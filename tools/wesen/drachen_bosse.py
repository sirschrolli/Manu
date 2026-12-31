"""
Die Boss-Drachen (2.0, Teil 8): die Herren ihrer Elemente, aus demselben Baukasten wie alle Drachen (drache.py), aber mit eigener Gestalt: Pyrrhon trägt eine Krone aus
Basalthörnern und Glut im Leib, Glaciara ein Diadem aus Eis, Verdantis ein Geweih, in dem es blüht, Terragon einen Stirnschild und keine Flügel, Voltarion geht auf seinen
Flügeln, Thalassa hat Flossen statt Beinen, um Nyxar schweben Splitter.

    python3 drache.py schau AUS.jpg pyrrhon glaciara …
"""
from __future__ import annotations

import math
import random
from dataclasses import replace

import numpy as np

from formen import V, _v, brocken, ei, gedreht, kapsel, kristall, kugel, rau, rauschen, stoff, strang, vereint, weich, wo

SEITEN = ((1, "l"), (-1, "r"))

#             Kopf  Hals  Beine Horn  Stachel Flügel Auge  Schwanz Schuppe Würfel Rumpf Dicke der Beine
GROSS = dict(kopf=1.05, hals=1.10, bein=1.02, horn=1.0, stachel=1.0, fluegel=1.20, auge=0.84, schwanz=1.08, schuppe=0.86, fein=1.15, rumpf=1.08, dick=1.10, schnauze=1.06)


def anmelden(dr) -> None:
    Bau, Rohr, Drache = dr.Bau, dr.Rohr, dr.Drache
    ARTEN, KLASSEN = dr.ARTEN, dr.KLASSEN
    gross = lambda **k: {i: {**GROSS, **k} for i in range(5)}  # noqa: E731  (Bosse gibt es nur in einem Alter)

    def buckel(d, sz, stoffe, r, orte, dick, saat):
        """Schwere Platten auf Schultern und Hüften: {@code orte}: (Ort, Richtung nach außen, Größe)."""
        rng = random.Random(saat)
        for i, (o, n, g) in enumerate(orte):
            n = np.asarray(n, float) / np.linalg.norm(n)
            sz(brocken(tuple(np.asarray(o, float) + n * dick * 0.2), (g * 0.62, g * 0.40, g * 0.74), (rng.uniform(-14, 14) - 18, rng.uniform(-14, 14), -math.degrees(math.atan2(n[0], n[1]))), 0.45, saat + i, 0.5), stoffe[i % len(stoffe)])

    # =================================================================== Pyrrhon
    lava = stoff("#ff7a1e", dunkel=0.62, hell=1.0, eigen=1.0, schein=(255, 122, 30, 1.0))
    glutweiss = stoff("#ffd25a", dunkel=0.6, hell=1.0, eigen=1.0, schein=(255, 200, 80, 1.0))
    basalt = stoff("#262024", dunkel=0.05, hell=0.60, korn=0.8, glanz=0.35, warm=18)
    risse = lambda g, w: (lambda p, n: np.abs(rauschen(p, g, 31) - 0.5) < w)  # noqa: E731  (dünne, gezackte Adern)

    def feuerkrone(d, k, w, q):
        b = d.b
        dr._hoerner([
            ((4.4, 6.9, 1.2), (13.5, 31.0, -23.0), (17.0, 13.0, -13.0), 3.4), ((6.0, 5.2, 0.2), (22.5, 13.0, -20.0), (17.5, 3.0, -8.5), 2.6),
            ((2.1, 8.2, 2.2), (5.0, 25.0, -9.0), (4.8, 15.5, -0.4), 2.0), ((6.6, 1.9, 0.0), (15.5, -4.0, -12.0), (12.2, -0.6, -4.6), 1.9),
            ((5.2, -1.6, 3.0), (10.5, -9.5, -4.0), (9.4, -4.4, 0.6), 1.5)])(d, k, w, q)
        for z, h in ((15.5, 4.8), (11.5, 3.6), (8.0, 2.8)):                           # Dornen auf dem Nasenrücken
            k(dorn((w(0, 4.4, z)), w(0, 4.4 + h, z - h * 0.9), 1.25 * q, w(0, 4.4 + h * 0.75, z - h * 0.1)), b.horn.mit(flecken=(wo(lambda p, n, y=w(0, 4.4 + h * 0.5, 0)[1]: p[..., 1] > y, b.spitze),)))
        kf = d.w.knochen["kiefer"].szene
        for v, _ in SEITEN:                                                          # Hauer und Kinnstacheln
            kf(dorn(w(v * 4.3, -3.6, 15.0), w(v * 6.6, 3.0, 17.5), 1.2 * q, w(v * 6.8, -1.6, 16.6)), dr.ZAHN)
            for z, l in ((17.5, 4.0), (12.5, 5.4), (7.5, 6.4), (2.5, 5.6)):
                kf(dorn(w(v * 3.0, -5.0, z), w(v * 4.4, -5.0 - l, z - l * 0.9), 1.25 * q, w(v * 4.0, -5.0 - l * 0.7, z)), b.horn.mit(flecken=(wo(lambda p, n, y=w(0, -5.0 - l * 0.55, 0)[1]: p[..., 1] < y, b.spitze),)))

    dorn = dr.dorn

    def basaltruecken(d, sz, r, von, bis, hoch):
        """Hohe Klingen aus Basalt; an ihrem Fuß und in ihren Sprüngen steht die Glut."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        weit = 7.6 * a["schuppe"]
        for z, i in dr._z(d, r, von, bis, weit):
            l = hoch * (1.62 if i % 3 == 0 else 1.12 if i % 3 == 1 else 0.86) * b.stachelhoch
            o, n = d.auf(r, z, 0.0, 1.3)
            u = [(-1.4, weit * 0.52), (-1.4, -weit * 0.60), (l * 0.40, -weit * 0.62 - l * 0.20), (l * 0.62, -weit * 0.36 - l * 0.52), (l, -weit * 0.2 - l * 0.74), (l * 0.74, -l * 0.30), (l * 0.42, -l * 0.02)]
            f = dr.gesetzt(dr.blatt(u, max(1.05 * a["fein"], l * 0.085), 0.15), tuple(o), rng.uniform(-5, 5))
            sz(f, b.stachel.mit(flecken=(wo(lambda p, n_, y=o[1] + l * 0.10, m=risse(5.6, 0.045): (p[..., 1] < y) | m(p, n_) & (p[..., 1] < y + l * 0.45), lava), wo(lambda p, n_, y=o[1] + l * 0.80: p[..., 1] > y, b.spitze))))  # noqa: B023
            for v in (1, -1):
                for w_, m in ((0.52, 0.52), (1.02, 0.34)):
                    d.zacke(sz, r, z - weit * rng.uniform(0.3, 0.6), v * w_, l * m + 0.6, weit * 0.74, b.stachel, b.spitze if m < 0.4 else None)
        return True

    def feuerschwanz(d, sz, o, m):
        """Ein Morgenstern aus Basalt, in dem es glüht."""
        b = d.b
        rng = random.Random(d.saat)
        c = o + np.array([0, 0, -2.0 * m])
        sz(brocken(tuple(c), (5.6 * m, 5.6 * m, 7.0 * m), (0, 0, 0), 0.5, 5, 1.2), b.stachel.mit(flecken=(wo(risse(4.2, 0.09), lava),)))
        for i in range(16):
            w, h = i * 2.4, -0.95 + 1.9 * (i + 0.5) / 16
            ri = np.array([math.cos(w) * math.sqrt(1 - h * h), math.sin(w) * math.sqrt(1 - h * h), h * 1.1])
            p = c + ri * np.array([4.8, 4.8, 6.0]) * m
            e = p + ri * rng.uniform(5.0, 8.6) * m + np.array([0, 0, -2.0]) * m
            sz(dorn(tuple(p), tuple(e), 1.8 * m), b.horn.mit(flecken=(wo(lambda q, n, p=_v(p), r_=_v(ri): ((q - p) @ r_) > 3.4 * m, b.spitze), wo(lambda q, n, p=_v(p), r_=_v(ri): ((q - p) @ r_) < 0.8 * m, lava))))

    def feuerschmuck(d):
        b, q = d.b, d.b.breit * d.a["rumpf"]
        x, y, z = d.vorn["x"], d.vorn["y"], d.vorn["z"]
        sv = d.w.knochen["vo_l"].szene
        st = b.stachel.mit(flecken=(wo(risse(7.0, 0.022), lava),))
        buckel(d, sv, (st,), None, [((x + 3.4 * q, y + 4.0, z + 1.0), (0.8, 0.75, 0.1), 10.0), ((x + 4.6 * q, y - 1.0, z + 2.0), (1.0, 0.2, 0.2), 8.0), ((x + 4.0 * q, y - 5.6, z + 1.4), (1.0, -0.1, 0.1), 6.4)], 2.0, 11)
        for dy, dz, l in ((6.5, -1.0, 12.0), (3.5, -4.4, 9.0), (2.0, 4.6, 7.5)):
            p = np.array([x + 4.4 * q, y + dy, z + dz])
            sv(dorn(tuple(p), tuple(p + np.array([0.62, 0.62, -0.62]) * l), 1.9, tuple(p + np.array([0.55, 0.30, -0.10]) * l)), b.horn.mit(flecken=(wo(lambda s, n, p=_v(p), l=l: ((s - p) @ _v((0.58, 0.58, -0.58))) > l * 0.55, b.spitze),)))
        x, y, z = d.hint["x"], d.hint["y"], d.hint["z"]
        sh = d.w.knochen["ho_l"].szene
        buckel(d, sh, (st,), None, [((x + 5.4 * q, y + 3.6, z - 1.0), (0.85, 0.65, -0.1), 10.5), ((x + 6.2 * q, y - 2.6, z + 0.4), (1.0, 0.1, 0.1), 8.4)], 2.0, 23)
        for dy, dz, l in ((5.0, -3.0, 10.0), (0.4, -5.0, 7.0)):
            p = np.array([x + 5.6 * q, y + dy, z + dz])
            sh(dorn(tuple(p), tuple(p + np.array([0.55, 0.50, -0.78]) * l), 1.7), b.horn.mit(flecken=(wo(lambda s, n, p=_v(p), l=l: ((s - p) @ _v((0.5, 0.46, -0.72))) > l * 0.55, b.spitze),)))

    ARTEN["pyrrhon"] = Bau(
        "Pyrrhon, der Aschenfürst", breit=1.16, halsdick=1.18, beine=1.22, kopf=1.12, schnauze=1.0, schuppe=1.06, schuppehoch=1.25, stachelhoch=1.18, akz=(0.20, 0.34, 0.20), masse=gross(horn=1.0),
        grund=basalt, akzent=stoff("#7c1512", dunkel=0.10, hell=0.62, korn=0.5, glanz=0.2, kuehl=345, warm=30),
        bauch=stoff("#5a2418", dunkel=0.10, hell=0.60, korn=0.5, warm=40),
        horn=stoff("#1c1619", dunkel=0.04, hell=0.62, glanz=0.55, korn=0.4), stachel=stoff("#2b2327", dunkel=0.05, hell=0.62, glanz=0.35, korn=0.8, warm=18),
        spitze=stoff("#ff8a2c", dunkel=0.42, hell=1.0, eigen=0.75, schein=(255, 122, 30, 0.85), kuehl=5, warm=48),
        kralle=stoff("#d98a35", dunkel=0.22, hell=0.95, glanz=0.4, kuehl=15),
        arm=stoff("#231a1d", dunkel=0.05, hell=0.58, korn=0.5, glanz=0.2), armakzent=stoff("#6d1512", dunkel=0.1, hell=0.58, kuehl=345, warm=35),
        auge="#ffd23c", schlund=glutweiss, maul=stoff("#7a2016", dunkel=0.14, hell=0.8, glanz=0.4, eigen=0.3, schein=(255, 90, 20, 0.35)),
        haut=dict(dunkel="#1f0c0e", mitte="#5e1512", hell="#a92c18", ader="#ff7a24", saum="#2a1012", glimm="#ff8a30", glimmhell=120, loecher=0.17, fuge=0.70, streu=0.34),
        glut=lava, glutwo=lambda d: (lambda p, n, y=d.h: (np.abs(rauschen(p, 9.0, 4) - 0.5) < 0.045) | (p[..., 1] < y - 4.0) & (p[..., 2] > 4.0) & (rauschen(p, 6.0, 9) > 0.50)),
        kopfputz=feuerkrone, kopfraum=(6.0, 6.0, 0.0), ruecken=basaltruecken, schwanzende=feuerschwanz, schmuck=feuerschmuck)

    # =================================================================== Glaciara
    eis = stoff("#8fd0f6", dunkel=0.34, hell=1.0, glanz=1.0, kuehl=262, warm=205)
    firn = stoff("#dff6ff", dunkel=0.55, hell=1.0, glanz=1.0, eigen=0.25, schein=(170, 230, 255, 0.35), kuehl=230, warm=200)

    def eisspiess(d, sz, o, ri, lg, r, kanten=6, grenze=0.52, unten=None, oben=None):
        ri = np.asarray(ri, float) / np.linalg.norm(ri)
        sz(kristall(tuple(o), tuple(ri), lg, r, kanten, 0.5), (unten or d.b.horn).mit(flecken=(wo(lambda p, n, o=_v(o), ri=_v(ri), g=lg: ((p - o) @ ri) > g * grenze, oben or d.b.spitze),)))

    def diadem(d, k, w, q):
        """Ein Kranz aus Eisspießen, in der Mitte am höchsten; Zapfen am Kinn, Schleier aus Eis an den Wangen."""
        b = d.b
        for x, y, z, e, l, r in ((0.0, 8.4, 3.0, (0.0, 1.0, -0.42), 27.0, 2.0), (2.2, 8.2, 2.4, (0.24, 1.0, -0.46), 20.0, 1.8), (4.2, 7.2, 1.6, (0.52, 1.0, -0.55), 24.0, 1.9), (5.8, 5.6, 0.8, (0.90, 0.86, -0.72), 19.0, 1.8),
                                 (6.7, 3.6, 0.4, (1.0, 0.36, -0.90), 17.0, 1.6), (6.9, 1.2, 0.2, (1.0, -0.12, -0.95), 13.0, 1.4), (3.2, 7.8, -1.5, (0.36, 0.72, -1.0), 25.0, 1.9)):
            for v in ((1, -1) if x else (1,)):
                eisspiess(d, k, np.array(w(v * x, y, z)), (v * e[0], e[1], e[2]), l * q, r * q)
        dr._faecher(d, k, w, q, (6.4, -0.4, 1.0), [(12.5, 2.4, -11.0), (13.6, -2.0, -12.5), (12.0, -6.4, -11.0)], eis, firn, b.horn, 0.45)
        kf = d.w.knochen["kiefer"].szene
        for v, _ in SEITEN:
            for x, z, l in ((1.6, 21.0, 4.6), (2.6, 17.5, 6.6), (3.1, 13.5, 8.2), (3.6, 9.0, 7.2), (4.0, 4.5, 5.4)):
                p = w(v * x, -5.0, z)
                kf(kapsel(p, (p[0], p[1] - l * q, p[2] - 1.6 * q), 0.95 * q, 0.14 * q), b.spitze)

    def eismaehne(d, sz, r, von, bis, hoch):
        """Eine Mähne aus schlanken Eisspießen, dicht wie Federn, nach hinten gelegt."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        for z, i in dr._z(d, r, von, bis, 4.8 * a["schuppe"]):
            for w_, m in ((0.0, 1.0), (0.36, 0.80), (-0.36, 0.80), (0.74, 0.55), (-0.74, 0.55), (1.12, 0.34), (-1.12, 0.34)):
                if abs(w_) > 1 and i % 2:
                    continue
                o, n = d.auf(r, z - (2.4 if abs(w_) in (0.36, 1.12) else 0.0), w_, 1.4)
                lg = hoch * (2.05 if i % 2 == 0 else 1.45) * m * rng.uniform(0.85, 1.15) * b.stachelhoch
                eisspiess(d, sz, o, n + np.array([rng.uniform(-0.08, 0.08), 0, -1.05 + rng.uniform(-0.15, 0.15)]), lg + 1.4, max(1.05 * a["fein"], 0.75 + lg * 0.075), 5, 0.6, b.stachel if abs(w_) < 0.7 else b.akzent)
        return True

    def eisfaecher(d, sz, o, m):
        """Am Schwanzende ein Fächer wie eine Eisblume."""
        for i, w_ in enumerate(np.linspace(-1.25, 1.25, 9)):
            l = (17.0 - 5.0 * abs(w_)) * m
            for kipp in (0.0, 1.571):
                ri = np.array([math.sin(w_) * math.sin(kipp), math.sin(w_) * math.cos(kipp), -math.cos(w_)])
                eisspiess(d, sz, o + np.array([0, 0, 2.0]), ri, l * (1.0 if kipp == 0 else 0.7), 1.25 * d.a["fein"], 5)

    def eisschmuck(d):
        q = d.b.breit * d.a["rumpf"]
        rng = random.Random(4)
        for n, m_, ex in (("vo_l", d.vorn, 5.0), ("ho_l", d.hint, 5.8)):
            sz = d.w.knochen[n].szene
            for i in range(6):
                l = 13.0 - i * 1.5
                eisspiess(d, sz, np.array([m_["x"] + ex * q * 0.9, m_["y"] + 5.0 - i * 2.3, m_["z"] - 1.0 + rng.uniform(-1, 1)]), (0.72, 0.55 - i * 0.12, -0.75), l, 1.15 * d.a["fein"] + 0.3, 5)
        um = d.fl["um"]
        for i, e in enumerate((0.0, 0.16, 0.32)):
            eisspiess(d, d.w.knochen["fu_l"].szene, np.array([um[0] + d.fl["l1"] + e * d.fl["l2"], um[1] + 1.4, um[2] - 1.0]), (0.2, 0.9, -0.7), 10.0 - i * 2.4, 1.1 * d.a["fein"], 5)

    ARTEN["glaciara"] = Bau(
        "Glaciara, die Frostkönigin", breit=0.96, hals=1.28, halsdick=0.94, beine=0.96, schwanz=1.18, kopf=1.0, schnauze=1.08, fluegel=1.12, schuppe=0.96, stachelhoch=1.0, akz=(0.10, 0.62, 0.12), masse=gross(),
        grund=stoff("#c4e6ff", dunkel=0.64, hell=1.0, korn=0.22, glanz=0.5, kuehl=262, warm=222, bunt_hell=0.7),
        akzent=stoff("#6fc2f8", dunkel=0.44, hell=1.0, korn=0.22, glanz=0.9, kuehl=265, warm=210),
        bauch=stoff("#a9dcfa", dunkel=0.52, hell=1.0, korn=0.22, glanz=0.6, kuehl=262, warm=218),
        horn=eis, stachel=stoff("#a8dcfb", dunkel=0.36, hell=1.0, glanz=1.0, kuehl=262, warm=205), spitze=firn,
        kralle=stoff("#5fb4ec", dunkel=0.3, hell=1.0, glanz=0.9, kuehl=262),
        arm=stoff("#dcf0fe", dunkel=0.56, hell=1.0, korn=0.22, glanz=0.4, kuehl=262, warm=224), armakzent=stoff("#93cff8", dunkel=0.46, hell=1.0, glanz=0.8, kuehl=265, warm=212),
        auge="#6fe6ff", schlund=stoff("#a8f0ff", dunkel=0.45, hell=1.0, eigen=0.9, schein=(150, 232, 255, 0.9)), maul=stoff("#5a74b4", dunkel=0.16, hell=0.88, glanz=0.4),
        haut=dict(dunkel="#7fa8d2", mitte="#b4d4ec", hell="#eef8ff", ader="#5fb0ea", saum="#f4fcff", loecher=0.03, streu=0.18, fuge=0.90, glimm="#bff0ff", glimmhell=46),
        glut=stoff("#a8f0ff", dunkel=0.6, hell=1.0, eigen=0.9, schein=(150, 226, 255, 0.75)), glutwo=lambda d: (lambda p, n, y=d.h: (rauschen(p, 5.0, 14) > 0.68) & (p[..., 1] < y + 2)),
        kopfputz=diadem, kopfraum=(4.0, 10.0, 0.0), ruecken=eismaehne, schwanzende=eisfaecher, schmuck=eisschmuck)

    # =================================================================== Nyxar
    leere = stoff("#b45cff", dunkel=0.55, hell=1.0, eigen=1.0, schein=(180, 92, 255, 1.0))
    sterne = stoff("#f0dcff", dunkel=0.6, hell=1.0, eigen=1.0, schein=(236, 210, 255, 1.0))
    nacht = dict(kuehl=262, warm=320)

    def schattenkrone(d, k, w, q):
        """Hörner, die sich wie Klauen nach oben und wieder nach vorn schließen."""
        b = d.b
        for (a_, c1, c2, e_), r in ((((4.6, 6.8, 0.8), (13.0, 13.0, -9.0), (15.0, 24.0, -6.0), (9.5, 31.0, 4.0)), 2.6), (((6.2, 4.6, 0.0), (15.0, 6.0, -9.0), (20.5, 13.0, -9.0), (19.0, 20.0, -1.0)), 2.0),
                                    (((2.2, 8.2, 1.4), (4.8, 15.0, -7.0), (6.0, 21.0, -7.5), (4.0, 26.0, -1.0)), 1.7), (((6.6, 1.2, 0.2), (13.0, -1.0, -6.0), (17.0, 0.6, -9.0), (18.5, 4.6, -8.0)), 1.6)):
            for v, _ in SEITEN:
                p = [w(v * s[0], s[1], s[2]) for s in (a_, c1, c2, e_)]
                ende = _v(np.array(p[3]))
                weit = float(np.linalg.norm(np.array(p[3]) - np.array(p[2])))
                k(strang(p, r * q, 0.22 * q), b.horn.mit(flecken=(wo(lambda s, n, e=ende, g=weit * 0.95: np.linalg.norm(s - e, axis=-1) < g, b.spitze),)))
        kf = d.w.knochen["kiefer"].szene
        for v, _ in SEITEN:
            for x, z, l in ((2.4, 19.0, 5.0), (3.2, 13.0, 7.5), (3.9, 7.0, 9.0)):
                kf(dorn(w(v * x, -4.8, z), w(v * (x + 1.0), -4.8 - l, z + 1.6), 1.1 * q, w(v * (x + 1.8), -4.8 - l * 0.6, z - 3.0)), b.horn.mit(flecken=(wo(lambda s, n, y=w(0, -4.8 - l * 0.55, 0)[1]: s[..., 1] < y, b.spitze),)))

    def splitterruecken(d, sz, r, von, bis, hoch):
        """Klingen aus Nacht; über ihnen schweben Splitter, die nichts hält."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        weit = 7.0 * a["schuppe"]
        for z, i in dr._z(d, r, von, bis, weit):
            l = hoch * (1.35 if i % 2 == 0 else 0.85) * b.stachelhoch
            d.zacke(sz, r, z, 0.0, l, weit * 0.9, b.stachel, b.spitze, zurueck=0.95)
            for v in (1, -1):
                d.zacke(sz, r, z - weit * 0.5, v * 0.7, l * 0.46 + 0.8, weit * 0.8, b.stachel, b.spitze, zurueck=1.0)
            if i % 2 == 0:                                                           # der schwebende Splitter
                o, n = d.auf(r, z - weit * 0.6, rng.uniform(-0.35, 0.35), 0.0)
                p = o + n * (l * 1.15 + 3.0)
                ri = np.array([rng.uniform(-0.3, 0.3), 1.0, rng.uniform(-0.7, -0.1)])
                g = rng.uniform(3.2, 5.6)
                sz(vereint(kristall(tuple(p), tuple(ri), g, 1.25 * a["fein"], 4, 0.8), kristall(tuple(p), tuple(-ri), g * 0.7, 1.25 * a["fein"], 4, 0.8)), leere if i % 4 else b.horn.mit(flecken=(wo(risse(2.6, 0.12), leere),)))
        return True

    def sensenschwanz(d, sz, o, m):
        """Zwei gekreuzte Sensenblätter."""
        b = d.b
        u = [(0.6, 5.0), (4.2, -1.0), (11.0, -5.0), (16.0, -12.5), (17.0, -20.0), (12.5, -14.0), (6.5, -9.5), (1.5, -9.0), (-1.4, -12.0), (-1.6, -2.0)]
        for kipp in (0, 180, 90, 270):
            g = m * (1.0 if kipp % 180 == 0 else 0.62)
            f = dr.blatt([(y * g, z * g) for y, z in u], 0.75 * d.a["fein"], 0.12)
            sz(dr.gesetzt(f, tuple(o), kipp), b.horn.mit(flecken=(wo(lambda p, n, g=g: np.hypot(np.hypot(p[..., 0] - o[0], p[..., 1] - o[1]), p[..., 2] - o[2]) > 14.0 * g, b.spitze),)))

    def schattenschmuck(d):
        q = d.b.breit * d.a["rumpf"]
        b = d.b
        for n, m_, ex, orte in (("vo_l", d.vorn, 4.6, ((6.0, 0.0, 13.0), (2.4, -3.0, 10.0), (-1.4, -3.4, 7.0))), ("ho_l", d.hint, 5.6, ((4.6, -2.0, 12.0), (0.4, -4.0, 8.0)))):
            sz = d.w.knochen[n].szene
            for dy, dz, l in orte:
                p = np.array([m_["x"] + ex * q * 0.9, m_["y"] + dy, m_["z"] + dz])
                e = p + np.array([0.62, 0.95, -0.10]) * l
                sz(dorn(tuple(p), tuple(e), 1.7, tuple(p + np.array([0.85, 0.25, -0.35]) * l * 0.8)), b.horn.mit(flecken=(wo(lambda s, n_, y=float(p[1] + 0.55 * l): s[..., 1] > y, b.spitze),)))

    ARTEN["nyxar"] = Bau(
        "Nyxar, der Schatten", breit=1.02, hals=1.14, halsdick=1.0, beine=1.02, schwanz=1.14, kopf=1.06, schnauze=1.10, fluegel=1.16, schuppe=0.98, schuppehoch=1.12, stachelhoch=1.22, akz=(0.16, 0.42, 0.18), masse=gross(),
        grund=stoff("#1b1628", dunkel=0.05, hell=0.56, korn=0.5, glanz=0.4, **nacht), akzent=stoff("#43287a", dunkel=0.09, hell=0.68, korn=0.4, glanz=0.6, **nacht),
        bauch=stoff("#35274f", dunkel=0.09, hell=0.62, korn=0.4, glanz=0.3, **nacht),
        horn=stoff("#17121f", dunkel=0.04, hell=0.62, glanz=0.8, **nacht), stachel=stoff("#1f1830", dunkel=0.05, hell=0.62, glanz=0.6, **nacht),
        spitze=stoff("#a04cf0", dunkel=0.34, hell=1.0, eigen=0.8, schein=(170, 80, 255, 0.9), glanz=0.8, **nacht),
        kralle=stoff("#b890e8", dunkel=0.3, hell=1.0, glanz=0.8, kuehl=270),
        arm=stoff("#1c162b", dunkel=0.05, hell=0.56, korn=0.4, glanz=0.4, **nacht), armakzent=stoff("#43287a", dunkel=0.09, hell=0.66, glanz=0.5, **nacht),
        auge="#ff5cf0", schlund=leere, maul=stoff("#4a1f66", dunkel=0.12, hell=0.8, glanz=0.4, eigen=0.25, schein=(160, 60, 255, 0.35)),
        haut=dict(dunkel="#0d0918", mitte="#22153f", hell="#4a2c86", ader="#8a4ce0", saum="#120c1e", glimm="#e6c8ff", glimmhell=150, loecher=0.13, streu=0.42, fuge=0.72),
        glut=leere, glutwo=lambda d: (lambda p, n, y=d.h: (np.abs(rauschen(p, 7.0, 6) - 0.5) < 0.075) | (rauschen(p, 1.5, 17) > 0.90)),
        kopfputz=schattenkrone, kopfraum=(4.0, 6.0, 0.0), ruecken=splitterruecken, schwanzende=sensenschwanz, schmuck=schattenschmuck)

    # =================================================================== Verdantis
    rinde = lambda p, n: (rauschen(p / _v((0.9, 0.9, 3.0)), 1.6, 6) - 0.5) * 3.4  # noqa: E731
    blueten = [stoff(c, dunkel=0.35, hell=1.0, eigen=0.12, schein=(255, 200, 230, 0.2)) for c in ("#ff9ccf", "#ffd4ea", "#fff2a8", "#f7f4ff")]
    laub = [stoff("#3f8f2e", dunkel=0.18, hell=0.92, korn=1.6, kuehl=165, warm=110), stoff("#6bb83a", dunkel=0.22, hell=0.97, korn=1.6, kuehl=155, warm=105), stoff("#9bd54a", dunkel=0.28, hell=1.0, korn=1.6, kuehl=140, warm=95)]
    moos = stoff("#5f9a34", dunkel=0.18, hell=0.92, korn=2.2, zelle=0.9)

    def bluete(sz, o, n, g, wer):
        o, n = np.asarray(o, float), np.asarray(n, float) / np.linalg.norm(n)
        u = np.cross(n, (0.0, 0.3, 1.0))
        u /= np.linalg.norm(u)
        s = np.cross(n, u)
        sz(vereint(*[ei(tuple(o + n * 0.5 * g + (u * math.cos(w) + s * math.sin(w)) * 1.25 * g), (0.95 * g, 0.95 * g, 0.95 * g)) for w in np.linspace(0, 5.03, 5)]), wer)
        sz(kugel(tuple(o + n * 1.0 * g), 0.72 * g), stoff("#f2b32c", dunkel=0.35, hell=1.0))

    def laubwolke(sz, o, g, rng, zahl=7):
        """Ein Büschel Laub: viele kleine Blätter um eine Mitte."""
        for i in range(zahl):
            s = np.asarray(o, float) + np.array([rng.gauss(0, 1), rng.gauss(0, 0.7), rng.gauss(0, 1)]) * g * 0.42
            sz(gedreht(ei(tuple(s), (g * rng.uniform(0.34, 0.5), g * 0.16, g * rng.uniform(0.24, 0.34))), tuple(s), x=rng.uniform(-60, 60), y=rng.uniform(0, 180), z=rng.uniform(-60, 60)), laub[rng.randrange(3)])

    def geweih(d, k, w, q):
        """Ein Geweih wie zwei junge Bäume, belaubt und in Blüte; ein Bart aus Ranken."""
        b = d.b
        rng = random.Random(12)
        holz = b.horn.mit(muster=rinde)
        for v, _ in SEITEN:
            P = lambda s: np.array(w(v * s[0], s[1], s[2]))  # noqa: E731,B023
            stamm = [(4.2, 6.8, 0.6), (8.0, 12.0, -6.0), (9.4, 19.0, -9.0), (13.6, 27.0, -10.0), (14.6, 35.0, -13.5)]
            k(strang([tuple(P(s)) for s in stamm], 2.9 * q, 0.9 * q), holz)
            aeste = [(1, (15.0, 14.6, -11.0), (20.5, 19.0, -14.0), 1.5), (2, (5.4, 25.0, -6.0), (3.6, 32.0, -5.0), 1.5), (3, (20.0, 31.0, -8.0), (24.5, 36.0, -10.5), 1.25), (3, (12.0, 31.5, -4.0), (12.4, 37.0, 1.0), 1.1), (2, (13.0, 20.0, -15.0), (15.6, 23.0, -22.0), 1.2)]
            enden = [stamm[-1]]
            for i, m_, e, r in aeste:
                k(strang([tuple(P(stamm[i])), tuple(P(m_)), tuple(P(e))], r * q, 0.55 * q), holz)
                enden.append(e)
            for e in enden:
                laubwolke(k, P(e), 5.4 * q, rng, 8)
                bluete(k, P((e[0] + rng.uniform(-1, 1), e[1] + 1.8, e[2] + 1.4)), (v * 0.2, 0.7, 0.7), 1.1 * q, blueten[rng.randrange(4)])
            k(strang([tuple(P((6.0, 4.2, 0.0))), tuple(P((11.5, 3.8, -6.0))), tuple(P((14.6, 7.0, -11.5)))], 1.7 * q, 0.6 * q), holz)
            laubwolke(k, P((14.6, 7.0, -11.5)), 3.8 * q, rng, 6)
            kf = d.w.knochen["kiefer"].szene
            for x, z, l in ((1.8, 20.0, 6.5), (2.8, 15.5, 10.0), (3.5, 10.5, 12.0), (4.0, 5.0, 10.0)):
                p = w(v * x, -5.0, z)
                kf(strang([p, (p[0] + v * 0.6 * q, p[1] - l * 0.5 * q, p[2] - 0.8 * q), (p[0] - v * 0.3 * q, p[1] - l * q, p[2] - 2.4 * q)], 0.75 * q, 0.42 * q), b.stachel)
                for t_ in (0.3, 0.5, 0.7, 0.9, 1.0):
                    s = (p[0] + v * (0.8 if int(t_ * 10) % 4 else -0.5) * q, p[1] - l * q * t_, p[2] - 1.8 * q * t_)
                    kf(ei(s, (1.1 * q, 0.8 * q, 0.65 * q)), laub[rng.randrange(3)])

    def waldruecken(d, sz, r, von, bis, hoch):
        """Auf ihrem Rücken wächst der Wald: Borke, Äste mit Laub, Farn und Blüten."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        weit = 8.4 * a["schuppe"]
        for z, i in dr._z(d, r, von, bis, weit):
            o, n = d.auf(r, z, 0.0, 1.0)
            l = hoch * (1.25 if i % 2 == 0 else 0.8)
            if i % 2 == 0:
                e = o + np.array([rng.uniform(-3, 3), l * 1.05, -l * 0.5])
                m_ = o + np.array([rng.uniform(-1.5, 1.5), l * 0.6, -l * 0.12])
                sz(strang([tuple(o - n), tuple(m_), tuple(e)], 1.9, 0.7), b.horn.mit(muster=rinde))
                laubwolke(sz, e, 5.6, rng, 8)
                bluete(sz, e + np.array([0, 2.0, 1.0]), (0, 1, 0.4), 1.1, blueten[rng.randrange(4)])
            for v in (1, -1):
                d.zacke(sz, r, z - weit * 0.4, v * 0.62, l * 0.55, weit * 0.85, b.stachel.mit(muster=rinde), b.akzent)
                o, n = d.auf(r, z - weit * rng.uniform(0.1, 0.9), v * rng.uniform(0.9, 1.5), -0.6)
                bluete(sz, o, n, rng.uniform(0.8, 1.15), blueten[rng.randrange(4)])
        return True

    def wurzelschwanz(d, sz, o, m):
        """Eine Keule aus Wurzeln, darum große Blätter."""
        b = d.b
        rng = random.Random(3)
        c = o + np.array([0, 0, -1.0 * m])
        sz(brocken(tuple(c), (4.6 * m, 4.6 * m, 6.4 * m), (0, 0, 0), 0.5, 5, 1.4), b.horn.mit(muster=rinde))
        for i in range(9):
            w_ = i * 0.698 + 0.2
            ri = np.array([math.cos(w_), math.sin(w_), -0.35 - 0.5 * (i % 3)])
            p = c + ri * 3.4 * m
            sz(strang([tuple(p), tuple(p + ri * 5.0 * m), tuple(p + ri * 8.0 * m + np.array([0, 1.6, -2.4]) * m)], 1.5 * m, 0.5 * m), b.horn.mit(muster=rinde))
            if i % 2 == 0:
                laubwolke(sz, p + ri * 8.0 * m, 3.6 * m, rng, 5)

    def waldschmuck(d):
        b, q = d.b, d.b.breit * d.a["rumpf"]
        rng = random.Random(8)
        r = d.r_rumpf
        d.brust(dr.fetzen(r, 2.1, 5.0, 0.52, 3, dr.ueber(d.h + 2.5)), moos)
        d.becken(dr.fetzen(r, 2.1, 5.0, 0.54, 8, dr.ueber(d.h + 1.5)), moos)
        borke = b.horn.mit(muster=rinde)
        for n, m_, ex, orte in (("vo_l", d.vorn, 3.8, ((4.4, 0.0, 9.5), (-1.0, 1.0, 7.5), (-6.0, 0.6, 6.0))), ("ho_l", d.hint, 5.4, ((3.6, -1.0, 10.0), (-2.8, 0.0, 8.0)))):
            sz = d.w.knochen[n].szene
            for i, (dy, dz, g) in enumerate(orte):
                p = np.array([m_["x"] + ex * q, m_["y"] + dy, m_["z"] + dz])
                sz(gedreht(brocken(tuple(p), (g * 0.24, g * 0.55, g * 0.50), (0, 0, 0), 0.4, i + 5, 0.6), tuple(p), z=-24 + i * 14), borke)
                if i < 2:
                    laubwolke(sz, p + np.array([1.6, g * 0.4, -1.0]), 4.0, rng, 5)
                    bluete(sz, p + np.array([g * 0.24, 0.6, 0.8]), (1, 0.4, 0.2), 1.1, blueten[(i + 1) % 4])

    ARTEN["verdantis"] = Bau(
        "Verdantis, die Hüterin des Hains", breit=1.12, hals=0.98, halsdick=1.10, beine=1.18, schwanz=0.98, kopf=1.10, schnauze=1.02, schuppe=1.10, schuppehoch=1.15, akz=(0.24, 0.50, 0.26), masse=gross(),
        grund=stoff("#2f6d31", dunkel=0.14, hell=0.80, korn=0.6, glanz=0.12, kuehl=170, warm=120, bunt_hell=0.85), akzent=stoff("#6fae3a", dunkel=0.22, hell=0.93, korn=0.5, kuehl=150, warm=108, bunt_hell=0.85),
        bauch=stoff("#a08a56", dunkel=0.24, hell=0.92, korn=0.6, kuehl=60, warm=90),
        horn=stoff("#6a4a2c", dunkel=0.14, hell=0.76, korn=0.7, kuehl=30, warm=70), stachel=stoff("#59452c", dunkel=0.14, hell=0.74, korn=0.7, kuehl=40, warm=80),
        spitze=stoff("#c89a58", dunkel=0.28, hell=0.95), kralle=stoff("#4a3420", dunkel=0.12, hell=0.8, glanz=0.3),
        arm=stoff("#5c4026", dunkel=0.13, hell=0.74, korn=0.9, kuehl=30, warm=75), armakzent=stoff("#4d8f36", dunkel=0.17, hell=0.88, korn=0.5, kuehl=160, warm=115),
        auge="#ffe24a", schlund=stoff("#c8ff6a", dunkel=0.45, hell=1.0, eigen=0.85, schein=(190, 255, 100, 0.85)),
        haut=dict(dunkel="#2f5a1c", mitte="#5e9a2c", hell="#a6d64e", ader="#e2f59a", saum="#f49ac8", loecher=0.06, streu=0.30, fuge=0.82, glimm="#d8ff8a", glimmhell=40),
        glut=stoff("#c8ff6a", dunkel=0.6, hell=1.0, eigen=0.9, schein=(200, 255, 110, 0.8)), glutwo=lambda d: (lambda p, n, y=d.h: (np.abs(rauschen(p, 8.0, 22) - 0.5) < 0.035) & (p[..., 1] < y + 5)),
        kopfputz=geweih, kopfraum=(10.0, 16.0, 0.0), ruecken=waldruecken, schwanzende=wurzelschwanz, schmuck=waldschmuck)

    # =================================================================== Terragon
    class OhneFluegel(Drache):
        """Zu schwer zum Fliegen."""
        def fluegel(self, v, n) -> None:
            self.fl = None

    KLASSEN["terragon"] = OhneFluegel
    gold = stoff("#ffc23c", dunkel=0.36, hell=1.0, glanz=1.0, eigen=0.45, schein=(255, 190, 60, 0.55), kuehl=35, warm=62)
    fels = stoff("#7b736d", dunkel=0.17, hell=0.86, korn=0.9, zelle=1.3, kuehl=290, warm=70)
    schiefer = stoff("#4c4744", dunkel=0.12, hell=0.74, korn=0.9, zelle=1.3, kuehl=290, warm=60)
    ader = lambda p, n: np.abs(rauschen(p, 6.5, 12) - 0.5) < 0.035  # noqa: E731

    def stirnschild(d, k, w, q):
        """Ein Schild aus Fels über Stirn und Nacken, zwei schwere Widderhörner, ein Rammdorn auf der Nase."""
        b = d.b
        rng = random.Random(5)
        for x, y, z, g, rx, rz in ((0.0, 9.0, 1.5, (4.6, 2.4, 5.4), -24, 0), (4.6, 8.6, 0.0, (3.6, 2.2, 4.6), -28, -26), (7.6, 6.0, -1.5, (3.0, 2.6, 4.2), -28, -58), (0.0, 6.8, 10.0, (3.4, 1.9, 4.4), 8, 0), (3.4, 6.2, 8.4, (2.4, 1.8, 3.6), 8, -30),
                                   (0.0, 12.6, -4.0, (4.4, 2.2, 3.8), -52, 0), (5.2, 11.8, -5.0, (3.6, 2.2, 3.6), -50, -30), (9.0, 8.6, -5.6, (3.0, 2.2, 3.4), -46, -58)):
            for v in ((1, -1) if x else (1,)):
                k(brocken(w(v * x, y, z), tuple(np.array(g) * q), (rx, v * rng.uniform(-6, 6), v * rz), 0.5, int(x * 7 + z * 3) + 40, 0.5 * q), (fels if (int(x * 3 + z)) % 3 else schiefer).mit(flecken=(wo(ader, gold),)))
        ringe = lambda s: (lambda p, n: np.where(np.sin(np.linalg.norm(p - _v(s), axis=-1) * 1.5 / q) > 0.55, -1.2, 0.3))  # noqa: E731
        for v, _ in SEITEN:                                                          # Widderhörner: nach hinten, hinab und wieder nach vorn
            pk = [(6.2, 5.4, -0.5), (13.0, 9.0, -6.5), (17.0, 4.0, -12.0), (17.5, -4.0, -9.5), (15.5, -7.0, -1.5), (14.8, -4.5, 5.5)]
            P = [w(v * s[0], s[1], s[2]) for s in pk]
            k(strang(P, 3.9 * q, 0.7 * q), b.horn.mit(muster=ringe(P[0]), flecken=(wo(lambda s, n, e=_v(np.array(P[-1])): np.linalg.norm(s - e, axis=-1) < 6.0 * q, b.spitze),)))
            for z, l in ((3.0, 5.0), (8.0, 4.0)):
                k(kristall(w(v * 6.0, 1.0, z - 3), (v * 1.0, 0.25, -0.3), l * q, 1.3 * q, 5, 0.5), gold)
        k(dr.dorn(w(0, 4.6, 18.0), w(0, 15.0, 20.5), 2.6 * q, w(0, 10.0, 16.0)), b.horn.mit(flecken=(wo(lambda p, n, y=w(0, 9.5, 0)[1]: p[..., 1] > y, b.spitze),)))
        kf = d.w.knochen["kiefer"].szene
        for v, _ in SEITEN:
            for x, z, g in ((2.6, 18.0, 2.0), (3.6, 12.0, 2.6), (4.4, 5.0, 3.0)):
                kf(brocken(w(v * x, -5.6, z), (g * 0.8 * q, g * q, g * 1.1 * q), (0, 0, v * 14), 0.5, int(z), 0.5 * q), schiefer)

    def gebirge(d, sz, r, von, bis, hoch):
        """Ein kleines Gebirge: Felszacken, dazwischen Drusen aus goldenem Kristall."""
        a, b = d.a, d.b
        rng = random.Random(int(von * 10) + d.saat)
        weit = 9.0 * a["schuppe"]
        for z, i in dr._z(d, r, von, bis, weit):
            l = hoch * (1.35 if i % 2 == 0 else 0.95) * b.stachelhoch
            o, n = d.auf(r, z, 0.0, 1.0)
            sz(brocken(tuple(o + (0, l * 0.24, -l * 0.10)), (l * 0.30 + 1.4, l * 0.62, l * 0.42 + 1.2), (-24 + rng.uniform(-8, 8), rng.uniform(-14, 14), rng.uniform(-7, 7)), 0.5, i, 0.7), fels.mit(flecken=(wo(ader, gold), wo(lambda p, n_, y=o[1] + l * 0.62: p[..., 1] > y, b.spitze))))
            for v in (1, -1):
                for w_, m in ((0.58, 0.80), (1.05, 0.62), (1.45, 0.46)):
                    o, n = d.auf(r, z - weit * rng.uniform(0.2, 0.7), v * w_, 0.5)
                    g = l * m
                    if rng.random() < 0.34:
                        for j in range(3):
                            ri = n + np.array([rng.uniform(-0.35, 0.35), rng.uniform(-0.1, 0.4), rng.uniform(-0.7, 0.2)])
                            sz(kristall(tuple(o - n), tuple(ri), g * rng.uniform(0.8, 1.25) + 2.0, max(1.2 * a["fein"], g * 0.17), 6, 0.45), gold)
                    else:
                        sz(brocken(tuple(o + n * g * 0.12), (g * 0.36 + 1.0, g * 0.30 + 0.8, g * 0.46 + 1.0), (rng.uniform(-24, 0), rng.uniform(-24, 24), -v * w_ * 46), 0.45, i + int(w_ * 9), 0.5), schiefer if rng.random() < 0.4 else fels.mit(flecken=(wo(ader, gold),)))
        return True

    def bergkeule(d, sz, o, m):
        """Ein Felsbrocken am Schwanzende, groß wie ein Mühlstein, mit Kristallen darin."""
        b = d.b
        rng = random.Random(9)
        c = o + np.array([0, 1.0, -5.0 * m])
        sz(brocken(tuple(c), (9.4 * m, 8.0 * m, 9.6 * m), (8, 12, 4), 0.5, 21, 1.2), fels.mit(flecken=(wo(ader, gold),)))
        for v in (1, -1):
            sz(brocken(tuple(c + np.array([v * 7.0, 1.0, -1.5]) * m), (5.4 * m, 5.4 * m, 6.2 * m), (0, v * 20, v * 14), 0.5, 22 + v, 1.0), schiefer)
        for i in range(12):
            w_, h = i * 2.4, -0.7 + 1.6 * (i + 0.5) / 12
            ri = np.array([math.cos(w_) * math.sqrt(1 - h * h), h, math.sin(w_) * math.sqrt(1 - h * h)])
            sz(kristall(tuple(c + ri * 6.4 * m), tuple(ri + rng.uniform(-0.2, 0.2)), rng.uniform(5.0, 9.0) * m, 1.7 * m, 6, 0.45), gold)

    def felsschmuck(d):
        b, q = d.b, d.b.breit * d.a["rumpf"]
        for n, m_, ex, orte in (("vo_l", d.vorn, 3.4, ((5.0, 1.0, 12.0), (-1.0, 3.0, 9.0), (-6.4, 2.0, 7.6))), ("ho_l", d.hint, 4.6, ((4.4, 0.0, 13.0), (-3.0, 1.4, 10.0)))):
            sz = d.w.knochen[n].szene
            for i, (dy, dz, g) in enumerate(orte):
                p = np.array([m_["x"] + ex * q, m_["y"] + dy, m_["z"] + dz])
                sz(brocken(tuple(p), (g * 0.36, g * 0.50, g * 0.52), (0, 10, -30 + i * 16), 0.5, i + 60, 0.7), (fels if i % 2 == 0 else schiefer).mit(flecken=(wo(ader, gold),)))
            p = np.array([m_["x"] + ex * q + 3.0, m_["y"] + 7.0, m_["z"] - 2.0])
            for ri, l in (((0.6, 1.0, -0.3), 11.0), ((0.95, 0.6, 0.2), 8.0), ((0.4, 0.8, -0.9), 8.5)):
                sz(kristall(tuple(p), ri, l, 1.9, 6, 0.45), gold)

    ARTEN["terragon"] = Bau(
        "Terragon, der Bergbrecher", breit=1.40, hals=0.74, halsdick=1.36, beine=1.55, schwanz=0.86, kopf=1.30, schnauze=0.92, schuppe=1.45, schuppehoch=1.45, stachelhoch=1.18, akz=(0.24, 0.50, 0.24), masse=gross(schwanz=1.0, bein=0.98),
        grund=stoff("#6b625c", dunkel=0.15, hell=0.82, korn=0.9, zelle=1.3, kuehl=290, warm=65), akzent=stoff("#8d5f35", dunkel=0.17, hell=0.80, korn=0.8, kuehl=30, warm=70),
        bauch=stoff("#a98f70", dunkel=0.24, hell=0.92, korn=0.7, kuehl=40, warm=80),
        horn=stoff("#3e3631", dunkel=0.10, hell=0.72, korn=0.6, glanz=0.2), stachel=fels, spitze=stoff("#d9a653", dunkel=0.3, hell=0.98, kuehl=38, warm=70), kralle=stoff("#c4b9a8", dunkel=0.3, hell=0.98, glanz=0.2),
        arm=schiefer, armakzent=fels, auge="#ffc83c", schlund=stoff("#ffb84a", dunkel=0.4, hell=1.0, eigen=0.85, schein=(255, 180, 70, 0.85)),
        haut=dict(dunkel="#43332a", mitte="#745745", hell="#a98360", ader="#5a4436", saum="#5f4a3a", loecher=0.0, streu=0.2),
        glut=gold, glutwo=lambda d: (lambda p, n: np.abs(rauschen(p, 9.0, 9) - 0.5) < 0.035),
        kopfputz=stirnschild, kopfraum=(8.0, 0.0, 0.0), ruecken=gebirge, schwanzende=bergkeule, schmuck=felsschmuck)
