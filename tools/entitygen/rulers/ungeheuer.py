"""
Was um Schrollis Hof treibt (seit 2.0): die Weltenschlange (Kopf, Kiefer, ein Glied, der Schwanz), ferne Welten und die Räder des Himmels. Gezeichnet werden sie von
CreatorVistaRenderer, der die Teile aneinanderreiht.

    python3 -B -m tools.entitygen.rulers.ungeheuer [schlange] [planet] [rad] [augen] [schau=AUS.jpg]

Die Schlange: eine Einheit ist 0,8 Blöcke; vorn ist −z, oben −y. Ein Glied ist zehn Einheiten lang, sein Ursprung liegt in der Mitte des Leibs.
"""
from __future__ import annotations

import math
import sys

import numpy as np
from PIL import Image

from ..stage import euler
from . import voxelnetz as V
from .schoepfer_dinge import _kapsel, _rgb, _stufen, lagen, rauschen

RUHE = (0.0, 0.0, 0.0, 1.0)
GLIED = 10.0


def _gitter(lo, hi, f):
    n = [int(round((h - l) / f)) for l, h in zip(lo, hi)]
    ecken = [np.asarray(l) + (np.arange(k) + 0.5) * f for l, k in zip(lo, n)]
    return np.stack(np.meshgrid(*ecken, indexing="ij"), -1), tuple((l + l + k * f) / 2 for l, k in zip(lo, n))


RUECKEN = _rgb("#050c1e", "#0c2142", "#153a66", "#24608c", "#4aa0b8")
BAUCH = _rgb("#3a3420", "#7a6c3c", "#b8a662", "#e4d69a", "#fff6d4")
GOLD = _rgb("#5a3606", "#a06c14", "#d8a234", "#f8d878", "#fff8dc")
STERN = np.array([0.80, 0.96, 1.0])


def _haut(p, d, oben, saat, f):
    """Schuppen auf dem Rücken, breite Platten am Bauch, dazwischen Sterne: (Farbe, Glanz)."""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    w = np.degrees(np.arctan2(x, -y))                                                              # 0 oben, 180 unten
    korn = rauschen(x.shape, 6.0 / f, saat)
    reihe = np.floor(w / 15.0)
    schuppe = ((z / 2.5 + 0.5 * (reihe % 2)) % 1.0)
    hell = 0.42 + 0.34 * schuppe - 0.20 * (np.abs(w % 15.0 - 7.5) > 6.4) + 0.30 * (korn - 0.5)
    farbe = _stufen(np.clip(hell, 0, 1), RUECKEN)
    unten = np.abs(w) > 122.0
    platte = (z % 2.5) / 2.5
    farbe = np.where(unten[..., None], _stufen(np.clip(0.40 + 0.45 * platte + 0.2 * (korn - 0.5), 0, 1), BAUCH), farbe)
    naht = np.abs(np.abs(w) - 120.0) < 3.5
    farbe = np.where(naht[..., None], _stufen(np.clip(0.5 + korn * 0.4, 0, 1), GOLD), farbe)
    r = np.random.default_rng(saat)
    stern = (r.random(x.shape) > 0.966) & (np.abs(w) < 112)
    linie = (np.abs(np.abs(w) - 62.0 - 9.0 * np.sin(z * math.pi / 5.0)) < 2.6) & ~unten
    glanz = np.where(stern, 1.0, np.where(linie, 0.75, 0.0))
    farbe = np.where((stern | linie)[..., None], STERN, farbe)
    return farbe, glanz


def schlange():
    """(Die Glieder, von denen es siebzig gibt, sind etwas gröber als der Kopf.)"""
    knochen, flaechen = [], []

    def teil(name, lo, hi, koerper, saat):
        f = 1.0 if name in ("kopf", "kiefer") else 1.25
        nr = len(knochen)
        knochen.append((name, -1, (0.0, 0.0, 0.0), RUHE))
        p, mitte = _gitter(lo, hi, f)
        voll, farbe, glanz = koerper(p, saat, f)
        flaechen.extend(V.gitter(voll, np.clip(farbe, 0, 1), glanz, f, mitte=mitte, knochen=nr))

    R = 8.0

    def dornen(p, zahl, hoch, schraeg):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        m, g = np.zeros(x.shape, bool), np.zeros(x.shape, bool)
        for k in range(zahl):
            z0 = -GLIED / 2 + (k + 0.5) * GLIED / zahl
            t = np.clip((-y - R + 1.5) / hoch, 0, 1)
            flaeche = (np.abs(x) < 0.9 - 0.3 * t) & (np.abs(z - z0 - schraeg * t) < (GLIED / zahl * 0.62) * (1 - t) ** 0.8 + 0.2) & (-y > R - 1.5) & (-y < R - 1.5 + hoch)
            m |= flaeche
            g |= flaeche & (t > 0.55)
        return m, g

    def glied(p, saat, f):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        d = np.sqrt(x ** 2 + np.where(y > 0, y * 1.12, y) ** 2)
        wulst = R + 0.35 * np.cos(z * math.pi / 2.5)
        leib = (d < wulst) & (d > wulst - 3.2) & (np.abs(z) < GLIED / 2 + 0.6)
        farbe, glanz = _haut(p, d, None, saat, f)
        dorn, spitze = dornen(p, 1, 8.0, 3.6)
        farbe = np.where(dorn[..., None], _stufen(np.clip(0.35 + 0.08 * (-y - R), 0, 1), GOLD), farbe)
        glanz = np.where(dorn, np.where(spitze, 0.55, 0.0), glanz)
        for s in (-1, 1):                                                                            # kurze Flossen an den Seiten
            fl = (_kapsel(p, (s * (R - 1), 1.5, -2), (s * (R + 4.5), 4.2, 3.4), 1.5, 0.4, ) < 0)
            farbe = np.where(fl[..., None], _stufen(np.clip(0.30 + 0.10 * (np.abs(x) - R), 0, 1), GOLD), farbe)
            glanz = np.where(fl, 0.0, glanz)
            leib |= fl
        return leib | dorn, farbe, glanz
    teil("glied", (-14, -16, -7), (14, 9, 9), glied, 5)

    def schwanz(p, saat, f):                                                                        # von z = −5 (am Leib) bis 42 (Spitze)
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        t = np.clip((z + 5) / 46.0, 0, 1)
        rad = R * (1 - t) ** 0.75 + 0.3
        d = np.sqrt(x ** 2 + y ** 2)
        leib = (d < rad) & (d > rad - 3.0) & (z > -5.6) & (z < 41)
        farbe, glanz = _haut(p, d, None, saat, f)
        faecher = np.zeros(x.shape, bool)
        for k in range(7):                                                                          # am Ende ein Fächer aus Stacheln
            w = math.radians(-66 + 22 * k)
            a, e = np.array([0, 0, 32.0]), np.array([0, math.sin(w) * 17, 34.0 + math.cos(w) * 17])
            faecher |= _kapsel(p, a, e, 1.5, 0.35) < 0
        dorn = (np.abs(x) < 0.7) & (-y > rad - 1) & (-y < rad + 5.5 * (1 - t) * (0.5 + 0.5 * np.cos(z * math.pi / 5.0))) & (z < 30)
        farbe = np.where((faecher | dorn)[..., None], _stufen(np.clip(0.45 + 0.03 * (z - 30), 0, 1), GOLD), farbe)
        glanz = np.where(faecher, np.where(z > 44, 0.7, 0.0), np.where(dorn, 0.0, glanz))
        return leib | faecher | dorn, farbe, glanz
    teil("schwanz", (-9, -19, -6), (9, 19, 53), schwanz, 9)

    def kopf(p, saat, f):                                                                           # von z = 5 (am Leib) bis −30 (Schnauze)
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        v = np.clip((5 - z) / 34.0, 0, 1)
        breit = np.interp(v, [0, 0.20, 0.42, 0.70, 0.92, 1.0], [7.6, 9.6, 10.6, 7.6, 5.4, 3.4])
        hoch = np.interp(v, [0, 0.20, 0.42, 0.70, 0.92, 1.0], [7.6, 8.8, 8.4, 5.6, 4.2, 2.6])
        d = np.sqrt((x / breit) ** 2 + ((y + 0.5) / hoch) ** 2)
        schaedel = (d < 1) & (z < 5.5) & (z > -29.5) & ((y < 1.6) | (z > -2.0))
        brauen, hoerner, zaehne = (np.zeros(x.shape, bool) for _ in range(3))
        auge = np.zeros(x.shape, bool)
        for s in (-1, 1):
            brauen |= _kapsel(p, (s * 4.6, -7.4, -18.5), (s * 9.6, -7.8, -4.0), 1.5, 2.2) < 0
            auge |= (np.sqrt(((np.abs(x) - 8.0) / 2.6) ** 2 + ((y + 3.9) / 2.0) ** 2 + ((z + 11.0) / 3.1) ** 2) < 1) & (x * s > 0)
            # Hörner: zwei lange nach hinten geschwungen, darunter kleinere
            for (a, b, c, r0) in (((6.5, -7.0, -3.0), (11.5, -15.0, 9.0), (10.0, -17.5, 25.0), 2.3), ((8.8, -3.0, 0.0), (15.5, -6.0, 9.0), (17.5, -6.0, 20.0), 1.8), ((8.8, 2.0, 1.0), (14.5, 4.0, 8.0), (16.5, 5.0, 16.0), 1.4)):
                m = np.array([s, 1, 1])
                hoerner |= (_kapsel(p, np.array(a) * m, np.array(b) * m, r0, r0 * 0.72) < 0) | (_kapsel(p, np.array(b) * m, np.array(c) * m, r0 * 0.72, 0.35) < 0)
            for k in range(7):                                                                      # Zähne des Oberkiefers, vorn zwei Fänge
                z0 = -27.0 + k * 3.3
                u = np.interp((5 - z0) / 34.0, [0, 0.42, 0.70, 0.92, 1.0], [7.6, 10.6, 7.6, 5.4, 3.4]) * 0.86
                lang = 7.5 if k == 1 else 3.0
                zaehne |= _kapsel(p, (s * u, 1.0, z0), (s * (u - 0.4), 1.0 + lang, z0 + 0.6), 1.05 if k == 1 else 0.8, 0.25) < 0
        grat = (np.abs(x) < 1.0) & (y < 0) & (-y < hoch + 2.2 - 2.0 * v) & (-y > hoch - 1.5) & (z < 5) & (z > -24)
        nuestern = (np.hypot(np.abs(x) - 2.4, y + 3.0) < 0.9) & (z < -26.5)
        farbe, glanz = _haut(p, d, None, saat, f)
        horn = hoerner | brauen | grat
        farbe = np.where(horn[..., None], _stufen(np.clip(0.28 + 0.028 * (z + 12) + 0.25 * (rauschen(x.shape, 5.0, 3) - 0.5), 0, 1), GOLD), farbe)
        farbe = np.where(zaehne[..., None], np.array([0.95, 0.93, 0.84]), farbe)
        rachen = (y > 0.2) & schaedel & (z < -2) & (np.abs(x) < breit * 0.8)
        farbe = np.where(rachen[..., None], np.array([0.45, 0.06, 0.12]), farbe)
        pupille = auge & (np.abs(z + 11.0) < 0.55)
        farbe = np.where(auge[..., None], np.where(pupille[..., None], np.array([0.02, 0.02, 0.05]), np.array([1.0, 0.82, 0.25])), farbe)
        farbe = np.where(nuestern[..., None], np.array([0.05, 0.02, 0.05]), farbe)
        glanz = np.where(horn | zaehne | rachen | nuestern, 0.0, glanz)
        glanz = np.where(auge & ~pupille, 1.0, glanz)
        return schaedel | horn | zaehne | auge, farbe, glanz
    teil("kopf", (-20, -19.5, -31), (20, 10.5, 27), kopf, 13)

    def kiefer(p, saat, f):                                                                         # Gelenk im Ursprung (am Schädel bei y = 2, z = −1)
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        v = np.clip(-z / 27.0, 0, 1)
        breit = np.interp(v, [0, 0.35, 0.68, 0.92, 1.0], [8.8, 9.4, 6.6, 4.6, 2.8])
        tief = np.interp(v, [0, 0.35, 0.68, 0.92, 1.0], [6.4, 5.6, 4.0, 3.0, 1.6])
        d = np.sqrt((x / breit) ** 2 + (np.maximum(0, y) / tief) ** 2)
        k = (d < 1) & (y > -0.6) & (z < 4.5) & (z > -26.5)
        zaehne = np.zeros(x.shape, bool)
        for s in (-1, 1):
            for i in range(6):
                z0 = -24.0 + i * 3.4
                u = np.interp(-z0 / 27.0, [0, 0.35, 0.68, 0.92, 1.0], [8.8, 9.4, 6.6, 4.6, 2.8]) * 0.82
                zaehne |= _kapsel(p, (s * u, 0.0, z0), (s * (u - 0.2), -4.6 if i == 0 else -2.8, z0 + 0.4), 0.9, 0.25) < 0
        farbe, glanz = _haut(np.stack([x, np.abs(y) + 3.0, z], -1), d, None, saat, f)
        zunge = (np.hypot(x / 2.6, (y + 0.6) / 1.0) < 1) & (z < -3) & (z > -25)
        innen = (y < 0.6) & (np.abs(x) < breit * 0.84) & k
        farbe = np.where(innen[..., None], np.array([0.42, 0.05, 0.10]), farbe)
        farbe = np.where(zunge[..., None], np.array([0.72, 0.16, 0.26]), farbe)
        farbe = np.where(zaehne[..., None], np.array([0.95, 0.93, 0.84]), farbe)
        bart = np.zeros(x.shape, bool)
        for s in (-1, 0, 1):
            bart |= _kapsel(p, (s * 3.0, 3.5, -20.0 + abs(s) * 4), (s * 4.4, 10.0, -16.0 + abs(s) * 4), 1.2, 0.3) < 0
        farbe = np.where(bart[..., None], _stufen(np.full(x.shape, 0.6), GOLD), farbe)
        return k | zaehne | zunge | bart, farbe, np.zeros(x.shape)
    teil("kiefer", (-10, -5.4, -27), (10, 11, 5), kiefer, 17)
    return knochen, flaechen


def _schlange(ruecken, bauch, gold, stern):
    def fn(bild, glanz):
        for im in (bild, glanz):
            a = im[..., :3].astype(float) / 255
            hell = a @ np.array([0.35, 0.50, 0.15])
            warm = a[..., 0] - a[..., 2]
            l = glanz[..., 3] > 110
            satt = a.max(-1) - a.min(-1)
            rot = (a[..., 0] > 0.3) & (a[..., 1] < a[..., 0] * 0.35)
            neu = np.where((warm > 0.30)[..., None], _stufen(hell, gold), np.where((warm > 0.04)[..., None], _stufen(hell, bauch), _stufen(hell * 1.35, ruecken)))
            neu = np.where(((satt < 0.16) & (hell > 0.8))[..., None], a, neu)
            neu = np.where(l[..., None], stern, neu)
            neu = np.where(rot[..., None] & ~l[..., None], a, neu)
            im[..., :3] = np.round(np.clip(neu, 0, 1) * 255).astype(np.uint8)
        return bild, glanz
    return fn


SCHLANGEN = {"_1": lambda a, b: (a, b),
             "_2": _schlange(_rgb("#0a0420", "#1e0c4a", "#3a1a80", "#6a3ac0", "#b088f0"), _rgb("#2a1440", "#5a3088", "#9460c8", "#cca8f0", "#f4e8ff"), _rgb("#30105a", "#6a2ab0", "#a860f0", "#dcb0ff", "#ffffff"), np.array([0.95, 0.85, 1.0])),
             "_3": _schlange(_rgb("#0c0403", "#220c08", "#3c170e", "#5a2614", "#8a4420"), _rgb("#401004", "#9a2a06", "#e8620e", "#ffb030", "#fff0a0"), _rgb("#1a0a08", "#4a1a0c", "#a8400e", "#ff9a20", "#fff0b0"), np.array([1.0, 0.66, 0.20])),
             "_4": _schlange(_rgb("#01020a", "#040a22", "#081a44", "#10407c", "#30a0d8"), _rgb("#06122c", "#103a68", "#2a80b8", "#80d8f8", "#f0ffff"), _rgb("#062040", "#1060a0", "#30b0e8", "#a0f0ff", "#ffffff"), np.array([0.85, 1.0, 1.0]))}


def planet(r: int = 11):
    """Eine ferne Welt (kleiner und gröber als die, die er wirft), mit Ring."""
    from .schoepfer_dinge import welt
    return welt(r)


def _planet(farben):
    def fn(bild, glanz):
        for im in (bild, glanz):
            a = im[..., :3].astype(float) / 255
            hell = a @ np.array([0.30, 0.45, 0.25])
            im[..., :3] = np.round(np.clip(_stufen(np.clip(hell * 1.15, 0, 1), farben), 0, 1) * 255).astype(np.uint8)
        return bild, glanz
    return fn


PLANETEN = {"_1": lambda a, b: (a, b), "_2": _planet(_rgb("#1a0838", "#4a1c88", "#9a4ad0", "#e898e0", "#fff0ff")), "_3": _planet(_rgb("#1a0402", "#6a1404", "#c8480a", "#ffb040", "#fff8d0")),
            "_4": _planet(_rgb("#04122c", "#0c3a70", "#3a90c8", "#a8e4f4", "#ffffff"))}


def rad(f: float = 1.0):
    """Ein Vierundzwanzigstel vom Rad des Himmels: ein Bogen aus Gold, in der Mitte ein Auge, außen ein Strahl (Halbmesser 100 Einheiten, in der Ebene x–y)."""
    R = 100.0
    lo, hi = (-16, -R - 17, -5), (16, -R + 9, 5)
    p, mitte = _gitter(lo, hi, f)
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    q, w = np.hypot(x, y) - R, np.degrees(np.arctan2(x, -y))
    drin = np.abs(w) <= 7.5 + 0.35
    kranz = drin & (np.abs(q) < 5.0) & (np.abs(z) < 2.6 - 0.28 * np.abs(q))
    leiste = drin & (np.abs(np.abs(q) - 5.2) < 1.2) & (np.abs(z) < 2.2)
    strahl = (np.abs(w) < 3.4 * (1 - np.clip((q - 5) / 11.0, 0, 1))) & (q > 4) & (q < 16) & (np.abs(z) < 1.2)
    bogen = R * np.radians(w)
    auge = drin & ((bogen / 6.6) ** 2 + (q / 3.4) ** 2 < 1) & (np.abs(z) < 3.4)
    iris = auge & (np.hypot(bogen, q) < 2.7)
    pupille = auge & (np.hypot(bogen * 1.9, q) < 1.7)
    niet = drin & (np.abs(np.abs(w) - 6.0) < 0.5) & (np.abs(q) < 1.0) & (np.abs(z) < 3.0)
    voll = kranz | leiste | strahl | auge | niet
    korn = rauschen(x.shape, 5.0, 21)
    farbe = _stufen(np.clip(0.52 + 0.5 * (korn - 0.5) + 0.05 * np.abs(z), 0, 1), GOLD)
    farbe = np.where((kranz & (np.abs(q) < 3.9))[..., None], _stufen(np.clip(0.35 + 0.4 * korn, 0, 1), RUECKEN), farbe)
    farbe = np.where(auge[..., None], np.array([0.98, 0.97, 0.93]), farbe)
    farbe = np.where(iris[..., None], np.array([0.30, 0.78, 1.0]), farbe)
    farbe = np.where(pupille[..., None], np.array([0.02, 0.03, 0.10]), farbe)
    sterne = kranz & (np.random.default_rng(3).random(x.shape) > 0.96) & ~auge
    farbe = np.where(sterne[..., None], STERN, farbe)
    glanz = np.where(iris & ~pupille, 1.0, np.where(auge & ~pupille, 0.65, np.where(sterne, 1.0, np.where(strahl & (q > 8), 0.5, np.where(niet, 0.8, 0.0)))))
    return [("bogen", -1, (0.0, 0.0, 0.0), RUHE)], V.gitter(voll, np.clip(farbe, 0, 1), glanz, f, mitte=mitte)


def _rad(gold, grund, stern):
    def fn(bild, glanz):
        for im in (bild, glanz):
            a = im[..., :3].astype(float) / 255
            hell = a @ np.array([0.35, 0.50, 0.15])
            warm, kalt = a[..., 0] - a[..., 2], a[..., 2] - a[..., 0]
            l = glanz[..., 3] > 240
            neu = np.where((warm > 0.10)[..., None], _stufen(hell, gold), np.where((kalt > 0.05)[..., None], _stufen(hell * 1.6, grund), a))
            neu = np.where((l & (kalt > 0.1))[..., None], stern, neu)
            im[..., :3] = np.round(np.clip(neu, 0, 1) * 255).astype(np.uint8)
        return bild, glanz
    return fn


RAEDER = {"_1": lambda a, b: (a, b), "_2": _rad(_rgb("#2a1458", "#5a34a8", "#9a70e8", "#d4b8ff", "#ffffff"), _rgb("#08041c", "#180c40", "#301c70", "#5030a0", "#8058d0"), np.array([0.85, 0.70, 1.0])),
          "_3": _rad(_rgb("#3a1204", "#8a3208", "#e07a18", "#ffc850", "#fff8d0"), _rgb("#0c0403", "#200a06", "#40160a", "#702c10", "#a85018"), np.array([1.0, 0.70, 0.25])),
          "_4": _rad(_rgb("#082040", "#1a60a0", "#50b8e8", "#b0f0ff", "#ffffff"), _rgb("#01030c", "#040c24", "#0a2048", "#144078", "#2870b0"), np.array([0.8, 1.0, 1.0]))}


def augen():
    """Das Auge am Himmel: ein Bild für Augapfel und Lidstrich (oben), eins für die Iris (unten), beide als Licht gemalt (schwarz ist durchsichtig)."""
    w, h = 256, 128
    y, x = np.mgrid[0:h, 0:w]
    u, v = (x + 0.5) / w * 2 - 1, (y + 0.5) / h * 2 - 1
    lid = (1 - np.abs(u) ** 1.8) ** 0.9
    rand = np.clip(1 - np.abs(np.abs(v) - lid) * 9.0, 0, 1) * (np.abs(u) < 0.995)
    innen = np.abs(v) < lid
    a = np.degrees(np.arctan2(v * 0.5, u))
    adern = np.clip(1 - np.abs(np.sin(np.radians(a * 7.0) + 5.0 * np.sin(u * 5.0) + v * 2.0)) * 7.0, 0, 1) * np.clip(np.abs(u) * 1.5 - 0.45, 0, 1)
    grau = innen * (0.16 + 0.10 * np.clip(1 - np.abs(v) / np.maximum(0.05, lid), 0, 1)) + innen * adern * 0.35
    bild = np.zeros((h, w, 4))
    bild[..., :3] = 1.0
    bild[..., 3] = np.clip(np.maximum(grau, rand ** 1.3), 0, 1)
    ziel = V.TEX
    Image.fromarray((bild * 255).round().astype(np.uint8), "RGBA").save(ziel / "auge.png", optimize=True)
    n = 128
    y, x = np.mgrid[0:n, 0:n]
    u, v = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
    d, a = np.hypot(u, v), np.degrees(np.arctan2(v, u))
    faser = 0.5 + 0.5 * np.sin(np.radians(a * 17.0) + d * 7.0) * np.cos(np.radians(a * 5.0) - d * 9.0)
    licht = (d < 0.95) * (0.35 + 0.65 * faser) * np.clip((0.97 - d) * 9, 0, 1) * np.clip((d - 0.20) * 4, 0, 1)
    ring = np.clip(1 - np.abs(d - 0.90) * 16, 0, 1) + 0.9 * np.clip(1 - np.abs(np.hypot(u * 2.6, v) - 0.66) * 9, 0, 1)
    schlitz = np.hypot(u * 2.6, v) < 0.62
    glut = np.where(schlitz, 0.0, np.clip(licht + ring, 0, 1))
    bild = np.zeros((n, n, 4))
    bild[..., :3] = 1.0
    bild[..., 3] = glut
    Image.fromarray((bild * 255).round().astype(np.uint8), "RGBA").save(ziel / "auge_iris.png", optimize=True)


def main(was):
    bild = next((w.split("=")[1] for w in was if w.startswith("schau=")), None)
    was = [w for w in was if "=" not in w] or ["schlange", "planet", "rad", "augen"]
    if "schlange" in was:
        k, f = schlange()
        if bild:
            nr = {n: i for i, (n, *_) in enumerate(k)}
            alle = []
            # zur Ansicht: der Kopf, vier Glieder in einem Bogen, der Schwanz
            weg = [(np.array([0.0, -6.0 * math.sin(i * 0.5), 5.0 + 5.0 + i * GLIED * 0.98]), euler(-14.0 * math.cos(i * 0.5), 0, 0)) for i in range(5)]
            for teil, (ort, r) in [("kopf", (np.zeros(3), euler(0, 0, 0))), ("kiefer", (np.array([0, 2.0, -1.0]), euler(26, 0, 0)))] + [("glied", w) for w in weg] + [("schwanz", (weg[-1][0] + np.array([0, 0, 10.0]), weg[-1][1]))]:
                for x in f:
                    if x.knochen == nr[teil]:
                        alle.append(V.Flaeche(r @ x.p + ort, r @ x.a, r @ x.b, r @ x.n, x.bild, x.glanz, 0))
            V.schau(alle, bild, ((48, 12), (120, 8), (20, -6)), 700, 7.2, ziel=(0, -2, 20))
        else:
            print("schlange", V.schreiben("schlange", k, f, SCHLANGEN))
    if "planet" in was:
        k, f = planet()
        print(len(f)) if bild else print("planet", V.schreiben("planet", k, f, PLANETEN))
    if "rad" in was:
        k, f = rad()
        if bild:
            V.schau(f, bild.replace(".jpg", "_rad.jpg"), ((20, 10), (160, 10)), 600, 3.6, ziel=(0, -104, 0))
        else:
            print("rad", V.schreiben("himmelsrad", k, f, RAEDER))
    if "augen" in was and not bild:
        augen()


if __name__ == "__main__":
    main(sys.argv[1:])
