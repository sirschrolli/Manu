"""
Die Riesenwiese (Java 2.0, Schmetterlings-Boss): eine Waldwiese aus der Sicht von jemandem, der nur noch so groß ist wie eine Ameise. Grashalme wie Bäume, Blumen wie Türme, Tautropfen wie Häuser;
dazwischen liegt, was Menschen hier verloren haben: eine Goldmünze, ein Ring, ein Ritterhelm.

(0, 0, 0) ist der mittlere Block des Bodens, gekämpft wird bis zum Halbmesser 50. Im Norden (−z) neigt sich eine Glockenblume über den Platz: An ihr hängt später die Puppe.
Ansehen: ``python3 -B -m tools.schoepfung.riesenwiese AUS.jpg [BLICK …]``, ausgeben: ``python3 -B -m tools.schoepfung riesenwiese``.
"""
from __future__ import annotations

import math
import sys

import numpy as np

from .bloecke import NUMMER
from .grund import OBEN, UNTEN, WEIT, Buehne, polar

KAMPF = 50.0
#: hier hängt die Puppe an ihrem Faden (Welt: x, y, z)
HAKEN = (0.0, 40.0, -16.0)


def _n(v):
    v = np.asarray(v, float)
    return v / max(1e-9, float(np.linalg.norm(v)))


def setze(b: Buehne, p: np.ndarray, nr: np.ndarray, nur_luft=False):
    i = np.floor(p[:, 0] + 0.5).astype(int) + WEIT
    j = np.floor(p[:, 1] + 0.5).astype(int) - UNTEN
    k = np.floor(p[:, 2] + 0.5).astype(int) + WEIT
    g = (i >= 0) & (j >= 0) & (k >= 0) & (i < b.v.shape[0]) & (j < b.v.shape[1]) & (k < b.v.shape[2])
    if nur_luft:
        g[g] &= b.v[i[g], j[g], k[g]] == 0
    b.v[i[g], j[g], k[g]] = nr[g]


def blatt(b: Buehne, p0, d, quer, lang, breite, biege, farbe, falte=0.0, dick=1, nur_luft=False, dreh=0.0):
    """
    Ein Blatt (Halm, Blütenblatt, Laub): läuft ab ``p0`` in Richtung ``d``, ``quer`` liegt es in der Breite. ``breite(t)`` halbe Breite, ``biege(t)`` um so viel Grad hat es sich dort von seiner
    Oberseite weg geneigt, ``falte`` hebt die Ränder, ``farbe(t, s, w)`` → Name je Punkt (w: Zufall), ``dreh`` verdreht es bis zur Spitze (Grad).
    """
    d, quer = _n(d), _n(quer)
    n = _n(np.cross(quer, d))
    if n[1] < 0:
        quer, n = -quer, -n
    zt = int(lang * 1.9) + 2
    t = np.linspace(0, 1, zt)
    a = np.radians(np.array([biege(x) for x in t]))
    ri = d[None] * np.cos(a)[:, None] - n[None] * np.sin(a)[:, None]
    no = n[None] * np.cos(a)[:, None] + d[None] * np.sin(a)[:, None]
    ort = np.asarray(p0, float)[None] + np.r_[np.zeros((1, 3)), np.cumsum((ri[1:] + ri[:-1]) / 2, axis=0)] * lang / (zt - 1)
    w = np.array([breite(x) for x in t])
    zs = int(max(w) * 3.8) + 3
    s = np.linspace(-1, 1, zs)
    tw = np.radians(dreh) * t
    q_ = quer[None] * np.cos(tw)[:, None] + no * np.sin(tw)[:, None]
    n_ = no * np.cos(tw)[:, None] - quer[None] * np.sin(tw)[:, None]
    p = ort[:, None] + q_[:, None] * (s[None, :, None] * w[:, None, None]) + n_[:, None] * (falte * np.abs(s)[None, :, None] * w[:, None, None])
    T, S = np.meshgrid(t, s, indexing="ij")
    f = farbe(T, S, b.wuerfel.random(T.shape))
    for i in range(dick):
        setze(b, (p - n_[:, None] * i * 0.8).reshape(-1, 3), f.reshape(-1), nur_luft)
    return ort


def verlauf(namen, rippe=None, rippe_breit=0.13, rand=None, streu=0.5):
    """Farbe längs des Blattes: weich gewürfelt von Name zu Name; die Mittelrippe und der Rand eigens."""
    nr = np.array([NUMMER[n] for n in namen], np.uint16)

    def f(t, s, w):
        i = np.clip(np.floor(t * (len(nr) - 1) + 0.5 + (w - 0.5) * 2 * streu), 0, len(nr) - 1).astype(int)
        aus = nr[i]
        if rand is not None:
            aus = np.where(np.abs(s) > 0.84, NUMMER[rand], aus)
        if rippe is not None:
            aus = np.where(np.abs(s) < rippe_breit, NUMMER[rippe], aus)
        return aus.astype(np.uint16)
    return f


def rillen(hell, dunkel):
    """Ein Blütenblatt mit zwei Längsrillen."""
    return lambda t, s, w: np.where((np.abs(np.abs(s) - 0.42) < 0.13) & (t < 0.94) | (t < 0.06), NUMMER[dunkel], NUMMER[hell]).astype(np.uint16)


GRUEN = ((("gruenwolle", "gruenwolle", "moosblock", "limettenbeton", "limettenbeton", "limettenwolle"), "limettenwolle"),
         (("gruenbeton", "gruenbeton", "gruenwolle", "gruenwolle", "moosblock", "terra_limette"), "moosblock"),
         (("gruenwolle", "moosblock", "limettenbeton", "limettenwolle", "limettenwolle", "limettenwolle"), "goldwolle"),
         (("terra_gruen", "gruenbeton", "gruenbeton", "gruenwolle", "gruenwolle", "moosblock"), "terra_limette"))


def halm(b: Buehne, x, z, hoch, wohin, neig, breit, art=0, y=0.0, dreh=0.0):
    """Ein Grashalm: steht fast senkrecht und neigt sich oben nach ``wohin`` (Grad)."""
    g = math.radians(wohin)
    r = np.array([math.cos(g), 0.0, math.sin(g)])
    quer = np.array([-r[2], 0.0, r[0]])
    d = _n(np.array([0.0, 1.0, 0.0]) + r * 0.10)
    farben, rippe = GRUEN[art % len(GRUEN)]
    return blatt(b, (x, y - 2, z), d, quer, hoch, lambda t: breit * (1 - t) ** 0.55 * min(1.0, 0.72 + t * 2.2), lambda t: neig * t ** 1.9, verlauf(farben, rippe, 0.10 if breit > 2.8 else 0.16, streu=0.14), falte=0.30,
                 dick=2 if breit > 3 else 1, dreh=dreh)


def stiel(b: Buehne, punkte, r0, r1, farben=("gruenbeton", "terra_limette", "limettenbeton")):
    """Ein Blumenstiel durch die Punkte; zurück kommen seine feinen Orte."""
    p = np.array(punkte, float)
    fein = []
    for i in range(len(p) - 1):
        a, c, d, e = p[max(0, i - 1)], p[i], p[i + 1], p[min(len(p) - 1, i + 2)]
        for t in np.linspace(0, 1, 12, endpoint=i == len(p) - 2):
            fein.append(0.5 * (2 * c + (d - a) * t + (2 * a - 5 * c + 4 * d - e) * t * t + (3 * c - a - 3 * d + e) * t ** 3))
    fein = np.array(fein)
    for i in range(len(fein) - 1):
        u = i / (len(fein) - 1)
        b.rundstab(fein[i], fein[i + 1], r0 + (r1 - r0) * u, farben[min(len(farben) - 1, int(u * len(farben) + b.wuerfel.random() * 0.9))])
    # eine helle Ader läuft mit
    for q, u in zip(fein, np.linspace(0, 1, len(fein))):
        r = r0 + (r1 - r0) * u
        b.block(round(q[0] - _n((q[0], 0, q[2]))[0] * r), round(q[1]), round(q[2] - _n((q[0], 0, q[2]))[2] * r), "limettenwolle")
    return fein


def _ebene(n):
    """Zwei Richtungen quer zu n."""
    n = _n(n)
    h = np.array([0.0, 1.0, 0.0]) if abs(n[1]) < 0.9 else np.array([1.0, 0.0, 0.0])
    u = _n(np.cross(h, n))
    return u, np.cross(n, u)


def knauf(b: Buehne, m, n, r, hoch, farbe):
    """Ein gewölbtes Körbchen: halbe Kugel, flach, auf der Seite, nach der n zeigt. ``farbe(tiefe 0..1, w)``."""
    m, n = np.asarray(m, float), _n(n)
    v, x, y, z = b.fenster(m - r - 2, m + r + 2)
    px, py, pz = x - m[0], y - m[1], z - m[2]
    h = px * n[0] + py * n[1] + pz * n[2]
    q = np.sqrt(np.maximum(px ** 2 + py ** 2 + pz ** 2 - h ** 2, 0))
    d = np.hypot(q / r, np.maximum(h, 0) / hoch)
    voll = (d <= 1) & (h > -2.2)
    w = b.wuerfel.random(v.shape)
    v[voll] = farbe(q[voll] / r, w[voll])


def margerite(b: Buehne, x, z, hoch, hin, kopf=40.0, r=1.0, y=0.0):
    """Eine Margerite; ihr Gesicht neigt sich um ``kopf`` Grad nach ``hin`` (Grad)."""
    g = math.radians(hin)
    vor = np.array([math.cos(g), 0.0, math.sin(g)])
    oben = np.array([x, y + hoch, z]) + vor * 7.0
    stiel(b, [(x, y - 3, z), np.array([x, y + hoch * 0.45, z]) - vor * 2.5, np.array([x, y + hoch * 0.85, z]) + vor * 1.5, oben], 2.3 * r, 1.5 * r)
    k = math.radians(kopf)
    n = np.array([0.0, 1.0, 0.0]) * math.cos(k) + vor * math.sin(k)
    u, w = _ebene(n)
    zahl = 14
    for lage, (versatz, lang, tief) in enumerate(((0.5, 15.0, 1.6), (0.0, 18.5, 0.0))):
        for i in range(zahl):
            a = 2 * math.pi * (i + versatz) / zahl + b.wuerfel.uniform(-0.05, 0.05)
            d = u * math.cos(a) + w * math.sin(a)
            quer = np.cross(n, d)
            l_ = lang * r * b.wuerfel.uniform(0.90, 1.06)
            haengt = b.wuerfel.uniform(4, 30)
            b_ = 1.85 * r
            blatt(b, oben + d * 4.6 * r - n * tief, d, quer, l_, lambda t: b_ * (0.50 + 0.72 * math.sin(math.pi * min(1.0, t * 0.86 + 0.06)) ** 0.8) * (1 if t < 0.93 else 0.6), lambda t: -10 + (haengt + 10) * t,
                  rillen("graubeton", "terra_weiss") if lage == 0 else rillen("schnee", "quarz"), falte=0.10)
    nr = [NUMMER[q] for q in ("gelbbeton", "goldwolle", "wabe", "ocker_y", "orangebeton")]
    knauf(b, oben, n, 6.6 * r, 4.2 * r, lambda q, w_: np.select([w_ < 0.10, (q > 0.78) & (w_ < 0.75), w_ < 0.42], [nr[3], nr[2], nr[1]], nr[0]).astype(np.uint16))
    knauf(b, oben, -n, 5.4 * r, 2.6 * r, lambda q, w_: np.where(w_ < 0.5, NUMMER["gruenbeton"], NUMMER["terra_limette"]).astype(np.uint16))
    return oben, n


def mohn(b: Buehne, x, z, hoch, hin, kopf=35.0, r=1.0, y=0.0, farben=("warzenblock", "rotbeton", "rotwolle", "rotbeton", "rotwolle", "pilzhut")):
    """Eine Mohnblüte: vier weite, geknitterte Blätter um ein schwarzes Herz."""
    g = math.radians(hin)
    vor = np.array([math.cos(g), 0.0, math.sin(g)])
    oben = np.array([x, y + hoch, z]) + vor * 6.0
    fein = stiel(b, [(x, y - 3, z), np.array([x, y + hoch * 0.5, z]) + vor * -3.0, np.array([x, y + hoch * 0.88, z]) + vor * 0.5, oben], 1.9 * r, 1.3 * r)
    for q in fein[4::2]:                                                                          # Härchen
        a = b.wuerfel.uniform(0, 2 * math.pi)
        for i in range(2, 4):
            b.block(round(q[0] + math.cos(a) * i * r), round(q[1]), round(q[2] + math.sin(a) * i * r), "terra_limette", True)
    k = math.radians(kopf)
    n = np.array([0.0, 1.0, 0.0]) * math.cos(k) + vor * math.sin(k)
    u, w = _ebene(n)
    for i, (a0, tief, auf) in enumerate(((45, 0.8, 50), (225, 0.8, 50), (135, 0.0, 62), (315, 0.0, 62))):
        a = math.radians(a0 + b.wuerfel.uniform(-6, 6))
        d = u * math.cos(a) + w * math.sin(a)
        wel = b.wuerfel.uniform(0, 6)
        blatt(b, oben + d * 1.0 - n * tief, d, np.cross(n, d), 17.0 * r, lambda t: 13.0 * r * math.sin(math.pi * min(1.0, t * 0.60 + 0.03)) ** 0.75 * (1 - 0.06 * math.sin(t * 9 + wel)), lambda t: -auf * math.sin(min(1.0, t * 1.15) * math.pi * 0.5) + 14 * t,
              verlauf(farben, None), falte=0.16, dick=1)
    nr = [NUMMER[q] for q in ("schwarzbeton", "schwarzwolle", "terra_limette", "goldwolle")]
    knauf(b, oben + n * 1.0, n, 3.4 * r, 4.6 * r, lambda q, w_: np.where(q > 0.7, nr[2], np.where(w_ < 0.2, nr[3], nr[2])).astype(np.uint16))
    for i in range(22):                                                                           # Staubfäden
        a = 2 * math.pi * i / 22
        d = u * math.cos(a) + w * math.sin(a)
        b.rundstab(oben + d * 2.6 * r, oben + d * 6.2 * r + n * 4.2 * r, 0.45, "schwarzbeton")
        q = oben + d * 6.6 * r + n * 4.8 * r
        b.block(*np.round(q), "violettwolle" if i % 2 else "schwarzbeton")
    return oben, n


def kornblume(b: Buehne, x, z, hoch, hin, kopf=30.0, r=1.0, y=0.0):
    """Eine Kornblume: blaue, gezackte Trichter um ein violettes Herz, darunter ein geschuppter Knopf."""
    g = math.radians(hin)
    vor = np.array([math.cos(g), 0.0, math.sin(g)])
    oben = np.array([x, y + hoch, z]) + vor * 5.0
    stiel(b, [(x, y - 3, z), np.array([x, y + hoch * 0.5, z]) + vor * 3.0, np.array([x, y + hoch * 0.88, z]) - vor * 0.5, oben], 1.7 * r, 1.2 * r, ("terra_gruen", "moosblock", "gruenbeton"))
    k = math.radians(kopf)
    n = np.array([0.0, 1.0, 0.0]) * math.cos(k) + vor * math.sin(k)
    u, w = _ebene(n)
    m = oben - n * 3.5 * r
    knauf(b, m, n, 4.0 * r, 4.5 * r, lambda q, w_: np.where(w_ < 0.3, NUMMER["terra_gruen"], NUMMER["moosblock"]).astype(np.uint16))
    knauf(b, m, -n, 4.0 * r, 4.5 * r, lambda q, w_: np.where(w_ < 0.3, NUMMER["terra_gruen"], NUMMER["moosblock"]).astype(np.uint16))
    for i in range(11):
        a = 2 * math.pi * i / 11
        d = _n(u * math.cos(a) + w * math.sin(a) + n * 0.45)
        q = np.cross(n, d)
        for s in (-1, 0, 1):                                                                      # drei Zacken je Trichter
            d2 = _n(d + _n(q) * s * 0.22)
            blatt(b, oben + d * 1.5, d2, np.cross(n, d2), 14.5 * r, lambda t: r * (0.7 + 2.1 * math.sin(math.pi * min(1, t * 0.9 + 0.05))), lambda t: 24 * t, verlauf(("blaubeton", "blaubeton", "blauwolle", "hellblau", "hellblauwolle"), None), falte=0.2)
    for i in range(26):
        a = b.wuerfel.uniform(0, 2 * math.pi)
        q = b.wuerfel.uniform(0, 0.55)
        d = _n(n + (u * math.cos(a) + w * math.sin(a)) * q)
        b.rundstab(oben, oben + d * b.wuerfel.uniform(5, 8) * r, 0.5, "violettwolle" if i % 3 else "magentawolle")
    return oben, n


def pusteblume(b: Buehne, x, z, hoch, r=13.0, y=0.0, biegung=(0, 0)):
    """Eine Pusteblume: eine Kugel aus hunderten Schirmchen."""
    oben = np.array([x + biegung[0], y + hoch, z + biegung[1]], float)
    stiel(b, [(x, y - 3, z), (x + biegung[0] * 0.2, y + hoch * 0.5, z + biegung[1] * 0.2), oben], 1.7, 1.2, ("rosawolle", "terra_limette", "limettenbeton"))
    b.form(oben - 4, oben + 4, lambda px, py, pz: [(np.sqrt((px - oben[0]) ** 2 + (py - oben[1]) ** 2 + (pz - oben[2]) ** 2) <= 2.9, "terra_weiss")])
    zahl = 130
    for i in range(zahl):
        h = 1 - 2 * (i + 0.5) / zahl
        a = i * 2.399963
        q = math.sqrt(1 - h * h)
        d = np.array([math.cos(a) * q, h, math.sin(a) * q])
        if d[1] < -0.9:
            continue
        for t in np.arange(3, r - 2.5, 0.7):
            b.block(*np.round(oben + d * t), "pilzstiel" if t < 5 else "glas_weiss", True)
        m = oben + d * (r - 1)
        u, w = _ebene(d)
        b.block(*np.round(m), "weisswolle")
        for k in range(6):
            g = k * math.pi / 3
            e = m + (u * math.cos(g) + w * math.sin(g)) * 1.5 + d * 0.9
            b.block(*np.round(e), "glas_weiss" if k % 2 else "schnee", True)
    return oben


def klee(b: Buehne, x, z, hoch, r, dreh=0.0, neig=8.0, y=0.0):
    """Ein Kleeblatt auf seinem Stängel: drei Herzen mit heller Zeichnung – eine Plattform, auf der man stehen kann."""
    stiel(b, [(x, y - 2, z), (x + 1.0, y + hoch * 0.5, z + 0.6), (x, y + hoch, z)], 1.25, 0.9, ("terra_limette", "limettenbeton"))
    h = y + hoch
    for i in range(3):
        g = math.radians(dreh + 120 * i)
        mx, mz = x + math.cos(g) * r * 0.98, z + math.sin(g) * r * 0.98
        dx, dz = b.x - mx, b.z - mz
        u = (dx * math.cos(g) + dz * math.sin(g)) / r                                              # −1 innen … 1 außen
        w = (-dx * math.sin(g) + dz * math.cos(g)) / r
        herz = (np.hypot(u - 0.10, w * 0.98) < 0.96) & (np.hypot(u - 1.08, w * 1.5) > 0.34) & (np.abs(w) < (u + 1.12) * 0.95)
        zeich = herz & (np.abs(u - 0.18 + 0.75 * np.abs(w)) < 0.13)
        ader = herz & (np.abs(w) < 0.05)
        hh = np.round(h + 0.5 - neig / 60.0 * r * (u + 1) * 0.5 + np.abs(w) * 1.4).astype(int)
        for lage in range(int(hh.min()), int(hh.max()) + 1):
            m = herz & (hh == lage)
            b.flach(m, lage, "moosblock")
            b.flach(m & (b.zufall < 0.35), lage, "gruenbeton")
            b.flach(m & zeich, lage, "limettenwolle")
            b.flach(m & ader, lage, "limettenbeton")
            b.flach(m & (b.zufall > 0.5), lage - 1, "gruenbeton")


def tautropfen(b: Buehne, x, y, z, r):
    """Ein Tautropfen: eine Kugel aus Glas, in der sich der Himmel spiegelt; man kann hindurchgehen."""
    def fn(px, py, pz):
        d = np.sqrt((px - x) ** 2 + ((py - y) / 0.90) ** 2 + (pz - z) ** 2)
        hell = np.sqrt((px - x + r * 0.42) ** 2 + (py - y - r * 0.50) ** 2 + (pz - z - r * 0.42) ** 2) < r * 0.34
        sichel = (py < y - r * 0.35) & (d > r - 1.2)
        schale = (d <= r) & (d > r - 1.15)
        return [(d <= r - 1.15, "luft"), (schale, "glas_tau"), (schale & sichel, "glas_hellblau"), (schale & hell, "glas_weiss"), ((d <= r) & (d > r - 1.15) & (np.sqrt((px - x + r * 0.5) ** 2 + (py - y - r * 0.6) ** 2 + (pz - z - r * 0.5) ** 2) < 1.4), "seelaterne")]
    b.form((x - r - 1, y - r - 1, z - r - 1), (x + r + 1, y + r + 1, z + r + 1), fn)


def glocke(b: Buehne, m, r, tief, farben=("violettbeton", "violettwolle", "amethyst", "blauwolle")):
    """Eine hängende Blütenglocke; ``m`` ist ihr oberes Ende. Innen leuchtet der Stempel."""
    nr = [NUMMER[q] for q in farben]
    v, x, y, z = b.fenster((m[0] - r * 1.5 - 1, m[1] - tief * 1.25, m[2] - r * 1.5 - 1), (m[0] + r * 1.5 + 1, m[1] + 2, m[2] + r * 1.5 + 1))
    u = (m[1] - y) / tief
    q, a = np.hypot(x - m[0], z - m[2]), np.arctan2(z - m[2], x - m[0])
    zipfel = 0.98 + 0.17 * np.cos(a * 5)
    uu = np.clip(u, 0, 1.2)
    rr = r * np.interp(uu, (0.0, 0.05, 0.14, 0.30, 0.55, 0.75, 0.90, 1.0, 1.15), (0.30, 0.52, 0.74, 0.82, 0.78, 0.84, 1.02, 1.22, 1.46))
    voll = (u >= 0) & (u <= zipfel) & (np.abs(q - rr) < 0.80) | ((u >= 0) & (u < 0.08) & (q < rr))
    w = b.wuerfel.random(v.shape)
    strich = np.abs(np.sin(a * 2.5)) < 0.13
    f = np.where(strich & (u < 0.94), nr[3], np.where(u + (w - 0.5) * 0.10 < 0.34, nr[0], np.where(u + (w - 0.5) * 0.10 < 0.80, nr[1], nr[2])))
    v[voll] = f[voll].astype(np.uint16)
    b.rundstab((m[0], m[1] - 1, m[2]), (m[0], m[1] - tief * 0.86, m[2]), 0.6, "glas_gelb")
    for i in range(4):
        b.block(round(m[0] + (i - 1.5) * 0.7), round(m[1] - tief * 0.90), round(m[2]), "ocker_y")
    knauf(b, (m[0], m[1] + 0.5, m[2]), (0, 1, 0), r * 0.42, 2.0, lambda q_, w_: np.full(q_.shape, NUMMER["gruenbeton"], np.uint16))


def glockenblume(b: Buehne):
    """Die große Glockenblume im Norden: ihr Bogen reicht bis über den Kampfplatz, am Ende der Haken für die Puppe."""
    hx, hy, hz = HAKEN
    weg = [(5, -3, -62), (6, 22, -63), (4, 46, -56), (1, 60, -40), (0, 58, -26), (hx, hy + 11, hz), ]
    fein = stiel(b, weg, 3.0, 1.1, ("terra_gruen", "gruenbeton", "terra_limette", "limettenbeton"))
    for i, (seite, r, tief) in enumerate(((1, 5.5, 12), (-1, 6.5, 14), (1, 7.0, 15), (-1, 6.0, 13), (1, 5.0, 11))):
        q = fein[len(fein) * (38 + 11 * i) // 100]
        e = np.array([q[0] + seite * (9 + 2 * (i % 2)), q[1] - 1.5, q[2] + 1.0])
        m = (q + e) / 2 + np.array([0, 2.5, 0])
        stiel(b, [q, m, e], 1.0, 0.7, ("limettenbeton", "terra_limette"))
        glocke(b, e, r, tief)
    for i, (h, seite) in enumerate(((10, 1), (18, -1), (27, 1))):                                  # schmale Blätter am Stiel
        q = fein[int(len(fein) * h / 110)]
        blatt(b, q, (seite * 0.8, 0.75, 0.3), (0.2, 0.1, 1.0), 26 - i * 4, lambda t: 3.6 * math.sin(math.pi * min(1, t * 0.95 + 0.05)) ** 0.8, lambda t: 70 * t ** 1.4, verlauf(GRUEN[2][0], "limettenwolle"), falte=0.25)
    # ein fester Ring am Ende, daran hängt der Seidenfaden
    b.rundstab((hx, hy + 11, hz), (hx, hy + 6, hz), 1.0, "limettenbeton")


def boden(b: Buehne):
    r, h1, h2 = b.r, b.rauschen(7.0, 3), b.rauschen(3.0, 4)
    hoch = np.clip((r - KAMPF - 2) / 26.0, 0, 1) ** 1.3 * (4 + 9 * b.rauschen(11.0, 8)) + np.where(r > KAMPF, (h1 - 0.5) * 4 * np.clip((r - KAMPF) / 10, 0, 1), 0)
    hoch = np.clip(np.round(hoch), 0, 14).astype(int)
    b.hoch = hoch
    for lage in range(-4, 15):
        b.flach((r < 133) & (hoch >= lage), lage, "erde")
    oben = [(hoch == lage) & (r < 133) for lage in range(0, 15)]
    for lage, m in enumerate(oben):
        b.misch(m, lage, [("moosblock", 0.52), ("gras", 0.0), ("gruenwolle", 0.10), ("wurzelerde", 0.20), ("podsol", 0.10), ("grobe_erde", 0.08)])
        b.flach(m & (h2 > 0.62), lage, "wurzelerde")
        b.flach(m & (h2 > 0.66) & (b.zufall < 0.5), lage, "podsol")
        b.flach(m & (h1 > 0.60) & (h2 < 0.55), lage, "moosblock")
        b.flach(m & (h1 < 0.36) & (b.zufall < 0.7), lage, "podsol")
        b.flach(m & (h1 < 0.33) & (b.zufall < 0.25), lage, "schlammziegel")


def kiesel(b: Buehne, x, z, r, was=("stein", "andesit", "moosstein")):
    nr = [NUMMER[q] for q in was]
    v, px, py, pz = b.fenster((x - r - 1, -2, z - r - 1), (x + r + 1, r + 1, z + r + 1))
    d = np.sqrt(((px - x) / 1.15) ** 2 + ((py + r * 0.25) / 0.72) ** 2 + (pz - z) ** 2)
    w = b.wuerfel.random(v.shape)
    m = d <= r
    v[m] = np.select([(py > r * 0.35) & (w < 0.45), w < 0.3], [nr[2], nr[1]], nr[0])[m].astype(np.uint16)


def muenze(b: Buehne, x, z, r=11.0, hin=0.0, lehnt=16.0):
    """Eine verlorene Goldmünze, halb im Boden, ein wenig schräg; darauf eine Krone."""
    g, l_ = math.radians(hin), math.radians(lehnt)
    vor = np.array([math.cos(g), 0.0, math.sin(g)])
    n = vor * math.cos(l_) + np.array([0, 1.0, 0]) * math.sin(l_)
    u = np.array([-math.sin(g), 0.0, math.cos(g)])
    w = np.cross(u, n)
    w = w if w[1] > 0 else -w
    m = np.array([x, r * 0.50, z])
    v, px, py, pz = b.fenster(m - r - 3, m + r + 3)
    q = np.stack([px - m[0], py - m[1], pz - m[2]], -1)
    a, h, t = q @ u, q @ w, q @ n
    d = np.hypot(a, h)
    voll = (d <= r) & (np.abs(t) <= 1.5)
    rand = (d <= r) & (d > r - 1.7) & (np.abs(t) <= 2.3)
    kr = (np.abs(a) < 5.2) & (h > -3.6) & (h < np.where(np.abs(a) > 3.6, 3.6, np.where(np.abs(a) < 1.2, 4.4, np.where(np.abs(np.abs(a) - 2.4) < 0.9, 0.6, 2.2)))) & (np.abs(t) <= 2.3)
    perl = (np.abs(d - (r - 3.1)) < 0.55) & (np.abs(t) <= 1.5) & (np.sin(np.arctan2(h, a) * 15) > 0.2)
    v[voll] = NUMMER["gold"]
    v[voll & (b.wuerfel.random(v.shape) < 0.22)] = NUMMER["rohgold"]
    v[perl] = NUMMER["rohgold"]
    v[rand] = NUMMER["gold"]
    v[kr] = NUMMER["gelbbeton"]
    v[kr & (h < -2.0)] = NUMMER["wabe"]


def ring(b: Buehne, x, z, r=10.0, hin=0.0):
    """Ein Goldring mit einem Rubin, halb im Boden: ein Tor."""
    g = math.radians(hin)
    u = np.array([-math.sin(g), 0.0, math.cos(g)])
    n = np.array([math.cos(g), 0.0, math.sin(g)])
    m = np.array([x, r * 0.52, z])
    v, px, py, pz = b.fenster(m - r - 3, m + np.array([r + 3, r + 9, r + 3]))
    q = np.stack([px - m[0], py - m[1], pz - m[2]], -1)
    a, h, t = q @ u, q[..., 1], q @ n
    d = np.hypot(a, h)
    reif = (np.hypot((d - r) / 1.25, t / 2.4) <= 1.0)
    v[reif] = NUMMER["gold"]
    v[reif & (np.abs(t) < 0.6) & (np.sin(np.arctan2(h, a) * 14) > 0.3)] = NUMMER["rohgold"]
    fass = (np.abs(a) + np.abs(t) * 1.1 < 4.4) & (h > r - 0.6) & (h < r + 1.8)
    stein = (np.abs(a) + np.abs(t) * 1.1 < 3.9 - np.clip(h - (r + 3.6), 0, 9) * 1.2) & (h >= r + 1.4) & (h < r + 6.4)
    v[fass] = NUMMER["gold"]
    v[stein] = NUMMER["redstein"]
    v[stein & (a + t > 1.2)] = NUMMER["rotbeton"]
    v[stein & (h > r + 4.4)] = NUMMER["rosabeton"]


def helm(b: Buehne, x, z, r=10.0, hin=0.0):
    """Ein Ritterhelm, umgekippt: die Halsöffnung zeigt nach ``hin`` – eine Höhle mit Lichtschlitzen."""
    g = math.radians(hin)
    vor = np.array([math.cos(g), 0.0, math.sin(g)])
    u = np.array([-vor[2], 0.0, vor[0]])
    m = np.array([x, r * 0.60, z])
    v, px, py, pz = b.fenster(m - r * 1.7 - 2, m + r * 1.7 + 2)
    q = np.stack([px - m[0], py - m[1], pz - m[2]], -1)
    t, a, h = q @ vor, q @ u, q[..., 1]                                                           # t: zur Halsöffnung hin
    weit = np.where(t < 0, 1.0, 1.0 + np.clip(t / r, 0, 1.4) * 0.10)
    d = np.sqrt((np.minimum(t, 0) / 1.15) ** 2 + (a / weit) ** 2 + (h / weit) ** 2)
    laenge = t <= r * 1.05
    schale = (d <= r) & (d > r - 1.7) & laenge
    innen = (d <= r - 1.7) & (t <= r * 1.05 + 1) & (py > 0)
    w = b.wuerfel.random(v.shape)
    v[innen] = 0
    v[schale] = np.where(w[schale] < 0.20, NUMMER["graubeton"], NUMMER["eisen"])
    v[schale & (w < 0.06)] = NUMMER["moosblock"]
    kamm = (np.abs(a) < 1.3) & (np.hypot(np.minimum(t, 0) / 1.15, h) <= r + 2.0) & (np.hypot(np.minimum(t, 0) / 1.15, h) > r - 0.5) & laenge & (h > -2)
    v[kamm] = NUMMER["gold"]
    saum = (d <= r + 1.0) & (d > r - 1.7) & (t > r * 1.05 - 2.0) & laenge
    v[saum] = NUMMER["gold"]
    # Sehschlitz und Atemlöcher: oben auf der umgekippten Seite
    schlitz = (d > r - 2.2) & (d <= r + 1) & (np.abs(t + r * 0.40) < 1.1) & (np.abs(a) > 1.5) & (np.abs(a) < r * 0.80) & (h > 0)
    v[schlitz] = 0
    for i in range(5):
        for s in (1, -1):
            loch = (np.abs(t - r * 0.05 - (i % 2) * 2.2) < 0.7) & (np.abs(a - s * (2.6 + i * 1.3)) < 0.6) & (h > 0) & (d > r - 2.2)
            v[loch] = 0


def eichel(b: Buehne, m, n, r=5.0):
    """Eine Eichel, die jemand verloren hat: ein Eichhörnchen vermutlich."""
    m, n = np.asarray(m, float), _n(n)
    v, px, py, pz = b.fenster(m - r * 2.2 - 2, m + r * 2.2 + 2)
    q = np.stack([px - m[0], py - m[1], pz - m[2]], -1)
    h = q @ n
    d = np.sqrt(np.maximum((q ** 2).sum(-1) - h ** 2, 0))
    w = b.wuerfel.random(v.shape)
    nuss = np.hypot(d / r, np.maximum(h, 0) / (r * 1.45)) <= 1
    spitze = (h > r * 1.35) & (h < r * 1.75) & (d < 0.9)
    hut = (np.hypot(d / (r * 1.16), np.minimum(h - 1.0, 0) / (r * 0.80)) <= 1) & (h < 1.6)
    stiel_ = (h < -r * 0.6) & (h > -r * 1.30) & (d < 1.1)
    v[nuss] = np.where(np.sin(np.arctan2(q[..., 1], q[..., 0]) * 9)[nuss] > 0.8, NUMMER["fichtenstamm"], NUMMER["wabe"])
    v[nuss & (w < 0.16)] = NUMMER["fichtenstamm"]
    v[spitze] = NUMMER["fichte"]
    v[hut] = np.where(w[hut] < 0.4, NUMMER["podsol"], np.where(w[hut] < 0.7, NUMMER["fichte"], NUMMER["grobe_erde"]))
    v[stiel_] = NUMMER["eichstamm"]


def zweige(b: Buehne):
    """Ein abgebrochener Zweig und Kiefernnadeln: Stämme und Stangen aus der Sicht einer Ameise."""
    a, c = np.array([-34.0, 2.2, 22.0]), np.array([-12.0, 2.6, 37.0])
    b.rundstab(a, c, 2.6, "eichstamm", 2.1)
    b.rundstab((a + c) / 2, (a + c) / 2 + np.array([-5.0, 8.0, 8.0]), 1.5, "eichstamm", 0.7)
    b.rundstab(a + (c - a) * 0.8, a + (c - a) * 0.8 + np.array([9.0, 5.0, -2.0]), 1.2, "eichstamm", 0.6)
    for (x, z), g, l_ in ((polar(18, 150), 20, 19), (polar(29, 300), 100, 21), (polar(26, 30), 155, 18), (polar(9, 40), 60, 17), (polar(42, 128), 80, 20)):
        for s in (-7, 7):                                                                         # immer zwei, am Ende verbunden
            k = math.radians(g + s)
            b.rundstab((x, 1.0, z), (x + math.cos(k) * l_, 1.0 + abs(s) * 0.06, z + math.sin(k) * l_), 0.62, "fichtenstamm")
        b.rundstab((x, 1.0, z), (x - math.cos(math.radians(g)) * 2, 1.0, z - math.sin(math.radians(g)) * 2), 1.0, "fichte")


def blueten_am_boden(b: Buehne):
    """Herabgefallene Blütenblätter: bunte, leicht gewölbte Inseln."""
    w = b.wuerfel
    for i, (r, g, l_, fa) in enumerate(((16, 200, 15, "rosa"), (27, 120, 17, "weiss"), (33, 250, 16, "blau"), (24, 20, 14, "rot"), (40, 70, 16, "rosa"), (38, 300, 15, "weiss"), (43, 160, 15, "rot"), (12, 320, 12, "weiss"),
                                       (30, 345, 13, "blau"), (44, 215, 15, "gelb"), (38, 112, 13, "gelb"), (20, 65, 12, "blau"))):
        x, z = polar(r, g)
        a = w.uniform(0, 2 * math.pi)
        d = np.array([math.cos(a), 0.10, math.sin(a)])
        f = {"rosa": ("magentawolle", "rosabeton", "rosawolle", "rosawolle"), "weiss": ("quarz", "schnee", "schnee", "weisswolle"), "blau": ("blaubeton", "blauwolle", "hellblau", "hellblauwolle"),
             "rot": ("warzenblock", "rotbeton", "rotwolle", "rotwolle"), "gelb": ("wabe", "gelbbeton", "goldwolle", "goldwolle")}[fa]
        b_ = {"weiss": 2.9, "blau": 3.2}.get(fa, 5.2)
        blatt(b, (x, 1.0, z), d, (-d[2], 0, d[0]), l_, lambda t: b_ * math.sin(math.pi * min(1, t * 0.92 + 0.05)) ** 0.7, lambda t: 12 * t, verlauf(f, None), falte=0.20)


def gras(b: Buehne):
    w = b.wuerfel
    def hoehe(x, z):
        i, k = int(round(x)) + WEIT, int(round(z)) + WEIT
        return int(b.hoch[i, k]) if 0 <= i < 2 * WEIT and 0 <= k < 2 * WEIT else 0
    # der Wald aus Halmen ringsum: hinten hoch und dicht
    for r0, r1, zahl, h0, h1, br, arten in ((96, 126, 190, 58, 98, 4.2, (1, 3, 3)), (76, 96, 86, 42, 76, 3.8, (0, 1, 3)), (59, 76, 44, 22, 50, 3.2, (0, 0, 2, 1))):
        for i in range(zahl):
            g = (i + w.uniform(0.1, 0.9)) * 360.0 / zahl
            r = w.uniform(r0, r1)
            x, z = polar(r, g)
            wohin = g + w.uniform(-100, 100) if r < 96 else w.uniform(0, 360)                     # vorn neigen sie sich nach außen: Der Himmel bleibt frei
            halm(b, x, z, w.uniform(h0, h1), wohin, w.uniform(12, 92), br * w.uniform(0.75, 1.15), arten[int(w.integers(0, len(arten)))], hoehe(x, z), w.uniform(-45, 45))
    # einzelne Büschel am Rand des Platzes: Deckung
    for g, r, h, n in ((14, 45, 24, 70), (52, 46, 22, 60), (112, 44, 26, 60), (140, 30, 17, 72), (190, 46, 26, 66), (224, 40, 20, 64), (248, 47, 22, 80), (322, 30, 17, 70), (348, 47, 27, 66)):
        x, z = polar(r, g)
        merken(b, "grass", x, z, 2.4, h * 0.6)
        for k in range(4):
            a = g + (k - 1.5) * 62 + w.uniform(-15, 15)
            halm(b, x + math.cos(math.radians(a)) * 1.6, z + math.sin(math.radians(a)) * 1.6, h * (1 - 0.16 * (k % 3)), a, n + w.uniform(-12, 18), 1.9 - 0.2 * (k % 3), (0, 2, 0, 1)[k], 0, w.uniform(-25, 25))


def merken(b: Buehne, art: str, x: float, z: float, r: float, hoch: float):
    """Ein Ding, hinter dem man in Deckung geht und gegen das die Raupe rollt (für GiantMeadowPlan.java)."""
    if math.hypot(x, z) - r < KAMPF + 2:
        b.dinge.append((art, x, z, r, hoch))


def plan_schreiben(b: Buehne) -> str:
    """``GiantMeadowPlan.java``: was auf dem Kampfplatz steht."""
    from pathlib import Path
    ziel = Path(__file__).resolve().parents[2] / "src/main/java/io/github/sirschrolli/kingdomsatwar/arena/GiantMeadowPlan.java"
    z = ",\n".join(f'            new Thing(Kind.{a.upper()}, {x:.1f}, {zz:.1f}, {r:.1f}, {h:.1f})' for a, x, zz, r, h in b.dinge)
    ziel.write_text(f'''package io.github.sirschrolli.kingdomsatwar.arena;

import java.util.List;

/**
 * Was auf der Riesenwiese steht und liegt (von der Mitte des Platzes aus, in Blöcken): Dahinter ist man vor dem Flügelsturm sicher, und daran rollt sich die Raupe den Kopf wund.
 *
 * <p>ERZEUGT von tools/schoepfung/riesenwiese.py – nicht von Hand ändern.
 */
public final class GiantMeadowPlan {{
    public enum Kind {{
        /** Ein Ritterhelm, eine Goldmünze, ein Ring, eine Eichel, ein Kiesel: hart, groß und im Weg. */
        HELMET, COIN, RING, ACORN, PEBBLE,
        /** Kleeblatt auf seinem Stängel, ein Büschel Gras: Sie geben nach. */
        CLOVER, GRASS,
        /** Ein Tautropfen: Wer hineinläuft, wird erfrischt. */
        DEW;

        /** Hält es eine rollende Riesenraupe auf? */
        public boolean hard() {{
            return this.ordinal() <= PEBBLE.ordinal();
        }}
    }}

    /** Ein Ding: wo es steht, wie weit (Halbmesser) und wie hoch es ist. */
    public record Thing(Kind kind, double x, double z, double radius, double height) {{}}

    /** Hier oben (von der Mitte aus) hängt der Seidenfaden der Puppe an der Glockenblume. */
    public static final double HOOK_X = {HAKEN[0]:.1f};
    public static final double HOOK_Y = {HAKEN[1] + 6:.1f};
    public static final double HOOK_Z = {HAKEN[2]:.1f};

    public static final List<Thing> THINGS = List.of(
{z});

    private GiantMeadowPlan() {{}}
}}
''')
    return f"{ziel.name}: {len(b.dinge)} Dinge"


def bauen() -> Buehne:
    b = Buehne("riesenwiese", 12)
    b.dinge = []
    boden(b)
    gras(b)
    hin = lambda g: g + 180                                                                       # noqa: E731  (die Blüten sehen zur Mitte)
    for g, r, h, k, gr in ((236, 59, 33, 84, 1.0), (304, 62, 45, 92, 1.15), (152, 60, 36, 84, 1.0), (24, 62, 31, 82, 0.95), (98, 70, 48, 88, 1.1), (270, 92, 76, 96, 1.35), (200, 88, 66, 92, 1.2), (340, 90, 70, 94, 1.25)):
        x, z = polar(r, g)
        margerite(b, x, z, h, hin(g), k, gr, max(0, b.hoch[int(x) + WEIT, int(z) + WEIT] - 1))
    for g, r, h, k, gr in ((213, 62, 27, 64, 0.95), (333, 60, 32, 66, 0.95), (64, 62, 36, 62, 1.0), (126, 74, 46, 60, 1.1), (287, 80, 64, 70, 1.15)):
        x, z = polar(r, g)
        mohn(b, x, z, h, hin(g), k, gr, max(0, b.hoch[int(x) + WEIT, int(z) + WEIT] - 1))
    for g, r, h, k, gr in ((183, 58, 24, 66, 0.95), (4, 58, 24, 64, 0.9), (252, 72, 50, 78, 1.1), (44, 76, 50, 66, 1.15), (318, 80, 58, 76, 1.15), (140, 80, 54, 66, 1.1)):
        x, z = polar(r, g)
        kornblume(b, x, z, h, hin(g), k, gr, max(0, b.hoch[int(x) + WEIT, int(z) + WEIT] - 1))
    for g, r, h, gr in ((225, 72, 54, 13.0), (80, 62, 42, 12.0), (350, 74, 52, 12.0), (168, 76, 50, 12.0)):
        x, z = polar(r, g)
        pusteblume(b, x, z, h, gr, max(0, b.hoch[int(x) + WEIT, int(z) + WEIT] - 1), polar(-5, g))
    blueten_am_boden(b)
    for g, r, h, gr, dr in ((32, 41, 9, 7.0, 10), (40, 33, 5, 5.0, 60), (158, 42, 11, 7.5, 40), (150, 33, 6, 5.0, 0), (214, 43, 8, 6.5, 80), (58, 44, 7, 6.0, 30), (330, 42, 10, 6.5, 0), (262, 40, 7, 5.5, 20)):
        x, z = polar(r, g)
        klee(b, x, z, h, gr, dr)
        merken(b, "clover", x, z, 1.4, h)
    for g, r, gr in ((120, 22, 3.0), (232, 24, 3.6), (355, 20, 2.6), (84, 30, 2.4), (280, 34, 3.2), (185, 37, 4.6), (48, 24, 2.2), (308, 24, 2.4)):
        kiesel(b, *polar(r, g), gr)
        if gr >= 3.0:
            merken(b, "pebble", *polar(r, g), gr * 1.05, gr * 0.5)
    zweige(b)
    eichel(b, (*polar(27, 196)[:1], 4.6, polar(27, 196)[1]), (0.55, 0.10, 0.83), 4.6)
    helm(b, *polar(38, 2), 9.5, 192)
    muenze(b, *polar(39, 176), 11.0, 348, 15)
    ring(b, *polar(36, 308), 9.5, 118)
    merken(b, "acorn", *polar(27, 196), 5.2, 9.0)
    merken(b, "helmet", *polar(38, 2), 10.5, 15.0)
    for i in (-7.5, -2.5, 2.5, 7.5):                                                              # die Münze steht quer: eine Wand aus vier Kreisen
        g = math.radians(348)
        merken(b, "coin", polar(39, 176)[0] - math.sin(g) * i, polar(39, 176)[1] + math.cos(g) * i, 3.0, 16.0)
    for i in (-8.6, 8.6):                                                                         # der Ring ist ein Tor: nur seine beiden Füße sind im Weg
        g = math.radians(118)
        merken(b, "ring", polar(36, 308)[0] - math.sin(g) * i, polar(36, 308)[1] + math.cos(g) * i, 2.2, 12.0)
    glockenblume(b)
    for g, r, gr, y in ((60, 36, 5.0, None), (134, 41, 6.5, None), (204, 31, 4.2, None), (20, 47, 7.0, None), (246, 33, 5.2, None), (100, 47, 5.5, None)):
        x, z = polar(r, g)
        tautropfen(b, x, gr * 0.90 - 0.5 if y is None else y, z, gr)
        merken(b, "dew", x, z, gr, gr * 1.8)
    for (x, z), y, gr in ((polar(41, 32), 13.0, 2.9), (polar(42, 158), 15.4, 3.2)):                # kleine Tropfen auf dem Klee
        tautropfen(b, x + 3, y, z + 2, gr)
    return b


# (so ruft tools/schoepfung/__main__ beim Ausgeben auch den Plan für das Spiel ab)
NEBENBEI = plan_schreiben


BLICKE = {"spieler": ((0, 3.0, 40), (0, 20, -40)), "boden": ((-20, 2.6, 26), (30, 13, -24)), "halb": ((34, 46, 52), (0, 8, -14)), "oben": ((0.1, 108, 42), (0, 0, -4)), "helm": ((10, 4, 14), (44, 9, 0)),
          "muenze": ((-8, 4, 12), (-44, 9, -4)), "nord": ((16, 6, 14), (-4, 30, -50)), "sued": ((6, 4, -34), (-10, 20, 50))}


def licht() -> dict:
    from .blick import himmel_malen
    return dict(himmel=himmel_malen("#2f7fd8", "#cfeaf2", "#8fc07a", 0.0), nebel="#cfe6d8", nebel_von=80.0, nebel_bis=330.0, umgebung=(0.60, 0.68, 0.74), sonnenfarbe=(1.25, 1.12, 0.86), sonne=(-0.42, 0.78, 0.46))


if __name__ == "__main__":
    from PIL import Image
    import time
    t = time.time()
    b = bauen()
    print(b.zahl(), "Blöcke", round(time.time() - t, 1), "s")
    was = sys.argv[2:] or list(BLICKE)
    bilder = [b.sehen(*BLICKE[k], w=900, h=506, feld=72.0, **licht()) for k in was]
    sp = 1 if len(bilder) == 1 else 2
    aus = Image.new("RGB", (900 * sp, 506 * ((len(bilder) + sp - 1) // sp)))
    for i, im in enumerate(bilder):
        aus.paste(im, (i % sp * 900, i // sp * 506))
    aus.save(sys.argv[1], quality=90)
