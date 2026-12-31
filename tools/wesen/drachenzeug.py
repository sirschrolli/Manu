"""
Was Drachen tragen (2.0, Teil 8): Panzer aus Stahl und aus Drakonium, dazu das Sattelzeug (Sattel für zwei, Satteltaschen). Alles hängt an denselben Knochen wie der Drache
selbst (drache.py) und geht so mit jeder Bewegung mit. Je Art und Alter eine eigene Form: Sie wird über seinen Leib gelegt.

    python3 drachenzeug.py AUS.jpg [ART] [-alter N]        alle drei Stücke an einem Drachen
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import drache  # noqa: E402
from formen import V, _v, ei, kasten, kapsel, rauschen, ring, schnitt, stoff, strang, vereint, weich, wo  # noqa: E402
from gestalt import Wesen  # noqa: E402

STAHL = stoff("#94a1b1", dunkel=0.15, hell=0.98, glanz=0.45, kuehl=255, warm=80)
STAHL_DUNKEL = stoff("#5d6877", dunkel=0.13, hell=0.90, glanz=0.3, kuehl=255, warm=80)
MESSING = stoff("#c99a42", dunkel=0.17, hell=0.98, glanz=0.6, warm=85)
NIETE = stoff("#e2e8ee", dunkel=0.30, hell=1.0, glanz=0.8)
ROT = stoff("#96221f", dunkel=0.10, hell=0.92, glanz=0.55, dreh_hell=26, bunt_hell=1.0, warm=45)
ROT_DUNKEL = stoff("#4a1518", dunkel=0.08, hell=0.80, glanz=0.35, dreh_hell=20, bunt_hell=1.0, warm=40)
GOLD = stoff("#dca63a", dunkel=0.18, hell=0.99, glanz=0.75, warm=88)
ADER = stoff("#ff8a2c", dunkel=0.45, hell=1.0, eigen=0.75, schein=(255, 122, 36, 0.95), dreh_hell=30, bunt_hell=1.1, warm=70)
LEDER = stoff("#6d4124", dunkel=0.11, hell=0.86, glanz=0.18)
LEDER_HELL = stoff("#93602f", dunkel=0.15, hell=0.92, glanz=0.2)
LEDER_DUNKEL = stoff("#3b2417", dunkel=0.08, hell=0.72, glanz=0.15)
NAHT = stoff("#d9b98a", dunkel=0.3, hell=0.97)
HOLZ = stoff("#8a6238", dunkel=0.16, hell=0.9, glanz=0.12)
TUCH = stoff("#8c2330", dunkel=0.11, hell=0.90, dreh_hell=18, warm=50)
BORTE = stoff("#d8ac4c", dunkel=0.2, hell=0.98, glanz=0.3)
FELL = stoff("#d8cbb2", dunkel=0.32, hell=1.0, korn=1.2)


class Blech:
    """
    Ein Blech über einem Rohr: von {@code e0} (freie Kante) bis {@code e1}, um den Winkel {@code mitte} herum, zu jeder Seite {@code halb} weit (Bogenmaß).
    {@code hoch}: wie weit es über der Haut liegt; {@code spitz}: so weit läuft die freie Kante in der Mitte aus; {@code auf}: so weit steht sie ab.
    """

    def __init__(self, r, e0, e1, mitte, halb, hoch, dick=1.6, spitz=0.0, auf=0.0, beide=False, ecke=1.5, saum=1.5, fein=1.5, niete=6.0, nach=1, rahmen=True, wulst=1.0):
        self.r, self.e0, self.e1, self.mitte, self.hoch, self.dick = r, e0, e1, mitte, hoch, dick
        self.halb = halb if callable(halb) else (lambda e: halb)
        self.spitz, self.auf, self.beide, self.ecke, self.saum, self.fein, self.niete, self.nach, self.rahmen, self.wulst = spitz, auf, beide, ecke, saum, fein, niete, nach, rahmen, wulst

    def _lage(self, p: V):
        e, w, d, rr = self.r.rund(p)
        if self.beide:
            w = np.abs(w)
        w = np.mod(w - self.mitte + math.pi, 2 * math.pi) - math.pi
        halb = self.halb(e)
        q = w / halb
        e0, e1 = self.e0, self.e1
        aus = self.spitz * np.maximum(0.0, 1.0 - np.abs(q) ** 1.6)
        if self.nach > 0:                                                            # die freie Kante liegt bei e0 (nach hinten, am Bein nach oben)
            hinten, vorn = e0 - aus - e, e - e1
            t = np.clip((e - e0) / (e1 - e0), 0, 1)
        else:
            hinten, vorn = e - e1 - aus, e0 - e
            t = np.clip((e1 - e) / (e1 - e0), 0, 1)
        s = w * rr
        a, b = np.maximum(hinten, vorn), np.abs(s) - halb * rr
        k = self.ecke
        kante = np.minimum(np.maximum(a + k, b + k), 0) + np.hypot(np.maximum(a + k, 0), np.maximum(b + k, 0)) - k
        self.frei = hinten
        return e, s, d, kante, t

    def _saum(self, kante):
        """Der Rand: ringsum oder nur an der freien Kante."""
        return -(kante if self.rahmen else np.maximum(self.frei, -99.0)) < self.saum

    def form(self, p: V) -> V:
        e, s, d, kante, t = self._lage(p)
        h = self.hoch + self.auf * (1 - t) + self.dick
        h = h + np.where(self._saum(kante), self.fein * self.wulst, 0.0) + np.where(self._niete(s, kante), self.fein * 0.9, 0.0)
        return np.maximum(np.maximum(kante, d - h), -d - 2.0)

    def _niete(self, s, kante):
        if self.niete <= 0:
            return np.zeros(np.shape(s), bool)
        m = np.mod(s + self.niete * 0.5, self.niete) - self.niete * 0.5
        return np.hypot(m, -kante - self.saum - 1.7) < 0.62 * self.fein

    def ist_saum(self, p: V, n: V) -> V:
        return self._saum(self._lage(p)[3])

    def ist_niete(self, p: V, n: V) -> V:
        e, s, d, kante, t = self._lage(p)
        return self._niete(s, kante)

    def ist_ader(self, p: V, n: V) -> V:
        """Glühende Adern im Drakonium: eine geschlängelte in der Mitte, Zweige zu den Seiten."""
        e, s, d, kante, t = self._lage(p)
        f = self.fein
        ph = self.e0 * 0.7 + self.mitte * 3
        e, s = np.floor(e / f) * f, np.floor(s / f + 0.5) * f                        # (in ganzen Würfeln, sonst zerfallen die Linien)
        haupt = np.abs(s - np.rint(2.0 * np.sin(e * 0.30 + ph)) * f) < 0.6 * f
        if not self.rahmen:                                                          # schmale Schienen tragen nur eine kurze Ader
            return haupt & (-kante > self.saum + 0.2)
        zweig = (np.mod(e + np.abs(s) * 0.5 + 20 * f, 7 * f) < f * 0.9) & (np.abs(s) < 5.5 * f) & (np.mod(np.floor(e / (7 * f)) + (s > 0), 2) < 1)
        return (haupt | zweig) & (-kante > self.saum + 1.0)

    def muster(self, p: V, n: V) -> V:
        """Getriebenes Blech: eine Rippe in der Mitte, eine gravierte Linie am Saum entlang, zur freien Kante hin heller."""
        e, s, d, kante, t = self._lage(p)
        m = np.where(np.abs(s) < 0.7 * self.fein, 1.6, 0.0) if self.rahmen else 0.0
        m = m + np.where(self.rahmen & (np.abs(-kante - self.saum - 0.75) < 0.75), -2.0, 0.0)
        return m + (1 - t) * 1.2 - t * 1.6 + (rauschen(p, 2.3, 7) - 0.5) * 1.3


NARBE = stoff("#d99c86", dunkel=0.36, hell=0.97, korn=0.5, warm=40)
NARBE_DUNKEL = stoff("#8d3f45", dunkel=0.20, hell=0.86, korn=0.5, warm=20)
RISS = stoff("#2b2622", dunkel=0.06, hell=0.5, korn=0.4)
RUBIN = stoff("#e0263c", dunkel=0.22, hell=1.0, glanz=0.9, eigen=0.35, schein=(255, 60, 70, 0.55), warm=20)
HELLE = {"eis", "kristall", "zwerg"}                                                 # auf heller Haut sind Narben dunkler als die Schuppen


class Schramme:
    """Krallenspuren, längst verheilt: {@code zahl} flache Wülste nebeneinander, schräg über einem Rohr, zu den Enden hin spitz."""

    def __init__(self, r, e, w, lang, schraeg, hoch, zahl=3, weit=3.4, fein=1.5, breit=0.75):
        self.r, self.e, self.w, self.lang, self.schraeg, self.hoch, self.zahl, self.weit, self.fein, self.breit = r, e, w, lang, schraeg, hoch, zahl, weit, fein, breit

    def __call__(self, p: V) -> V:
        e, w, d, rr = self.r.rund(p)
        s, u = (np.mod(w - self.w + math.pi, 2 * math.pi) - math.pi) * rr, e - self.e
        c, z = math.cos(self.schraeg), math.sin(self.schraeg)
        a, q = u * c + s * z, s * c - u * z
        f = np.full(np.shape(e), 99.0)
        for i in range(self.zahl):
            m = i - (self.zahl - 1) * 0.5
            l = self.lang * (1.0 - 0.16 * abs(m) - (0.1 if i == 0 else 0.0))
            t = (a - m * 1.1) / l
            breite = self.fein * self.breit * np.sqrt(np.clip(1.0 - t * t, 0.0, 1.0))
            f = np.minimum(f, np.where(np.abs(t) < 1.0, np.abs(q - m * self.weit - 0.3 * np.sin(a * 0.35 + i * 1.7)) - breite, 9.0))
        return np.maximum(np.maximum(f, d - self.hoch), -d - 1.0)


class Zeug:
    """Ein Stück Drachenzeug: {@code teil} ist "stahl", "drakonium", "sattel" oder "zeichen" (Narben und Ringe)."""

    def __init__(self, art: str, alter: int, teil: str):
        d = self.d = drache.Drache(art, alter)
        self.art, self.teil, self.fein = art, teil, d.a["fein"]
        self.w = Wesen(f"{teil}_{art}_{alter}", weit=220, fein=self.fein, verborgen=[], einzeln=[], drache=d, leib={})
        self.w.info["feiner"] = dict(brust=3, taschen=3, fahne=2) if teil == "sattel" else {**{n: 2 for n in ("narbe1", "narbe1_b", "narbe2", *(f"ring{i}" for i in range(1, 6)))}, "narbe3": 3, "narbe3_b": 3} if teil == "zeichen" else dict(kopf=3, kopf_b=3)
        self.koepfe = ("", "_b") if "hals1_b" in d.w.knochen else ("",)
        self.w.info["spiegel"] = {}
        for name, b in d.w.knochen.items():
            sz = self.w.k(name, b.eltern, tuple(b.um))
            h = getattr(b.szene, "raum_hinweis", None)
            if h is not None:
                sz.raum_hinweis = (np.asarray(h[0], float) - 6, np.asarray(h[1], float) + 6)

        getattr(self, {"sattel": "_sattel", "zeichen": "_zeichen"}.get(teil, "_panzer"))()
        for r in d.w.knochen:                                                        # rechts dasselbe wie links, gespiegelt
            if r.endswith("_r") and self.w.knochen[r[:-1] + "l"].szene.teile:
                self.w.info["spiegel"][r] = r[:-1] + "l"

    def sz(self, name: str):
        return self.w.knochen[name].szene

    # ---------------------------------------------------------------- Panzer
    def _blech(self, knochen: str, r, e0, e1, mitte, halb, hoch, dunkel=False, **k) -> Blech:
        stahl = self.teil == "stahl"
        if not stahl:
            k["spitz"] = k.get("spitz", 0.0) * 1.7 + 1.0
            k.setdefault("niete", 0.0)
        b = Blech(r, e0, e1, mitte, halb, hoch, fein=self.fein if not knochen.startswith("kopf") else self.fein / 3, **k)
        grund = (STAHL_DUNKEL if dunkel else STAHL) if stahl else (ROT_DUNKEL if dunkel else ROT)
        rand = (MESSING if b.rahmen else STAHL.mit(hell=1.6)) if stahl else GOLD
        fl = [wo(b.ist_niete, NIETE if b.rahmen else MESSING), wo(b.ist_saum, rand)] if stahl else [wo(b.ist_ader, ADER), wo(b.ist_saum, rand)]
        self.sz(knochen)(b.form, grund.mit(muster=b.muster, flecken=tuple(fl)))
        self.w.info["leib"].setdefault(knochen, lambda p, r=r: r(p) - 0.9)
        return b

    def _riemen(self, knochen: str, r, e, breit, w0, hoch, schnalle=True) -> None:
        """Ein Lederriemen um den Leib, ab dem Winkel w0 nach unten herum."""
        b = Blech(r, e - breit * 0.5, e + breit * 0.5, math.pi, math.pi - w0, hoch, dick=1.0, saum=-1.0, niete=0.0, ecke=0.0, fein=self.fein)
        naht = wo(lambda p, n: np.abs(np.abs(b._lage(p)[0] - e) - breit * 0.5 + 0.9) < 0.45, LEDER_HELL)
        self.sz(knochen)(b.form, LEDER.mit(flecken=(naht,)))
        self.w.info["leib"].setdefault(knochen, lambda p, r=r: r(p) - 0.9)

    def _panzer(self) -> None:
        d, a, b = self.d, self.d.a, self.d.b
        stahl = self.teil == "stahl"
        h = d.h
        schu = b.schuppehoch
        r = d.r_rumpf
        # Hals: je Glied zwei Schienen, die übereinanderliegen; oben bleibt ein Spalt für die Stacheln, unten die Kehle frei
        for i, um, h2 in [(i, um, z) for z in self.koepfe for i, um in enumerate(d.halsglied[:d.HALS])]:
            l = d.halslang
            for j in (1, 0):
                e0 = um[2] + l * (0.5 * j) - 0.8
                if i == d.HALS - 1 and j == 1:
                    continue
                self._blech(f"hals{i + 1}{h2}", d.r_hals, e0, e0 + l * 0.5 + 2.2, 1.04, 0.82 - 0.03 * i, 2.7 * schu, dick=1.3, auf=1.3, spitz=1.6, beide=True, dunkel=j == 0, niete=5.0, rahmen=False, wulst=0.0)
        # Brust: der Kragen vorn unten, darunter die Brustplatte
        self._blech("brust", r, 14.0, 23.5, math.pi, 1.30, 2.4 * schu, dick=1.5, spitz=0.0)
        # Flanken: eine große Platte zwischen den Beinen, darüber Schienen
        self._blech("brust", r, -3.0, 5.2, 1.42, 0.66, 3.5 * schu, dick=1.4, auf=1.0, spitz=2.4, beide=True)
        self._blech("becken", r, -11.0, -2.6, 1.30, 0.64, 3.3 * schu, dick=1.4, auf=1.0, spitz=2.4, beide=True, dunkel=True)
        for j, e in enumerate((-14.5, -21.0, -27.5)):
            self._blech("becken", r, e - 1.6, e + 6.4, 0.72, 0.50, (3.2 - 0.2 * j) * schu, dick=1.4, auf=1.4, spitz=2.2, beide=True, dunkel=j % 2 == 0, rahmen=False, wulst=0.0)
        self._riemen("brust", r, 2.2, 3.4, 2.0, 1.9 * schu)
        self._riemen("becken", r, -7.0, 3.4, 1.9, 1.9 * schu)
        # Schwanz: fünf Schienen, jede etwas kleiner
        for i in range(5):
            um, l, t = d.schwanzglied[i], d.schwanzlang, i / 8
            for j in (0, 1) if i < 3 else (0,):
                e1 = um[2] - l * 0.5 * j + 0.6
                self._blech(f"schwanz{i + 1}", d.r_schwanz, e1 - l * (0.5 if i < 3 else 0.62) - 1.8, e1, 1.02, 0.80, 2.7 * schu * (1 - 0.5 * t), dick=1.3, auf=1.2, spitz=1.6, beide=True, dunkel=(i * 2 + j) % 2 == 1, niete=4.6, rahmen=False, wulst=0.0)
        self._beine(schu)
        for z in self.koepfe:
            self._stirn("kopf" + z)
        if not stahl:                                                                # Klingen auf den Schultern, an den Hüften und am Schwanz
            g = GOLD.mit(flecken=())
            for z, lg in ((-16.5, 7.5), (-23.5, 6.5)):
                for v in (1, -1):
                    o, n = d.auf(r, z, v * 0.98, -3.4 * schu)
                    d.stachel(self.sz("becken"), o, n, lg, 1.6, g, zurueck=1.0)
            for i in range(4):
                um, l = d.schwanzglied[i], d.schwanzlang
                for v in (1, -1):
                    o, n = d.auf(d.r_schwanz, um[2] - l * 0.4, v * 1.15, -2.2 * schu)
                    d.stachel(self.sz(f"schwanz{i + 1}"), o, n, 6.4 - 0.7 * i, 1.45, g, zurueck=1.1)

    def _beine(self, schu: float) -> None:
        d, a, b = self.d, self.d.a, self.d.b
        q = b.beine * a["dick"]
        R = drache.Rohr
        stahl = self.teil == "stahl"
        # Schulter: ein großes gewölbtes Blech, darunter zwei Schienen
        x, y, z, l1, l2 = d.vorn["x"], d.vorn["y"], d.vorn["z"], d.vorn["l1"], d.vorn["l2"]
        ro = R([(-y - 5, z, 4.6 * q, 6.8 * q, 6.8 * q), (-y + 1, z, 5.0 * q, 7.0 * q, 6.7 * q), (-y + 7, z, 4.5 * q, 5.4 * q, 5.4 * q), (-y + l1 + 1, z, 3.6 * q, 4.0 * q, 4.2 * q)], "y", x)
        self._blech("vo_l", ro, -y - 3.0, -y + 6.4, 1.45, 1.10, 1.9 * schu, dick=2.0, spitz=2.6, auf=1.2, nach=-1)
        self._blech("vo_l", ro, -y + 4.6, -y + 11.0, 1.35, 0.98, 1.6 * schu, dick=1.4, spitz=2.0, auf=1.0, nach=-1, dunkel=True, rahmen=False, wulst=0.0)
        y2 = y - l1
        ru = R([(-y2 - 2.2, z, 3.7 * q, 4.0 * q, 4.3 * q), (-y2 + 4, z, 3.6 * q, 3.7 * q, 4.4 * q), (-y2 + 10, z, 2.9 * q, 2.9 * q, 3.2 * q), (-y2 + l2 + 0.8, z, 2.8 * q, 2.8 * q, 2.8 * q)], "y", x)
        self._blech("vu_l", ru, -y2 + 0.6, -y2 + l2 - 1.2, 0.35, 1.30, 1.7 * schu, dick=1.3, spitz=0.0, saum=1.6, nach=-1)
        x, y, z, l1, l2 = d.hint["x"], d.hint["y"], d.hint["z"], d.hint["l1"], d.hint["l2"]
        ro = R([(-y - 5, z, 4.4 * q, 6.6 * q, 6.6 * q), (-y + 1, z, 5.6 * q, 8.6 * q, 8.2 * q), (-y + 8, z, 5.0 * q, 6.8 * q, 6.6 * q), (-y + l1 + 1, z, 3.8 * q, 4.4 * q, 4.4 * q)], "y", x)
        self._blech("ho_l", ro, -y - 3.0, -y + 7.4, 1.40, 1.05, 2.0 * schu, dick=1.9, spitz=3.0, auf=1.2, nach=-1)
        self._blech("ho_l", ro, -y + 5.8, -y + 12.6, 1.30, 0.95, 1.7 * schu, dick=1.4, spitz=2.0, auf=1.0, nach=-1, dunkel=True, rahmen=False, wulst=0.0)
        y2 = y - l1
        ru = R([(-y2 - 2.4, z, 3.8 * q, 4.4 * q, 4.2 * q), (-y2 + 4, z, 3.6 * q, 3.4 * q, 4.9 * q), (-y2 + 10, z, 2.8 * q, 2.7 * q, 3.4 * q), (-y2 + l2 + 1, z, 2.5 * q, 2.6 * q, 2.6 * q)], "y", x)
        self._blech("hu_l", ru, -y2 + 0.4, -y2 + l2 - 1.0, 0.30, 1.25, 1.7 * schu, dick=1.3, saum=1.6, nach=-1)
        if not stahl:
            for k, yy, zz_, xx in (("vo_l", d.vorn["y"], d.vorn["z"], d.vorn["x"]), ("ho_l", d.hint["y"], d.hint["z"], d.hint["x"])):
                for i, (dy, dz) in enumerate(((3.0, 3.0), (2.0, -2.6))):
                    o = np.array([xx + 6.2 * q, yy + dy, zz_ + dz])
                    d.stachel(self.sz(k), o, np.array([0.80, 0.60, 0.0]), 8.0 - 1.4 * i, 1.7, GOLD, zurueck=0.8)

    def _stirn(self, kopf: str = "kopf") -> None:
        """Die Rossstirn: ein Blech vom Nasenrücken bis zwischen die Brauen, mit einem Grat und einem Dorn darauf; ein Riemen hält sie."""
        d, q, H = self.d, self.d.kq, self.d.H
        zz = lambda z: float(H[2] + d.zz(z) * q)  # noqa: E731
        r = d.r_kopf
        f = self.fein / 3
        # über den Augen schmal, auf der Schnauze breit und seitlich hinabgezogen
        breite = lambda e: np.interp(e, [zz(5.0), zz(9.0), zz(12.6), zz(14.5), zz(21.0), zz(24.0)], [0.34, 0.42, 0.62, 1.12, 1.20, 0.80])  # noqa: E731
        self._blech(kopf, r, zz(5.6), zz(23.4), 0.0, breite, 1.5 * q, dick=1.0 * q, saum=0.95 * q, ecke=1.2 * q, spitz=1.6 * q, niete=3.4 * q, wulst=0.9)
        k = self.sz(kopf)
        hoehe = lambda z: sum(float(x) for x in np.array(r.masse(np.float32(zz(z))))[[0, 2]])  # noqa: E731
        grat = strang([(0, hoehe(z) + dy * q, zz(z)) for z, dy in ((23.0, 1.6), (18.0, 2.5), (13.0, 2.7), (8.5, 2.6))], 0.95 * q, 1.25 * q)
        k(grat, MESSING if self.teil == "stahl" else GOLD)
        o = hoehe(9.6)
        dorn = drache.dorn((0, o + 1.6 * q, zz(9.6)), (0, o + (9.6 if self.teil == "stahl" else 13.0) * q, zz(6.0)), 1.7 * q, (0, o + 6.0 * q, zz(9.4)), 0.2)
        k(dorn, NIETE.mit(hell=-1.0) if self.teil == "stahl" else GOLD)
        b = Blech(r, zz(12.4), zz(12.4) + 1.6 * q, math.pi, math.pi - 0.60, 1.3 * q, dick=0.5 * q, saum=-1.0, niete=0.0, ecke=0.0, fein=f)
        k(schnitt(b.form, lambda p: (d.maul_y + 0.2 * q) - p[..., 1]), LEDER)
        self.w.info["leib"][kopf] = lambda p: r(p) - 0.3 * q

    # ---------------------------------------------------------------- Narben und Ringe
    def _zeichen(self) -> None:
        """
        Was er erlebt hat: drei Narben (am Hals, an der Hüfte, über dem Auge) und fünf goldene Ringe am Schwanz, für jeden besiegten Boss einer. Jedes Stück hängt an einem
        eigenen Knochen ({@code narbe1..3}, {@code ring1..5}) und wird im Spiel nur gezeigt, wenn er es sich verdient hat.
        """
        d, b, f = self.d, self.d.b, self.fein
        schu = b.schuppehoch
        haut = RISS if self.art == "knochen" else NARBE_DUNKEL if self.art in HELLE else NARBE
        um = d.halsglied[1]
        for z in self.koepfe:                                                        # (der Zweiköpfige trägt sie an beiden Hälsen und Köpfen)
            k = self._eigen("narbe1" + z, "hals2" + z, um, d.r_hals)
            k(Schramme(d.r_hals, um[2] + d.halslang * 0.35, 1.25, 7.5, 0.65, 3.0 * schu + 0.1, weit=3.9, fein=f / 2, breit=0.82), haut)
            q, H = d.kq, d.H
            zz = lambda v: float(H[2] + d.zz(v) * q)  # noqa: E731
            k = self._eigen("narbe3" + z, "kopf" + z, self.w.knochen["kopf" + z].um, d.r_kopf)
            k(Schramme(d.r_kopf, zz(12.0), -0.95, 5.6 * q, 0.95, 1.5 * q, zahl=2, weit=2.0 * q, fein=f / 3, breit=1.05), haut)
        k = self._eigen("narbe2", "becken", self.w.knochen["becken"].um, d.r_rumpf)
        k(Schramme(d.r_rumpf, -20.0, -1.02, 9.5, -0.55, 3.0 * schu + 0.1, zahl=3, weit=4.2, fein=f / 2, breit=0.9), haut)
        for i in range(5):
            stelle = 4.72 + 0.66 * i
            j = int(stelle)
            um, l = d.schwanzglied[j], d.schwanzlang
            e = um[2] - l * (stelle - j)
            k = self._eigen(f"ring{i + 1}", f"schwanz{j + 1}", um, d.r_schwanz)
            band = Blech(d.r_schwanz, e - 1.15, e + 1.15, 0.0, math.pi, 1.9 * schu, dick=1.1, saum=0.0, niete=0.0, ecke=0.0, fein=f / 2)
            k(band.form, GOLD.mit(muster=lambda p, n: (rauschen(p, 1.2, 9) - 0.5) * 1.4))
            for v in (1, -1):
                o, n = d.auf(d.r_schwanz, e, v * 0.95, -(1.9 * schu + 1.6))
                k(ei(tuple(o), (1.5, 1.5, 1.5)), RUBIN)

    def _eigen(self, name: str, eltern: str, um, r):
        k = self.w.k(name, eltern, tuple(um))
        h = getattr(self.w.knochen[eltern].szene, "raum_hinweis", None)
        if h is not None:
            k.raum_hinweis = h
        self.w.info["leib"][name] = lambda p, r=r: r(p) - 0.9
        return k

    # ---------------------------------------------------------------- Sattel
    def _sattel(self) -> None:
        """
        Der Sattel für zwei: Vorn sitzt, wer lenkt, dahinter zwischen den Flügeln, wer mitfliegt. Eine Decke mit Borte darunter, Riemen um die Brust, Steigbügel vor den Flügeln.
        Die Satteltaschen hängen an einem eigenen Knochen und lassen sich im Spiel weglassen.
        """
        d, a, b = self.d, self.d.a, self.d.b
        h, r, schu = d.h, d.r_rumpf, b.schuppehoch
        s = d.sitz
        k = self.sz("brust")
        self.w.info["leib"]["brust"] = lambda p: r(p) - 0.9
        # Decke: vorn breit über die Schultern, hinten schmal zwischen den Flügeln
        decke = Blech(r, 15.6, 26.6, 0.0, 1.20, 3.2 * schu, dick=0.6, saum=1.15, niete=0.0, fein=0.5, wulst=1.0)
        schmal = Blech(r, -1.6, 17.0, 0.0, 0.40, 3.2 * schu, dick=0.6, saum=1.15, niete=0.0, fein=0.5, wulst=1.0)
        for t in (decke, schmal):
            raute = wo(lambda p, n, t=t: self._rauten(t, p), BORTE)
            k(t.form, TUCH.mit(muster=lambda p, n, t=t: (rauschen(p, 1.4, 3) - 0.5) * 1.2 - np.where(np.abs(-t._lage(p)[3] - t.saum - 0.8) < 0.8, 1.6, 0.0), flecken=(wo(t.ist_saum, BORTE), raute)))
        oben = float(s[1]) + 3.2 * schu - 0.6
        self.sitzhoch = oben
        # die beiden Sitze: gepolstertes Leder mit Naht, Vorderzwiesel mit Knauf, hinten eine Lehne
        naht = lambda y: wo(lambda p, n: (np.abs(p[..., 1] - y) < 0.55) & (n[..., 1] < 0.6), NAHT)  # noqa: E731
        for z, br, lg, dy in ((18.6, 6.4, 6.6, 0.0), (6.4, 5.4, 6.0, 1.2)):
            f = weich(1.6, ei((0, oben + dy + 1.0, z), (br, 2.6, lg)), kasten((0, oben + dy - 0.6, z), (br * 0.86, 1.4, lg * 0.80), 1.0))
            k(f, LEDER_HELL.mit(muster=lambda p, n: (rauschen(p, 2.0, 5) - 0.5) * 1.1, flecken=(naht(oben + dy + 0.2),)))
        for z, br, hh, dy, dz in ((25.2, 5.4, 6.4, 0.0, 0.5), (12.6, 6.6, 8.2, 0.4, -1.0), (0.4, 6.0, 9.2, 1.2, -2.2)):
            u0, u1 = np.array([0, oben + dy - 1.0, z]), np.array([0, oben + dy + hh * 0.62, z + dz])
            bogen = strang([(-br, u0[1], z), (-br * 0.92, u0[1] + hh * 0.55, z + dz * 0.5), (0, u0[1] + hh, z + dz), (br * 0.92, u0[1] + hh * 0.55, z + dz * 0.5), (br, u0[1], z)], 1.5, 1.5)
            wand = schnitt(ei((0, u0[1] + 0.5, z + dz * 0.4), (br * 0.96, hh * 0.98, 1.7)), lambda p, y=u0[1]: y - p[..., 1])
            k(wand, LEDER)
            k(bogen, LEDER_DUNKEL)
        kn = np.array([0, oben + 6.4, 25.8])
        k(vereint(kapsel(tuple(kn - (0, 1.5, 0)), tuple(kn + (0, 1.4, 0.4)), 1.3, 1.3), ei(tuple(kn + (0, 2.6, 0.5)), (2.1, 1.3, 2.1))), MESSING)
        # Haltegriffe für den Mitfliegenden
        for v in (1, -1):
            k(strang([(v * 5.6, oben + 5.6, 12.0), (v * 7.0, oben + 5.2, 10.4), (v * 7.0, oben + 3.4, 9.6), (v * 5.6, oben + 2.6, 10.6)], 0.8, 0.8), MESSING)
        # Riemen um die Brust und hinter den Flügeln
        self._riemen("brust", r, 21.6, 3.2, 1.02, 2.1 * schu)
        self._riemen("brust", r, 0.4, 3.0, 0.36, 2.4 * schu)
        # Steigbügel: vorn vor den Schultern, für den zweiten hinter den Flügeln
        q = b.breit * a["rumpf"]
        for v in (1, -1):
            for z, y0, y1, x in ((23.4, h + 6.0, h - 5.5, 12.6 * q), (1.6, h + 6.4, h - 4.0, 15.2 * q)):
                k(vereint(kapsel((v * x * 0.80, y0, z), (v * x, y0 - 5.0, z), 0.95, 0.95), kapsel((v * x, y0 - 5.0, z), (v * (x + 0.6), y1 + 2.6, z), 0.95, 0.95)), LEDER_DUNKEL)
                k(vereint(strang([(v * (x + 0.6), y1 + 2.8, z), (v * (x + 0.6), y1 + 0.6, z + 2.9), (v * (x + 0.6), y1 - 2.2, z + 3.1), (v * (x + 0.6), y1 - 2.6, z), (v * (x + 0.6), y1 - 2.2, z - 3.1), (v * (x + 0.6), y1 + 0.6, z - 2.9), (v * (x + 0.6), y1 + 2.8, z)], 0.8, 0.8),
                          kasten((v * (x + 0.6), y1 - 2.8, z), (1.8, 0.7, 3.0), 0.4)), STAHL)
        self._taschen(h, q, schu)
        self._fahne()

    def _fahne(self) -> None:
        """
        Der Mast für das Banner hinter dem zweiten Sitz: in einem ledernen Köcher, mit Messingringen und einer Lanzenspitze. Das Tuch selbst weht im Spiel (client/dragon/DragonBanner);
        dort stehen dieselben Punkte (30 bis 66 über dem Sitz).
        """
        s = self.d.sitz
        t = self.w.k("fahne", "brust", tuple(self.w.knochen["brust"].um))
        t.raum_hinweis = (np.array([-6.0, s[1] - 5, -20]), np.array([6.0, s[1] + 82, 4]))
        a, b = np.array([0.0, s[1] + 1.0, -4.0]), np.array([0.0, s[1] + 68.0, -10.0])
        ort = lambda hoch: a + (b - a) * (hoch - 1.0) / 67.0  # noqa: E731
        t(kapsel(tuple(a), tuple(b), 0.95, 0.85), HOLZ.mit(muster=lambda p, n: (rauschen(p / _v((0.7, 3.0, 0.7)), 1.6, 4) - 0.5) * 2.0))
        t(kapsel(tuple(a - (0, 1.0, 0)), tuple(ort(9.0)), 1.9, 2.0), LEDER.mit(flecken=(wo(lambda p, n: np.abs(p[..., 1] - s[1] - 7.6) < 0.6, NAHT),)))
        for hoch in (10.0, 29.6, 48.0, 66.4):
            o = ort(hoch)
            t(schnitt(kapsel(tuple(o - (0, 2, 0)), tuple(o + (0, 2, 0)), 1.6, 1.6), lambda p, o=o: np.abs(p[..., 1] - o[1]) - 0.55), MESSING)
        t(ei(tuple(b), (1.9, 1.2, 1.9)), MESSING)
        t(drache.dorn(tuple(b), tuple(b + (0, 8.5, -1.0)), 1.9, tuple(b + (0, 4.6, -0.5)), 0.2), NIETE)

    def _rauten(self, t: Blech, p: V) -> V:
        e, s, d, kante, _ = t._lage(p)
        x, y = np.mod(np.abs(s), 8.0) - 4.0, np.mod(e + 1.0, 8.0) - 4.0
        return (np.abs(np.abs(x) + np.abs(y) - 1.8) < 0.8) & (-kante > t.saum + 1.6)

    def _taschen(self, h: float, q: float, schu: float) -> None:
        d = self.d
        t = self.w.k("taschen", "becken", tuple(self.w.knochen["becken"].um))
        t.raum_hinweis = (np.array([-24.0, h - 14, -22]), np.array([24.0, h + 22, 8]))
        r = d.r_rumpf
        self.w.info["leib"]["taschen"] = lambda p: r(p) - 0.9
        for z in (-10.6, -5.0):
            gurt = Blech(r, z - 0.9, z + 0.9, 0.0, 1.50, 3.1 * schu, dick=0.7, saum=-1.0, niete=0.0, ecke=0.0, fein=self.fein)
            t(gurt.form, LEDER_DUNKEL)
        for v in (1, -1):
            c = np.array([v * (13.6 * q + 2.2 * schu), h - 0.6, -7.8])
            korb = weich(0.8, kasten(tuple(c), (3.3, 5.2, 5.2), 1.6), ei(tuple(c + (v * 1.2, -1.6, 0)), (3.2, 4.4, 4.9)))
            t(korb, LEDER_HELL.mit(muster=lambda p, n: (rauschen(p, 2.2, 11) - 0.5) * 1.6, flecken=(wo(lambda p, n, c=c: np.abs(np.abs(p[..., 2] - c[2]) - 4.3) < 0.5, NAHT),)))
            klappe = kasten(tuple(c + (v * 0.7, 3.2, 0)), (3.9, 2.8, 5.7), 1.2)
            t(klappe, LEDER.mit(flecken=(wo(lambda p, n, c=c: np.abs(p[..., 1] - c[1] - 1.1) < 0.5, NAHT),)))
            for z in (-2.7, 2.7):
                t(kasten(tuple(c + (v * 3.8, 0.4, z)), (0.9, 2.9, 0.8), 0.3), LEDER_DUNKEL)
                t(kasten(tuple(c + (v * 4.3, -1.6, z)), (0.7, 0.9, 1.2), 0.3), MESSING)
            # obenauf eine zusammengerollte Decke, mit zwei Riemen
            x, y, z = c[0] - v * 0.8, h + 8.0, c[2]
            schnecke = lambda p, n, x=x, y=y: np.where((np.abs(n[..., 2]) > 0.6) & (np.mod(np.arctan2(p[..., 1] - y, p[..., 0] - x) / math.tau * 1.9 + np.hypot(p[..., 1] - y, p[..., 0] - x), 1.9) < 0.6), -2.6, 0.0)  # noqa: E731
            streif = wo(lambda p, n, z=z: (np.abs(np.abs(p[..., 2] - z) - 4.6) < 0.8), stoff("#5c6b86", dunkel=0.15, hell=0.9))
            f = schnitt(kapsel((x, y, z - 9), (x, y, z + 9), 2.7, 2.7), lambda p, z=z: np.abs(p[..., 2] - z) - 6.6)
            t(f, FELL.mit(muster=schnecke, flecken=(streif,)))
            for dz in (-2.7, 2.7):
                t(schnitt(kapsel((x, y, z - 9), (x, y, z + 9), 3.2, 3.2), lambda p, z=z + dz: np.abs(p[..., 2] - z) - 0.6), LEDER_DUNKEL)


def main() -> None:
    import drache_clips as c
    from ansehen import bogen
    a = [x for x in sys.argv[1:] if not x.startswith("-")]
    alter = int(sys.argv[sys.argv.index("-alter") + 1]) if "-alter" in sys.argv else 3
    if "-alter" in sys.argv:
        a.remove(sys.argv[sys.argv.index("-alter") + 1])
    art = a[1] if len(a) > 1 else "feuer"
    d, nz, hs = drache.baue(art, alter)
    from gestalt import netz
    bl, tx = [], []
    for teil in ("stahl", "drakonium", "sattel"):
        z = Zeug(art, alter, teil)
        g = netz(z.w, z.fein)
        print(teil, len(g.flaechen), "Vierecke", g.textur.size)
        for yaw, pitch, clip, t, dist in ((40, 14, "ruhe", 0, 14), (112, 10, "ruhe", 0, 15)) if teil != "sattel" else ((30, 38, "ruhe", 0, 10), (150, 30, "gleiten", 0, 11)):
            lage = c.loese(d, c.CLIPS[clip].f(t))
            if teil == "sattel":
                lage["sitz"] = (None, None, (1, 0.1, 1))
            bl.append(drache.bild(d, nz, hs, lage, groesse=(940, 660), yaw=yaw, pitch=pitch, dist=dist, ziel=(0, 38, 0), ss=1, dazu=[(z.w, g)]))
            tx.append(f"{teil} {art}")
    bogen(bl, 2, a[0], tx)


if __name__ == "__main__":
    main()
