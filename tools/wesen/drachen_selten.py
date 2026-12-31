"""
Die seltenen Drachen (2.0, Teil 8): Kristalldrache, Knochendrache, Zwergdrache und der zweiköpfige Drache. Kristall- und Zwergdrache sind aus demselben Baukasten wie die sechs
Elementdrachen (drache.py), der Knochendrache ist ein Gerippe mit einem Seelenfeuer in der Brust, der zweiköpfige halb Feuer, halb Eis.

    python3 drache.py schau AUS.jpg kristall knochen zwerg zwilling
"""
from __future__ import annotations

import math
import random
from dataclasses import replace

import numpy as np

from formen import V, _v, ei, gedreht, kapsel, kasten, kristall, kugel, rau, rauschen, schnitt, stoff, strang, vereint, weich, wo

SEITEN = ((1, "l"), (-1, "r"))


def anmelden(dr) -> None:
    Bau, Rohr, Drache = dr.Bau, dr.Rohr, dr.Drache
    ARTEN, KLASSEN, ALTERSMASSE = dr.ARTEN, dr.KLASSEN, dr.ALTERSMASSE

    # =================================================================== Kristall
    def kristallruecken(d, sz, r, von, bis, hoch):
        """Drusen: aus jeder Stelle des Rückgrats wachsen drei, vier Kristalle in verschiedene Richtungen."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        for z, i in dr._z(d, r, von, bis, 8.6 * a["schuppe"]):
            gross = i % 2 == 0
            l = hoch * (1.75 if gross else 1.0) * a["stachel"]
            for w, m, nach in ((0.0, 1.0, -0.62), (0.42, 0.60, -0.10), (-0.46, 0.68, -1.05)) if gross else ((0.10, 1.0, -0.5), (-0.62, 0.62, -0.8)):
                w *= 1 if (i // 2) % 2 == 0 else -1
                o, n = d.auf(r, z - rng.uniform(0, 1.6), w, 1.6)
                ri = n + np.array([rng.uniform(-0.12, 0.12), rng.uniform(-0.05, 0.05), nach + rng.uniform(-0.12, 0.12)])
                lg = max(3.0, l * m * rng.uniform(0.9, 1.15))
                e = ri / np.linalg.norm(ri)
                sz(kristall(tuple(o), tuple(ri), lg + 1.6, max(1.45 * a["fein"], 1.25 + lg * 0.125), 6, 0.42),
                   b.stachel.mit(flecken=(wo(lambda p, n_, o=_v(o), ri=_v(e), g=lg: ((p - o) @ ri) > g * 0.80, b.spitze),)))
        return True

    def druse(d, sz, ort, nach, lang, zahl, saat, streu=0.55):
        """Ein Büschel Kristalle an einer Stelle."""
        rng = random.Random(saat)
        a, b = d.a, d.b
        nach = np.asarray(nach, float) / np.linalg.norm(nach)
        for i in range(zahl):
            ri = nach + np.array([rng.uniform(-streu, streu) for _ in range(3)]) * (0.0 if i == 0 else 1.0)
            ri /= np.linalg.norm(ri)
            lg = lang * (1.0 if i == 0 else rng.uniform(0.45, 0.8)) * a["stachel"]
            o = np.asarray(ort, float) - ri * 1.2
            sz(kristall(tuple(o), tuple(ri), lg + 1.2, max(1.35 * a["fein"], 1.1 + lg * 0.15), 6, 0.42),
               b.stachel.mit(flecken=(wo(lambda p, n_, o=_v(o), ri=_v(ri), g=lg: ((p - o) @ ri) > g * 0.80, b.spitze),)))

    def kristallschmuck(d):
        q = d.b.breit * d.a["rumpf"]
        for v, n in ((1, "l"),):                                                     # (rechts spiegelt es sich)
            x, y, z = d.vorn["x"], d.vorn["y"], d.vorn["z"]
            druse(d, d.w.knochen["vo_" + n].szene, (x + 5.6 * q, y + 2.0, z + 0.5), (0.85, 0.75, -0.35), 13.0, 4, 3)
            x, y, z = d.hint["x"], d.hint["y"], d.hint["z"]
            druse(d, d.w.knochen["ho_" + n].szene, (x + 6.4 * q, y + 2.5, z - 1.0), (0.80, 0.70, -0.55), 13.0, 4, 5)
            um = d.fl["um"]
            druse(d, d.w.knochen["fu_" + n].szene, (um[0] + d.fl["l1"] + 1.0, um[1] + 1.8, um[2] - 0.6), (0.15, 0.85, -0.5), 8.5, 3, 7)

    kris = dict(glanz=1.0, kuehl=285, warm=330, bunt_hell=0.75, dreh_hell=20)
    ARTEN["kristall"] = Bau(
        "Kristalldrache", breit=1.03, hals=1.04, halsdick=1.0, beine=1.05, schuppehoch=1.10, stachelhoch=1.1, akz=(0.14, 0.62, 0.16),
        grund=stoff("#3d3457", dunkel=0.10, hell=0.82, korn=0.35, glanz=0.45, kuehl=280, warm=310),
        akzent=stoff("#7d49cf", dunkel=0.17, hell=0.92, korn=0.3, glanz=0.8, kuehl=285, warm=325, bunt_hell=0.85),
        bauch=stoff("#a894dc", dunkel=0.27, hell=0.98, korn=0.3, glanz=0.5, kuehl=285, warm=320),
        horn=stoff("#9a48ee", dunkel=0.20, hell=0.95, **kris), stachel=stoff("#9a48ee", dunkel=0.20, hell=0.95, eigen=0.18, schein=(170, 86, 255, 0.42), **kris),
        spitze=stoff("#e3a2ff", dunkel=0.36, hell=0.99, eigen=0.30, schein=(226, 150, 255, 0.62), **kris),
        kralle=stoff("#dcb8ff", dunkel=0.35, hell=1.0, glanz=0.9, kuehl=285),
        arm=stoff("#46377a", dunkel=0.13, hell=0.82, korn=0.35, glanz=0.4, kuehl=280, warm=320), armakzent=stoff("#8a55dc", dunkel=0.2, hell=0.95, glanz=0.8, kuehl=285, warm=325),
        auge="#ff9cf4", schlund=stoff("#f3a8ff", dunkel=0.4, hell=1.0, eigen=0.8, schein=(240, 160, 255, 0.85)), maul=stoff("#6a3a78", dunkel=0.12, hell=0.8, glanz=0.4),
        haut=dict(dunkel="#2b1a56", mitte="#6236b4", hell="#b487f4", ader="#f2d4ff", saum="#ff9cf0", loecher=0.0, streu=0.34, fuge=0.74, glimm="#e39cff", glimmhell=60),
        glut=stoff("#e08cff", dunkel=0.55, hell=1.0, eigen=1.0, schein=(224, 140, 255, 0.95)), glutwo=lambda d: (lambda p, n, y=d.h: (rauschen(p, 6.0, 12) > 0.60) & (p[..., 1] < y + 4)),
        kopfputz=dr._hoerner_kristall([((3.6, 7.2, 2.2), (8.0, 21.0, -15.0), 2.1), ((5.6, 6.0, 0.8), (14.6, 14.0, -14.0), 1.7), ((1.6, 8.2, 3.6), (2.6, 17.0, -4.5), 1.5),
                                       ((6.6, 2.6, 0.6), (14.4, 3.0, -9.0), 1.4), ((4.6, 7.0, -0.6), (10.6, 13.0, -20.0), 1.3)]),
        ruecken=kristallruecken, schwanzende=dr._schwanz_kristall, schmuck=kristallschmuck)

    # =================================================================== Zwerg
    ZWERG = {
        0: dict(kopf=1.86, hals=0.50, bein=0.74, horn=0.18, stachel=0.26, fluegel=0.46, auge=1.78, schwanz=0.74, schuppe=1.9, fein=2.5, rumpf=0.86, dick=1.26, schnauze=0.52),
        1: dict(kopf=1.74, hals=0.56, bein=0.78, horn=0.34, stachel=0.36, fluegel=0.58, auge=1.70, schwanz=0.84, schuppe=1.8, fein=2.5, rumpf=0.88, dick=1.22, schnauze=0.56),
        2: dict(kopf=1.64, hals=0.62, bein=0.80, horn=0.52, stachel=0.46, fluegel=0.68, auge=1.62, schwanz=0.92, schuppe=1.7, fein=2.0, rumpf=0.90, dick=1.18, schnauze=0.60),
        3: dict(kopf=1.56, hals=0.66, bein=0.82, horn=0.72, stachel=0.56, fluegel=0.76, auge=1.56, schwanz=1.00, schuppe=1.6, fein=2.0, rumpf=0.90, dick=1.14, schnauze=0.62),
        4: dict(kopf=1.52, hals=0.68, bein=0.82, horn=0.95, stachel=0.66, fluegel=0.80, auge=1.50, schwanz=1.04, schuppe=1.55, fein=2.0, rumpf=0.94, dick=1.16, schnauze=0.64),
    }

    def zwergputz(d, k, w, q):
        """Zwei gebogene Hörnchen und große, gefächerte Ohren mit hellem Saum."""
        b = d.b
        dr._hoerner([((3.4, 7.4, 1.4), (6.4, 15.5, -7.0), (7.4, 11.0, -5.5), 1.9)])(d, k, w, q)
        dr._faecher(d, k, w, q, (5.6, 4.6, 0.4), [(10.5, 13.0, -5.0), (14.6, 9.6, -7.5), (15.8, 5.0, -8.0), (13.0, 1.0, -7.0)], b.haut_stoff, b.spitze, b.horn, 0.55)

    def zwergschwanz(d, sz, o, m):
        """Ein kleiner Fächer wie ein Blatt am Schwanzende."""
        b = d.b
        u = [(0.0, 4.0), (3.0, 1.0), (7.5, -5.0), (7.0, -9.5), (3.4, -9.0), (0.0, -14.0), (-3.4, -9.0), (-7.0, -9.5), (-7.5, -5.0), (-3.0, 1.0)]
        strahl = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 0] - o[0], -(p[..., 2] - o[2] - 4.0)) * 6.0)) < 0.24, -1.8, 0.0)  # noqa: E731
        m = 0.75 + 0.25 * m
        f = dr.blatt([(y * m, z * m) for y, z in u], 0.55 * d.a["fein"], 0.1)
        sz(dr.gesetzt(f, tuple(o), 90), b.haut_stoff.mit(muster=strahl, flecken=(wo(lambda p, n: np.hypot(p[..., 0] - o[0], p[..., 2] - o[2]) > 8.4 * m, b.spitze),)))

    zw = Bau(
        "Zwergdrache", breit=1.0, halsdick=1.05, beine=1.0, schuppehoch=0.80, stachelhoch=0.9, akz=(0.20, 0.62, 0.20), masse=ZWERG, lieb=True,
        grund=stoff("#2c9a90", dunkel=0.16, hell=0.90, korn=0.35, glanz=0.35, kuehl=215, warm=150, bunt_hell=0.8),
        akzent=stoff("#4fd0a6", dunkel=0.22, hell=0.97, korn=0.3, glanz=0.4, kuehl=200, warm=130, bunt_hell=0.75),
        bauch=stoff("#ffdf9c", dunkel=0.30, hell=1.0, korn=0.3, kuehl=40, warm=85),
        horn=stoff("#f0dcb4", dunkel=0.26, hell=1.0, glanz=0.3), stachel=stoff("#ff8f6c", dunkel=0.24, hell=0.98, glanz=0.3, kuehl=0, warm=60, bunt_hell=0.85),
        spitze=stoff("#ffd06c", dunkel=0.36, hell=1.0, glanz=0.4, kuehl=40, warm=85),
        kralle=stoff("#fff0d0", dunkel=0.36, hell=1.0, glanz=0.3),
        arm=stoff("#23857f", dunkel=0.15, hell=0.86, korn=0.35, kuehl=215, warm=150), armakzent=stoff("#4fd0a6", dunkel=0.22, hell=0.96, kuehl=200, warm=130),
        auge="#ffb43c",
        haut=dict(dunkel="#a13a58", mitte="#f0708a", hell="#ffb39a", ader="#ffe3a4", saum="#ffd87a", loecher=0.0, streu=0.22, fuge=0.90),
        kopfputz=zwergputz, schwanzende=zwergschwanz)
    zw.haut_stoff = stoff("#f27a8c", dunkel=0.22, hell=0.98, glanz=0.25, kuehl=350, warm=60, bunt_hell=0.85)
    ARTEN["zwerg"] = zw

    # =================================================================== Knochen
    class Gerippe(Drache):
        """Ein Drache nur aus Knochen: Wirbel, Rippen, Schulterblätter, ein Becken; zwischen den Rippen brennt das Seelenfeuer, das ihn zusammenhält."""
        knochig = True

        def _wirbel(self, sz, y, z, g, dorn_, quer=1.0, tief=0.0, wohin=None):
            """Ein Wirbel: Körper, Querfortsätze, oben der Dornfortsatz (nach hinten geneigt)."""
            b = self.b
            sz(vereint(ei((0, y, z), (2.7 * g, 2.5 * g, 2.25 * g)), kasten((0, y + 0.4 * g, z), (4.7 * g * quer, 0.75 * g, 0.95 * g), 0.3)), b.grund)
            if dorn_ > 0.6:
                f = dr.blatt([(-0.5, 1.5 * g), (-0.5, -1.7 * g), (dorn_ * 0.55, -2.4 * g - dorn_ * 0.14), (dorn_, -1.9 * g - dorn_ * 0.50), (dorn_ * 0.62, -dorn_ * 0.10)], max(0.7 * self.a["fein"], 0.75 * g), 0.15)
                (wohin or sz)(dr.gesetzt(f, (0, y + 1.7 * g, z)), b.grund.mit(flecken=(wo(lambda p, n, h=y + 1.7 * g + dorn_ * 0.62: p[..., 1] > h, b.akzent),)))
            if tief > 0.6:
                sz(dr.dorn((0, y - 1.8 * g, z), (0, y - 1.8 * g - tief, z - tief * 0.6), 1.0 * g), b.grund)

        def rumpf(self) -> None:
            b, a = self.b, self.a
            q, h = b.breit * a["rumpf"], self.h
            self.w.k("wurzel", None, (0, h, 0))
            st = [(27, h + 2.4, 6.6 * q, 6.4, 7.6), (20, h + 1.2, 9.2 * q, 8.0, 10.4), (13, h + 0.4, 10.8 * q, 9.0, 12.4), (4, h, 11.2 * q, 9.2, 12.6), (-6, h - 0.4, 10.4 * q, 8.8, 10.6),
                  (-15, h - 0.4, 9.6 * q, 8.6, 9.2), (-23, h - 0.2, 8.4 * q, 7.8, 8.0), (-31, h, 6.8 * q, 6.4, 6.6)]
            self.r_rumpf = Rohr(st)
            k = self.brust = self.k("brust", "wurzel", (0, h - 1, -2), (-19, -20, -12), (19, 32, 38))
            g = self.becken = self.k("becken", "wurzel", (0, h - 1, -4), (-18, -16, -34), (18, 30, 12))
            self.sitz = np.array([0.0, h + 1.0 + 8.1 * q, 18.0])
            s = self.k("sitz", "brust", (0, h + 0.4 + 7.4 * q, 17), (-14, -6, -13), (14, 24, 13))
            ys = h + 5.4 * q
            hoch = 11.0 * a["stachel"] * b.stachelhoch
            for i, z in enumerate(np.arange(26.0, -31.0, -5.4)):
                self._wirbel(k if z > -3 else g, ys, z, 1.12 * q * (1.0 - 0.10 * abs(z) / 30), hoch * (1.0 if i % 2 == 0 else 0.72), 1.15, wohin=s if z > 8.5 else None)
            # Rippen: vom Wirbel hinaus, hinab und unten nach vorn zum Brustbein
            for i, z in enumerate((22.4, 17.6, 12.8, 8.0, 3.2, -1.4, -5.6)):
                f = (0.80, 0.95, 1.04, 1.05, 1.0, 0.90, 0.74)[i] * q
                offen = i > 4                                                       # die letzten beiden enden frei
                for v in (1, -1):
                    p = [(v * 1.8, ys + 0.2, z), (v * 7.4 * f, ys + 2.0, z - 1.0), (v * 11.3 * f, h - 0.6, z - 1.8), (v * 10.2 * f, h - 7.0, z - 1.4)]
                    p += [(v * 7.2 * f, h - 10.4, z - 0.6)] if offen else [(v * 6.4 * f, h - 11.6 * f, z + 0.6), (v * 1.6, h - 12.4 * f, z + 2.0)]
                    k(strang(p, 1.45, 1.05 if not offen else 0.75), b.grund.mit(muster=lambda p_, n: (rauschen(p_, 1.5, 17) - 0.5) * 1.6))
            k(weich(0.6, kasten((0, h - 12.4 * q, 12.0), (2.1, 1.0, 10.0), 0.8), ei((0, h - 12.0 * q, 22.0), (2.6, 1.8, 3.6))), b.akzent)
            for v in (1, -1):                                                        # Schulterblätter und Schlüsselbeine, Ansätze der Flügel
                k(gedreht(weich(0.8, ei((v * 9.6 * q, h + 3.4, 13.0), (1.15, 6.6, 4.4)), kasten((v * 9.9 * q, h + 4.0, 13.4), (0.7, 5.6, 0.7), 0.3)), (v * 9.6 * q, h + 3.4, 13.0), z=v * 14), b.grund)
                k(strang([(v * 9.6 * q, h - 2.5, 15.0), (v * 6.6 * q, h - 5.5, 21.5), (v * 1.4, h - 9.5, 24.0)], 1.25, 1.0), b.grund)
                k(vereint(kugel((v * 6.2 * q, h + 8.6, 11.0), 3.1 * q), kapsel((v * 2.4, ys + 1.0, 11.5), (v * 6.2 * q, h + 8.6, 11.0), 1.7, 1.9)), b.grund)
                # Becken: zwei Schaufeln, unten der Ring
                g(gedreht(ei((v * 6.4 * q, h + 3.6, -15.0), (1.25, 5.6, 7.4)), (v * 6.4 * q, h + 3.6, -15.0), z=v * 24), b.grund)
                g(vereint(kugel((v * 9.0 * q, h - 0.5, -17.0), 3.0 * q), strang([(v * 9.0 * q, h - 0.5, -17.0), (v * 6.0 * q, h - 6.6, -17.0), (v * 1.0, h - 8.2, -15.0)], 1.5, 1.2),
                          strang([(v * 9.0 * q, h - 0.5, -17.0), (v * 7.0 * q, h - 3.0, -24.0), (v * 2.0, h - 3.6, -27.0)], 1.35, 0.9)), b.grund)
            # das Seelenfeuer: ein Kern, von dem Flammen aufsteigen
            kern = rau(ei((0, h - 2.6, 9.0), (4.3 * q, 4.8 * q, 6.4)), 1.3, (2.4, 2.4, 2.4), 5)
            k(kern, b.glut.mit(muster=lambda p, n: np.clip(2.6 - np.abs(p[..., 1] - (h - 3.4)) * 0.55, -3, 3) + (rauschen(p, 2.0, 3) - 0.5) * 3.0))
            for i, (x, z, l) in enumerate(((0.6, 11.5, 5.5), (-1.6, 7.0, 6.4), (1.8, 4.6, 4.6), (-0.8, 14.4, 4.0))):
                k(dr.dorn((x, h + 0.5, z), (x + 0.6, h + 1.0 + l * 0.8, z - l * 0.6), 1.5), b.glut)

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
            for i in range(n):
                um = (0, y0, z0 + lang * i)
                sz = self.k(f"hals{i + 1}", eltern, um, (-13, -14, -9), (13, 24, lang + 9))
                gr = (1.22 - 0.07 * i) * (0.55 + 0.45 * a["rumpf"])
                for j in (0.18, 0.68):
                    d = (8.4 - 0.7 * i) * a["stachel"] * b.stachelhoch * (1.0 if j > 0.5 else 0.72)
                    self._wirbel(sz, y0 + 1.2, um[2] + lang * j, gr, 0.0 if i == 0 and j < 0.5 else d, 1.1, tief=3.0 * a["stachel"])
                    for v in (1, -1):                                                # Halsrippen
                        sz(dr.dorn((v * 3.6 * gr, y0 + 0.4, um[2] + lang * j), (v * 5.2 * gr, y0 - 3.4, um[2] + lang * j - 5.0), 0.95 * gr), b.grund)
                sz(kapsel((0, y0 + 1.0, um[2] - 0.5), (0, y0 + 1.0, um[2] + lang + 0.5), 1.25 * gr, 1.25 * gr), b.arm)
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
            self.schwanzglied, self.schwanzlang = [], lang
            for i in range(n):
                um = (0, y0, z0 - lang * i)
                sz = self.k(f"schwanz{i + 1}", eltern, um, (-13, -12, -lang - 8 - (14 if i == n - 1 else 0)), (13, 20, 7))
                hebt = 4.2 * (1 - i / 3.0) if i < 3 else 0.0                          # die Wirbelsäule läuft vom Rücken in die Mitte
                for j in (0.22, 0.72):
                    t = (i + j) / n
                    gr = 1.18 * (1 - 0.62 * t) * (0.5 + 0.5 * a["rumpf"])
                    self._wirbel(sz, y0 + hebt * (1 - j * 0.3), um[2] - lang * j, gr, 9.0 * (1 - 0.72 * t) * a["stachel"] * b.stachelhoch, 1.25 * (1 - 0.4 * t), tief=5.0 * (1 - t) * a["stachel"])
                sz(kapsel((0, y0 + hebt, um[2] + 0.5), (0, y0 + hebt * 0.7, um[2] - lang - 0.5), 1.3 * (1 - 0.55 * i / n), 1.2 * (1 - 0.55 * i / n)), b.arm)
                self.schwanzglied.append(um)
                eltern = f"schwanz{i + 1}"
                if i == n - 1:
                    b.schwanzende(self, sz, np.array([0, y0, um[2] - lang]), a["stachel"])

        def _roehre(self, sz, a_, b_, r, wer) -> None:
            """Ein Röhrenknochen: schlank, an beiden Enden verdickt."""
            a_, b_ = np.asarray(a_, float), np.asarray(b_, float)
            sz(weich(0.7, kapsel(tuple(a_), tuple(b_), r, r * 0.92), ei(tuple(a_), (r * 1.7, r * 1.35, r * 1.7)), ei(tuple(b_), (r * 1.6, r * 1.3, r * 1.6))), wer.mit(muster=lambda p, n: (rauschen(p, 1.7, 23) - 0.5) * 1.7))

        def vorderbein(self, v, n) -> None:
            b, a = self.b, self.a
            q = b.beine * a["dick"]
            x, y, z = v * 10.2 * b.breit * a["rumpf"], self.h - 2.5, 14.0
            l1, l2, hh = 14.0 * a["bein"], 13.6 * a["bein"], 5.4
            self.vorn = dict(l1=l1, l2=l2, hoch=hh, z=z, y=y, x=abs(x))
            o = self.k("vo_" + n, "brust", (x, y, z), (-9, -l1 - 7, -12), (9, 10, 12))
            self._roehre(o, (x, y, z), (x, y - l1, z), 1.85 * q, b.grund)
            y2 = y - l1
            u = self.k("vu_" + n, "vo_" + n, (x, y2, z), (-8, -l2 - 6, -10), (8, 6, 9))
            self._roehre(u, (x, y2, z + 1.2 * q), (x, y2 - l2, z + 0.6 * q), 1.15 * q, b.grund)
            self._roehre(u, (x, y2 + 0.6, z - 1.7 * q), (x, y2 - l2, z - 0.9 * q), 1.05 * q, b.grund)
            u(dr.dorn((x, y2 + 0.8, z - 2.2 * q), (x + v * 0.8, y2 + 3.0, z - 7.4 * q * a["stachel"]), 1.4 * q), b.akzent)
            y3 = y2 - l2
            hd = self.k("vh_" + n, "vu_" + n, (x, y3, z), (-11, -8, -11), (11, 5, 20))
            hd(vereint(ei((x, y3 - 0.6, z), (2.6 * q, 1.7, 2.6 * q)), ei((x, y3 - 3.0, z + 1.2), (2.9 * q, 1.7, 3.0 * q))), b.grund)
            self._zehen(hd, x, y3 - hh, z + 0.6, v, 0.92 * q, b.grund)

        def hinterbein(self, v, n) -> None:
            b, a = self.b, self.a
            q = b.beine * a["dick"]
            x, y, z = v * 9.6 * b.breit * a["rumpf"], self.h - 0.5, -17.0
            l1, l2, l3, hh = 16.0 * a["bein"], 15.5 * a["bein"], 10.0 * a["bein"], 2.6
            self.hint = dict(l1=l1, l2=l2, l3=l3, hoch=hh, z=z, y=y, x=abs(x))
            o = self.k("ho_" + n, "becken", (x, y, z), (-9, -l1 - 7, -14), (9, 11, 14))
            self._roehre(o, (x, y, z), (x, y - l1, z), 2.15 * q, b.grund)
            y2 = y - l1
            u = self.k("hu_" + n, "ho_" + n, (x, y2, z), (-8, -l2 - 6, -10), (8, 7, 10))
            self._roehre(u, (x, y2, z + 0.9 * q), (x, y2 - l2, z + 0.3 * q), 1.45 * q, b.grund)
            self._roehre(u, (x + v * 1.2, y2 - 0.8, z - 1.7 * q), (x + v * 0.8, y2 - l2, z - 1.1 * q), 0.95 * q, b.grund)
            u(ei((x, y2, z + 3.0 * q), (1.7 * q, 2.1 * q, 1.2 * q)), b.akzent)
            y3 = y2 - l2
            m = self.k("hm_" + n, "hu_" + n, (x, y3, z), (-7, -l3 - 6, -12), (7, 6, 7))
            for dx in (-1.35, 0.0, 1.35):
                self._roehre(m, (x + dx * q * 0.8, y3, z), (x + dx * q, y3 - l3, z + 0.3), 0.85 * q, b.grund)
            m(dr.dorn((x, y3 + 0.4, z - 1.2 * q), (x, y3 + 2.6, z - 6.0 * a["stachel"]), 1.35), b.akzent)
            y4 = y3 - l3
            zh = self.k("hz_" + n, "hm_" + n, (x, y4, z), (-11, -5, -11), (11, 6, 19))
            zh(ei((x, y4 - 0.2, z + 0.6), (3.1 * q, 1.9, 3.3 * q)), b.grund)
            self._zehen(zh, x, y4 - hh, z + 0.2, v, 0.98 * q, b.grund)

    bein_ = stoff("#d6c9a8", dunkel=0.21, hell=0.99, korn=0.55, kuehl=55, warm=95)
    ARTEN["knochen"] = Bau(
        "Knochendrache", breit=1.0, hals=1.04, schwanz=1.04, schuppehoch=0.16, stachelhoch=1.15, akz=(0.0, 0.0, 0.0), schaedel=True,
        grund=bein_, akzent=stoff("#a3906a", dunkel=0.17, hell=0.90, korn=0.6, kuehl=50, warm=90), bauch=stoff("#c4b48e", dunkel=0.2, hell=0.95, korn=0.5, kuehl=50, warm=90),
        horn=stoff("#6d5f4a", dunkel=0.11, hell=0.82, korn=0.5, glanz=0.15, kuehl=45), stachel=stoff("#8f7f60", dunkel=0.15, hell=0.88, korn=0.5, kuehl=50),
        spitze=stoff("#4c4034", dunkel=0.10, hell=0.70, glanz=0.2, kuehl=40), kralle=stoff("#4a3f34", dunkel=0.10, hell=0.78, glanz=0.35),
        arm=stoff("#8a7a5c", dunkel=0.14, hell=0.86, korn=0.5, kuehl=50), armakzent=bein_,
        auge="#5cffd2", maul=stoff("#7d6d52", dunkel=0.13, hell=0.8), schlund=stoff("#4dffc8", dunkel=0.4, hell=1.0, eigen=0.9, schein=(77, 255, 200, 0.95)),
        haut=dict(dunkel="#1d2424", mitte="#34423f", hell="#5d716a", ader="#77867c", saum="#23302d", loecher=0.30, streu=0.36, fuge=0.72, glimm="#58ffd0", glimmhell=55),
        glut=stoff("#46f0c0", dunkel=0.34, hell=1.0, eigen=0.85, schein=(80, 255, 208, 0.95), kuehl=190, warm=170),
        kopfputz=dr._hoerner([((4.0, 7.0, 1.0), (10.5, 15.0, -19.0), (10.5, 9.0, -9.5), 2.3), ((5.8, 5.2, 0.4), (13.4, 4.8, -13.0), (11.8, 4.0, -5.0), 1.6), ((2.0, 7.6, 1.2), (3.4, 14.5, -8.0), (3.2, 11.4, -2.0), 1.3)]),
        schwanzende=lambda d, sz, o, m: [d.stachel(sz, o + (0, 0, 5.0 - 2.8 * i), np.array([math.sin(w), math.cos(w), 0.0]), l * m, 1.35, d.b.akzent, zurueck=1.6, spitze=d.b.spitze)
                                         for i, (w, l) in enumerate(((1.57, 9.0), (-1.57, 9.0), (0.6, 7.0), (-0.6, 7.0), (2.4, 5.5), (-2.4, 5.5)))])
    KLASSEN["knochen"] = Gerippe

    # =================================================================== zwei Köpfe
    class Zwilling(Drache):
        """Halb Feuer, halb Eis: Auf dem Rückgrat stoßen beide Seiten zusammen, jede trägt ihren eigenen Hals, ihren Kopf, ihre Beine und ihren Flügel."""

        def __init__(self, name: str, alter: int = 3):
            gemein = dict(breit=1.12, halsdick=0.86, kopf=0.92, hals=1.02, beine=1.06, schuppe=1.0, schuppehoch=1.02, fluegel=1.0, schwanz=1.02, schnauze=1.0, stachelhoch=1.05)
            self.links, self.rechts = replace(ARTEN["feuer"], **gemein), replace(ARTEN["eis"], **gemein)
            super().__init__(name, alter)

        def fell(self, r, s, glut=False):
            """Auf Rumpf und Schwanz: links Feuer, rechts Eis, dazwischen eine ausgefranste Grenze. An Hals und Beinen nur die eigene Seite."""
            if self.seite:
                return super().fell(r, s, glut)
            self.b = self.links
            f, st = super().fell(r, s, glut)
            self.b = self.rechts
            _, st2 = super().fell(r, s, False)
            self.b = self.mein
            grenze = wo(lambda p, n: p[..., 0] + (rauschen(p, 3.2, 31) - 0.5) * 6.0 < 0.0, st2)
            return f, st.mit(flecken=(grenze,) + st.flecken)

        seite = 0

        def _als(self, v: int) -> None:
            self.seite, self.b = v, self.links if v > 0 else self.rechts if v < 0 else self.mein

        def rumpf(self) -> None:
            self.mein = self.b
            super().rumpf()

        def _grat(self, sz, r, von, bis, hoch, dicht=1.0) -> None:
            """Rückenplatten und Eiskristalle im Wechsel; am Hals nur die eigenen."""
            if self.seite:
                return super()._grat(sz, r, von, bis, hoch, dicht)
            a = self.a
            weit, z, i = 7.0 * a["schuppe"] / dicht, von, 0
            rng = random.Random(int(von * 10))
            while z >= bis:
                self.z_jetzt = z
                l = hoch * (1.0 if i % 2 == 0 else 0.8) * a["stachel"] * self.mein.stachelhoch
                f, e = self.links, self.rechts
                self.zacke(sz, r, z, 0.10, l, weit * 0.98, f.akzent, f.spitze)
                self.zacke(sz, r, z - weit * 0.45, 0.62, l * 0.48 + 0.8, weit * 0.72, f.akzent, f.spitze)
                for w, m in ((-0.16, 0.95), (-0.62, 0.62), (-1.05, 0.36)):
                    o, n = self.auf(r, z - weit * 0.5, w, 1.2)
                    ri = n + np.array([rng.uniform(-0.12, 0.12), 0.0, -0.75 + rng.uniform(-0.15, 0.15)])
                    lg = max(2.2, l * m * rng.uniform(0.85, 1.15))
                    d_ = ri / np.linalg.norm(ri)
                    sz(kristall(tuple(o), tuple(ri), lg + 1.4, max(1.05 * a["fein"], 0.95 + lg * 0.115), 5, 0.55),
                       e.stachel.mit(flecken=(wo(lambda p, n_, o=_v(o), ri=_v(d_), g=lg: ((p - o) @ ri) > g * 0.60, e.spitze),)))
                z -= weit
                i += 1

        def hals(self) -> None:
            for v, z in ((1, ""), (-1, "_b")):
                self._als(v)
                self.zusatz = z
                super().hals()
            self.zusatz = ""
            self._als(0)

        def kopf(self) -> None:
            for v, z in ((1, ""), (-1, "_b")):
                self._als(v)
                self.zusatz = z
                super().kopf()
            self.zusatz = ""
            self._als(0)
            f = self.w.info["feiner"]
            f.update({k + "_b": m for k, m in list(f.items())})

        def schwanz(self) -> None:
            super().schwanz()
            sz = self.w.knochen[f"schwanz{self.SCHWANZ}"].szene
            o = np.array([0, self.h, self.schwanzglied[-1][2] - self.schwanzlang])
            self.links.schwanzende(self._mit(self.links), sz, o + (1.2, 0, 0), self.a["stachel"] * 0.8)
            self.rechts.schwanzende(self._mit(self.rechts), sz, o + (-1.2, 0, 0), self.a["stachel"] * 0.8)
            self.b = self.mein

        def _mit(self, b):
            self.b = b
            return self

        def hautfarben(self, seite: str) -> dict:
            return (self.links if seite == "l" else self.rechts).haut

        def seiten(self) -> None:
            """Hier gleichen sich die Seiten nicht: Beide werden gebaut."""
            for v, n in SEITEN:
                self._als(v)
                self.vorderbein(v, n)
                self.hinterbein(v, n)
                self.fluegel(v, n)
            self._als(0)

    e, f = ARTEN["eis"], ARTEN["feuer"]
    ARTEN["zwilling"] = replace(f, titel="Zweiköpfiger Drache", breit=1.12, halsdick=0.86, kopf=0.92, hals=1.02, beine=1.06, schuppehoch=1.02, stachelhoch=1.05, schwanzende=None, glutwo=None, glut=None)
    KLASSEN["zwilling"] = Zwilling
