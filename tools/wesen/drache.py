"""
Drachen (2.0, Teil 8). Ein Drache besteht aus Gliedern, die jedes für sich gerade gebaut sind (Hals und Schwanz längs z, Beine längs y, Flügelarme und Finger längs x);
erst die Haltung biegt sie. So liegen Schuppen und Platten immer sauber in den Würfeln. Zwischen den Fingern spannt sich eine Flughaut (Haut), die im Spiel aus den Knochen
ausgerechnet wird: Sie bleibt straff, faltet sich und bläht sich.

Maße in Bildpunkten (16 = 1 Block) für einen ausgewachsenen Drachen; das Spiel macht ihn je nach Alter kleiner oder größer.

    python3 drache.py schau AUS.jpg [ART…] [-alter N]     je Art: schräg von vorn, von der Seite, von hinten
    python3 drache.py kopf AUS.jpg [ART…]                 der Kopf aus der Nähe
"""
from __future__ import annotations

import math
import random
import sys
from dataclasses import dataclass, field, replace
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ansehen import drehung  # noqa: E402
from formen import (V, _v, brocken, ei, fetzen, gedreht, kapsel, kasten, kristall, kugel, ohne, rau, rauschen, schnitt, stoff, strang, ueber, vereint, vieleck, weich, wo)  # noqa: E402
from gestalt import Wesen  # noqa: E402
from szene import Stoff  # noqa: E402

SEITEN = ((1, "l"), (-1, "r"))
ALTER = ("schluepfling", "jung", "halb", "gross", "alt")
ARTEN: dict[str, "Bau"] = {}


# ------------------------------------------------------------------ Rohre mit Schuppen

def _hash(i, j, saat: int):
    h = np.sin(i * 127.1 + j * 311.7 + saat * 74.7) * 43758.5453
    return h - np.floor(h)


class Rohr:
    """
    Ein Glied längs einer Achse: Stützstellen (entlang, Mitte hoch, halbe Breite, halbe Höhe oben, unten). {@code achse}: "z" (entlang = z, hoch = y),
    "y" (Beine: entlang = −y, hoch = z, also vorn) oder "x" (Flügel: entlang = |x|, hoch = y). {@code quer}: seitliche Mitte.
    """

    def __init__(self, stuetzen, achse="z", quer=0.0, n=2.8, von=None, bis=None, seite=1):
        s = np.array(sorted(stuetzen), np.float32)
        self.s, self.achse, self.quer, self.n, self.seite = s, achse, quer, n, seite
        self.von = float(s[0, 0]) if von is None else von
        self.bis = float(s[-1, 0]) if bis is None else bis
        t = np.linspace(s[0, 0], s[-1, 0], 160)
        from scipy.interpolate import PchipInterpolator
        self.t = t.astype(np.float32)
        self.w = [PchipInterpolator(s[:, 0], s[:, k])(t).astype(np.float32) for k in range(1, 5)]

    def lage(self, p: V):
        """(entlang, seitlich, hoch)"""
        if self.achse == "z":
            return p[..., 2], p[..., 0] - self.quer, p[..., 1]
        if self.achse == "y":
            return -p[..., 1], (p[..., 0] - self.quer) * self.seite, p[..., 2]
        return p[..., 0] * self.seite, p[..., 2] - self.quer, p[..., 1]

    def masse(self, e):
        return [np.interp(e, self.t, w) for w in self.w]

    def rund(self, p: V):
        """entlang, Winkel (0 oben, ±π unten), Abstand zur Oberfläche ohne Schuppen, mittlerer Halbmesser"""
        e, x, y = self.lage(p)
        ec = np.clip(e, self.von, self.bis)
        m, a, bo, bu = self.masse(ec)
        dy = y - m
        b = np.where(dy > 0, bo, bu)
        rho = (np.abs(x / a) ** self.n + np.abs(dy / b) ** self.n) ** (1.0 / self.n)
        r = np.minimum(a, b)
        d = (rho - 1.0) * r
        dz = np.abs(e - ec)
        d = np.where(dz > 0, np.sqrt(np.maximum(d + r, 0) ** 2 + (dz * 1.25) ** 2) - r, d)
        return e, np.arctan2(x / a, dy / b), d, (a + 0.5 * (bo + bu)) * 0.5

    def __call__(self, p: V) -> V:
        return self.rund(p)[2]


@dataclass
class Schuppung:
    """Wie ein Glied beschuppt ist: Reihenlänge, Breite einer Schuppe, Höhe; ab welchem Winkel der Bauch beginnt; wie spitz und hoch die Schuppen oben sind."""
    lang: float = 5.5
    breit: float = 6.0
    hoch: float = 1.5
    bauch: float = 2.15
    kamm: float = 0.55
    kammhoch: float = 1.2
    saat: int = 1
    akzent: float = 0.34
    akzentoben: float = 0.75
    streu: float = 1.0
    dreh: int = 1                    # 1: freie Kante zeigt gegen die Laufrichtung (nach hinten), −1: andersherum
    fuge: float = 1.0                # so breit ist die Fuge zwischen zwei Schuppen (ein Würfel)
    kante: float = 1.7               # um so viel heller ist ihre freie Kante


class Schuppen:
    """
    Rechnet zu jedem Punkt eines Rohrs seine Schuppe aus. Jede ist eine Platte mit runder freier Kante, ringsum eine Fuge, so breit wie ein Würfel; die Reihen
    sind versetzt wie Ziegel. Oben auf dem Rücken stehen die Platten hinten ab.
    """

    def __init__(self, r: Rohr, s: Schuppung):
        self.r, self.s = r, s

    def teilung(self, i, w):
        s = self.s
        _, a, bo, bu = self.r.masse((i + 0.5) * s.lang * s.dreh)
        rr = (a + 0.5 * (bo + bu)) * 0.5
        n = np.maximum(4.0, np.rint(2 * s.bauch * rr / s.breit))
        return rr, n, (w + s.bauch) / (2 * s.bauch) * n + 0.5 * np.mod(i, 2)

    def reihe_(self, i, w):
        return np.floor(self.teilung(i, w)[2])

    def _zelle(self, p: V):
        e, w, d, _ = self.r.rund(p)
        s = self.s
        e = e * s.dreh
        aw = np.abs(w)
        unten = aw > s.bauch

        def reihe(i):
            rr, n, c = self.teilung(i, w)
            j = np.floor(c)
            return j, (0.5 - np.abs(c - j - 0.5)) * 2 * s.bauch * rr / n, np.abs(2 * (c - j) - 1)

        i = np.floor(e / s.lang)
        u = e - i * s.lang                                                          # Bildpunkte von der freien Kante der Reihe an
        j, dv, k = reihe(i)
        oben = np.clip(1.0 - aw / max(1e-3, s.kamm * 2), 0, 1)
        kante = s.lang * (0.34 + 0.22 * oben) * k ** 2.0                             # so weit weicht die freie Kante an den Ecken zurück
        drunter = u < kante                                                          # dort schaut die nächste Reihe hervor
        j1, dv1, k1 = reihe(i - 1)
        i2, j2 = np.where(drunter, i - 1, i), np.where(drunter, j1, j)
        u2 = np.where(drunter, u + s.lang, u)
        tief = drunter & (kante - u < s.fuge)                                        # der Absatz unter der freien Kante: Nur er ist wirklich vertieft
        fuge = np.where(drunter, (dv1 < s.fuge * 0.5) | tief, dv < s.fuge * 0.5)
        rest = np.where(drunter, 0.0, u - kante)                                     # Abstand zur freien Kante (auf der Platte)
        self.tief = tief
        return e, w, d, i2, j2, u2, fuge, unten, oben, rest

    def _bauch(self, e):
        l = self.s.lang * 1.08
        ib = np.floor(e / l)
        return ib, e - ib * l, l

    def form(self, p: V) -> V:
        s = self.s
        e, w, d, i, j, u, fuge, unten, oben, rest = self._zelle(p)
        # erhaben sind nur ganze Reihen und einzelne Schuppen (gerade Kanten: das spart Flächen); wie rund sie sind, ist gemalt
        i0 = np.floor(e / s.lang)
        u0 = e - i0 * s.lang
        c = self.reihe_(i0, w)
        h = np.where(u0 > s.lang - s.fuge, 0.0, 1.0)
        dick = _hash(i0, c, s.saat + 5) < (0.22 + 0.30 * oben)
        h = h * (1.0 + np.where(dick, (0.62 + 0.38 * s.kammhoch * oben), 0.0))
        _, ub, _ = self._bauch(e)
        hb = np.where(ub > s.lang * 1.08 - s.fuge, 0.0, 1.0)
        return d - np.where(d < 5.0, np.where(unten, hb, h) * s.hoch, 0.0)

    def muster(self, p: V, n: V) -> V:
        s = self.s
        e, w, d, i, j, u, fuge, unten, oben, rest = self._zelle(p)
        t = (_hash(i, j, s.saat) - 0.5) * 2.4 * s.streu
        t = t + np.where(rest < s.fuge * 1.05, s.kante, 0.0) - np.clip((u / s.lang - 0.55) / 0.6, 0, 1) * 1.5
        t = np.where(fuge, -3.4, t)
        ib, ub, l = self._bauch(e)
        tb = np.where(ub < s.fuge * 1.05, 1.0, 0.0) - np.clip((ub / l - 0.5) / 0.5, 0, 1) * 1.4 + (_hash(ib, 3.0, s.saat) - 0.5) * 0.9
        tb = np.where(ub > l - s.fuge, -3.0, tb)
        return np.where(unten, tb, t)

    def ist_bauch(self, p: V, n: V) -> V:
        return np.abs(self.r.rund(p)[1]) > self.s.bauch

    def ist_akzent(self, p: V, n: V) -> V:
        s = self.s
        e, w, d, i, j, u, fuge, unten, oben, rest = self._zelle(p)
        return ~unten & (_hash(i, j, s.saat + 11) < s.akzent + (s.akzentoben - s.akzent) * np.clip(1.9 - np.abs(w) / 0.75, 0, 1))

    def ist_glut(self, p: V, n: V, wo_=None) -> V:
        """In den Fugen zwischen den Schuppen (für Glut, die durchscheint)."""
        e, w, d, i, j, u, fuge, unten, oben, rest = self._zelle(p)
        m = fuge & ~unten
        return m if wo_ is None else m & wo_(p, n)


def blatt(punkte, dick: float, rund: float = 0.2):
    """Eine Platte in der Ebene y–z um x = 0: Ecken als (y, z), halbe Dicke {@code dick}."""
    f = vieleck((0, 0, 0), punkte, dick, rund)

    def g(p: V) -> V:
        return f(np.stack([p[..., 1], p[..., 0], p[..., 2]], axis=-1))
    return g


def gesetzt(f, ort, kipp: float = 0.0):
    """Schiebt eine Form an ihren Ort und kippt sie um die Längsachse (Grad, > 0 zur linken Seite)."""
    o, c, s = _v(ort), math.cos(math.radians(kipp)), math.sin(math.radians(kipp))

    def g(p: V) -> V:
        q = p - o
        return f(np.stack([q[..., 0] * c - q[..., 1] * s, q[..., 0] * s + q[..., 1] * c, q[..., 2]], axis=-1))
    return g


def flach(f, x0: float, k: float):
    """Drückt eine Form quer (x) zusammen: Stacheln und Kämme sind Platten."""
    def g(p: V) -> V:
        q = p.copy()
        q[..., 0] = x0 + (p[..., 0] - x0) * k
        return f(q)
    return g


def dorn(a, b, r: float, c=None, r2: float = 0.12):
    """Ein Dorn oder Horn von a nach b; mit c gebogen (Bézier)."""
    if c is None:
        return kapsel(a, b, r, r * r2)
    a, b, c = (np.asarray(q, float) for q in (a, b, c))
    n = 7
    pk = [tuple((1 - t) ** 2 * a + 2 * (1 - t) * t * c + t * t * b) for t in np.linspace(0, 1, n)]
    return strang(pk, r, r * r2)


# ------------------------------------------------------------------ Stoffe, die alle teilen

SCHWARZ = stoff("#120f12", dunkel=0.03, hell=0.8, glanz=1.0)
WEISS = stoff("#fdfdff", dunkel=0.8, hell=1.0, eigen=0.5)
ZAHN = stoff("#f3ead2", dunkel=0.55, hell=1.0, glanz=0.3, eigen=0.25)
MAUL = stoff("#8e2f38", dunkel=0.12, hell=0.8, glanz=0.4)
ZUNGE = stoff("#d4545f", dunkel=0.25, hell=0.95, glanz=0.7)


def iris(farbe: str, staerke: float = 0.95):
    return stoff(farbe, dunkel=0.45, hell=1.0, glanz=0.4, eigen=0.6, schein=(*(int(farbe[i:i + 2], 16) for i in (1, 3, 5)), staerke))


@dataclass
class Bau:
    """Alles, was eine Drachenart ausmacht."""
    titel: str
    grund: Stoff
    akzent: Stoff
    bauch: Stoff
    horn: Stoff
    spitze: Stoff
    kralle: Stoff
    arm: Stoff
    armakzent: Stoff
    auge: str
    haut: dict                                    # Farben der Flughaut
    stachel: Stoff | None = None                   # Farbe der Rückenstacheln (sonst wie das Horn)
    glut: Stoff | None = None                      # leuchtet in den Ritzen
    glutwo: object = None                          # (Drache) -> Maske(p, n)
    akz: tuple = (0.34, 0.75, 0.34)                # Anteil der farbigen Schuppen: Seite, Rücken, Beine
    maul: Stoff = MAUL
    schlund: Stoff | None = None                   # was tief im Rachen glimmt
    breit: float = 1.0
    hals: float = 1.0
    halsdick: float = 1.0
    schwanz: float = 1.0
    beine: float = 1.0                             # Dicke der Beine
    fluegel: float = 1.0
    kopf: float = 1.0
    schnauze: float = 1.0
    schuppe: float = 1.0
    schuppehoch: float = 1.0
    stachelhoch: float = 1.0
    kopfputz: object = None                        # (Drache, Szene, H, q): Hörner, Kämme, Flossen
    ruecken: object = None                         # (Drache): Stacheln statt der üblichen
    schwanzende: object = None                     # (Drache, Szene, Ort, Maß)
    schmuck: object = None                         # (Drache): was sonst noch auf ihm wächst
    masse: dict | None = None                      # eigene Maße je Alter (Zwergdrachen bleiben klein und rund)
    schaedel: bool = False                         # ein blanker Schädel: große Augenhöhlen, Löcher hinter den Augen
    lieb: bool = False                             # große runde Pupillen und kleine Zähne, auch wenn er groß ist
    kopfraum: tuple = (0.0, 0.0, 0.0)              # so viel mehr Platz braucht sein Kopfputz (seitlich, nach oben, nach hinten)


#                       Kopf  Hals  Beine Horn  Stachel Flügel Auge  Schwanz Schuppe Würfel Rumpf Dicke der Beine
ALTERSMASSE = {
    0: dict(kopf=1.70, hals=0.56, bein=0.80, horn=0.22, stachel=0.35, fluegel=0.50, auge=1.55, schwanz=0.70, schuppe=1.65, fein=2.5, rumpf=0.80, dick=1.20, schnauze=0.66),
    1: dict(kopf=1.38, hals=0.76, bein=0.90, horn=0.46, stachel=0.55, fluegel=0.68, auge=1.32, schwanz=0.84, schuppe=1.40, fein=2.0, rumpf=0.88, dick=1.10, schnauze=0.80),
    2: dict(kopf=1.16, hals=0.90, bein=0.97, horn=0.74, stachel=0.80, fluegel=0.86, auge=1.15, schwanz=0.94, schuppe=1.15, fein=1.5, rumpf=0.95, dick=1.02, schnauze=0.91),
    3: dict(kopf=1.00, hals=1.00, bein=1.00, horn=1.00, stachel=1.00, fluegel=1.00, auge=1.00, schwanz=1.00, schuppe=1.00, fein=1.5, rumpf=1.00, dick=1.00, schnauze=1.0),
    4: dict(kopf=1.02, hals=1.04, bein=0.98, horn=1.36, stachel=1.32, fluegel=1.06, auge=0.92, schwanz=1.06, schuppe=0.92, fein=1.5, rumpf=1.06, dick=1.08, schnauze=1.04),
}


KLASSEN: dict[str, type] = {}                      # Arten, die anders gebaut sind (drachen_selten.py)


class Drache:
    HALS, SCHWANZ = 5, 8
    fl: dict | None = None                         # die Maße der Flügel (Terragon und Thalassa haben keine)
    zusatz = ""                                    # Endung der Knochennamen (der zweite Kopf eines zweiköpfigen Drachen)
    knochig = False

    def __new__(cls, name: str, alter: int = 3):
        return object.__new__(KLASSEN.get(name, cls))

    def __init__(self, name: str, alter: int = 3):
        b = self.b = ARTEN[name]
        a = self.a = (b.masse or ALTERSMASSE)[alter]
        self.alter, self.name = alter, name
        w = self.w = Wesen(name, weit=220, fein=a["fein"], verborgen=[], einzeln=[], drache=self)
        w.info["feiner"] = dict(kopf=3, kiefer=3, zunge=2, augen=4) if a["fein"] >= 1.5 else dict(kopf=2, kiefer=2, zunge=2, augen=2)
        self.saat = sum(ord(c) for c in name)
        self.h = (27.6 * a["bein"] + 5.4) * 0.955 + 2.5                              # Höhe der Rückenlinie über den Schultern: so hoch, wie die Beine tragen (34 beim großen)
        self.bf = self.h / 34.0
        self.haeute, self.stehen = [], {}
        s = self.sch = lambda **k: Schuppung(**{**dict(lang=5.6 * a["schuppe"] * b.schuppe, breit=6.0 * a["schuppe"] * b.schuppe, hoch=1.5 * b.schuppehoch * math.sqrt(a["schuppe"]), saat=self.saat, akzent=b.akz[0], akzentoben=b.akz[1], fuge=a["fein"]), **k})  # noqa: E731,E501
        self.rumpf()
        self.hals()
        self.schwanz()
        self.kopf()
        w.info["spiegel"] = {}
        self.seiten()
        if b.schmuck:
            b.schmuck(self)

    def seiten(self) -> None:
        """Beine und Flügel: gebaut wird die linke Seite."""
        w = self.w
        mitte = set(w.knochen)
        self.vorderbein(1, "l")
        self.hinterbein(1, "l")
        self.fluegel(1, "l")
        for name in [k for k in w.knochen if k not in mitte]:                          # die rechte Seite ist das Spiegelbild der linken
            b_ = w.knochen[name]
            r_ = name[:-1] + "r"
            w.k(r_, b_.eltern[:-1] + "r" if b_.eltern not in mitte else b_.eltern, (-b_.um[0], b_.um[1], b_.um[2]))
            w.info["spiegel"][r_] = name

    def hautfarben(self, seite: str) -> dict:
        return self.b.haut

    # ---------------------------------------------------------------- Hilfen
    def k(self, name, eltern, um, lo, hi, **kw):
        if self.zusatz:
            name += self.zusatz
            eltern += self.zusatz if not eltern == "brust" else ""
        sz = self.w.k(name, eltern, um, **kw)
        sz.raum_hinweis = (np.asarray(um, float) + lo, np.asarray(um, float) + hi)
        return sz

    def fell(self, r: Rohr, s: Schuppung, glut=False) -> tuple:
        """Form und Stoff eines beschuppten Glieds."""
        b = self.b
        q = Schuppen(r, s)
        fl = [wo(q.ist_bauch, b.bauch.mit(muster=q.muster)), wo(q.ist_akzent, b.akzent.mit(muster=q.muster))]
        if b.glut is not None and glut:
            m = b.glutwo(self) if b.glutwo else None
            fl.insert(0, wo(lambda p, n: q.ist_glut(p, n, m), b.glut))
        return q.form, b.grund.mit(muster=q.muster, flecken=tuple(fl))

    def auf(self, r: Rohr, e: float, w: float, tief: float = 0.0):
        """Ein Punkt auf einem Rohr längs z und die Richtung nach außen."""
        m, a, bo, bu = (float(x) for x in r.masse(np.float32(e)))
        b = bo if math.cos(w) > 0 else bu
        x, y = math.sin(w), math.cos(w)
        n = np.array([x / a, y / b])
        n /= np.linalg.norm(n)
        return np.array([r.quer + x * (a - tief), m + y * (b - tief), e]), np.array([n[0], n[1], 0.0])

    def stachel(self, sz, ort, nach, lang, r, stoff_, zurueck=1.0, platt=1.7, spitze=None):
        """Ein nach hinten gebogener Stachel (eine Platte) am Ort {@code ort} in Richtung {@code nach}."""
        o = np.asarray(ort, float)
        d = np.asarray(nach, float)
        e = o + d * lang + np.array([0, 0, -lang * 0.75 * zurueck])
        c = o + d * lang * 0.62 + np.array([0, 0, -lang * 0.10 * zurueck])
        f = dorn(tuple(o - d * r * 0.6), tuple(e), r, tuple(c))
        if abs(d[0]) < 0.35:
            f = flach(f, o[0], platt)
        st = stoff_
        if spitze is not None:
            st = stoff_.mit(flecken=stoff_.flecken + (wo(lambda p, n, o=o, d=d, l=lang: ((p - _v(o)) @ _v(d)) > l * 0.52, spitze),))
        sz(f, st)

    # ---------------------------------------------------------------- Rumpf, Hals, Schwanz
    def rumpf(self) -> None:
        b, a = self.b, self.a
        q, h = b.breit * a["rumpf"], self.h
        self.w.k("wurzel", None, (0, h, 0))
        st = [(27, h + 2.4, 6.6 * q, 6.4, 7.6), (20, h + 1.2, 9.2 * q, 8.0, 10.4), (13, h + 0.4, 10.8 * q, 9.0, 12.4), (4, h, 11.2 * q, 9.2, 12.6), (-6, h - 0.4, 10.4 * q, 8.8, 10.6),
              (-15, h - 0.4, 9.6 * q, 8.6, 9.2), (-23, h - 0.2, 8.4 * q, 7.8, 8.0), (-31, h, 6.8 * q, 6.4, 6.6)]
        r = self.r_rumpf = Rohr(st)
        vorn, hinten = Rohr(st, von=-5.0, bis=25.0), Rohr(st, von=-30.0, bis=1.0)
        sv, sh = self.sch(hoch=1.8 * b.schuppehoch), self.sch(hoch=1.7 * b.schuppehoch)
        k = self.brust = self.k("brust", "wurzel", (0, h - 1, -2), (-19, -20, -12), (19, 32, 38))
        f, stv = self.fell(vorn, sv, glut=True)
        k(f, stv)
        self.stoff_brust = stv
        for v, _ in SEITEN:                                                          # Schultern und die Ansätze der Flügel
            k(rau(ei((v * 8.2 * q, h - 0.5, 14), (4.4 * q, 8.2, 7.6)), 0.4, (2, 2, 2), 5), stv)
            k(ei((v * 5.6 * q, h + 7.6, 10), (4.6, 4.2, 7.4)), stv)
        g = self.becken = self.k("becken", "wurzel", (0, h - 1, -4), (-18, -16, -34), (18, 30, 12))
        f, sth = self.fell(hinten, sh)
        g(f, sth)
        self.stoff_becken = sth
        # die Stacheln zwischen Hals und Flügeln hängen an einem eigenen Knochen: Trägt er einen Reiter, legen sie sich an
        self.sitz = np.array([0.0, h + 1.0 + 8.1 * q, 18.0])                          # dort sitzt der Reiter (auf den Schuppen)
        s = self.k("sitz", "brust", (0, h + 0.4 + 7.4 * q, 17), (-14, -6, -13), (14, 24, 13))
        self._grat(Weiche(self, s, k, 8.0), r, 25.0, 0.0, 12.5, 0.95)
        self._grat(g, r, -4.0, -30.0, 11.0, 0.92)

    def _grat(self, sz, r, von, bis, hoch, dicht=1.0) -> None:
        """Stacheln den Rücken entlang: eine Reihe großer in der Mitte, daneben kleinere."""
        b, a = self.b, self.a
        if b.ruecken is not None and b.ruecken(self, sz, r, von, bis, hoch):
            return
        st = b.stachel or b.horn
        weit = 7.0 * a["schuppe"] / dicht
        z, i = von, 0
        while z >= bis:
            self.z_jetzt = z
            l = hoch * (1.0 if i % 2 == 0 else 0.68) * a["stachel"] * b.stachelhoch
            self.zacke(sz, r, z, 0.0, l, weit * 0.98, st, b.spitze)
            for v in (1, -1):
                o, d = self.auf(r, z - weit * 0.5, v * 0.62, 0.8)
                self.zacke(sz, r, z - weit * 0.45, v * 0.60, l * 0.48 + 0.8, weit * 0.72, b.akzent, b.spitze)
            z -= weit
            i += 1

    def zacke(self, sz, r, z, w, hoch, lang, wer, spitze=None, dick=None, zurueck=0.62) -> None:
        """Eine Rückenplatte: dreieckig, nach hinten geschwungen, unten im Leib verankert; {@code w}: Winkel von der Mitte aus."""
        o, d = self.auf(r, z, w, 1.2)
        fein = self.a["fein"]
        dick = max(0.95 * fein, lang * 0.13) if dick is None else dick
        f = blatt([(-1.4, lang * 0.45), (-1.4, -lang * 0.55), (hoch * 0.45, -lang * 0.55 - hoch * 0.16), (hoch, -lang * 0.30 - hoch * zurueck), (hoch * 0.62, -hoch * 0.10)], dick, 0.15)
        kipp = math.degrees(math.atan2(d[0], d[1]))
        st = wer
        if spitze is not None:
            st = wer.mit(flecken=wer.flecken + (wo(lambda p, n, o=_v(o), d=_v(d), h=hoch: ((p - o) @ d) > h * 0.55, spitze),))
        sz(gesetzt(f, tuple(o), kipp), st)

    def hals(self) -> None:
        b, a = self.b, self.a
        n, h = self.HALS, self.h
        lang = 9.6 * b.hals * a["hals"]
        z0, y0 = 23.0, h + 2.0
        self.halsglied, self.halslang = [], lang
        ges = lang * n
        d0, d1 = 7.4 * b.halsdick * a["rumpf"], 5.0 * b.halsdick * (0.55 + 0.45 * a["kopf"])
        st = [(z0 - 4 + (ges + 8) * t, y0 + 0.4 * t, (d0 + (d1 - d0) * t ** 0.75) * 0.94, (d0 + (d1 - d0) * t ** 0.75) * 0.98, (d0 + (d1 - d0) * t ** 0.75) * 1.10) for t in np.linspace(0, 1, 6)]
        self.r_hals = Rohr(st)
        eltern = "brust"
        s = self.sch(lang=4.9 * a["schuppe"] * b.schuppe, breit=5.2 * a["schuppe"] * b.schuppe, hoch=1.35 * b.schuppehoch, kamm=0.8, kammhoch=1.6, bauch=2.05)
        for i in range(n):
            um = (0, y0, z0 + lang * i)
            sz = self.k(f"hals{i + 1}", eltern, um, (-13, -14, -9), (13, 24, lang + 9))
            r = Rohr(st, von=um[2] - (2.0 if i else 4.0), bis=um[2] + lang + 0.5)
            f, stf = self.fell(r, replace(s, saat=s.saat + i), glut=True)
            sz(f, stf)
            self._grat(sz, self.r_hals, um[2] + lang * 0.72, um[2] + lang * (0.05 if i else 0.40), 10.5 - 0.6 * i, 1.12)   # (vor dem Sattel bleibt Platz)
            self.halsglied.append(um)
            eltern = f"hals{i + 1}"
        self.kopf_um = (0, y0 + 0.4, z0 + ges)

    def schwanz(self) -> None:
        b, a = self.b, self.a
        n, h = self.SCHWANZ, self.h
        lang = 11.0 * b.schwanz * a["schwanz"]
        z0, y0 = -28.0, h
        ges = lang * n
        d0 = 6.9 * b.breit * a["rumpf"]
        dick = lambda t: (d0 - 0.7) * (1 - t) ** 0.92 + 0.95  # noqa: E731
        st = [(z0 + 4 - (ges + 4) * t, y0, dick(t), dick(t) * 0.97, dick(t) * 0.97) for t in np.linspace(0, 1, 9)]
        self.r_schwanz = Rohr(st)
        eltern = "becken"
        s = self.sch(kamm=0.7, kammhoch=1.3)
        self.schwanzglied, self.schwanzlang = [], lang
        for i in range(n):
            um = (0, y0, z0 - lang * i)
            t = (i + 0.5) / n
            sz = self.k(f"schwanz{i + 1}", eltern, um, (-13, -12, -lang - 8 - (14 if i == n - 1 else 0)), (13, 20, 7))
            r = Rohr(st, von=um[2] - lang - (0.4 if i < n - 1 else 0), bis=um[2] + (2.2 if i else 3.6))
            m = 1.0 - 0.42 * t
            f, stf = self.fell(r, replace(s, lang=s.lang * m, breit=s.breit * m, hoch=s.hoch * (1 - 0.45 * t), saat=s.saat + 20 + i))
            sz(f, stf)
            self._grat(sz, self.r_schwanz, um[2] - 1.0, um[2] - lang + 1.5, 10.0 * (1 - 0.66 * t), 1.0 + 0.45 * t)
            self.schwanzglied.append(um)
            eltern = f"schwanz{i + 1}"
            if i == n - 1 and b.schwanzende:
                b.schwanzende(self, sz, np.array([0, y0, um[2] - lang]), a["stachel"])

    # ---------------------------------------------------------------- Beine
    def _zehen(self, sz, x, y, z, v, gross, wer, hinten=True, faecher=30, lang=1.0) -> None:
        """Drei Zehen nach vorn, eine nach hinten, jede mit Kralle; (x, y, z) ist die Mitte des Fußes am Boden (y = Sohle)."""
        b = self.b
        for i, w in enumerate((-faecher, 0, faecher) + ((180,) if hinten else ())):
            c, s_ = math.cos(math.radians(w)), math.sin(math.radians(w)) * v
            l = (6.8 if w == 0 else 5.9 if w != 180 else 3.6) * gross * lang
            p0 = np.array([x + s_ * 1.6 * gross, y + 2.1 * gross, z + c * 1.8 * gross])
            p1 = p0 + np.array([s_ * l * 0.55, 0.55 * gross, c * l * 0.55])
            p2 = p0 + np.array([s_ * l, -0.55 * gross, c * l])
            sz(strang([tuple(p0), tuple(p1), tuple(p2)], 1.85 * gross, 1.45 * gross), wer)
            k0 = p2 + np.array([s_ * 0.4, 0.55, c * 0.4]) * gross
            k1 = k0 + np.array([s_ * 4.4, -1.9, c * 4.4]) * gross * (0.8 if w == 180 else 1.0)
            kc = k0 + np.array([s_ * 2.8, 0.9, c * 2.8]) * gross
            sz(dorn(tuple(k0), tuple(k1), 1.15 * gross, tuple(kc), 0.18), b.kralle)

    def vorderbein(self, v, n) -> None:
        b, a = self.b, self.a
        q = b.beine * a["dick"]
        x, y, z = v * 10.2 * b.breit * a["rumpf"], self.h - 2.5, 14.0
        l1, l2, hh = 14.0 * a["bein"], 13.6 * a["bein"], 5.4
        self.vorn = dict(l1=l1, l2=l2, hoch=hh, z=z, y=y, x=abs(x))
        st = [(-y - 5, z, 4.2 * q, 6.4 * q, 6.4 * q), (-y + 1, z, 4.9 * q, 6.9 * q, 6.6 * q), (-y + 7, z, 4.5 * q, 5.4 * q, 5.4 * q), (-y + l1 + 1, z, 3.6 * q, 4.0 * q, 4.2 * q)]
        s = self.sch(lang=4.7 * a["schuppe"], breit=4.9 * a["schuppe"], hoch=1.25 * b.schuppehoch, bauch=9.0, kamm=0.4, kammhoch=0.4, akzent=b.akz[2], akzentoben=b.akz[2])
        o = self.k("vo_" + n, "brust", (x, y, z), (-9, -l1 - 7, -12), (9, 10, 12))
        f, stf = self.fell(Rohr(st, "y", x, seite=v), replace(s, saat=s.saat + 40))
        o(f, stf)
        y2 = y - l1
        u = self.k("vu_" + n, "vo_" + n, (x, y2, z), (-8, -l2 - 6, -10), (8, 6, 9))
        st2 = [(-y2 - 2.2, z, 3.7 * q, 4.0 * q, 4.3 * q), (-y2 + 4, z, 3.6 * q, 3.7 * q, 4.4 * q), (-y2 + 10, z, 2.9 * q, 2.9 * q, 3.2 * q), (-y2 + l2 + 0.8, z, 2.8 * q, 2.8 * q, 2.8 * q)]
        f, stf = self.fell(Rohr(st2, "y", x, seite=v), replace(s, saat=s.saat + 41))
        u(f, stf)
        # Dornen am Ellbogen
        for i, (dy, l) in enumerate(((0.5, 5.2), (-3.6, 3.8))):
            u(dorn((x + v * 0.4, y2 + dy, z - 3.2 * q), (x + v * 1.4, y2 + dy + 2.4, z - 3.6 * q - l * a["stachel"]), 1.5), (b.stachel or b.horn).mit(flecken=(wo(lambda p, n_, g=z - 3.4 * q - l * 0.45: p[..., 2] < g, b.spitze),)))
        y3 = y2 - l2
        hd = self.k("vh_" + n, "vu_" + n, (x, y3, z), (-11, -8, -11), (11, 5, 20))
        hd(weich(1.0, ei((x, y3 - 2.0, z + 0.8), (3.7 * q, 2.9, 3.9 * q)), kugel((x, y3, z), 2.9 * q)), stf)
        self._zehen(hd, x, y3 - hh, z + 0.6, v, 1.0 * q, stf)

    def hinterbein(self, v, n) -> None:
        b, a = self.b, self.a
        q = b.beine * a["dick"]
        x, y, z = v * 9.6 * b.breit * a["rumpf"], self.h - 0.5, -17.0
        l1, l2, l3, hh = 16.0 * a["bein"], 15.5 * a["bein"], 10.0 * a["bein"], 2.6
        self.hint = dict(l1=l1, l2=l2, l3=l3, hoch=hh, z=z, y=y, x=abs(x))
        s = self.sch(lang=4.9 * a["schuppe"], breit=5.1 * a["schuppe"], hoch=1.3 * b.schuppehoch, bauch=9.0, kamm=0.4, kammhoch=0.4, akzent=b.akz[2], akzentoben=b.akz[2])
        st = [(-y - 5, z, 4.4 * q, 6.6 * q, 6.6 * q), (-y + 1, z, 5.6 * q, 8.6 * q, 8.2 * q), (-y + 8, z, 5.0 * q, 6.8 * q, 6.6 * q), (-y + l1 + 1, z, 3.8 * q, 4.4 * q, 4.4 * q)]
        o = self.k("ho_" + n, "becken", (x, y, z), (-9, -l1 - 7, -14), (9, 11, 14))
        f, stf = self.fell(Rohr(st, "y", x, seite=v), replace(s, saat=s.saat + 50))
        o(f, stf)
        y2 = y - l1
        u = self.k("hu_" + n, "ho_" + n, (x, y2, z), (-8, -l2 - 6, -10), (8, 7, 10))
        st2 = [(-y2 - 2.4, z, 3.8 * q, 4.4 * q, 4.2 * q), (-y2 + 4, z, 3.6 * q, 3.4 * q, 4.9 * q), (-y2 + 10, z, 2.8 * q, 2.7 * q, 3.4 * q), (-y2 + l2 + 1, z, 2.5 * q, 2.6 * q, 2.6 * q)]
        f, stf = self.fell(Rohr(st2, "y", x, seite=v), replace(s, saat=s.saat + 51))
        u(f, stf)
        y3 = y2 - l2
        m = self.k("hm_" + n, "hu_" + n, (x, y3, z), (-7, -l3 - 6, -12), (7, 6, 7))
        st3 = [(-y3 - 1.8, z, 2.6 * q, 2.7 * q, 2.8 * q), (-y3 + 5, z, 2.4 * q, 2.3 * q, 2.4 * q), (-y3 + l3 + 0.8, z, 2.8 * q, 2.6 * q, 2.6 * q)]
        f, stf = self.fell(Rohr(st3, "y", x, seite=v), replace(s, lang=s.lang * 0.85, breit=s.breit * 0.85, saat=s.saat + 52))
        m(f, stf)
        m(dorn((x, y3 + 0.4, z - 1.8 * q), (x, y3 + 3.0, z - 2.2 * q - 4.2 * a["stachel"]), 1.4), b.horn)
        y4 = y3 - l3
        zh = self.k("hz_" + n, "hm_" + n, (x, y4, z), (-11, -5, -11), (11, 6, 19))
        zh(ei((x, y4 - 0.2, z + 0.6), (3.7 * q, 2.4, 3.9 * q)), stf)
        self._zehen(zh, x, y4 - hh, z + 0.2, v, 1.08 * q, stf)

    # ---------------------------------------------------------------- Kopf
    def kopf(self) -> None:
        b, a = self.b, self.a
        q = self.kq = 1.06 * b.kopf * a["kopf"] * (0.82 if self.alter == 0 else 1.0)
        l = b.schnauze * a["schnauze"]
        H = self.H = np.array(self.kopf_um, float)
        zz = lambda z: z if z < 8 else 8 + (z - 8) * l * 0.82  # noqa: E731  (nur die Schnauze wird länger oder kürzer)
        self.zz = zz
        w = lambda x, y, z: (float(H[0] + x * q), float(H[1] + y * q), float(H[2] + zz(z) * q))  # noqa: E731
        self.wo = w
        kr = b.kopfraum
        k = self.k("kopf", f"hals{self.HALS}", tuple(H), ((-20 - kr[0]) * q, -12 * q, (-34 - kr[2]) * q), ((20 + kr[0]) * q, (30 + kr[1]) * q, 31 * q))
        rohr = lambda st: Rohr([(H[2] + zz(z) * q, H[1] + m * q, x * q, o * q, u * q) for z, m, x, o, u in st], n=4.4)  # noqa: E731
        ober = self.r_kopf = rohr([(-4, 2.2, 5.2, 5.2, 4.8), (2, 3.0, 6.8, 6.0, 5.4), (7.5, 3.0, 6.5, 5.4, 5.0), (11.5, 2.2, 5.2, 4.2, 4.6), (16, 1.9, 4.5, 3.6, 4.2), (21, 2.2, 4.5, 3.9, 4.2), (25.4, 2.0, 3.9, 3.3, 3.8)])
        s = Schuppung(lang=4.1 * q, breit=3.9 * q, hoch=0.62 * b.schuppehoch, bauch=9.0, kamm=0.5, kammhoch=0.0, saat=self.saat + 70, akzent=0.16, akzentoben=1.05, streu=1.0, fuge=a["fein"] / 3.0, kante=2.0)
        f, st = self.fell(ober, s)
        self.stoff_kopf = st
        maul_y = H[1] - 1.0 * q
        self.maul_y = maul_y
        gaumen = wo(lambda p, n: (n[..., 1] < -0.55) & (p[..., 1] < maul_y + 0.9 * q) & (p[..., 2] > H[2] + 3 * q), b.maul)
        schlund = wo(lambda p, n: (n[..., 1] < -0.55) & (p[..., 1] < maul_y + 0.9 * q) & (p[..., 2] < H[2] + (9.5 + 2.5 * rauschen(p, 1.6, 3)) * q), b.schlund or b.maul)
        st = st.mit(flecken=(schlund, gaumen) + st.flecken)
        ra = 1.42 * q * a["auge"]
        ax, ay, az = 5.75, 4.3, 9.6
        orte = [np.array(w(v * ax, ay, az)) for v, _ in SEITEN]
        # die Augenhöhle: ein schräger Schlitz, der nach vorn unten läuft
        frei = [gedreht(ei(tuple(o + (v * 0.7 * q, 0, 0)), (ra * 1.35, ra * 0.98, ra * 1.55)), tuple(o), x=14) for o, (v, _) in zip(orte, SEITEN)]
        nasen = [ei(w(v * 3.1, 4.6, 24.6), (0.95 * q, 0.75 * q, 1.35 * q)) for v, _ in SEITEN]
        if b.schaedel:                                                               # blanker Schädel: tiefe Höhlen, Fenster hinter den Augen und in der Schnauze
            frei = [ei(tuple(o + (v * 0.4 * q, -0.2 * q, 0)), (ra * 1.7, ra * 1.35, ra * 1.75)) for o, (v, _) in zip(orte, SEITEN)]
            nasen = [ei(w(v * 3.0, 4.4, 24.0), (1.3 * q, 1.2 * q, 2.2 * q)) for v, _ in SEITEN]
            nasen += [gedreht(ei(w(v * 6.0, 2.6, 2.6), (1.7 * q, 2.0 * q, 1.9 * q)), w(v * 6.0, 2.6, 2.6), x=20) for v, _ in SEITEN]
            nasen += [gedreht(ei(w(v * 4.6, 2.6, 16.4), (0.9 * q, 0.9 * q, 2.6 * q)), w(v * 4.6, 2.6, 16.4), x=-8) for v, _ in SEITEN]
        schaedel = weich(1.0 * q, f, *[kasten(w(v * 5.0, 0.4, 3.6), (2.5 * q, 3.6 * q, 4.6 * q), 1.6 * q) for v, _ in SEITEN], *[kasten(w(v * 2.6, 4.7, 22.6), (1.7 * q, 1.5 * q, 2.4 * q), 0.9 * q) for v, _ in SEITEN])
        self.loecher = frei + nasen
        k(ohne(schnitt(schaedel, lambda p: (maul_y - p[..., 1]) - 60.0 * (p[..., 2] < H[2] + 2.2 * q)), *frei, *nasen), st)
        if b.schaedel:                                                               # innen ist er dunkel, nicht hohl
            k(ei(w(0, 2.2, 8.0), (4.4 * q, 3.4 * q, 9.0 * q)), SCHWARZ)
        k(vereint(*[kugel(w(v * 2.7, 4.4, 24.0), 0.8 * q) for v, _ in SEITEN], *[ei(tuple(o - (v * 1.0 * q, 0, 0)), (ra * 0.8, ra * 0.8, ra * 1.2)) for o, (v, _) in zip(orte, SEITEN)]), SCHWARZ)
        # Brauenwülste, die über die Augen ragen und hinten in einen Dorn auslaufen
        for v, _ in SEITEN:
            k(dorn(w(v * 4.0, 5.2, 15.0), w(v * 8.2, 9.4, 1.0), 1.55 * q, w(v * 6.5, 6.9, 9.0), 0.72), b.akzent.mit(muster=lambda p, n: (rauschen(p, 1.8 * q, 5) - 0.5) * 1.6), wichtig=1)
            k(dorn(w(v * 7.2, 8.6, 3.0), w(v * 9.8, 12.4, -6.5 * (0.4 + 0.6 * a["horn"])), 1.45 * q), b.horn.mit(flecken=(wo(lambda p, n: p[..., 2] < H[2] - 1.5 * q, b.spitze),)))
            # Wangendornen: ein Kragen aus Platten hinter dem Kiefer
            for i, (x, y, z, dx, dy, dz, r) in enumerate(((6.0, 1.4, 0.4, 3.6, 0.8, -7.4, 1.35), (5.9, -1.4, 1.0, 3.2, -0.8, -6.2, 1.25), (5.2, -3.6, 1.6, 2.4, -2.0, -5.0, 1.1))):
                m = 0.45 + 0.55 * a["horn"]
                k(dorn(w(v * x, y, z), w(v * (x + dx * m), y + dy * m, z + dz * m), r * q), b.horn.mit(flecken=(wo(lambda p, n, g=H[2] + (z + dz * m * 0.55) * q: p[..., 2] < g, b.spitze),)))
        # Nasenhöcker
        for z, l_ in ((10.5, 2.6), (13.6, 2.3), (16.6, 2.0), (21.4, 4.6)):
            m_, a_, bo, _ = (float(x) for x in ober.masse(np.float32(H[2] + zz(z) * q)))
            l_ *= q * (0.4 + 0.6 * a["stachel"])
            k(flach(dorn((0, m_ + bo - 0.6, H[2] + zz(z) * q), (0, m_ + bo + l_, H[2] + zz(z) * q - l_ * 0.8), (1.0 + 0.10 * l_) * q), 0, 1.35), (b.stachel or b.horn).mit(flecken=(wo(lambda p, n, y=m_ + bo + l_ * 0.45: p[..., 1] > y, b.spitze),)))
        # obere Zähne
        zahn_ = []
        for v, _ in SEITEN:
            for z, g in ((9.0, 0.7), (12.0, 1.0), (15.2, 1.15), (18.4, 1.0), (21.8, 1.9), (24.8, 0.95)):
                m_, a_, _, _ = (float(x) for x in ober.masse(np.float32(H[2] + zz(z) * q)))
                x = v * (a_ - 0.55 * q)
                g *= 0.42 if b.lieb else 0.75 if self.alter < 2 else 1.0
                zahn_.append(kapsel((x, maul_y + 0.5 * q, H[2] + zz(z) * q), (x * 0.96, maul_y - 2.7 * g * q, H[2] + (zz(z) - 0.5) * q), (0.72 + 0.16 * g) * q, 0.12 * q))
            zahn_.append(kapsel(w(v * 1.4, -0.7, 26.0), w(v * 1.3, -3.4, 25.8), 0.75 * q, 0.12 * q))
        k(vereint(*zahn_), ZAHN, wichtig=1.6)
        # Unterkiefer
        kf = self.k("kiefer", "kopf", w(0, -1.2, 2.6), (-12 * q, -11 * q, -12 * q), (12 * q, 6 * q, 28 * q))
        unter = rohr([(-0.5, -3.0, 5.4, 2.2, 3.0), (6, -3.0, 5.2, 2.2, 3.1), (12, -2.9, 4.3, 2.1, 2.7), (18, -2.7, 3.8, 1.9, 2.5), (22.5, -2.6, 3.6, 1.8, 2.6), (24.8, -2.4, 3.0, 1.6, 2.2)])
        f, stk = self.fell(unter, replace(s, bauch=2.0, akzentoben=0.35, saat=s.saat + 3))
        boden = wo(lambda p, n: (n[..., 1] > 0.6) & (p[..., 1] > maul_y - 1.4 * q) & (np.abs(p[..., 0]) < 3.6 * q), b.maul)
        schlund = wo(lambda p, n: (n[..., 1] > 0.6) & (p[..., 1] > maul_y - 1.4 * q) & (p[..., 2] < H[2] + (9.5 + 2.5 * rauschen(p, 1.6, 4)) * q), b.schlund or b.maul)
        kf(schnitt(f, lambda p: p[..., 1] - (maul_y - 0.25 * q)), stk.mit(flecken=(schlund, boden) + stk.flecken))
        zahn_ = []
        for v, _ in SEITEN:
            for z, g in ((10.4, 0.7), (13.5, 0.95), (16.7, 1.0), (19.9, 1.45), (23.0, 0.85)):
                m_, a_, _, _ = (float(x) for x in unter.masse(np.float32(H[2] + zz(z) * q)))
                x = v * (a_ - 0.8 * q)
                g *= 0.45 if b.lieb else 1.0
                zahn_.append(kapsel((x, maul_y - 0.8 * q, H[2] + zz(z) * q), (x * 0.98, maul_y + 2.0 * g * q, H[2] + (zz(z) - 0.2) * q), (0.62 + 0.14 * g) * q, 0.12 * q))
            for i, (z, l_) in enumerate(((3.0, 5.4), (7.0, 4.4), (11.0, 3.4))):
                m_, a_, _, bu = (float(x) for x in unter.masse(np.float32(H[2] + zz(z) * q)))
                m = 0.45 + 0.55 * a["horn"]
                kf(dorn((v * (a_ - 0.7 * q), m_ - bu * 0.45, H[2] + zz(z) * q), (v * (a_ + l_ * 0.42 * m * q), m_ - bu * 0.6 - l_ * 0.34 * m * q, H[2] + (zz(z) - l_ * m) * q), 1.15 * q), b.stachel or b.horn)
        kf(vereint(*zahn_), ZAHN, wichtig=1.6)
        kf(dorn(w(0, -3.4, 23.0), w(0, -6.4, 19.5), 1.0 * q), b.horn)
        zu = self.k("zunge", "kiefer", w(0, -1.9, 6.0), (-4 * q, -3 * q, -4 * q), (4 * q, 4 * q, 20 * q))
        zu(flach(strang([w(0, -1.9, 5.0), w(0, -1.3, 11.0), w(0, -1.2, 17.0), w(0, -1.5, 21.5)], 1.15 * q, 0.65 * q), 0.0, 0.48), ZUNGE)
        self.w.info["verborgen"].append("zunge" + self.zusatz)
        # Augen
        au = self.k("augen", "kopf", w(0, ay, az), (-10 * q, -5 * q, -6 * q), (10 * q, 5 * q, 6 * q))
        ir = iris(b.auge)
        klein = b.lieb or self.alter < 2                                             # die Kleinen haben große runde Pupillen und einen Glanzpunkt
        for (v, _), c in zip(SEITEN, orte):
            au(ei(tuple(c - (v * 0.25 * q, 0, 0)), (ra * 0.92, ra * 0.92, ra * 1.30)), ir, wichtig=2)
            blick = np.array([v * 0.96, 0.05, 0.26])
            quer = np.cross(blick, (0, 1, 0))
            pb = 0.62 if klein else 0.20
            pup = lambda p, c=c, u=quer, bl=blick, pb=pb: np.maximum(np.hypot(((p - c) @ u) / (ra * pb), (p[..., 1] - c[1]) / (ra * 0.86)) - 1.0, (0.30 * ra - (p - c) @ bl) * 2.0)  # noqa: E731
            au(schnitt(pup, ei(tuple(c - (v * 0.20 * q, 0, 0)), (ra * 0.95, ra * 0.93, ra * 1.32))), SCHWARZ, wichtig=3)
            if klein:
                au(kugel(tuple(c + blick * ra * 0.80 + np.array([0, 0.42, 0.34]) * ra), ra * 0.30), WEISS, wichtig=4)
        self.w.info["einzeln"].append("augen" + self.zusatz)
        if b.kopfputz:
            b.kopfputz(self, k, w, q)


class Weiche:
    """Baut, was vor {@code grenze} steht, an den einen Knochen und das Übrige an den anderen."""

    def __init__(self, d: Drache, vorn, hinten, grenze: float):
        self.d, self.vorn, self.hinten, self.grenze = d, vorn, hinten, grenze

    def __call__(self, *a, **k):
        return (self.vorn if self.d.z_jetzt > self.grenze else self.hinten)(*a, **k)


def b_akz(b: Bau) -> float:
    return 0.34


# ------------------------------------------------------------------ Flügel

class Haut:
    """
    Flughaut: Gitter aus Punkten, jeder hängt an mehreren Knochen: Ort = Σ (M_b · v + W · t_b). {@code punkte}: je Punkt Liste (Knochen, v (3), W); {@code uv} in
    Bildpunkten der Haut; {@code bausch}: wie weit er sich im Wind wölbt.
    """

    def __init__(self, name, eltern):
        self.name, self.eltern, self.punkte, self.uv, self.bausch, self.vierecke = name, eltern, [], [], [], []


def _fluegel(self: Drache, v: int, n: str) -> None:
    b, a = self.b, self.a
    q = b.fluegel * a["fluegel"]
    dq = 0.5 + 0.5 * a["fluegel"]
    x, y, z = v * 6.4 * b.breit * a["rumpf"], self.h + 8.6, 11.0
    l1, l2 = 23.0 * q, 34.0 * q
    fing = [(40.0 * q, 38.0 * q), (38.0 * q, 34.0 * q), (32.0 * q, 28.0 * q), (24.0 * q, 21.0 * q)]
    self.fl = dict(l1=l1, l2=l2, finger=fing, um=(abs(x), y, z), q=q)
    ax = abs(x)
    s = Schuppung(lang=4.6 * a["schuppe"], breit=4.4 * a["schuppe"], hoch=1.15 * b.schuppehoch, bauch=9.0, kamm=0.5, kammhoch=0.8, saat=self.saat + 90, dreh=-1, fuge=a["fein"])

    def fell(r, s_):
        if self.knochig:                                                             # blanke Armknochen: in der Mitte schlank, an den Enden dick
            mitte_, halb = (r.von + r.bis) / 2, (r.bis - r.von) / 2
            taille = lambda p: 0.95 * dq * np.clip(1.0 - (np.abs(r.lage(p)[0] - mitte_) / halb) ** 3, 0, 1) + 0.3  # noqa: E731
            return (lambda p: r(p) + taille(p)), b.arm.mit(muster=lambda p, n_: (rauschen(p, 1.6, 21) - 0.5) * 1.6)
        k_ = Schuppen(r, s_)
        return k_.form, b.arm.mit(muster=k_.muster, flecken=(wo(k_.ist_akzent, b.armakzent.mit(muster=k_.muster)),))

    o = self.k("fo_" + n, "brust", (x, y, z), (-l1 - 9 if v < 0 else -9, -10, -10), (9 if v < 0 else l1 + 9, 12, 10))
    f, st = fell(Rohr([(ax - 2.0, y, 4.6 * dq, 4.4 * dq, 4.4 * dq), (ax + 6, y, 4.2 * dq, 3.8 * dq, 3.8 * dq), (ax + l1 * 0.7, y, 3.2 * dq, 3.0 * dq, 3.0 * dq), (ax + l1 + 1.4, y, 3.5 * dq, 3.3 * dq, 3.3 * dq)], "x", z, seite=v), s)
    o(f, st)
    x2 = v * (ax + l1)
    u = self.k("fu_" + n, "fo_" + n, (x2, y, z), (-l2 - 7 if v < 0 else -7, -9, -10), (7 if v < 0 else l2 + 7, 11, 10))
    f, st2 = fell(Rohr([(ax + l1 - 2.0, y, 3.5 * dq, 3.2 * dq, 3.2 * dq), (ax + l1 + l2 * 0.3, y, 3.0 * dq, 2.7 * dq, 2.7 * dq), (ax + l1 + l2 * 0.8, y, 2.4 * dq, 2.2 * dq, 2.2 * dq), (ax + l1 + l2 + 1.0, y, 2.9 * dq, 2.7 * dq, 2.7 * dq)], "x", z, seite=v), replace(s, saat=s.saat + 1))
    u(f, st2)
    spitz = lambda o_, d_, l_: b.horn.mit(flecken=(wo(lambda p, n_, o_=np.asarray(o_, float), d_=np.asarray(d_, float): ((p - _v(o_)) @ _v(d_ / np.linalg.norm(d_))) > l_ * 0.5, b.spitze),))  # noqa: E731
    # Dornen am Ellbogen und an der Vorderkante
    for i, (e, l_) in enumerate(((0.02, 7.5), (0.34, 3.4), (0.62, 3.0))):
        p0 = (x2 + v * l2 * e, y + 1.0, z - (2.4 if i == 0 else -2.0) * dq)
        d = (0.25 * v, 0.85, -0.75 if i == 0 else 0.7)
        u(dorn(p0, tuple(p0[j] + d[j] * l_ * a["stachel"] for j in range(3)), 1.35 * dq), spitz(p0, d, l_ * a["stachel"]))
    x3 = v * (ax + l1 + l2)
    h_ = self.k("fh_" + n, "fu_" + n, (x3, y, z), (-9, -8, -9), (9, 15, 18))
    h_(ei((x3, y, z), (3.5 * dq, 3.2 * dq, 3.5 * dq)), st2)
    kl = (x3 + v * 1.0, y + 1.6 * dq, z + 2.0 * dq)
    h_(dorn(kl, (x3 + v * 3.6 * dq, y + 6.2 * dq, z + 11.0 * dq), 1.75 * dq, (x3 + v * 1.6 * dq, y + 8.4 * dq, z + 6.4 * dq), 0.14), b.horn.mit(flecken=(wo(lambda p, n_: p[..., 2] > z + 6.4 * dq, b.spitze),)))
    h_(dorn((x3 - v * 1.0, y + 1.6 * dq, z - 0.6), (x3 - v * 3.0 * dq, y + 8.0 * dq, z - 4.0 * dq), 1.35 * dq), b.horn)
    r_f = ((1.75, 1.25, 0.45), (1.55, 1.10, 0.40), (1.45, 1.0, 0.40), (1.35, 0.95, 0.40))
    for i, ((la, lb), (r0, r1, r2)) in enumerate(zip(fing, r_f), 1):
        r0, r1, r2 = r0 * dq, r1 * dq, max(r2 * dq, 0.42 * a["fein"])
        A = self.k(f"f{i}_{n}", "fh_" + n, (x3, y, z), (-la - 4 if v < 0 else -4, -4, -4), (4 if v < 0 else la + 4, 4.5, 4))
        knoten = lambda p, x0=x3: np.abs((p[..., 0] - x0) * v / (7.2 * q) % 1.0 - 0.5)  # noqa: E731
        glied = lambda r_a, r_b, xa, xb: (lambda p, fz=kapsel((xa, y, z), (xb, y, z), r_a, r_b): fz(p) - np.where(knoten(p) > 0.40, 0.45 * dq, 0.0))  # noqa: E731
        fing_st = b.arm.mit(muster=lambda p, n_: np.where(knoten(p) > 0.42, 1.0, 0.0) - np.where((knoten(p) > 0.30) & (knoten(p) < 0.40), 1.2, 0.0))
        A(glied(r0, r1, x3, x3 + v * la), fing_st)
        x4 = x3 + v * la
        B = self.k(f"f{i}b_{n}", f"f{i}_{n}", (x4, y, z), (-lb - 3 if v < 0 else -3, -4, -4), (3 if v < 0 else lb + 3, 4.5, 4))
        B(glied(r1, r2, x4, x4 + v * lb), fing_st)
        B(dorn((x4 + v * (lb - 4.0 * dq), y, z), (x4 + v * (lb + 1.5), y, z), r2 * 1.8 + 0.2), b.spitze)
        self.w.info["einzeln"] += [f"f{i}_{n}", f"f{i}b_{n}"]
    self.w.info["einzeln"].append("fh_" + n)


Drache.fluegel = _fluegel


# ------------------------------------------------------------------ Haltungen

def lage_(w: Wesen, pose) -> dict:
    from ansehen import lagen
    return lagen(w, pose)


SPREIZUNG = (17.0, 8.0, -2.0, -9.0, -10.0)         # so weit gehen die beiden Hälse auseinander und wieder zueinander (Grad je Glied)


def zweifach(d: "Drache", pose: dict) -> dict:
    """Beim zweiköpfigen Drachen bewegen sich beide Hälse: der rechte wie ein Spiegelbild des linken."""
    if "hals1_b" not in d.w.knochen:
        return pose
    p, m, eins = dict(pose), np.diag([-1.0, 1.0, 1.0]), np.eye(3)
    for i, s in enumerate(SPREIZUNG, 1):
        r, o, g = pose.get(f"hals{i}") or (None, None, None)
        r = eins if r is None else r
        weg = np.array([4.8 * d.a["rumpf"], 0, 0]) if i == 1 else np.zeros(3)
        o = np.zeros(3) if o is None else np.asarray(o, float)
        p[f"hals{i}"] = (drehung(0, s, 0) @ r, o + weg, g)
        p[f"hals{i}_b"] = (drehung(0, -s, 0) @ m @ r @ m, o * (-1, 1, 1) - weg, g)
    for k in ("kopf", "kiefer", "zunge", "augen"):
        if k in pose:
            r, o, g = pose[k]
            p[k + "_b"] = (None if r is None else m @ r @ m, o, g)
    return p


def bein2(hy, hz, zy, zz_, l1, l2, knie: int):
    """Zwei Glieder von der Hüfte (hy, hz) zum Knöchel (zy, zz): Winkel des oberen und des unteren (Grad, absolut, > 0 nach hinten). {@code knie}: 1 vorn, −1 hinten."""
    dy, dz = zy - hy, zz_ - hz
    d = min(math.hypot(dy, dz), (l1 + l2) * 0.9995)
    phi = math.atan2(-dz, -dy)
    c1 = min(1.0, max(-1.0, (l1 * l1 + d * d - l2 * l2) / (2 * l1 * d)))
    c2 = min(1.0, max(-1.0, (l2 * l2 + d * d - l1 * l1) / (2 * l2 * d)))
    return math.degrees(phi - knie * math.acos(c1)), math.degrees(phi + knie * math.acos(c2))


def achsen(x, z) -> np.ndarray:
    """Eine Drehung aus zwei Richtungen: wohin der linke Arm zeigt und wohin seine Vorderkante."""
    x, z = np.asarray(x, float), np.asarray(z, float)
    x = x / np.linalg.norm(x)
    z = z - x * (z @ x)
    z /= np.linalg.norm(z)
    return np.stack([x, np.cross(z, x), z], axis=1)


def euler(m) -> tuple:
    """Die Winkel (x, y, z) zu einer Drehung, wie {@link drehung} sie nimmt."""
    x = math.asin(min(1.0, max(-1.0, -m[1, 2])))
    return math.degrees(x), math.degrees(math.atan2(m[0, 2], m[2, 2])), math.degrees(math.atan2(m[1, 0], m[1, 1]))


SPREIZ = dict(fo=(0, 15, 0), fu=(0, -34, 0), finger=(30, 52, 78, 106), krumm=(6, 8, 9, 10))
# angelegt: der Ellbogen hinten oben, das Handgelenk hoch über der Schulter, die Finger nach hinten hinab, die Haut dazwischen in Falten
FALT = dict(fo=euler(achsen((0.40, 0.36, -0.86), (0.30, 0.83, 0.47))), fu=(0, -121, 0), finger=(160, 168, 177, 187), krumm=(6, 6, 6, 6))


def fluegel_pose(p: dict, v: int, n: str, fo, fu, finger, krumm, fh=(0, 0, 0)) -> None:
    r = lambda x, y, z: drehung(x, v * y, v * z)  # noqa: E731
    p["fo_" + n], p["fu_" + n], p["fh_" + n] = (r(*fo), None, None), (r(*fu), None, None), (r(*fh), None, None)
    for i, (g, k) in enumerate(zip(finger, krumm), 1):
        g = (0, g, 0) if not isinstance(g, tuple) else g
        k = (0, k, 0) if not isinstance(k, tuple) else k
        p[f"f{i}_{n}"], p[f"f{i}b_{n}"] = (r(*g), None, None), (r(*k), None, None)


def mische(a: dict, b: dict, t: float) -> dict:
    """Zwischen zwei Flügelstellungen."""
    m = lambda x, y: tuple(p + (q - p) * t for p, q in zip(x, y))  # noqa: E731
    d = lambda x: x if isinstance(x, tuple) else (0, x, 0)  # noqa: E731
    n = lambda x, y: tuple(m(d(p), d(q)) for p, q in zip(x, y))  # noqa: E731
    return dict(fo=m(a["fo"], b["fo"]), fu=m(a["fu"], b["fu"]), finger=n(a["finger"], b["finger"]), krumm=n(a["krumm"], b["krumm"]), fh=m(a.get("fh", (0, 0, 0)), b.get("fh", (0, 0, 0))))


def stand(d: Drache, maul=0.0, fluegel=None, hals=(-38, -20, 2, 16, 16), kopf=(28, 0, 0), dreh=0.0, schwanz=(-22, -12, 2, 8, 10, 8, 4, 3), schlenk=5.0, fuss=((1.5, -2.0), (-3.0, 3.0))) -> dict:
    """Er steht: Hals im Bogen, Schwanz fast am Boden, Flügel angelegt (oder in der Stellung {@code fluegel})."""
    p = {}
    n = len(hals)
    for i, w in enumerate(hals, 1):
        p[f"hals{i}"] = (drehung(w, dreh / n, 0), None, None)
    p["kopf"] = (drehung(kopf[0], kopf[1], kopf[2]), None, None)
    p["kiefer"] = (drehung(maul, 0, 0), None, None)
    for i, w in enumerate(schwanz, 1):
        p[f"schwanz{i}"] = (drehung(w, schlenk * math.sin(i * 0.9), 0), None, None)
    for (v, s), dv, dh in zip(SEITEN, fuss[0], fuss[1]):
        a = d.vorn
        o, u = bein2(a["y"], a["z"], a["hoch"], a["z"] + 0.5 + dv, a["l1"], a["l2"], -1)
        p["vo_" + s], p["vu_" + s], p["vh_" + s] = (drehung(o, 0, 0), None, None), (drehung(u - o, 0, 0), None, None), (drehung(-u, 0, 0), None, None)
        a = d.hint
        m = 24.0
        zt = a["z"] + 3.0 + dh
        ay, az = a["hoch"] + a["l3"] * math.cos(math.radians(m)), zt - a["l3"] * math.sin(math.radians(m))
        o, u = bein2(a["y"], a["z"], ay, az, a["l1"], a["l2"], 1)
        p["ho_" + s], p["hu_" + s] = (drehung(o, 0, 0), None, None), (drehung(u - o, 0, 0), None, None)
        p["hm_" + s], p["hz_" + s] = (drehung(-m - u, 0, 0), None, None), (drehung(m, 0, 0), None, None)
    f = fluegel or FALT
    for v, s in SEITEN:
        fluegel_pose(p, v, s, **f)
    return p


# halb geöffnet und hoch erhoben: Er droht oder brüllt
DROH = dict(fo=euler(achsen((0.74, 0.62, -0.26), (0.10, 0.28, 0.95))), fu=(0, -48, 10), finger=(48, 66, 88, 112), krumm=(7, 8, 9, 10))


def flug(d: Drache, heben=8.0, maul=0.0, fluegel=None) -> dict:
    """Er fliegt: Hals gestreckt, Beine angezogen, Flügel ausgebreitet."""
    p = {}
    for i, w in enumerate((-14, -6, 2, 6, 8), 1):
        p[f"hals{i}"] = (drehung(w, 0, 0), None, None)
    p["kopf"] = (drehung(8, 0, 0), None, None)
    p["kiefer"] = (drehung(maul, 0, 0), None, None)
    for i, w in enumerate((-4, -3, 0, 2, 3, 3, 2, 1), 1):
        p[f"schwanz{i}"] = (drehung(w, 5 * math.sin(i * 0.8), 0), None, None)
    for v, s in SEITEN:
        p["vo_" + s], p["vu_" + s], p["vh_" + s] = (drehung(38, 0, 0), None, None), (drehung(-92, 0, 0), None, None), (drehung(66, 0, 0), None, None)
        p["ho_" + s], p["hu_" + s], p["hm_" + s], p["hz_" + s] = (drehung(12, 0, 0), None, None), (drehung(62, 0, 0), None, None), (drehung(-40, 0, 0), None, None), (drehung(48, 0, 0), None, None)
        f = dict(fluegel or SPREIZ)
        f["fo"] = (f["fo"][0], f["fo"][1], f["fo"][2] + heben)
        fluegel_pose(p, v, s, **f)
    return p


# ------------------------------------------------------------------ Flughaut

def _kette(d: Drache, lg: dict, v: int, n: str, i: int):
    """Ein Finger als Linie: s (0 bis 1) -> (Knochen, Ort darin, in den Maßen des Baus)."""
    la, lb = d.fl["finger"][i - 1]
    ax, y, z = d.fl["um"]
    x3 = ax + d.fl["l1"] + d.fl["l2"]

    def f(s):
        e = s * (la + lb)
        return (f"f{i}_{n}" if e <= la else f"f{i}b_{n}"), np.array([v * (x3 + e), y, z])
    return f


def haut(d: Drache, v: int, n: str) -> Haut:
    """Spannt die Flughaut einer Seite auf (gemessen an der ausgebreiteten Stellung)."""
    p = {}
    fluegel_pose(p, v, n, **SPREIZ)
    lg = lage_(d.w, p)
    ort = lambda k, q: lg[k][0] @ q + lg[k][1]  # noqa: E731
    ax, y, z = d.fl["um"]
    l1, l2 = d.fl["l1"], d.fl["l2"]
    x3 = ax + l1 + l2
    h = Haut("haut_" + n, None)
    rein = lambda q: np.array([v * q[0], q[1], q[2]])  # noqa: E731

    def arm(t):
        """vom Handgelenk (0) zur Schulter (1), an der Hinterkante des Arms"""
        e = t * (l1 + l2)
        return ("fu_" + n if e <= l2 else "fo_" + n), rein((x3 - e, y - 0.4, z - 1.0))

    br = d.b.breit * d.a["rumpf"]
    flanke = lambda s: ("brust" if s < 0.5 else "becken", rein((8.6 * br - 2.4 * br * s, d.h + 7.0 - 5.5 * s, 9.0 - 33.0 * s)))  # noqa: E731
    vorn = lambda s: (("brust", rein((ax + 1.0, y - 1.0, z + 6.0))) if s <= 0 else None)  # noqa: E731,F841

    def punkt(teile, uv_dazu=0.0, bausch=0.0):
        """teile: (Gewicht, Knochen, Ort)"""
        sammel, wo_ = {}, np.zeros(3)
        for g, k, q in teile:
            if abs(g) < 1e-9:
                continue
            a = sammel.setdefault(k, [np.zeros(3), 0.0])
            a[0] += g * q
            a[1] += g
            wo_ += g * ort(k, q)
        h.punkte.append([(k, a[0], a[1]) for k, a in sammel.items()])
        h.uv.append((wo_[0] * v, wo_[2]))
        h.bausch.append(bausch * v)                                                # (gespiegelt zeigt die Senkrechte der rechten Haut nach unten)
        return len(h.punkte) - 1

    def feld(nr, ns, nt, f):
        """Ein Feld der Haut: f(s, t) -> (Teile, Bausch)"""
        idx = [[punkt(*f(i / ns, j / nt)) for j in range(nt + 1)] for i in range(ns + 1)]
        for i in range(ns):
            for j in range(nt):
                h.vierecke.append((idx[i][j], idx[i + 1][j], idx[i + 1][j + 1], idx[i][j + 1], nr, i / ns, (i + 1) / ns, j / nt, (j + 1) / nt))

    for nr in (1, 2, 3):
        a, b = _kette(d, lg, v, n, nr), _kette(d, lg, v, n, nr + 1)
        feld(nr, 8, 4, lambda s, t: ([(1 - t, *a(s)), (t, *b(s))], 0.0, math.sin(math.pi * t) * math.sin(math.pi * min(1.0, s * 0.62 + 0.1))))
    f4 = _kette(d, lg, v, n, 4)

    def innen(s, t):
        T = [((1 - t), *f4(1.0)), (t, *flanke(1.0))]
        teile = [((1 - t), *f4(s)), (t, *flanke(s)), ((1 - s), *arm(t))] + [(s * g, k, q) for g, k, q in T]
        teile += [(-(1 - s) * (1 - t), *f4(0.0)), (-(1 - s) * t, *flanke(0.0)), (-s * (1 - t), *f4(1.0)), (-s * t, *flanke(1.0))]
        return teile, 0.0, math.sin(math.pi * t) * math.sin(math.pi * min(1.0, s * 0.62 + 0.05))
    feld(4, 8, 6, innen)

    def vorne(s, t):
        """die kleine Haut vor dem Arm: s von der Schulter zum Handgelenk, t vom Arm zur Vorderkante"""
        k, q = arm(1.0 - s)
        a_ = ("brust", rein((ax + 1.5, y - 1.5, z + 7.0)))
        b_ = ("fu_" + n, rein((x3, y, z + 0.5)))
        return [((1 - t), k, q + np.array([0, 0.4, 1.0])), (t * (1 - s), *a_), (t * s, *b_)], 0.0, 0.0
    feld(5, 8, 2, vorne)
    return h


def _st_karte(h: Haut, b: int, hh: int, x0: float, z1: float, je: float):
    """Je Bildpunkt der Haut: Feld, s, t (gerechnet aus den Vierecken)."""
    feld_, S, T = np.zeros((hh, b), np.int8), np.zeros((hh, b), np.float32), np.zeros((hh, b), np.float32)
    uv = np.array(h.uv)
    for a, b_, c, d_, nr, s0, s1, t0, t1 in h.vierecke:
        eck = [((uv[i][0] - x0) * je, (z1 - uv[i][1]) * je) for i in (a, b_, c, d_)]
        st = ((s0, t0), (s1, t0), (s1, t1), (s0, t1))
        for tri in ((0, 1, 2), (0, 2, 3)):
            (ax, ay), (bx, by), (cx, cy) = (eck[i] for i in tri)
            det = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
            if abs(det) < 1e-9:
                continue
            X0, X1 = max(0, int(min(ax, bx, cx)) - 1), min(b, int(max(ax, bx, cx)) + 2)
            Y0, Y1 = max(0, int(min(ay, by, cy)) - 1), min(hh, int(max(ay, by, cy)) + 2)
            if X1 <= X0 or Y1 <= Y0:
                continue
            X, Y = np.meshgrid(np.arange(X0, X1) + 0.5, np.arange(Y0, Y1) + 0.5)
            u = ((by - cy) * (X - cx) + (cx - bx) * (Y - cy)) / det
            w = ((cy - ay) * (X - cx) + (ax - cx) * (Y - cy)) / det
            q = 1 - u - w
            m = (u >= -0.02) & (w >= -0.02) & (q >= -0.02) & (feld_[Y0:Y1, X0:X1] == 0)
            s_ = u * st[tri[0]][0] + w * st[tri[1]][0] + q * st[tri[2]][0]
            t_ = u * st[tri[0]][1] + w * st[tri[1]][1] + q * st[tri[2]][1]
            feld_[Y0:Y1, X0:X1][m] = nr
            S[Y0:Y1, X0:X1][m] = s_[m]
            T[Y0:Y1, X0:X1][m] = t_[m]
    return feld_, S, T


def _farbe(c: str):
    return np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)], np.float32)


def hautbild(d: Drache, h: Haut):
    """Malt die Flughaut (Farbe und Leuchten) auf ihre eigene Fläche; schreibt die Bildorte in {@code h.uv}."""
    c = d.hautfarben(h.name[-1])
    uv = np.array(h.uv)
    je = 1.5 / d.a["fein"]
    x0, z1 = uv[:, 0].min() - 1, uv[:, 1].max() + 1
    b, hh = int((uv[:, 0].max() - x0) * je) + 2, int((z1 - uv[:, 1].min()) * je) + 2
    F, S, T = _st_karte(h, b, hh, x0, z1, je)
    X, Y = np.meshgrid(np.arange(b), np.arange(hh))
    P = np.stack([X / je, Y / je, np.zeros_like(X)], -1).astype(np.float32)
    r1, r2 = rauschen(P, 9.0, d.saat + 3), rauschen(P, 3.2, d.saat + 4)
    fein_ = _hash(X, Y, d.saat)
    lang = np.choose(F, [1, 78, 72, 60, 48, 58]).astype(np.float32) * d.fl["q"]
    weit = np.choose(F, [1, 34, 38, 40, 58, 12]).astype(np.float32) * d.fl["q"] * np.where(F == 4, 1.0, 0.25 + 0.75 * S)
    kachel = c.get("kachel", 6.0) * d.a["schuppe"]
    reihe = np.floor(S * lang / kachel + (T - 0.5) ** 2 * 1.6 + r1 * 0.35)
    zr = S * lang / kachel + (T - 0.5) ** 2 * 1.6 + r1 * 0.35 - reihe
    sp = T * np.maximum(1.0, np.rint(weit / kachel)) + 0.5 * np.mod(reihe, 2) + _hash(reihe, F, 7) * 0.35
    spalte = np.floor(sp)
    zs = sp - spalte
    ton = (_hash(reihe * 3 + F, spalte, d.saat + 1) - 0.5) * c.get("streu", 0.30)
    fuge = (zr < 1.0 / kachel * 1.05) | (zs * weit / np.maximum(1.0, np.rint(weit / kachel)) < 1.0)
    rand = 0.17 * np.sin(np.pi * np.clip(T, 0, 1)) ** 0.75 + 0.05 * (r2 - 0.3) + 0.05 * (_hash(np.floor(T * weit / 3.0), F, 3) - 0.4) * (S > 0.6)
    wert = np.clip(0.10 + 0.95 * S ** 0.9 + ton + (r1 - 0.5) * 0.25, 0, 1)
    dunkel, mitte, hell = _farbe(c["dunkel"]), _farbe(c["mitte"]), _farbe(c["hell"])
    f = np.where(wert[..., None] < 0.5, dunkel + (mitte - dunkel) * (wert[..., None] * 2), mitte + (hell - mitte) * (wert[..., None] * 2 - 1))
    f = f * np.where(fuge, c.get("fuge", 0.72), 1.0)[..., None]
    am = np.minimum(T, 1 - T) * weit                                              # Abstand zu den Fingern
    f = f * np.clip(0.62 + am / 7.0, 0, 1)[..., None]
    if c.get("ader"):
        a_ = _farbe(c["ader"])
        for t0 in (0.30, 0.66):
            m = np.abs(T - t0 - 0.06 * np.sin(S * 9 + F * 2 + t0 * 5) * S) * weit < 0.62
            f = np.where((m & (F < 5))[..., None], a_ * (0.75 + 0.35 * r2[..., None]), f)
    saum = (S > 1 - rand - 2.2 / lang) & (F < 5)
    f = np.where(saum[..., None], _farbe(c.get("saum", c["hell"])) * (0.85 + 0.3 * fein_[..., None]), f)
    da = (F > 0) & ((S < 1 - rand) | (F == 5))
    loch = (F > 0) & (F < 5) & (S > 0.52) & (_hash(reihe * 5 + F * 17, spalte, d.saat + 9) < c.get("loecher", 0.05)) & ~fuge
    da &= ~loch
    bild = np.zeros((hh, b, 4), np.uint8)
    bild[..., :3] = np.clip(f * (0.94 + 0.12 * fein_[..., None]), 0, 255)
    bild[..., 3] = np.where(da, 255, 0)
    glut = np.zeros_like(bild)
    if c.get("blitz"):
        g = _farbe(c["blitz"])
        rng = random.Random(d.saat)
        for nr in (1, 2, 3, 4):
            for _ in range(c.get("blitze", 4)):
                t, s = rng.uniform(0.15, 0.85), 1.02
                for _ in range(60):
                    s -= rng.uniform(0.008, 0.02)
                    t += rng.uniform(-0.035, 0.035)
                    if s < rng.uniform(0.15, 0.4):
                        break
                    m = (F == nr) & (np.abs(S - s) * lang < 0.9) & (np.abs(T - t) * weit < 0.55 + 0.9 * max(0, s - 0.75)) & da
                    bild[m, :3] = g
                    glut[m, :3], glut[m, 3] = g, c.get("blitzhell", 230)
    if c.get("glimm"):
        g = _farbe(c["glimm"])
        m = da & (F < 5) & (S > 0.62) & fuge
        glut[m, :3], glut[m, 3] = g, c.get("glimmhell", 90)
        bild[m, :3] = bild[m, :3] * 0.5 + g * 0.5
    h.bild, h.glut = bild, glut
    h.uv = [((u - x0) * je, (z1 - w) * je) for u, w in h.uv]
    return h


def haut_ecken(d: Drache, h: Haut, lg: dict, wind=0.0):
    """Wo die Haut in dieser Haltung liegt: Ecken der Vierecke [n, 4, 3] und Bildorte."""
    p = np.array([sum((lg[k][0] @ q + g * lg[k][1] for k, q, g in teile), np.zeros(3)) for teile in h.punkte])
    vs = np.array([q[:4] for q in h.vierecke], int)
    if wind:
        n = np.zeros_like(p)
        e = p[vs]
        kn = np.cross(e[:, 2] - e[:, 0], e[:, 3] - e[:, 1])
        for j in range(4):
            np.add.at(n, vs[:, j], kn)
        n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
        p = p + n * (np.array(h.bausch) * wind)[:, None]
    return p[vs], np.array(h.uv, np.float32)[vs]


# ------------------------------------------------------------------ die Arten

def _hoerner(paare, wer="horn"):
    """Hörner: je Paar (x, y, z), (x, y, z) Ende, (x, y, z) Biegung, Dicke."""
    def f(d: Drache, k, w, q):
        h, b = d.a["horn"], d.b
        for a_, e_, c_, r in paare:
            for v, _ in SEITEN:
                a, e, c = (np.array([v * p[0], p[1], p[2]], float) for p in (a_, e_, c_))
                e, c = a + (e - a) * h, a + (c - a) * h
                lang = float(np.linalg.norm(e - a)) * q
                o, ri = np.array(w(*a)), (e - a) / max(1e-6, np.linalg.norm(e - a))
                ringe = lambda p, n, o=_v(o), ri=_v(ri): np.where(((p - o) @ ri) % (2.6 * q) < 0.9 * q, -1.1, 0.25)  # noqa: E731
                st = b.horn.mit(muster=ringe, flecken=(wo(lambda p, n, o=_v(o), ri=_v(ri), l=lang: ((p - o) @ ri) > l * 0.58, b.spitze),))
                k(dorn(w(*a), w(*e), r * q * (0.7 + 0.3 * h), w(*c), 0.10), st)
    return f


def _brust_glut(hoch=6.0):
    """Glut an Kehle und Brust: nur in den Ritzen der unteren Hälfte."""
    return lambda d: (lambda p, n, y=d.h: (p[..., 1] < y + 1.5) & (p[..., 2] > 2.0) & (rauschen(p, 7.0, 4) > 0.36))


FEUER = "feuer"
ARTEN["feuer"] = Bau(
    "Feuerdrache", stachelhoch=1.12, akz=(0.28, 0.80, 0.30),
    grund=stoff("#33232a", dunkel=0.06, hell=0.62, korn=0.5, glanz=0.15, warm=20),
    akzent=stoff("#bf2419", dunkel=0.14, hell=0.72, korn=0.4, glanz=0.2, kuehl=340, warm=50, bunt_hell=1.0, dreh_hell=26),
    bauch=stoff("#d9913a", dunkel=0.22, hell=0.95, korn=0.35, kuehl=20, warm=80),
    horn=stoff("#241a1d", dunkel=0.05, hell=0.66, glanz=0.25),
    spitze=stoff("#cf3a1c", dunkel=0.22, hell=0.78, glanz=0.25, kuehl=350, warm=55, bunt_hell=1.0, dreh_hell=28),
    kralle=stoff("#e0902f", dunkel=0.25, hell=1.0, glanz=0.35, kuehl=20),
    arm=stoff("#3a1a1c", dunkel=0.06, hell=0.66, korn=0.4),
    armakzent=stoff("#a5231b", dunkel=0.14, hell=0.68, kuehl=340, warm=50, bunt_hell=1.0, dreh_hell=24),
    auge="#ff9a1c",
    schlund=stoff("#ff7a1e", dunkel=0.35, hell=1.0, eigen=0.9, schein=(255, 128, 36, 0.95)),
    haut=dict(dunkel="#4a1216", mitte="#a32a1c", hell="#d8482a", ader="#6d1a19", saum="#7d1f1b", glimm="#ff7a2a", glimmhell=70, loecher=0.07),
    glut=stoff("#ff8a2a", dunkel=0.6, hell=1.0, eigen=1.0, schein=(255, 138, 42, 0.95)), glutwo=_brust_glut(),
    kopfputz=_hoerner([((4.0, 7.0, 1.5), (9.0, 17.0, -17.0), (8.8, 10.0, -9.5), 2.2), ((5.8, 5.4, 0.6), (12.0, 8.6, -12.5), (10.2, 5.8, -6.0), 1.6), ((1.9, 7.6, 1.5), (3.2, 14.0, -8.0), (3.0, 11.0, -2.5), 1.3)]),
    schwanzende=lambda d, sz, o, m: [d.stachel(sz, o + (0, 0, 6.0 - 3.4 * i), np.array([math.sin(w), math.cos(w), 0.0]), l * m, 1.5, d.b.akzent, zurueck=1.5, spitze=d.b.bauch)
                                     for i, (w, l) in enumerate(((0, 8.5), (1.3, 6.5), (-1.3, 6.5), (0, 7.5), (2.2, 5.0), (-2.2, 5.0)))],
)


def _z(d, r, von, bis, weit):
    z, i = von, 0
    while z >= bis:
        d.z_jetzt = z
        yield z, i
        z -= weit
        i += 1


def _kristallruecken(d: Drache, sz, r, von, bis, hoch):
    """Eiskristalle statt Rückenplatten: große in der Mitte, kleine daneben."""
    a, b = d.a, d.b
    rng = random.Random(int(von * 10) + d.saat)
    for z, i in _z(d, r, von, bis, 6.6 * a["schuppe"]):
        l = hoch * 1.12 * (1.0 if i % 2 == 0 else 0.66) * a["stachel"] * b.stachelhoch
        for w, m in ((0.0, 1.0), (0.55, 0.62), (-0.55, 0.62), (1.05, 0.36), (-1.05, 0.36)):
            o, n = d.auf(r, z - (2.6 if w else 0.0), w, 1.2)
            ri = n + np.array([rng.uniform(-0.12, 0.12), rng.uniform(-0.05, 0.1), -0.75 + rng.uniform(-0.15, 0.15)])
            lg = max(2.2, l * m * rng.uniform(0.85, 1.15))
            st = b.stachel if abs(w) < 1 else b.akzent
            sz(kristall(tuple(o), tuple(ri), lg + 1.4, max(1.05 * a["fein"], 0.95 + lg * 0.115), 5, 0.55),
               st.mit(flecken=(wo(lambda p, n_, o=_v(o), ri=_v(ri / np.linalg.norm(ri)), g=lg: ((p - o) @ ri) > g * 0.60, b.spitze),)))
    return True


def _flossenruecken(d: Drache, sz, r, von, bis, hoch):
    """Ein Segel aus Flossenhaut mit Strahlen: hoch auf Hals und Rücken, flach zum Schwanz hin."""
    a, b = d.a, d.b
    weit = 5.4 * a["schuppe"]
    for z, i in _z(d, r, von + 1.0, bis - 1.0, weit):
        l = hoch * 1.05 * a["stachel"] * b.stachelhoch * (1.0 + 0.12 * math.sin(z * 0.35))
        o, _ = d.auf(r, z, 0.0, 1.2)
        g = weit * 1.02
        f = blatt([(-1.2, 0.8), (-1.2, -g), (l * 0.70, -g - l * 0.34), (l * 0.58, -g * 0.5 - l * 0.34), (l, -l * 0.52), (l * 0.5, -l * 0.10)], 0.62 * a["fein"], 0.1)
        strahl = lambda p, n, z=z: np.where(np.abs(p[..., 2] - z + (p[..., 1] - o[1]) * 0.50) < 0.85 * a["fein"], -2.2, 0.0)  # noqa: E731,B023
        sz(gesetzt(f, tuple(o)), b.stachel.mit(muster=strahl, flecken=(wo(lambda p, n, y=o[1] + l * 0.60: p[..., 1] > y, b.spitze),)))
        for v in (1, -1):
            d.zacke(sz, r, z - weit * 0.4, v * 0.85, l * 0.30 + 0.8, weit * 0.8, b.akzent, b.spitze)
    return True


def _blattruecken(d: Drache, sz, r, von, bis, hoch):
    """Dornen aus Rinde und dazwischen große Blätter."""
    a, b = d.a, d.b
    rng = random.Random(int(von * 10) + d.saat)
    weit = 6.8 * a["schuppe"]
    for z, i in _z(d, r, von, bis, weit):
        l = hoch * a["stachel"] * b.stachelhoch
        if i % 2 == 0:
            d.zacke(sz, r, z, 0.0, l, weit * 0.9, b.horn, b.spitze)
        for v in (1, -1):
            o, n = d.auf(r, z - weit * (0.5 if i % 2 else 0.2), v * (0.5 if i % 2 else 0.85), 0.8)
            g = (0.62 if i % 2 else 0.46) * l * rng.uniform(0.85, 1.2) + 1.4
            u = [(-0.6, 0.5), (g * 0.28, g * 0.10), (g * 0.62, -g * 0.10), (g, -g * 0.72), (g * 0.42, -g * 0.78), (0.0, -g * 0.5)]
            f = gesetzt(blatt(u, 0.6 * a["fein"], 0.1), tuple(o), math.degrees(math.atan2(n[0], n[1])) + v * 16)
            rippe = lambda p, n_, o=o, n=n: np.where(np.abs((p[..., 2] - o[2]) + ((p - _v(o)) @ _v(n)) * 0.62) < 0.9 * a["fein"], 1.8, 0.0)  # noqa: E731
            sz(f, (b.akzent if (i + (v > 0)) % 3 else b.stachel).mit(muster=rippe))
    return True


def _felsruecken(d: Drache, sz, r, von, bis, hoch):
    """Felsbrocken und Platten, hier und da ein Erz."""
    a, b = d.a, d.b
    rng = random.Random(int(von * 10) + d.saat)
    weit = 7.4 * a["schuppe"]
    for z, i in _z(d, r, von, bis, weit):
        l = hoch * (1.0 if i % 2 == 0 else 0.7) * a["stachel"] * b.stachelhoch
        o, n = d.auf(r, z, 0.0, 1.0)
        h = np.array([l * 0.20 + 1.0, l * 0.50, l * 0.30 + 1.0])
        sz(brocken(tuple(o + (0, l * 0.30, -l * 0.14)), tuple(h), (-26 + rng.uniform(-8, 8), rng.uniform(-10, 10), rng.uniform(-8, 8)), 0.35, i, 0.5), b.stachel.mit(flecken=(wo(lambda p, n_, y=o[1] + l * 0.55: p[..., 1] > y, b.spitze),)))
        for v in (1, -1):
            for w, m in ((0.62, 0.62), (1.10, 0.44)):
                o, n = d.auf(r, z - weit * rng.uniform(0.2, 0.6), v * w, 0.6)
                g = l * m
                if rng.random() < 0.22:
                    sz(kristall(tuple(o), tuple(n + np.array([0, 0.1, -0.5])), g * 0.9 + 1.0, max(a["fein"], 1.3), 5, 0.5), b.glut or b.spitze)
                else:
                    sz(brocken(tuple(o + n * g * 0.18), (g * 0.30 + 0.7, g * 0.34 + 0.6, g * 0.36 + 0.8), (rng.uniform(-30, 0), rng.uniform(-30, 30), -v * w * 40), 0.3, i + 9, 0.4), b.akzent if rng.random() < 0.4 else b.stachel)
    return True


def _hoerner_kristall(liste):
    def f(d: Drache, k, w, q):
        b, h = d.b, 0.25 + 0.75 * d.a["horn"]
        for a_, e_, r in liste:
            for v, _ in SEITEN:
                a = np.array([v * a_[0], a_[1], a_[2]], float)
                e = a + (np.array([v * e_[0], e_[1], e_[2]], float) - a) * h
                o, z = np.array(w(*a)), np.array(w(*e))
                ri, lg = (z - o) / np.linalg.norm(z - o), float(np.linalg.norm(z - o))
                k(kristall(tuple(o), tuple(ri), lg, r * q, 6, 0.5), b.horn.mit(flecken=(wo(lambda p, n, o=_v(o), ri=_v(ri), g=lg: ((p - o) @ ri) > g * 0.55, b.spitze),)))
        # ein Bart aus Zapfen
        for v, _ in SEITEN:
            for x, z, l in ((2.6, 19.0, 4.2), (3.1, 14.5, 5.4), (3.6, 10.0, 6.2), (4.0, 5.5, 5.2)):
                p = w(v * x, -5.0, z)
                d.w.knochen["kiefer" + d.zusatz].szene(kapsel(p, (p[0], p[1] - l * q * h, p[2] - 1.2 * q), 0.95 * q, 0.16 * q), b.spitze)
    return f


def _faecher(d: Drache, k, w, q, grund, spitzen, wer, saum, strahl, dick=0.5):
    """Eine gefächerte Flosse an beiden Seiten des Kopfes: {@code grund}: (x, y, z) der Wurzel, {@code spitzen}: Enden ihrer Strahlen."""
    h = 0.35 + 0.65 * d.a["horn"]
    for v, _ in SEITEN:
        o = np.array([grund[0], grund[1], grund[2]], float)
        e = [o + (np.array(s, float) - o) * h for s in spitzen]
        W = lambda p: np.array(w(v * p[0], p[1], p[2]))  # noqa: E731,B023
        teile = []
        for s in e:
            k(dorn(tuple(W(o)), tuple(W(s)), 0.95 * q, None, 0.35), strahl)
        for s, t in zip(e, e[1:]):
            m = o + ((s + t) / 2 - o) * 0.84
            for dreieck in ((o, s, m), (o, m, t)):
                A, B, C = (W(p) for p in dreieck)
                n = np.cross(B - A, C - A)
                n /= np.linalg.norm(n)
                kanten = [(P, np.cross(Q - P, n) / np.linalg.norm(np.cross(Q - P, n))) for P, Q in ((A, B), (B, C), (C, A))]
                sgn = [1.0 if ((A + B + C) / 3 - P) @ g < 0 else -1.0 for P, g in kanten]
                teile.append(lambda p, A=A, n=n, kanten=kanten, sgn=sgn: np.maximum(np.abs((p - _v(A)) @ _v(n)) - dick * q, np.max(np.stack([((p - _v(P)) @ _v(g)) * z for (P, g), z in zip(kanten, sgn)], -1), -1)))
        O = W(o)
        weit = max(float(np.linalg.norm(W(s) - O)) for s in e)
        k(vereint(*teile), wer.mit(flecken=(wo(lambda p, n, O=_v(O), g=weit * 0.68: np.linalg.norm(p - O, axis=-1) > g, saum),)))


def _putz_wasser(d: Drache, k, w, q):
    b = d.b
    _hoerner([((3.6, 7.4, 1.5), (6.4, 13.0, -13.0), (6.2, 9.0, -6.5), 1.55), ((1.6, 8.2, 2.0), (2.2, 13.0, -7.0), (2.2, 10.8, -2.0), 1.1)])(d, k, w, q)
    _faecher(d, k, w, q, (6.2, 2.6, 0.5), [(12.5, 11.5, -7.0), (15.0, 6.5, -10.5), (14.4, 0.8, -11.0), (11.2, -4.0, -8.5)], b.stachel, b.spitze, b.horn)
    for v, _ in SEITEN:                                                              # Bartfäden
        k(strang([w(v * 3.6, 0.2, 24.0), w(v * 6.0, -3.0, 21.0), w(v * 7.4, -7.0, 15.5), w(v * 7.8, -9.0, 9.0)], 0.75 * q, 0.35 * q), b.horn)


def _putz_natur(d: Drache, k, w, q):
    """Hörner wie Äste, mit Blättern, ein Bart aus Ranken."""
    b, h = d.b, 0.3 + 0.7 * d.a["horn"]
    rng = random.Random(d.saat)
    for v, _ in SEITEN:
        for pk, r, aeste in (([(3.9, 7.0, 1.5), (7.0, 10.0, -5.0), (8.0, 14.0, -11.0), (10.5, 19.0, -15.5)], 1.9, ((1, (3.6, 2.8, -4.6)), (2, (-2.2, 5.4, -2.6)))),
                             ([(5.9, 5.0, 0.4), (9.4, 6.4, -5.5), (12.4, 9.4, -10.0)], 1.45, ((1, (2.8, -1.2, -4.2)),))):
            o = np.array(pk[0], float)
            pk = [o + (np.array(p, float) - o) * h for p in pk]
            k(strang([w(v * p[0], p[1], p[2]) for p in pk], r * q, 0.45 * q), b.horn.mit(muster=lambda p, n: (rauschen(p / _v((0.8, 0.8, 2.4)), q, 6) - 0.5) * 3.2))
            enden = [pk[-1]]
            for i, a in aeste:
                e = pk[i] + np.array(a) * h
                k(kapsel(w(v * pk[i][0], pk[i][1], pk[i][2]), w(v * e[0], e[1], e[2]), 0.95 * q, 0.35 * q), b.horn)
                enden.append(e)
            for e in enden:
                for _ in range(3):
                    s = np.array(w(v * (e[0] + rng.uniform(-1.4, 1.4)), e[1] + rng.uniform(-0.6, 1.6), e[2] + rng.uniform(-1.4, 1.4)))
                    k(gedreht(ei(tuple(s), (1.9 * q, 0.55 * q, 1.15 * q)), tuple(s), x=rng.uniform(-50, 50), y=rng.uniform(0, 180), z=rng.uniform(-50, 50)), b.akzent if rng.random() < 0.7 else b.stachel)
        for x, z, l in ((2.4, 19.5, 4.5), (3.2, 14.0, 7.0), (3.9, 8.0, 8.0)):
            p = w(v * x, -5.0, z)
            kf = d.w.knochen["kiefer"].szene
            kf(strang([p, (p[0] + v * 0.4 * q, p[1] - l * 0.5 * q * h, p[2] - 0.8 * q), (p[0], p[1] - l * q * h, p[2] - 2.0 * q)], 0.62 * q, 0.42 * q), b.stachel)
            for t in (0.45, 0.8, 1.0):
                s = (p[0] + v * 0.7 * q, p[1] - l * q * h * t, p[2] - 1.6 * q * t)
                kf(ei(s, (1.0 * q, 0.75 * q, 0.6 * q)), b.akzent)


def _schwanz_kristall(d, sz, o, m):
    b = d.b
    for w, l in ((0, 12.0), (0.9, 9.0), (-0.9, 9.0), (2.1, 7.0), (-2.1, 7.0), (3.14, 6.0)):
        ri = np.array([math.sin(w) * 0.85, math.cos(w) * 0.85, -1.0])
        l *= m
        sz(kristall(tuple(o + (0, 0, 2.5)), tuple(ri), l, 1.55 * d.a["fein"], 5, 0.55), b.stachel.mit(flecken=(wo(lambda p, n, ri=_v(ri / np.linalg.norm(ri)), g=l, o=_v(o): ((p - o) @ ri) > g * 0.45, b.spitze),)))


def _schwanz_blitz(d, sz, o, m):
    """Zwei gezackte Blitze, zu einer Klinge gekreuzt."""
    b = d.b
    zack = [(-0.8, 3.0), (3.4, -2.0), (1.6, -4.0), (5.4, -10.0), (0.6, -9.0), (0.2, -16.0), (-1.8, -8.0), (-4.6, -9.6), (-2.6, -4.0), (-3.6, -1.6)]
    f = blatt([(y * m, z * m) for y, z in zack], 0.7 * d.a["fein"], 0.1)
    for kipp in (0, 90):
        sz(gesetzt(f, tuple(o), kipp), b.akzent.mit(flecken=(wo(lambda p, n, z=o[2] - 7.0 * m: p[..., 2] < z, b.spitze),)))


def _schwanz_blatt(d, sz, o, m):
    b = d.b
    u = [(0.4, 3.0), (2.2, -1.0), (6.4, -6.0), (5.2, -10.0), (7.0, -13.0), (2.4, -15.0), (0.0, -20.0), (-2.4, -15.0), (-7.0, -13.0), (-5.2, -10.0), (-6.4, -6.0), (-2.2, -1.0)]
    rippe = lambda p, n: np.where((np.abs(p[..., 1] - o[1]) < 0.7) | (np.abs((np.abs(p[..., 1] - o[1]) - (o[2] - p[..., 2] - 3.0) * 0.55) % 4.2) < 0.8), 1.8, -0.4)  # noqa: E731
    sz(gesetzt(blatt([(y * m, z * m) for y, z in u], 0.62 * d.a["fein"], 0.1), tuple(o)), b.akzent.mit(muster=rippe))


def _schwanz_keule(d, sz, o, m):
    b = d.b
    rng = random.Random(d.saat)
    c = o + np.array([0, 0, -1.5 * m])
    sz(brocken(tuple(c), (5.0 * m, 4.6 * m, 6.0 * m), (0, 0, 0), 0.5, 3, 1.6), b.stachel)
    for i in range(12):
        w, h = i * 2.4, -0.9 + 1.8 * (i + 0.5) / 12
        ri = np.array([math.cos(w) * math.sqrt(1 - h * h), math.sin(w) * math.sqrt(1 - h * h), h * 1.05])
        p = c + ri * np.array([4.2, 3.9, 5.0]) * m
        e = p + ri * rng.uniform(3.6, 5.4) * m + np.array([0, 0, -1.0]) * m
        sz(dorn(tuple(p), tuple(e), 1.7 * m), b.horn.mit(flecken=(wo(lambda q, n, p=_v(p), r_=_v(ri): ((q - p) @ r_) > 1.8 * m, b.spitze),)))


def _schwanz_flosse(d, sz, o, m):
    b = d.b
    u = [(0.8, 6.0), (3.4, 0.0), (10.5, -9.5), (12.0, -17.0), (6.6, -13.5), (4.0, -17.0), (1.4, -11.5), (-2.6, -15.0), (-4.6, -10.5), (-8.6, -12.5), (-7.6, -6.5), (-2.8, 0.0)]
    strahl = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 1] - o[1], -(p[..., 2] - o[2] - 4.0)) * 9.0)) < 0.22, -2.2, 0.0)  # noqa: E731
    sz(gesetzt(blatt([(y * m, z * m) for y, z in u], 0.62 * d.a["fein"], 0.1), tuple(o)), b.stachel.mit(muster=strahl, flecken=(wo(lambda p, n: np.hypot(p[..., 1] - o[1], p[..., 2] - o[2]) > 11.0 * m, b.spitze),)))


def _schmuck_natur(d: Drache):
    """Moos auf den Schultern, Pilze und Blüten."""
    b, a = d.b, d.a
    rng = random.Random(d.saat + 1)
    moos = stoff("#5f9a34", dunkel=0.18, hell=0.9, korn=2.2, zelle=0.9)
    bl = [stoff(c, dunkel=0.3, hell=1.0) for c in ("#f3e27a", "#f29ac0", "#f6f4ee")]
    r = d.r_rumpf
    d.brust(fetzen(r, 1.9, 5.0, 0.60, 3, ueber(d.h + 3.5)), moos)
    d.becken(fetzen(r, 1.9, 5.0, 0.62, 8, ueber(d.h + 2.5)), moos)
    for sz, z0, z1 in ((d.brust, 2.0, 22.0), (d.becken, -26.0, -7.0)):
        for i in range(7):
            o, n = d.auf(r, rng.uniform(z0, z1), rng.choice((1, -1)) * rng.uniform(0.6, 1.5), -0.9)
            f = rng.choice(bl)
            sz(vereint(*[kugel(tuple(o + n * 0.5 + np.array([math.cos(w) * n[1], -math.cos(w) * n[0], math.sin(w)]) * 1.25), 0.85) for w in np.linspace(0, 5.03, 5)]), f)
            sz(kugel(tuple(o + n * 1.0), 0.75), stoff("#e8a52a", dunkel=0.3, hell=1.0))


def _tupfen(farbe):
    """Leuchtpunkte an den Flanken, in Reihen."""
    return lambda d: (lambda p, n, y=d.h: (np.abs(p[..., 1] - (y - 0.5 + 1.6 * np.sin(p[..., 2] * 0.22))) < 2.6) & (rauschen(p, 2.6, 6) > 0.42))


hell_ = lambda c, **k: stoff(c, **{**dict(dunkel=0.14, hell=0.80, korn=0.4, glanz=0.2, bunt_hell=0.95, dreh_hell=18), **k})  # noqa: E731

ARTEN["eis"] = Bau(
    "Eisdrache", breit=1.07, halsdick=1.08, beine=1.10, schuppehoch=1.05, kopf=1.03, akz=(0.06, 0.96, 0.10), stachelhoch=1.12,
    grund=stoff("#cfdbe6", dunkel=0.36, hell=1.0, korn=0.35, glanz=0.35, kuehl=255, warm=230),
    akzent=stoff("#2c62b8", dunkel=0.18, hell=0.86, korn=0.35, glanz=0.45, kuehl=275, warm=220, bunt_hell=0.8),
    bauch=stoff("#a9bfd4", dunkel=0.32, hell=0.98, korn=0.3, kuehl=260, warm=230),
    horn=stoff("#3c86d6", dunkel=0.22, hell=0.95, glanz=0.8, kuehl=275, warm=210), stachel=stoff("#4a9ae6", dunkel=0.26, hell=0.96, glanz=0.8, kuehl=272, warm=210),
    spitze=stoff("#b9ecff", dunkel=0.45, hell=1.0, glanz=1.0, kuehl=235, warm=200),
    kralle=stoff("#8fdcff", dunkel=0.35, hell=1.0, glanz=0.8, kuehl=250),
    arm=stoff("#3565ad", dunkel=0.16, hell=0.86, korn=0.4, kuehl=275, warm=220), armakzent=stoff("#c8d6e4", dunkel=0.34, hell=1.0, kuehl=255, warm=230),
    auge="#54dcff", schlund=stoff("#7fe2ff", dunkel=0.4, hell=1.0, eigen=0.8, schein=(130, 226, 255, 0.8)),
    maul=stoff("#4a5f9a", dunkel=0.14, hell=0.85, glanz=0.4),
    haut=dict(dunkel="#6f8cae", mitte="#a9c0d6", hell="#e6f0f8", ader="#5e9fdc", saum="#79c3f4", loecher=0.05, fuge=0.82, streu=0.26),
    kopfputz=_hoerner_kristall([((3.8, 7.2, 1.8), (9.2, 18.0, -15.5), 1.9), ((5.8, 5.6, 0.8), (13.4, 10.0, -13.5), 1.6), ((1.7, 8.0, 2.4), (3.2, 16.0, -8.0), 1.4), ((6.6, 2.0, 0.6), (12.6, 1.8, -9.5), 1.35)]),
    ruecken=_kristallruecken, schwanzende=_schwanz_kristall)

ARTEN["blitz"] = Bau(
    "Blitzdrache", breit=0.91, hals=1.08, halsdick=0.92, beine=0.92, fluegel=1.10, schwanz=1.06, schnauze=1.08, stachelhoch=1.15, akz=(0.13, 0.52, 0.13),
    grund=stoff("#2a2935", dunkel=0.07, hell=0.62, korn=0.45, glanz=0.3, warm=290),
    akzent=hell_("#e8b414", hell=0.93, kuehl=60, warm=100),
    bauch=stoff("#cf9a24", dunkel=0.22, hell=0.93, korn=0.35, kuehl=50, warm=95, bunt_hell=0.9),
    horn=stoff("#2a2733", dunkel=0.07, hell=0.68, glanz=0.4), stachel=hell_("#e3ab12", hell=0.94, kuehl=60, warm=100),
    spitze=stoff("#ffe450", dunkel=0.35, hell=1.0, glanz=0.4, kuehl=70, warm=105),
    kralle=stoff("#f3d24a", dunkel=0.3, hell=1.0, glanz=0.4, kuehl=60),
    arm=stoff("#2d2a36", dunkel=0.07, hell=0.66, korn=0.4), armakzent=hell_("#dba712", hell=0.92, kuehl=60, warm=100),
    auge="#fff24a", schlund=stoff("#fff07a", dunkel=0.5, hell=1.0, eigen=0.9, schein=(255, 240, 120, 0.9)),
    haut=dict(dunkel="#17151f", mitte="#292533", hell="#40384c", ader="#5a4d3a", saum="#d9a91e", blitz="#ffe640", blitze=3, blitzhell=235, loecher=0.05, fuge=0.70),
    glut=stoff("#fff07a", dunkel=0.6, hell=1.0, eigen=1.0, schein=(255, 238, 100, 0.95)), glutwo=lambda d: (lambda p, n, y=d.h: (rauschen(p, 5.5, 8) > 0.66) & (p[..., 1] > y - 8)),
    kopfputz=_hoerner([((3.8, 7.2, 1.8), (7.6, 13.0, -22.0), (7.0, 11.0, -9.0), 1.9), ((5.8, 5.8, 0.6), (12.4, 10.5, -17.0), (10.6, 7.4, -7.0), 1.5), ((1.7, 8.0, 2.0), (3.0, 14.5, -12.0), (2.8, 12.0, -4.0), 1.25), ((6.4, 2.4, 0.4), (11.6, 3.4, -12.0), (9.6, 2.2, -5.0), 1.2)]),
    schwanzende=_schwanz_blitz)

ARTEN["natur"] = Bau(
    "Naturdrache", halsdick=1.0, stachelhoch=1.15, akz=(0.26, 0.62, 0.28),
    grund=stoff("#2f7336", dunkel=0.14, hell=0.80, korn=0.5, glanz=0.12, kuehl=170, warm=125, bunt_hell=0.85),
    akzent=stoff("#7cbf3a", dunkel=0.22, hell=0.93, korn=0.4, glanz=0.15, kuehl=150, warm=110, bunt_hell=0.85),
    bauch=stoff("#b3b862", dunkel=0.25, hell=0.94, korn=0.35, kuehl=130, warm=100),
    horn=stoff("#6f4c2c", dunkel=0.14, hell=0.76, korn=0.6), stachel=stoff("#4f9a34", dunkel=0.18, hell=0.88, korn=0.5, kuehl=160, warm=115, bunt_hell=0.85),
    spitze=stoff("#b98a4c", dunkel=0.28, hell=0.92),
    kralle=stoff("#d9cda6", dunkel=0.34, hell=1.0, glanz=0.2),
    arm=stoff("#634527", dunkel=0.14, hell=0.74, korn=0.9), armakzent=stoff("#4a8a34", dunkel=0.16, hell=0.86, korn=0.5, kuehl=160, warm=115),
    auge="#c6ff3c", schlund=stoff("#b8f25a", dunkel=0.4, hell=1.0, eigen=0.7, schein=(180, 255, 90, 0.7)),
    haut=dict(dunkel="#3c5e1e", mitte="#6b992c", hell="#a9d24a", ader="#c9e582", saum="#7b5b2e", loecher=0.08, streu=0.34, fuge=0.80),
    kopfputz=_putz_natur, ruecken=_blattruecken, schwanzende=_schwanz_blatt, schmuck=_schmuck_natur)

ARTEN["erde"] = Bau(
    "Erddrache", breit=1.15, halsdick=1.14, beine=1.22, fluegel=0.94, schwanz=0.96, kopf=1.08, schnauze=0.94, schuppe=1.18, schuppehoch=1.18, stachelhoch=1.1, akz=(0.20, 0.55, 0.24),
    grund=stoff("#6f6a67", dunkel=0.16, hell=0.86, korn=0.9, zelle=1.4, kuehl=290, warm=70),
    akzent=stoff("#a8662c", dunkel=0.18, hell=0.82, korn=0.7, kuehl=30, warm=75, bunt_hell=0.85),
    bauch=stoff("#c39c6c", dunkel=0.25, hell=0.94, korn=0.6, kuehl=40, warm=80),
    horn=stoff("#54463c", dunkel=0.12, hell=0.76, korn=0.5), stachel=stoff("#7d7570", dunkel=0.18, hell=0.88, korn=0.8, kuehl=290, warm=70),
    spitze=stoff("#cf9446", dunkel=0.26, hell=0.94, kuehl=40, warm=80),
    kralle=stoff("#cfc6ba", dunkel=0.3, hell=1.0, glanz=0.2),
    arm=stoff("#5f4f43", dunkel=0.13, hell=0.78, korn=0.8), armakzent=stoff("#b06c2c", dunkel=0.2, hell=0.84, korn=0.6, bunt_hell=0.85),
    auge="#ffb02e", schlund=stoff("#ffb04a", dunkel=0.4, hell=1.0, eigen=0.7, schein=(255, 176, 74, 0.7)),
    haut=dict(dunkel="#43332a", mitte="#745745", hell="#a98360", ader="#5a4436", saum="#5f4a3a", loecher=0.09, streu=0.34),
    glut=stoff("#ffc24a", dunkel=0.55, hell=1.0, glanz=0.8, eigen=0.7, schein=(255, 194, 74, 0.6)), glutwo=lambda d: (lambda p, n: rauschen(p, 6.0, 9) > 0.80),
    kopfputz=_hoerner([((4.4, 6.8, 1.8), (13.0, 8.0, -9.5), (9.0, 14.0, -10.5), 2.7), ((5.9, 4.8, 0.4), (12.6, 1.6, -9.0), (11.4, 5.0, -4.0), 1.9), ((2.0, 8.0, 2.0), (3.6, 13.0, -6.5), (3.2, 11.0, -1.5), 1.6)]),
    ruecken=_felsruecken, schwanzende=_schwanz_keule)

ARTEN["wasser"] = Bau(
    "Wasserdrache", breit=0.95, hals=1.12, halsdick=0.94, schwanz=1.12, beine=0.94, stachelhoch=1.15, schuppe=0.94, akz=(0.14, 0.66, 0.20),
    grund=stoff("#205fa6", dunkel=0.14, hell=0.84, korn=0.35, glanz=0.6, kuehl=275, warm=215, bunt_hell=0.8),
    akzent=stoff("#2fb4cc", dunkel=0.2, hell=0.94, korn=0.35, glanz=0.7, kuehl=245, warm=190, bunt_hell=0.75),
    bauch=stoff("#93dcdc", dunkel=0.3, hell=1.0, korn=0.3, glanz=0.4, kuehl=235, warm=180),
    horn=stoff("#1f7fb4", dunkel=0.18, hell=0.9, glanz=0.5, kuehl=260, warm=200), stachel=stoff("#2aa6c6", dunkel=0.22, hell=0.95, glanz=0.5, kuehl=250, warm=190),
    spitze=stoff("#bdf6f6", dunkel=0.42, hell=1.0, glanz=0.7, kuehl=225, warm=180),
    kralle=stoff("#d5f7fa", dunkel=0.4, hell=1.0, glanz=0.5, kuehl=240),
    arm=stoff("#1d5796", dunkel=0.14, hell=0.84, korn=0.35, glanz=0.4, kuehl=275, warm=215), armakzent=stoff("#38b8cc", dunkel=0.2, hell=0.94, glanz=0.5, kuehl=245, warm=190),
    auge="#6ff6ff", schlund=stoff("#7ff3ff", dunkel=0.4, hell=1.0, eigen=0.75, schein=(127, 243, 255, 0.75)),
    haut=dict(dunkel="#123f70", mitte="#1d7ea8", hell="#63d3de", ader="#a6f3f3", saum="#c9fbff", loecher=0.04, streu=0.22, fuge=0.84),
    glut=stoff("#8ffcff", dunkel=0.6, hell=1.0, eigen=1.0, schein=(143, 252, 255, 0.9)), glutwo=_tupfen("#8ffcff"),
    kopfputz=_putz_wasser, ruecken=_flossenruecken, schwanzende=_schwanz_flosse)


import drachen_selten  # noqa: E402

drachen_selten.anmelden(sys.modules[__name__])     # Kristall-, Knochen-, Zwerg- und zweiköpfiger Drache
import drachen_bosse  # noqa: E402

drachen_bosse.anmelden(sys.modules[__name__])      # Pyrrhon, Glaciara, Nyxar …


# ------------------------------------------------------------------ Ansehen

GEBAUT: dict = {}


def baue(name: str, alter: int = 3, fein: float | None = None):
    from gestalt import netz
    if (name, alter, fein) not in GEBAUT:
        d = Drache(name, alter)
        nz = netz(d.w, fein=d.a["fein"] if fein is None else fein)
        hs = [hautbild(d, haut(d, v, n)) for v, n in SEITEN] if d.fl else []
        GEBAUT[name, alter, fein] = (d, nz, hs)
    return GEBAUT[name, alter, fein]


def bild(d, nz, hs, pose, groesse=(960, 720), yaw=35.0, pitch=8.0, dist=None, ziel=None, himmel=((92, 122, 170), (186, 202, 222)), hoch=0.0, ss=2, glut=1.0, licht=1.0, wind=0.0, boden=True, fov=34.0,
         scale=1.0, tex=None, dazu=()):
    from ansehen import Buehne, _L0, _L1, wiese
    pose = zweifach(d, pose)
    b = Buehne(*groesse, ss=ss, sky=himmel)
    z = (0.0, 24.0 - 38.0 * scale - hoch, 0.0) if ziel is None else (ziel[0], 24.0 - ziel[1], -ziel[2])
    b.camera(yaw=0, pitch=pitch, dist=15.0 * scale if dist is None else dist, target=z, fov=fov)
    lg = lage_(d.w, pose)
    q, n, uv = b.stellen(nz, pose, yaw=yaw, scale=scale, hoch=hoch)
    y = drehung(0, yaw, 0)
    haeute = []
    for h in hs:
        e, u = haut_ecken(d, h, lg, wind)
        e = e * scale @ y.T
        e[..., 1] += hoch
        haeute.append((np.stack([e[..., 0], 24.0 - e[..., 1], -e[..., 2]], -1), u, h))
    if boden:
        b.boden([q] + [np.repeat(e, 3, axis=0) for e, _, _ in haeute], size=30.0, tex=wiese() if tex is None else tex)
    b.zeige(nz, pose, yaw=yaw, scale=scale, hoch=hoch, glut=glut, licht=licht)
    for _, g in dazu:                                                                # was er trägt (drachenzeug.py)
        b.zeige(g, pose, yaw=yaw, scale=scale, hoch=hoch, glut=1.0, licht=licht)
    auge = b.target - b.cam.T @ np.array([0, 0, b.dist])
    for e, u, h in haeute:
        kn = np.cross(e[:, 1] - e[:, 0], e[:, 2] - e[:, 0]) + np.cross(e[:, 2] - e[:, 0], e[:, 3] - e[:, 0])
        kn /= np.maximum(np.linalg.norm(kn, axis=1, keepdims=True), 1e-9)
        weg = np.einsum("ni,ni->n", kn, e.mean(axis=1) - auge) > 0
        kn[weg] *= -1
        hell = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, kn @ _L0) + np.maximum(0, kn @ _L1))) * licht
        g = h.glut.copy()
        g[..., 3] = np.clip(g[..., 3] * glut, 0, 255).astype(np.uint8)
        b._emit(e.astype(np.float64), u.astype(np.float64), hell[:, None] * np.ones(3), h.bild, g)
    return b.image()


def schau(aus: str, arten, alter: int = 3) -> None:
    from ansehen import bogen
    bl, na = [], []
    for a in arten:
        d, nz, hs = baue(a, alter)
        t = ALTERSMASSE[alter]
        s = 1.0 if alter >= 3 else 1.12
        bl += [bild(d, nz, hs, stand(d, maul=22, fluegel=DROH, hals=(-46, -20, 8, 22, 20), kopf=(26, 10, 0)), yaw=-48, pitch=5, scale=s, dist=17 * s, ziel=(0, 50 * s, 0)), bild(d, nz, hs, stand(d), yaw=84, pitch=6, scale=s),
               bild(d, nz, hs, stand(d), yaw=140, pitch=14, scale=s), bild(d, nz, hs, flug(d, maul=18, heben=16), yaw=28, pitch=-16, hoch=60, dist=20 * s, boden=False, scale=s, wind=5, ziel=(0, 100 * s, 0))]
        na += [f"{d.b.titel} ({len(nz.flaechen)})", "von der Seite", "von hinten", "im Flug"]
    bogen(bl, 2, aus, na)


def main() -> None:
    import time
    t0 = time.time()
    was, aus, *rest = sys.argv[1:]
    alter = 3
    if "-alter" in rest:
        i = rest.index("-alter")
        alter = int(rest[i + 1])
        del rest[i:i + 2]
    arten = rest or list(ARTEN)
    if was == "schau":
        schau(aus, arten, alter)
    elif was == "kopf":
        from ansehen import bogen
        bl = []
        for a in arten:
            d, nz, hs = baue(a, alter)
            for yaw, maul in ((40, 0), (84, 26), (12, 18)):
                bl.append(bild(d, nz, hs, stand(d, maul=maul), yaw=yaw, pitch=4, dist=4.6, ziel=tuple(np.array(drehung(0, yaw, 0) @ np.array([0, 73, 66])) ), groesse=(720, 620)))
        bogen(bl, 3, aus)
    print(round(time.time() - t0, 1), "s")


if __name__ == "__main__":
    main()
