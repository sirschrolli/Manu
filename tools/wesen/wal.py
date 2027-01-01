"""
Wale (Kostprobe für 2.0, seine Wahl in Runde 4: „Meer: nur Wale“; noch nicht im Spiel): Buckelwal, Pottwal, Blauwal, Schwertwal und Narwal aus dem Baukasten der Wesen.

Ein Wal ist ein Rumpf aus Querschnitten (Halbmesser und Höhe je Stelle der Länge), dazu Kiefer, Brustflossen, Rückenfinne und die waagerechte Schwanzfluke. Kopf ist +z, oben ist +y.

    python3 wal.py schau AUS.jpg [ART…]         je Art: von der Seite und schräg von vorn
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import ei, flecken, gedreht, kapsel, kasten, kugel, ohne, rauschen, schnitt, stoff, strang, vereint, weich, wo  # noqa: E402
from gestalt import Wesen  # noqa: E402

ARTEN: dict[str, tuple] = {}
SEITEN = ((1, "l"), (-1, "r"))
SCHWARZ = stoff("#0d0e12", dunkel=0.03, hell=0.8, glanz=1.0)
GLANZ = stoff("#f4f8ff", dunkel=0.75, hell=1.0, eigen=0.3)
ZAHN = stoff("#f2ead2", dunkel=0.5, hell=1.0, glanz=0.3)
MUND = stoff("#c77a7c", dunkel=0.25, hell=0.9, glanz=0.4)
POCKE = stoff("#d9d4c2", dunkel=0.4, hell=1.0, korn=0.5, zelle=0.5)


def art(name: str, titel: str):
    def f(g):
        ARTEN[name] = (g, titel)
        return g
    return f


def rumpf(stellen, hinten: float, vorn: float, rund: float = 2.0):
    """Ein Leib aus Querschnitten. ``stellen``: (z, Mitte y, halbe Breite, hoch, tief); dazwischen weich; begrenzt auf hinten…vorn. ``rund``: 2 rund, größer kantiger."""
    s = np.array(sorted(stellen), dtype=np.float64)

    def quer(z):
        # Catmull-Rom über die Stellen, damit der Umriss keine Ecken hat
        i = np.clip(np.searchsorted(s[:, 0], z) - 1, 0, len(s) - 2)
        t = np.clip((z - s[i, 0]) / np.maximum(s[i + 1, 0] - s[i, 0], 1e-6), 0, 1)
        a, b, c, d = (s[np.clip(i + k, 0, len(s) - 1), 1:] for k in (-1, 0, 1, 2))
        t = t[..., None]
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3)

    def f(p):
        z = p[..., 2]
        q = quer(np.clip(z, s[0, 0], s[-1, 0]))
        rx, ho, ti = (np.maximum(q[..., k], 0.15) for k in (1, 2, 3))
        y = p[..., 1] - q[..., 0]
        ry = np.where(y > 0, ho, ti)
        d = (np.power(np.power(np.abs(p[..., 0]) / rx, rund) + np.power(np.abs(y) / ry, rund), 1.0 / rund) - 1.0) * np.minimum(rx, ry)
        return np.maximum(d, np.maximum(hinten - z, z - vorn))
    f.quer = quer
    return f


def blatt(punkte, dicke: float):
    """Ein flaches Blatt in der x-z-Ebene um y = 0: ein Vieleck, in der Mitte ``dicke`` dick, zum Rand hin dünner."""
    v = np.array(punkte, dtype=np.float64)

    def f(p):
        x, z = p[..., 0], p[..., 2]
        d = np.full(x.shape, 1e9)
        innen = np.zeros(x.shape, bool)
        for (ax, az), (bx, bz) in zip(v, np.roll(v, -1, axis=0)):
            ex, ez = bx - ax, bz - az
            t = np.clip(((x - ax) * ex + (z - az) * ez) / (ex * ex + ez * ez), 0, 1)
            d = np.minimum(d, np.hypot(x - ax - t * ex, z - az - t * ez))
            hit = ((az > z) != (bz > z)) & (x < (bx - ax) * (z - az) / np.where(np.abs(bz - az) < 1e-9, 1e-9, bz - az) + ax)
            innen ^= hit
        r = np.where(innen, -d, d)
        h = dicke * np.clip(-r / (dicke * 2.2), 0.0, 1.0) ** 0.5 + 0.32
        return np.maximum(r, np.abs(p[..., 1]) - h)
    return f


def furchen(zahl: int, breit: float, unter: float, vorn: float, hinten: float, mitte=0.0):
    """Kehlfurchen: dunkle Linien längs am hellen Bauch."""
    def g(p, n):
        w = np.arctan2(np.abs(p[..., 0]), -(p[..., 1] - mitte))
        return (np.abs(((w * zahl / 1.5) % 1.0) - 0.5) < breit) & (p[..., 1] < unter) & (p[..., 2] < vorn) & (p[..., 2] > hinten)
    return g


class Wal:
    def __init__(self, name, lang, stellen, oben, bauch, muster=(), rund=2.0, teile=(0.50, 0.30, 0.14), fluke=(24.0, 9.0), flosse=None, finne=None, kiefer=None, auge=(0.0, 0.0, 0.0), augr=0.9,
                 blas=None, bauchgrenze=-0.2, glanz=True):
        """``lang``: ganze Länge; ``stellen`` in Anteilen: (Ort 0 hinten … 1 vorn, Mitte y, halbe Breite, hoch, tief) in Einheiten."""
        w = self.w = Wesen(name, art=name, verborgen=[], laengen=[lang], spinne={}, einzeln=[], hoch=0.0, fein=1.0, feiner={})
        L = lang
        z = self.z = lambda u: (u - 0.5) * L  # noqa: E731
        s = [(z(u), y, rx, ho, ti) for u, y, rx, ho, ti in stellen]
        ganz = self.ganz = rumpf(s, z(0.0), z(1.0), rund)
        quer = ganz.quer
        hell = (lambda p, n, g=bauchgrenze: (p[..., 1] - quer(np.clip(p[..., 2], s[0][0], s[-1][0]))[..., 0]) / np.maximum(quer(np.clip(p[..., 2], s[0][0], s[-1][0]))[..., 3], 0.2)
                < g + (rauschen(p, 9.0, 3) - 0.5) * 0.25, bauch)
        self.haut = oben.mit(flecken=(*muster, hell) if bauch is not None else tuple(muster))      # (der erste Fleck liegt obenauf: Furchen über dem hellen Bauch)
        # vier Glieder: Leib, Hüfte, Schwanz, Stiel – sie überlappen sich, damit beim Biegen nichts aufklafft
        g1, g2, g3 = 1 - teile[0], 1 - teile[0] - teile[1], 1 - teile[0] - teile[1] - teile[2]
        self.knick = (z(g1), z(g2), z(g3))
        y_ = lambda u: float(quer(np.array([z(u)]))[0, 0])  # noqa: E731
        leib = self.leib = w.k("leib", None, (0, y_(0.62), z(0.62)))
        huefte = w.k("huefte", "leib", (0, y_(g1), z(g1)))
        schw = w.k("schwanz", "huefte", (0, y_(g2), z(g2)))
        stiel = w.k("stiel", "schwanz", (0, y_(g3), z(g3)))
        ab = lambda f, a, b: schnitt(f, lambda p: a - p[..., 2], lambda p: p[..., 2] - b)  # noqa: E731
        vorn = ab(ganz, z(g1) - 2.0, z(1.0))
        if kiefer:
            k0, tief, breit, spalt = kiefer                                                      # (ab wo, Höhe der Lippe, Anteil der Breite, Spalt)
            lippe = lambda p, t=tief: t + spalt * np.clip((p[..., 2] - z(k0)) / (z(1.0) - z(k0)), 0, 1)  # noqa: E731
            unten = lambda p: np.maximum(p[..., 1] - lippe(p), z(k0) - p[..., 2])  # noqa: E731
            leib(schnitt(vorn, lambda p: -unten(p)), self.haut)
            kf = w.k("kiefer", "leib", (0, tief, z(k0)))
            schmal = lambda p: ganz(p * np.array([1.0 / breit, 1.0, 1.0])) * breit  # noqa: E731
            innen = lambda p, n: (n[..., 1] > 0.65) & (ganz(p * np.array([1.12, 1.0, 1.0])) < -1.2)  # noqa: E731   (nur innen: an der Lippe sähe man sonst rosa Sprenkel)
            kf(schnitt(ab(schmal, z(k0) - 1.0, z(1.0)), lambda p: p[..., 1] - lippe(p) + 0.35), self.haut.mit(flecken=(*self.haut.flecken, wo(innen, MUND))))
            self.kiefer = kf
        else:
            leib(vorn, self.haut)
        huefte(ab(ganz, z(g2) - 1.6, z(g1) + 1.6), self.haut)
        schw(ab(ganz, z(g3) - 1.2, z(g2) + 1.4), self.haut)
        stiel(ab(ganz, z(0.0), z(g3) + 1.0), self.haut)
        # Schwanzfluke: waagerecht, in der Mitte gekerbt
        fb, ft = fluke
        y0 = y_(0.0)
        fl = w.k("fluke", "stiel", (0, y0, z(0.0) + 1.0))
        u = [(0.0, 0.10), (0.20, 0.42), (0.55, 0.20), (1.0, -0.62), (0.62, -0.58), (0.28, -0.66), (0.06, -0.44), (0.0, -0.34)]
        form = [(x * fb, t * ft) for x, t in u] + [(-x * fb, t * ft) for x, t in reversed(u[1:-1])]
        fl(geschoben_(blatt(form, 1.25), (0, y0, z(0.0) + 0.5)), self.haut)
        # Brustflossen: an der Seite, nach hinten unten
        if flosse:
            u0, yf, lf, bf, winkel, unterseite = flosse
            for v, n in SEITEN:
                zf = z(u0)
                q = quer(np.array([zf]))[0]
                x0 = q[1] * math.sqrt(max(0.05, 1 - min(0.95, abs((yf - q[0]) / (q[3] if yf < q[0] else q[2]))) ** 2)) * 0.90
                f = w.k(f"flosse_{n}", "leib", (v * x0, yf, zf))
                p = [(0, bf * 0.5), (lf * 0.35, bf * 0.52), (lf * 0.75, bf * 0.18), (lf, -bf * 0.45), (lf * 0.82, -bf * 0.52), (lf * 0.4, -bf * 0.50), (0, -bf * 0.5)]
                b = blatt([(v * a, c) for a, c in p], 1.15)
                form = geschoben_(gedreht(b, (0, 0, 0), y=v * winkel[0], z=-v * winkel[1]), (v * x0, yf, zf))
                f(form, oben if unterseite is None else oben.mit(flecken=(wo(lambda p, n: n[..., 1] < 0.1, unterseite),)))
        if finne:
            u0, hf, bf, neig = finne
            zf = z(u0)
            yo = float(quer(np.array([zf]))[0] @ np.array([1, 0, 1, 0]))
            p = [(0, bf * 0.55), (hf * 0.5, bf * 0.18 - neig * 0.45), (hf, -neig), (hf * 0.92, -neig - bf * 0.10), (hf * 0.4, -bf * 0.30 - neig * 0.25), (0, -bf * 0.52)]
            b = blatt(p, 1.1)                                                                     # (Blatt in x-z, aufgestellt: x wird y)
            ziel = leib if u0 > g1 else huefte
            ziel(lambda q, b=b, yo=yo, zf=zf: b(np.stack([q[..., 1] - yo + 1.4, q[..., 0], q[..., 2] - zf], -1)), oben)
        # Augen: klein, tief an der Seite
        ua, ya, _ = auge
        za = z(ua)
        q = quer(np.array([za]))[0]
        xa = q[1] * (max(0.05, 1 - abs((ya - q[0]) / (q[3] if ya < q[0] else q[2])) ** rund)) ** (1 / rund)
        for v, n in SEITEN:
            leib(ei((v * (xa - 0.25), ya, za), (0.9 * augr, 1.25 * augr, 1.6 * augr)), oben.mit(hell=-0.5))
            leib(kugel((v * (xa + 0.20), ya, za), 0.82 * augr), SCHWARZ, wichtig=4)
            leib(kugel((v * (xa + 0.78 * augr), ya + 0.36 * augr, za + 0.3 * augr), 0.26 * augr), GLANZ, wichtig=6)
        # wo die Teile liegen (sonst suchte der Netzbauer nur in einem kleinen Würfel um den Ursprung)
        bx, ho, ti = max(a[2] for a in s) + 4, max(a[3] for a in s) + 5, max(a[4] for a in s) + 5
        raum = lambda sz, lo, hi: setattr(sz, "raum_hinweis", (lo, hi))  # noqa: E731
        hoch = ho + (finne[1] + 3 if finne else 0)
        raum(leib, (-bx, -ti, z(g1) - 4), (bx, hoch, z(1.0) + 46))
        raum(huefte, (-bx, -ti, z(g2) - 4), (bx, hoch, z(g1) + 4))
        raum(schw, (-bx, -ti, z(g3) - 4), (bx, ho, z(g2) + 4))
        raum(stiel, (-bx, -ti, z(0.0) - 4), (bx, ho, z(g3) + 4))
        raum(fl, (-fb - 3, y0 - 5, z(0.0) - ft * 0.75 - 3), (fb + 3, y0 + 5, z(0.0) + ft * 0.5 + 4))
        if kiefer:
            raum(self.kiefer, (-bx, -ti, z(kiefer[0]) - 4), (bx, 6, z(1.0) + 4))
        if flosse:
            lf = flosse[2] + 6
            for v, n in SEITEN:
                um = w.knochen[f"flosse_{n}"].um
                raum(w.knochen[f"flosse_{n}"].szene, (um[0] - (8 if v > 0 else lf), um[1] - lf, um[2] - lf), (um[0] + (lf if v > 0 else 8), um[1] + 8, um[2] + flosse[3] + 6))
        self.raum = raum
        self.seite = lambda u, y: float(quer(np.array([z(u)]))[0, 1] * max(0.0, 1 - abs((y - quer(np.array([z(u)]))[0, 0]) / quer(np.array([z(u)]))[0, 3 if y < quer(np.array([z(u)]))[0, 0] else 2]) ** rund) ** (1 / rund))  # noqa: E731
        self.oben_ = lambda u: float(quer(np.array([z(u)]))[0] @ np.array([1, 0, 1, 0]))  # noqa: E731


def geschoben_(f, um):
    um = np.asarray(um, dtype=np.float64)
    return lambda p: f(p - um)


@art("buckelwal", "Buckelwal")
def buckelwal() -> Wesen:
    oben = stoff("#39485a", dunkel=0.10, hell=0.84, glanz=0.5, korn=0.35, zelle=1.6)
    bauch = stoff("#e6ebe9", dunkel=0.42, hell=1.0, glanz=0.3)
    grau = stoff("#55677a", dunkel=0.2, hell=0.9, glanz=0.4)
    fu = furchen(7, 0.17, -2.5, 78, -22, 0.0)
    w = Wal("buckelwal", 176.0,
            [(0.0, 1.0, 2.6, 2.2, 2.2), (0.08, 0.6, 3.2, 4.0, 3.4), (0.22, 0.2, 7.6, 7.8, 7.0), (0.40, 0.0, 15.0, 13.6, 13.0), (0.58, 0.0, 19.6, 16.0, 17.6), (0.72, -0.4, 19.0, 14.4, 18.0),
             (0.84, -0.8, 15.6, 11.0, 14.6), (0.93, -1.0, 11.0, 7.4, 9.6), (0.985, -1.2, 6.2, 4.0, 4.6), (1.0, -1.2, 2.2, 1.6, 1.8)],
            oben, bauch, muster=(flecken(11.0, 0.70, grau, 5, lambda p, n: n[..., 1] > 0.2), wo(fu, stoff("#8794a0", dunkel=0.3, hell=0.95, glanz=0.3))), teile=(0.53, 0.22, 0.15), fluke=(35.0, 27.0), flosse=(0.70, -6.0, 62.0, 15.0, (26, 24), bauch),
            finne=(0.36, 8.0, 17.0, 6.0), kiefer=(0.72, -3.2, 1.03, 1.6), auge=(0.735, -2.6, 0), augr=1.5, bauchgrenze=-0.30)
    rng = random.Random(4)                                                                      # Höcker auf Kopf und Lippen, ein paar Seepocken
    for u in np.linspace(0.80, 0.975, 9):
        y = w.oben_(u)
        w.leib(ei((0, y + 0.1, w.z(u)), (1.15, 0.8, 1.3)), oben, wichtig=2)
        for v in (1, -1):
            x = w.seite(u, 3.4 if u < 0.94 else 1.6)
            w.leib(ei((v * x * 0.98, 3.4 if u < 0.94 else 1.6, w.z(u) + 1.4), (1.0, 1.0, 1.2)), oben, wichtig=2)
            w.kiefer(ei((v * w.seite(u, -5.6) * 1.0, -5.6 if u < 0.95 else -3.6, w.z(u)), (1.0, 1.0, 1.2)), oben, wichtig=2)
    for i in range(16):
        u, v, y = rng.uniform(0.74, 0.96), rng.choice((1, -1)), rng.uniform(-9.5, -5.0)
        w.kiefer(kugel((v * w.seite(u, y) * 1.02, y, w.z(u)), rng.uniform(0.6, 1.1)), POCKE, wichtig=3)
    return w.w


@art("pottwal", "Pottwal")
def pottwal() -> Wesen:
    oben = stoff("#4b4a50", dunkel=0.10, hell=0.82, glanz=0.45, korn=0.5, zelle=1.4)
    hell_ = stoff("#8d8a8a", dunkel=0.3, hell=0.95, glanz=0.3)
    weiss = stoff("#e4ded4", dunkel=0.45, hell=1.0)
    falten = lambda p, n: (np.abs(((p[..., 1] * 0.34 + np.sin(p[..., 2] * 0.16) * 0.55 + (rauschen(p, 7.0, 8) - 0.5) * 1.5) % 1.0) - 0.5) < 0.09) & (p[..., 2] < 20) & (p[..., 2] > -58) & (np.abs(n[..., 0]) > 0.35)  # noqa: E731
    w = Wal("pottwal", 200.0,
            [(0.0, 0.6, 2.6, 2.4, 2.4), (0.08, 0.3, 3.4, 4.8, 4.0), (0.22, 0.0, 8.2, 9.0, 8.4), (0.40, 0.0, 15.6, 14.8, 14.6), (0.56, 0.4, 18.8, 17.0, 16.8), (0.68, 1.0, 17.4, 17.4, 15.0),
             (0.82, 1.6, 15.2, 17.2, 13.4), (0.93, 2.0, 14.0, 16.6, 12.0), (0.98, 2.2, 12.6, 15.2, 10.6), (1.0, 2.2, 11.0, 13.6, 9.2)],
            oben, None, muster=(wo(falten, oben.mit(hell=-0.7)), wo(lambda p, n: p[..., 1] + (rauschen(p, 6.0, 12) - 0.5) * 9.0 < -12.5, hell_)), rund=2.7, teile=(0.55, 0.22, 0.14), fluke=(33.0, 25.0), flosse=(0.60, -9.0, 20.0, 13.0, (30, 30), None),
            finne=(0.34, 4.6, 22.0, 3.0), auge=(0.60, -7.4, 0), augr=1.35)
    z = w.z
    # schmaler Unterkiefer, innen weiß, mit einer Reihe Zähne
    kf = w.w.k("kiefer", "leib", (0, -11.0, z(0.66)))
    w.raum(kf, (-8, -20, z(0.63)), (8, -4, z(1.0)))
    kf(weich(1.6, kapsel((0, -12.6, z(0.66)), (0, -12.0, z(0.90)), 4.2, 2.6), kapsel((0, -12.0, z(0.90)), (0, -11.6, z(0.965)), 2.6, 2.0)), oben.mit(flecken=(wo(lambda p, n: n[..., 1] > 0.5, weiss), wo(lambda p, n: p[..., 2] > z(0.93), weiss))))
    for i, u in enumerate(np.linspace(0.74, 0.955, 11)):
        for v in (1, -1):
            x = np.interp(u, (0.74, 0.96), (2.7, 1.5))
            kf(kapsel((v * x, -10.4, z(u)), (v * x * 1.02, -8.6, z(u)), 0.62, 0.32), ZAHN, wichtig=3)
    w.leib(schnitt(ei((0, -11.2, z(0.83)), (6.4, 2.2, z(0.975) - z(0.83))), lambda p: p[..., 1] + 9.6), weiss, wichtig=2)
    rng = random.Random(9)                                                                      # Narben alter Kämpfe: helle Striche am Kopf
    for i in range(12):
        v, u, y = rng.choice((1, -1)), rng.uniform(0.74, 0.95), rng.uniform(-3, 11)
        du, dy = rng.uniform(0.02, 0.05), rng.uniform(-4.0, 4.0)
        w.leib(kapsel((v * w.seite(u, y), y, z(u)), (v * w.seite(u + du, y + dy), y + dy, z(u + du)), 0.42, 0.25), hell_, wichtig=2)
    return w.w


@art("blauwal", "Blauwal")
def blauwal() -> Wesen:
    oben = stoff("#4f7188", dunkel=0.14, hell=0.88, glanz=0.5)
    hell_ = stoff("#86a7b8", dunkel=0.3, hell=0.97, glanz=0.4)
    bauch = stoff("#b9ccd0", dunkel=0.4, hell=1.0, glanz=0.3)
    fu = furchen(9, 0.15, -2.0, 134, -14, 0.0)
    w = Wal("blauwal", 288.0,
            [(0.0, 1.0, 2.8, 2.6, 2.6), (0.07, 0.8, 3.6, 5.2, 4.2), (0.20, 0.4, 8.6, 9.4, 8.6), (0.38, 0.0, 17.0, 16.0, 15.6), (0.56, -0.4, 22.6, 18.6, 21.0), (0.70, -0.8, 23.6, 17.6, 22.4),
             (0.82, -0.8, 21.6, 14.2, 19.0), (0.92, -0.6, 16.6, 9.8, 13.2), (0.98, -0.4, 9.4, 5.6, 6.6), (1.0, -0.4, 3.4, 2.4, 2.6)],
            oben, bauch, muster=(flecken(8.0, 0.60, hell_, 21, lambda p, n: p[..., 1] > -6), wo(fu, hell_.mit(hell=-0.5))), teile=(0.55, 0.23, 0.14), fluke=(39.0, 27.0), flosse=(0.70, -8.0, 36.0, 13.0, (34, 26), bauch),
            finne=(0.25, 5.4, 11.0, 5.0), kiefer=(0.73, -3.0, 1.05, 2.4), auge=(0.745, -2.2, 0), augr=1.5, bauchgrenze=-0.34)
    w.leib(weich(2.0, ei((0, w.oben_(0.80) + 0.2, w.z(0.80)), (2.6, 2.2, 8.0)), ei((0, w.oben_(0.90) - 0.2, w.z(0.89)), (1.0, 1.4, 20.0))), oben)          # Kiel und Blasloch
    return w.w


@art("schwertwal", "Schwertwal")
def schwertwal() -> Wesen:
    oben = stoff("#20242c", dunkel=0.05, hell=0.74, glanz=0.9)
    weiss = stoff("#f2f4f2", dunkel=0.5, hell=1.0, glanz=0.5)
    grau = stoff("#8b95a0", dunkel=0.3, hell=0.95, glanz=0.5)
    L = 112.0
    z = lambda u: (u - 0.5) * L  # noqa: E731
    augen = lambda p, n: (((p[..., 1] - 3.6) / 2.6) ** 2 + ((p[..., 2] - z(0.835)) / 6.6) ** 2 < 1.0) & (np.abs(p[..., 0]) > 3)  # noqa: E731
    sattel = lambda p, n: (((p[..., 1] - 6.0) / 6.0) ** 2 + ((p[..., 2] - z(0.43)) / 8.0) ** 2 < 1.0) & (p[..., 2] < z(0.49))  # noqa: E731
    flanke = lambda p, n: (p[..., 1] < 1.5 - ((p[..., 2] - z(0.36)) / 11.0) ** 2 * 5.0) & (np.abs(p[..., 2] - z(0.36)) < 11.0)  # noqa: E731
    w = Wal("schwertwal", L,
            [(0.0, 0.4, 1.8, 1.8, 1.8), (0.08, 0.3, 2.2, 3.2, 2.8), (0.22, 0.0, 5.6, 6.2, 5.8), (0.40, 0.0, 10.4, 10.4, 9.8), (0.56, 0.0, 12.4, 12.0, 11.4), (0.72, 0.0, 11.6, 10.8, 10.6),
             (0.86, -0.2, 8.6, 7.8, 7.6), (0.95, -0.4, 5.6, 4.8, 4.8), (0.99, -0.5, 3.0, 2.8, 2.6), (1.0, -0.5, 1.8, 1.6, 1.6)],
            oben, weiss, muster=(wo(flanke, weiss), wo(sattel, grau), wo(augen, weiss)), teile=(0.55, 0.22, 0.14), fluke=(19.0, 15.0), flosse=(0.72, -5.0, 17.0, 12.0, (22, 34), None),
            finne=(0.52, 21.0, 17.0, 7.0), kiefer=(0.84, -2.4, 0.94, 0.8), auge=(0.865, 0.2, 0), augr=0.95, bauchgrenze=-0.56)
    for u in np.linspace(0.885, 0.975, 6):
        for v in (1, -1):
            x = w.seite(u, -2.0) * 0.80
            w.kiefer(kapsel((v * x, -2.4, z(u)), (v * x, -1.1, z(u)), 0.45, 0.22), ZAHN, wichtig=3)
    return w.w


@art("narwal", "Narwal")
def narwal() -> Wesen:
    oben = stoff("#7c8894", dunkel=0.2, hell=0.94, glanz=0.5)
    dunkel = stoff("#3f4854", dunkel=0.12, hell=0.8, glanz=0.5)
    bauch = stoff("#eef1ee", dunkel=0.5, hell=1.0, glanz=0.3)
    horn = stoff("#eadfc2", dunkel=0.4, hell=1.0, glanz=0.4)
    L = 84.0
    w = Wal("narwal", L,
            [(0.0, 0.3, 1.5, 1.5, 1.5), (0.09, 0.2, 1.9, 2.6, 2.4), (0.24, 0.0, 5.0, 5.2, 5.0), (0.42, 0.0, 8.4, 8.2, 8.0), (0.60, 0.0, 9.6, 9.0, 9.0), (0.78, 0.0, 8.4, 8.2, 7.8),
             (0.90, 0.2, 6.6, 6.8, 5.8), (0.97, 0.3, 4.6, 5.0, 3.8), (1.0, 0.2, 2.8, 3.2, 2.4)],
            oben, bauch, muster=(flecken(3.0, 0.56, dunkel, 31, lambda p, n: p[..., 1] > -5.5), flecken(1.7, 0.70, dunkel, 33, lambda p, n: p[..., 1] > -7.0)), teile=(0.55, 0.22, 0.14), fluke=(14.0, 12.0),
            flosse=(0.74, -4.6, 10.0, 7.0, (20, 30), None), finne=(0.46, 1.6, 16.0, 1.0), auge=(0.885, 0.4, 0), augr=0.8, bauchgrenze=-0.42)
    z = w.z
    def gewunden(p, a=z(0.985), b=z(0.985) + 40.0):                                             # der gedrehte Stoßzahn
        t = np.clip((p[..., 2] - a) / (b - a), 0, 1)
        r = 1.15 * (1 - t) ** 0.8 + 0.18
        x, y = p[..., 0] + 0.9, p[..., 1] - 0.2
        w_ = np.arctan2(y, x) + t * 34.0
        d = np.hypot(x, y) - r * (1.0 + 0.16 * np.cos(w_ * 2.0))
        return np.maximum(d, np.maximum(a - 3.0 - p[..., 2], p[..., 2] - b))
    zahn = w.w.k("zahn", "leib", (0.9, 0.2, z(0.97)))                                            # eigener Knochen in feineren Würfeln: sonst zerfiele die Spitze
    zahn(gewunden, horn.mit(flecken=(wo(lambda p, n: np.cos(np.arctan2(p[..., 1] - 0.2, p[..., 0] + 0.9) * 1.0 + np.clip((p[..., 2] - z(0.985)) / 40.0, 0, 1) * 34.0) > 0.55, horn.mit(hell=-0.28)),)))
    w.raum(zahn, (-4, -3, z(0.985) - 4), (3, 4, z(0.985) + 42))
    w.w.info["feiner"]["zahn"] = 4
    return w.w


def schwung(k: float = 1.0, maul: float = 0.0, seite: float = 0.0) -> dict:
    """Haltung beim Schwimmen: der Schwanz schlägt auf und ab (``k`` −1 … 1), der Leib gleicht es aus; ``maul`` in Grad offen, ``seite`` biegt ihn zur Seite."""
    from ansehen import drehung
    d = lambda x=0.0, y=0.0, z=0.0: (drehung(x, y, z), None, None)  # noqa: E731
    return {"leib": d(-3.0 * k, -seite * 0.5), "huefte": d(7.0 * k, seite), "schwanz": d(10.0 * k, seite * 1.1), "stiel": d(9.0 * k, seite * 0.8), "fluke": d(-20.0 * k),
            "kiefer": d(maul), "flosse_l": d(0, 0, 8 * k), "flosse_r": d(0, 0, -8 * k)}


def taucher() -> Wesen:
    """Ein Mensch zum Vergleich (1,8 Blöcke lang), liegend."""
    w = Wesen("taucher", art="taucher", verborgen=[], laengen=[32.0], spinne={}, einzeln=[], hoch=0.0, fein=1.0, feiner={})
    haut, haar = stoff("#d8a07a", dunkel=0.35, hell=1.0), stoff("#5a3a22", dunkel=0.2, hell=0.9)
    hemd, hose, schuh = stoff("#b8442e", dunkel=0.25, hell=0.95), stoff("#3a4a6a", dunkel=0.2, hell=0.9), stoff("#3a2c20", dunkel=0.2, hell=0.8)
    k = w.k("leib", None, (0, 0, 0))
    k(kasten((0, 1.0, 14.0), (4.0, 4.0, 4.0)), haut)
    k(kasten((0, 2.4, 13.0), (4.4, 3.4, 4.0)), haar, wichtig=2)
    k(kasten((0, 0, 4.0), (4.0, 2.2, 6.0)), hemd)
    for v in (1, -1):
        k(gedreht(kasten((v * 6.0, 0, 8.0), (1.9, 1.9, 6.0)), (v * 6.0, 0, 9.0), y=-v * 30.0), hemd)
        k(gedreht(kasten((v * 2.1, 0, -7.5), (1.9, 1.9, 6.0)), (v * 2.0, 0, -2.0), x=v * 10.0), hose)
        k(gedreht(kasten((v * 2.1, 0, -13.2), (2.0, 2.0, 1.2)), (v * 2.0, 0, -2.0), x=v * 10.0), schuh, wichtig=2)
    k.raum_hinweis = ((-14, -8, -18), (14, 8, 20))
    return w


def tiefe(breit: int, hoch: int, saat: int = 1):
    """Ein Bild vom Meer unter Wasser: oben hell, unten dunkel, schräge Lichtbahnen, Schwebteilchen (float 0…255)."""
    rng = np.random.default_rng(saat)
    y = np.linspace(0, 1, hoch)[:, None, None]
    oben, mitte, unten = (np.array(c, dtype=np.float32) for c in ((74, 158, 190), (26, 96, 140), (8, 36, 66)))
    a = np.where(y < 0.5, oben + (mitte - oben) * (y * 2) ** 0.8, mitte + (unten - mitte) * (y * 2 - 1).clip(0) ** 0.9) * np.ones((1, breit, 1))
    xx, yy = np.meshgrid(np.arange(breit), np.arange(hoch))
    bahn = np.zeros((hoch, breit))
    for _ in range(9):
        x0, b, s = rng.uniform(-0.1, 1.1) * breit, rng.uniform(10, 46), rng.uniform(0.25, 1.0)
        bahn += s * np.exp(-((xx - x0 - yy * 0.34) / (b * (1 + yy / hoch * 1.2))) ** 2)
    a = a + (bahn * (1 - yy / hoch) ** 1.4)[..., None] * np.array([34, 46, 44])
    for _ in range(110):
        x, yv, g = rng.integers(0, breit - 4), rng.integers(0, hoch - 4), rng.integers(2, 5)
        a[yv:yv + g, x:x + g] += rng.uniform(8, 34)
    return a.clip(0, 255).astype(np.float32)


def unter_wasser(nz, L, groesse, yaw, pitch, nah=1.0, pose=None, saat=1, mensch=None, versatz=(0.0, 0.0), vor=0.0):
    """Ein Wal unter Wasser; was weiter weg ist, versinkt im Blau."""
    from PIL import Image
    from ansehen import Buehne
    b = Buehne(*groesse)
    b.rgb[:] = np.asarray(Image.fromarray(tiefe(groesse[0], groesse[1], saat).astype(np.uint8)).resize((b.W, b.H), Image.BILINEAR), dtype=np.float32)
    grund = b.rgb.copy()
    weite = L / 16.0 * nah * (1.9 / (groesse[0] / groesse[1]))
    b.camera(yaw=yaw, pitch=pitch, dist=weite, target=(versatz[0], 24.0 - versatz[1], -vor), fov=32)          # (vor: nach vorn zum Kopf hin; in der Bühne ist vorn −z)
    b.zeige(nz, pose, licht=1.25)
    if mensch is not None:
        m, at, hoch, dreh = mensch
        b.zeige(m, None, at=at, hoch=hoch, yaw=dreh)
    da = b.z > 0
    fern = np.zeros_like(b.z)
    fern[da] = 1.0 / b.z[da]
    k = np.clip((fern / (weite * 16.0) - 0.55) * 0.42, 0.05, 0.55)[..., None]
    b.rgb[:] = np.where(da[..., None], b.rgb * (1 - k) + np.array([30, 104, 146], dtype=np.float32) * k, grund)
    return b.image()


def sprung(nz, groesse, saat=3):
    """Der Buckelwal springt aus dem Meer: Abendhimmel, Wellen, Gischt."""
    from PIL import Image
    from ansehen import Buehne, drehung
    rng = np.random.default_rng(saat)
    b = Buehne(*groesse)
    W, H = groesse
    y = np.linspace(0, 1, H)[:, None, None]
    himmel = np.where(y < 0.55, np.array([58, 78, 128.0]) + (np.array([236, 150, 104.0]) - np.array([58, 78, 128.0])) * (y / 0.55) ** 1.25, np.array([250, 196, 132.0])) * np.ones((1, W, 1))
    xx, yy = np.meshgrid(np.arange(W), np.arange(H))
    sx, sy = W * 0.80, H * 0.335
    himmel = himmel + np.exp(-(((xx - sx) ** 2 + (yy - sy) ** 2) / (2 * (H * 0.16) ** 2)))[..., None] * np.array([60, 52, 30])
    s = H * 0.055
    himmel[(np.abs(xx - sx) < s) & (np.abs(yy - sy) < s)] = (255, 240, 198)
    g = 14                                                                                       # Wolken aus Klötzen
    wolke = np.asarray(Image.fromarray(rng.random((H // g // 3 + 2, W // g // 7 + 2)).astype(np.float32)).resize((W // g + 1, H // g + 1), Image.BICUBIC))
    wolke = np.kron(wolke > 0.66, np.ones((g, g), bool))[:H, :W] & (yy < H * 0.36)
    himmel[wolke] = himmel[wolke] * 0.45 + np.array([255, 214, 190]) * 0.55
    b.rgb[:] = np.asarray(Image.fromarray(himmel.clip(0, 255).astype(np.uint8)).resize((b.W, b.H), Image.NEAREST), dtype=np.float32)
    b.camera(yaw=52, pitch=7, dist=15.6, target=(-6, 24.0 - 64.0, 0), fov=40)
    # das Meer: große Fläche aus Bildpunkten, hell, wo die Sonne glitzert, Schaum um den Wal
    n = 2560
    bl = 320.0                                                                                   # Blöcke im Quadrat
    r = lambda k: np.asarray(Image.fromarray(rng.random((k, k)).astype(np.float32)).resize((n, n), Image.BICUBIC))  # noqa: E731
    w = r(n // 3) * 0.5 + r(n // 11) * 0.8 + r(n // 45) * 0.7
    w = np.kron(w[::2, ::2], np.ones((2, 2)))
    a = np.zeros((n, n, 4), np.float32)
    a[..., :3] = np.array([26, 74, 104]) + (w[..., None] - 1.0) * np.array([70, 78, 74])
    a[w > 1.34, :3] = (214, 170, 140)
    gx, gz = np.meshgrid((np.arange(n) + 0.5) / n * bl - bl / 2, (np.arange(n) + 0.5) / n * bl - bl / 2)
    weg = np.hypot(gx, gz - 0.3)
    schaum = np.exp(-((weg - 2.1) / 1.15) ** 2) * 1.25 + np.exp(-((weg - 5.0) / 0.55) ** 2) * 0.55 + np.exp(-((weg - 7.6) / 0.45) ** 2) * 0.35
    fleck = np.kron(rng.random((n // 2, n // 2)), np.ones((2, 2)))
    a[fleck < schaum, :3] = (240, 246, 248)
    a[..., 3] = 255
    b.floor(size=bl, tex=a.clip(0, 255).astype(np.uint8))
    pose = {"leib": (drehung(-64, 0, 26), (0, 58, -4), None), "huefte": (drehung(14), None, None), "schwanz": (drehung(18), None, None), "stiel": (drehung(10), None, None),
            "flosse_l": (drehung(-10, 0, 62), None, None), "flosse_r": (drehung(-14, 0, -46), None, None), "kiefer": (drehung(3), None, None)}
    b.zeige(nz, pose, licht=1.45, toenung=(1.06, 0.99, 0.92))
    # Gischt: Würfelchen, die hochfliegen und fallen
    weiss = np.full((2, 2, 4), 255, np.uint8)
    rechts, hoch = b.cam.T @ np.array([1.0, 0, 0]), b.cam.T @ np.array([0, 1.0, 0])
    m = 1500
    wi, ra = rng.uniform(0, 2 * math.pi, m), np.abs(rng.normal(0, 1.0, m)) * 30 + 16
    hh = np.abs(rng.normal(0, 1.0, m)) * 30 * np.exp(-((ra - 22) / 26) ** 2) + rng.uniform(0, 5, m)
    ort = np.stack([np.cos(wi) * ra, 24.0 - hh, np.sin(wi) * ra], -1)
    gr = rng.uniform(0.5, 2.0, m) * np.where(hh > 34, 0.6, 1.0)
    # dazu Wasser, das vom Wal herabrinnt
    k = 420
    t = rng.uniform(0, 1, k)
    tr = np.stack([rng.normal(0, 13, k), 24.0 - t * 96 - rng.uniform(0, 6, k), rng.normal(0, 13, k) + t * 22], -1)
    ort, gr = np.concatenate([ort, tr]), np.concatenate([gr, rng.uniform(0.35, 1.0, k)])
    e = np.stack([-rechts + hoch, rechts + hoch, rechts - hoch, -rechts - hoch])
    ecken_ = ort[:, None] + gr[:, None, None] * e[None]
    uv = np.tile(np.array([[0, 2], [2, 2], [2, 0], [0, 0]], dtype=np.float64), (len(ort), 1, 1))
    ton = np.stack([rng.uniform(0.86, 1.0, len(ort))] * 3, -1) * np.array([0.97, 0.98, 1.0])
    b._emit(ecken_, uv, ton, weiss, None)
    return b.image()


TAFEL = {"buckelwal": "11 Blöcke lang", "pottwal": "12 Blöcke lang", "blauwal": "18 Blöcke lang", "schwertwal": "7 Blöcke lang", "narwal": "5 Blöcke, mit Stoßzahn 8"}


def tafel(aus: str) -> None:
    """Die Tafel fürs Handy: oben der springende Buckelwal, darunter alle fünf."""
    from PIL import Image, ImageDraw, ImageFont
    from ansehen import SCHRIFT
    from gestalt import netz
    nz = {n: netz(ARTEN[n][0](), fein=1.0) for n in ARTEN}
    mensch = netz(taucher(), fein=1.0)
    B, R = 1200, 12
    bild = Image.new("RGB", (B, 2200), (14, 18, 26))
    d = ImageDraw.Draw(bild)
    f = lambda s, art="ExtraBold": ImageFont.truetype(SCHRIFT.format(art), s)  # noqa: E731
    d.text((B / 2, 52), "Wale im Meer?", font=f(58), fill=(244, 232, 204), anchor="mm")
    y = 104
    oben = sprung(nz["buckelwal"], (B - 2 * R, 700))
    bild.paste(oben, (R, y))
    y += oben.height + R
    b2 = (B - 3 * R) // 2
    reihen = [[("buckelwal", b2, 380), ("pottwal", b2, 380)], [("blauwal", B - 2 * R, 440)], [("schwertwal", b2, 380), ("narwal", b2, 380)]]
    sicht = {"buckelwal": (62, 8, 1.06, schwung(0.8), (0, 0)), "pottwal": (62, 6, 1.14, schwung(-0.6, maul=17), (0, 0)), "blauwal": (70, 7, 1.10, schwung(0.7), (0, 0)),
             "schwertwal": (58, 9, 1.16, schwung(-0.8, maul=8), (0, 4)), "narwal": (54, 8, 1.60, schwung(0.8), (0, 0))}
    for nr, reihe in enumerate(reihen):
        x = R
        for n, b, h in reihe:
            L = ARTEN[n][0]().info["laengen"][0]
            yaw, pitch, nah, pose, um = sicht[n]
            m = (mensch, (14.0, 30.0), 44.0, 0.0) if n == "blauwal" else None
            im = unter_wasser(nz[n], L, (b, h), yaw, pitch, nah, pose, saat=10 + nr * 3 + (x > R), mensch=m, versatz=um, vor={"narwal": 22.0, "blauwal": 12.0}.get(n, 0.0))
            bild.paste(im, (x, y))
            if m:
                d.text((x + 636, y + 62), "Du", font=f(26), fill=(255, 250, 236), stroke_width=3, stroke_fill=(8, 26, 44), anchor="lm")
            d.text((x + 18, y + 14), ARTEN[n][1], font=f(38), fill=(255, 250, 236), stroke_width=3, stroke_fill=(8, 26, 44))
            d.text((x + 19, y + 62), TAFEL[n], font=f(24, "SemiBold"), fill=(206, 230, 240), stroke_width=2, stroke_fill=(8, 26, 44))
            x += b + R
        y += h + R
    bild = bild.crop((0, 0, B, y))
    bild.save(aus, quality=90)
    print(aus, bild.size)


def main() -> None:
    from ansehen import Buehne, bogen, lagen  # noqa: F401
    from gestalt import netz
    was, aus, *namen = sys.argv[1:]
    if was == "tafel":
        tafel(aus)
        return
    bilder, titel = [], []
    for n in namen or list(ARTEN):
        g, t = ARTEN[n]
        w = g()
        nz = netz(w, fein=1.0)
        L = w.info["laengen"][0]
        for yaw, pitch, d in ((90.0, 4.0, 1.0), (38.0, 12.0, 0.92)):
            b = Buehne(760, 400, sky=((18, 62, 96), (8, 26, 48)))
            b.camera(yaw=yaw, pitch=pitch, dist=L / 16 * 1.12 * d, target=(0, 24.0, 0), fov=32)
            b.zeige(nz)
            bilder.append(b.image())
            titel.append(t if yaw == 90.0 else t + " vorn")
        print(n, len(nz.flaechen), "Flächen")
    bogen(bilder, 2, aus, titel)


if __name__ == "__main__":
    main()
