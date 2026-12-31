"""
Die Spinnen (2.0, Teil 7): eine Bauweise für alle – Kopfbrust, Kiefer mit Klauen, Taster, Hinterleib, acht Beine aus Schenkel, Schiene und Fuß – und daraus viele Arten,
jede mit eigenem Körper, eigenem Muster und eigener Größe.

    python3 spinne.py schau AUS.jpg [ART…]           von vorn, von hinten, von oben
    python3 spinne.py nah AUS.jpg [ART…]             das Gesicht

Gebaut wird mit ausgestreckten Beinen (sie zeigen gerade zur Seite: so liegen die Würfel sauber längs am Bein). Wie sie stehen, rechnet {@link #stelle} aus: Der Fuß steht auf
seinem Platz, das Knie ragt nach oben. Dieselbe Rechnung macht das Spiel in jedem Bild (client/beast/SpiderLegs), nur dass die Füße dort wirklich auf den Blöcken stehen.

Maße in Bildpunkten (16 = 1 Block): x links, y oben, z vorn.
"""
from __future__ import annotations

import math
import random
import sys
from dataclasses import dataclass, replace
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import EINS, Haltung  # noqa: E402
from formen import (V, Sdf, _v, drehkoerper, ei, flecken, gedreht, kapsel, kasten, kristall, kugel, ohne, rau, rauschen, schnitt, stoff, strang, ueber, unter, vereint, weich, wo)  # noqa: E402, F401
from gestalt import Wesen  # noqa: E402

ARTEN: dict[str, tuple] = {}
TAU = 2 * math.pi
SEITEN = ((1, "l"), (-1, "r"))
OBEN = np.array([0.0, 1.0, 0.0])


def art(name: str, titel: str):
    def f(g):
        ARTEN[name] = (g, titel)
        return g
    return f


@dataclass(frozen=True)
class Bein:
    """Ein Bein der linken Seite; rechts steht es gespiegelt."""
    huefte: tuple                                   # wo es am Leib sitzt
    winkel: float                                   # wohin der Fuß steht: 0 vorn, 90 zur Seite, 180 hinten
    weit: float                                     # so weit steht der Fuß von der Hüfte weg
    lang: tuple                                     # Schenkel, Schiene, Fuß
    dick: tuple                                     # Halbmesser an Hüfte, Knie, Fessel, Spitze
    lehnt: float = 20.0                             # so schräg steht der Fuß auf (Grad)

    def fuss(self) -> tuple:
        w = math.radians(self.winkel)
        return (self.huefte[0] + math.sin(w) * self.weit, 0.0, self.huefte[2] + math.cos(w) * self.weit)


# ------------------------------------------------------------------ Beine stellen (dieselbe Rechnung wie im Spiel)

def _n(v):
    return v / max(1e-9, float(np.linalg.norm(v)))


def beuge(h, t, lang, lehnt, streck=0.0, oben=OBEN, aussen=None, pol=1.0):
    """Hüfte h, Fuß t -> Knie, Fessel, Fußspitze und die Achse, um die es sich beugt."""
    a, b, c = lang
    v = t - h
    d = v - oben * float(v @ oben)
    if np.linalg.norm(d) < 1e-3:
        d = aussen if aussen is not None else np.array([1.0, 0, 0])
    d = _n(d)
    w = math.radians(lehnt)
    grade = _n(v)
    m = _n((-oben * math.cos(w) + d * math.sin(w)) * (1 - streck) + grade * streck)
    for _ in range(8):
        k = t - m * c - h
        l = float(np.linalg.norm(k))
        if l <= (a + b) * 0.985:
            break
        m = _n(m * 0.72 + grade * 0.28)                                             # reicht es nicht, streckt sich das Bein
    kn = _n(k)
    l = min(max(l, abs(a - b) + 0.05), (a + b) * 0.9995)
    p = oben * pol + d * (1 - pol)                                                  # das Knie: nach oben (Spinnen) oder nach außen (Echsen)
    p = p - kn * float(p @ kn)
    if np.linalg.norm(p) < 0.05:
        p = -d + kn * float(d @ kn)
    p = _n(p)
    x = (a * a - b * b + l * l) / (2 * l)
    y = math.sqrt(max(0.0, a * a - x * x))
    knie = h + kn * x + p * y
    fessel = h + kn * l
    return knie, fessel, fessel + m * c, _n(np.cross(d, oben))


def _achsen(e, quer, s):
    """Die Drehung, die ein ausgestrecktes Beinstück in die Richtung e legt (Oberseite oben)."""
    x, z = e * s, quer * s
    z = _n(z - x * float(z @ x))
    return np.stack([x, np.cross(z, x), z], axis=1)


def stelle(h: Haltung, orte: dict | None = None, streck: dict | None = None) -> None:
    """Stellt alle Beine: {@code orte}: Bein -> Ort der Fußspitze (sonst der Ruheplatz), {@code streck}: Bein -> wie gestreckt."""
    lagen = {}
    fuehler = h.w.info.get("fuehler", ())
    for k, (hu, lang, fuss, lehnt) in h.w.info["spinne"].items():
        s = 1 if k[0] == "l" else -1
        eltern = h.w.knochen["o_" + k].eltern                                       # (Echsen: Die Hinterbeine sitzen an der Hüfte)
        if eltern not in lagen:
            lagen[eltern] = h.lage(eltern)
        m, t = lagen[eltern]
        # der gedachte Knochen des Fußplatzes: wie frei das Bein ist (Größe x), wohin es dann will (Versatz), wie gestreckt es ist (Größe y)
        gr = h.s.get("f_" + k, np.ones(3))
        frei = 1.0 if k in fuehler else min(1.0, max(0.0, 1.0 - float(gr[0])))
        ziel = np.array((orte or {}).get(k, fuss), float) * (1 - frei) + (np.array(fuss, float) + h.o.get("f_" + k, 0.0)) * frei
        oben = OBEN * (1 - frei) + m[:, 1] / np.linalg.norm(m[:, 1]) * frei
        oben = m[:, 1] if np.linalg.norm(oben) < 0.1 else _n(oben)
        hw = m @ np.array(hu, float) + t
        knie, fessel, spitze, quer = beuge(hw, ziel, lang, lehnt, (streck or {}).get(k, 1.0 - float(gr[1])), oben, np.array([s, 0, 0.0]), h.w.info.get("pol", 1.0))
        ro, rm, ru = _achsen(_n(knie - hw), quer, s), _achsen(_n(fessel - knie), quer, s), _achsen(_n(spitze - fessel), quer, s)
        h.r["o_" + k], h.r["m_" + k], h.r["u_" + k] = m.T @ ro, ro.T @ rm, rm.T @ ru
        h.fehlt = max(h.fehlt, float(np.linalg.norm(spitze - ziel)))


# ------------------------------------------------------------------ Bauen

class Bau:
    """Sammelt die Knochen einer Spinne."""

    def __init__(self, name: str, hoehe: float, beine, fein=0.5, weit=36, **info):
        self.w = Wesen(name, weit=weit, fein=fein, verborgen=[], einzeln=[], spinne={}, **info)
        self.w.info["feiner"] = {n: 2 for n in ("leib", "kiefer_l", "kiefer_r", "klaue_l", "klaue_r", "taster_l", "taster_r", "tasterspitze_l", "tasterspitze_r")}
        self.beine, self.hoehe = list(beine), hoehe
        self.leib = self.w.k("leib", None, (0, hoehe, 0))

    def k(self, name, eltern, um, schwingt=None):
        return self.w.k(name, eltern, um, schwingt)

    # --- Kiefer, Klauen, Taster
    def kiefer(self, m, lang, r, s, klaue, neig=16.0, breit=0.55, klauen=1.0, gift=None, haar=None, saat=0):
        """Zwei kräftige Grundglieder, darunter die gebogenen Klauen. {@code m}: Wurzel links."""
        x, y, z = m
        for v, n in SEITEN:
            sz = self.k("kiefer_" + n, "leib", (v * x, y, z))
            w = math.radians(neig)
            spitze = (v * (x + breit * 0.3), y - lang * math.cos(w), z + lang * math.sin(w))
            sz(weich(0.6, kapsel((v * x, y, z), tuple((a + b) / 2 for a, b in zip((v * x, y, z), spitze)), r * 0.92, r * 1.08), kapsel((v * x, y, z), spitze, r * 0.8, r * 0.78)), s)
            if haar is not None:
                buerste(sz, (v * x, y, z), spitze, r, 7, 0.9, haar, saat + (v > 0), hinten=False)
            kl = self.k("klaue_" + n, "kiefer_" + n, spitze)
            a = spitze
            g = klauen
            kl(strang([(a[0], a[1] + 0.2, a[2] - 0.1), (a[0] + v * 0.25 * g, a[1] - 0.9 * g, a[2] + 0.25 * g), (a[0] + v * 0.05 * g, a[1] - 1.9 * g, a[2] + 0.05 * g), (a[0] - v * 0.35 * g, a[1] - 2.7 * g, a[2] - 0.45 * g)],
                      0.52 * g ** 0.5, 0.16), klaue)
            if gift is not None:
                kl(ei((a[0] - v * 0.38 * g, a[1] - 3.05 * g, a[2] - 0.5 * g), (0.32, 0.48, 0.32)), gift, wichtig=2)

    def taster(self, m, glieder, r, s, spitze=None, haar=None, saat=0):
        """Die Taster neben den Kiefern: {@code glieder}: zwei Vektoren (links)."""
        for v, n in SEITEN:
            a = (v * m[0], m[1], m[2])
            b = (a[0] + v * glieder[0][0], a[1] + glieder[0][1], a[2] + glieder[0][2])
            c = (b[0] + v * glieder[1][0], b[1] + glieder[1][1], b[2] + glieder[1][2])
            eins = self.k("taster_" + n, "leib", a)
            eins(kapsel(a, b, r, r * 0.86), s)
            zwei = self.k("tasterspitze_" + n, "taster_" + n, b)
            zwei(kapsel(b, c, r * 0.84, r * 0.7), s if spitze is None else spitze)
            if haar is not None:
                buerste(eins, a, b, r, 5, 0.7, haar, saat + 3, hinten=False)
                buerste(zwei, b, c, r * 0.8, 6, 0.7, haar, saat + 5, hinten=False)

    # --- Beine
    def bein(self, stoffe, haar=None, haare=(6, 6, 4), haarlang=1.0, dornen=None, knick=1.15, tatze=None, saat=0, nur=None):
        """
        Alle Beine. {@code stoffe}(nr, glied) -> Stoff (glied 0 Schenkel, 1 Schiene, 2 Fuß), {@code haar}: Stoff der Haare, {@code dornen}: Stoff einzelner langer Borsten,
        {@code tatze}: Stoff der Fußspitze.
        """
        for nr, b in enumerate(self.beine, 1):
            if nur is not None and nr not in nur:
                continue
            for v, n in SEITEN:
                k = f"{n}{nr}"
                x, y, z = v * b.huefte[0], b.huefte[1], b.huefte[2]
                la, lb, lc = b.lang
                r0, r1, r2, r3 = b.dick
                o = self.k("o_" + k, "leib", (x, y, z))
                m = self.k("m_" + k, "o_" + k, (x + v * la, y, z))
                u = self.k("u_" + k, "m_" + k, (x + v * (la + lb), y, z))
                o(weich(0.5, kapsel((x, y, z), (x + v * la * 0.45, y, z), r0 * 0.95, r0 * 1.05), kapsel((x + v * la * 0.4, y, z), (x + v * la, y, z), r0 * 1.02, r1)), stoffe(nr, 0))
                m(weich(0.4, kapsel((x + v * la, y, z), (x + v * (la + lb * 0.16), y, z), r1 * knick, r1), kapsel((x + v * la, y, z), (x + v * (la + lb), y, z), r1, r2)), stoffe(nr, 1))
                xe = x + v * (la + lb)
                u(kapsel((xe, y, z), (xe + v * (lc - r3), y, z), r2, r3), stoffe(nr, 2))
                if tatze is not None:
                    u(kapsel((xe + v * lc * 0.80, y, z), (xe + v * (lc - r3), y, z), r3 * 1.45, r3 * 1.1), tatze)
                if haar is not None:
                    q = saat + nr * 17
                    beinhaar(self.w, "o_" + k, x + v * la * 0.05, x + v * la, y, z, r0, r1, haarlang, haare[0], haar, q)
                    beinhaar(self.w, "m_" + k, x + v * la, xe, y, z, r1, r2, haarlang, haare[1], haar, q + 5)
                    beinhaar(self.w, "u_" + k, xe, xe + v * lc * 0.92, y, z, r2, r3, haarlang * 0.7, haare[2], haar, q + 9)
                if dornen is not None:
                    rng = random.Random(saat + nr)
                    for i in range(3):
                        t = (i + 0.6) / 3.2
                        w = rng.uniform(-0.7, 0.7) + (0 if i % 2 else math.pi)
                        px = x + v * (la + lb * t)
                        m(kapsel((px, y + math.cos(w) * r1 * 0.8, z + math.sin(w) * r1 * 0.8), (px + v * 1.6, y + math.cos(w) * (r1 + 1.9), z + math.sin(w) * (r1 + 1.9)), 0.27, 0.16), dornen)
                fuss = b.fuss()
                self.k("f_" + k, None, (v * fuss[0], 0.0, fuss[2]))                 # sein Fußplatz (ohne Körper)
                self.w.info["spinne"][k] = ((x, y, z), b.lang, (v * fuss[0], 0.0, fuss[2]), b.lehnt)
                self.w.info["einzeln"] += ["o_" + k, "m_" + k, "u_" + k]
                lo, hi = min(x, x + v * (la + lb + lc)), max(x, x + v * (la + lb + lc))
                d = r0 + haarlang + 3.0
                for sz in (o, m, u):
                    sz.raum_hinweis = ((lo - d, y - d, z - d), (hi + d, y + d, z + d))


def buerste(sz, a, b, r, n: int, lang: float, s, saat=0, hinten=True, unten=0.45) -> None:
    """Kräftige Borsten ringsum an einem Glied von a nach b, die schräg zur Spitze hin abstehen."""
    rng = random.Random(saat * 7919 + 13)
    a, b = np.array(a, float), np.array(b, float)
    ax = _n(b - a)
    q = np.array([0, 0, 1.0]) if abs(ax[2]) < 0.8 else np.array([1.0, 0, 0])
    e1 = _n(np.cross(ax, q))
    e2 = np.cross(ax, e1)
    r = r if isinstance(r, tuple) else (r, r)
    for i in range(n):
        t = (i + rng.uniform(0.2, 0.8)) / n
        w = i * 2.399963 + rng.uniform(-0.4, 0.4)
        c = e1 * math.cos(w) + e2 * math.sin(w)
        rr = r[0] + (r[1] - r[0]) * t
        l = lang * rng.uniform(0.7, 1.25) * (unten if c[1] < -0.55 else 1.0)
        p = a + (b - a) * t + c * rr * 0.7
        e = a + (b - a) * t + c * (rr + l * 0.85) + ax * l * (0.9 if hinten else 0.5)
        sz(kapsel(tuple(p), tuple(e), 0.30, 0.18), s)


HAARFEIN = 0.25


def _strich(bild, a, b, farben, saum=0.0) -> None:
    """Ein Haar: ein Strich aus einzelnen Bildpunkten von a nach b (in Bildpunkten des Blatts), unten dunkel, an der Spitze hell."""
    n = max(1, int(math.ceil(max(abs(b[0] - a[0]), abs(b[1] - a[1])))))
    for i in range(n + 1):
        t = i / n
        x, y = int(round(a[0] + (b[0] - a[0]) * t)), int(round(a[1] + (b[1] - a[1]) * t))
        if 0 <= x < bild.shape[0] and 0 <= y < bild.shape[1]:
            bild[x, y] = (*farben[min(len(farben) - 1, int(t * len(farben)))], 255)


def _haarfarben(s) -> list:
    return [tuple(int(c) for c in s.leiter[i][:3]) for i in (3, 5, 6, 8)]


def beinhaar(w: Wesen, knochen: str, x0: float, x1: float, y: float, z: float, r0: float, r1: float, lang: float, dicht: float, s, saat=0, bis=0.6) -> None:
    """Feine Haare an einem ausgestreckten Beinstück: zwei gekreuzte Blätter durch seine Achse."""
    from gestalt import Flosse
    f = HAARFEIN
    v = 1 if x1 > x0 else -1
    l = abs(x1 - x0)
    far = _haarfarben(s)
    na = int(math.ceil((l + lang) / f))
    nb = int(math.ceil((max(r0, r1) + lang) / f)) * 2
    for achse, mitte_ in ((2, y), (1, z)):
        rng = random.Random(saat * 31 + achse)
        bild = np.zeros((na, nb, 4), np.uint8)
        for seite in (1, -1):
            for i in range(int(l * dicht)):
                t = rng.uniform(0.02, 0.97)
                r = r0 + (r1 - r0) * t
                h = lang * rng.uniform(0.45, 1.0)
                a = (t * l / f, nb / 2 + seite * (r - 0.3) / f)
                b = ((t * l + h * rng.uniform(0.35, 0.95)) / f, nb / 2 + seite * (r + h) / f)
                _strich(bild, a, b, far)
        if v < 0:
            bild = bild[::-1]
        w.info.setdefault("flossen", []).append(Flosse(knochen, achse, z if achse == 2 else y, x0 if v > 0 else x0 - na * f, mitte_ - nb / 2 * f, f, bild, bis))


def pelz(w: Wesen, knochen: str, m, r, lang: float, dicht: float, s, ebenen=((0, (-0.45, 0.0, 0.45)), (1, (-0.2, 0.35)), (2, (-0.7, -0.35, 0.0, 0.35, 0.7))), nach_hinten=0.8, saat=0, bis=0.6, unten=0.6) -> None:
    """Fell um einen eiförmigen Leib: Blätter quer durch ihn, an deren Rand feine Haare stehen (nach hinten gekämmt)."""
    from gestalt import Flosse
    f = HAARFEIN
    far = _haarfarben(s)
    m, r = np.array(m, float), np.array(r, float)
    for achse, lagen in ebenen:
        q = [i for i in range(3) if i != achse]
        for nr, e in enumerate(lagen):
            k = math.sqrt(max(0.0, 1 - e * e))
            ra, rb = r[q[0]] * k, r[q[1]] * k
            na, nb = (int(math.ceil((h + lang * 1.3) / f)) * 2 for h in (ra, rb))
            bild = np.zeros((na, nb, 4), np.uint8)
            rng = random.Random(saat * 101 + achse * 7 + nr)
            for i in range(int(math.pi * (ra + rb) * dicht)):
                w_ = rng.uniform(0, TAU)
                n = np.array([math.cos(w_) / ra, math.sin(w_) / rb])
                n /= np.linalg.norm(n)
                p = np.array([math.cos(w_) * ra, math.sin(w_) * rb])
                l = lang * rng.uniform(0.45, 1.0)
                weg = n.copy()
                if q[1] == 2:                                                       # das Blatt läuft längs: Die Haare liegen nach hinten
                    weg += np.array([0.0, -nach_hinten])
                if q[0] == 1 and p[0] < 0 or q[1] == 1 and p[1] < 0:
                    l *= unten
                weg /= np.linalg.norm(weg)
                a, b = p - n * 0.35, p + weg * l
                _strich(bild, (na / 2 + a[0] / f, nb / 2 + a[1] / f), (na / 2 + b[0] / f, nb / 2 + b[1] / f), far)
            w.info.setdefault("flossen", []).append(Flosse(knochen, achse, float(m[achse] + e * r[achse]), float(m[q[0]] - na / 2 * f), float(m[q[1]] - nb / 2 * f), f, bild, bis))


def augen(b: Bau, orte, glanz, blick=0.42) -> None:
    """Glänzende Knopfaugen: {@code orte}: (x, y, z, r) – x ≠ 0 kommt auf beide Seiten."""
    sz = b.leib
    weiss = stoff("#f4f6ff", dunkel=0.75, hell=1.0, eigen=0.32)
    rand = replace(glanz, schein=())
    for x, y, z, r in orte:
        for v in ((1, -1) if x else (1,)):
            aussen = v * x * 0.10
            if r <= 0.5:
                sz(kugel((v * x, y, z), r), glanz, wichtig=2)
                continue
            # nur die Mitte wirft im Dunkeln das Licht zurück, der Rand bleibt schwarz
            sz(kugel((v * x, y, z), r), rand, wichtig=2)
            sz(kugel((v * x + aussen, y - r * 0.12, z + r * 0.62), r * 0.52), glanz, wichtig=3)
            sz(kugel((v * x + r * 0.34, y + r * blick, z + r * 0.72), r * 0.26), weiss, wichtig=4)


def brut(b: Bau, m, r, n: int, farbe, dunkel, saat=0) -> None:
    """Die Jungen auf dem Rücken: kleine Kugeln mit Beinchen, dicht an dicht. Sie sitzen auf einem eigenen Knochen und können abspringen."""
    brut_in(b.k("brut", "hinterleib", m), m, r, n, farbe, dunkel, saat)


def brut_in(sz, m, r, n: int, farbe, dunkel, saat=0) -> None:
    rng = random.Random(saat)
    auge = stoff("#0b0a0e", glanz=1.0)
    for i in range(n):
        u = 1 - 0.95 * (i + 0.5) / n
        w = i * 2.399963
        q = math.sqrt(max(0.0, 1 - u * u))
        p = (m[0] + q * math.cos(w) * r[0], m[1] + u * r[1], m[2] + q * math.sin(w) * r[2])
        g = rng.uniform(0.78, 1.05)
        f = farbe if i % 3 else dunkel
        sz(ei(p, (g, g * 0.85, g * 1.1)), f)
        dreh = rng.uniform(0, TAU)
        sz(kugel((p[0] + math.cos(dreh) * g, p[1] + 0.15, p[2] + math.sin(dreh) * g), g * 0.62), f.mit(hell=-0.8))
        sz(kugel((p[0] + math.cos(dreh) * g * 1.5, p[1] + 0.35, p[2] + math.sin(dreh) * g * 1.5), 0.24), auge, wichtig=2)
        for j in range(5):
            a = dreh + (j - 2) * 0.62 + math.pi * (j % 2)
            sz(strang([p, (p[0] + math.cos(a) * g * 1.5, p[1] + 0.7, p[2] + math.sin(a) * g * 1.5), (p[0] + math.cos(a) * g * 2.1, p[1] - 0.3, p[2] + math.sin(a) * g * 2.1)], 0.22, 0.16), f.mit(hell=-0.6))


# ------------------------------------------------------------------ Muster

def winkelbaender(z0, zelle, breite, steil=0.8, weit=3.0):
    """Pfeilspitzen auf dem Hinterleib, die nach vorn zeigen."""
    return lambda p, n: (n[..., 1] > 0.1) & (np.abs(p[..., 0]) < weit) & (((p[..., 2] - z0 + np.abs(p[..., 0]) * steil) % zelle) < breite)


def quer(z0, zelle, breite, wellig=0.5):
    """Querbänder rings um den Hinterleib."""
    return lambda p, n: ((p[..., 2] - z0 + np.sin(p[..., 0] * 1.3) * wellig) % zelle) < breite


def mitte(breite, wellig=0.0, z=(-99, 99)):
    """Ein Streifen längs über den Rücken."""
    return lambda p, n: (np.abs(p[..., 0]) < breite + np.sin(p[..., 2] * 1.7) * wellig) & (n[..., 1] > 0.0) & (p[..., 2] > z[0]) & (p[..., 2] < z[1])


def ringe(hx, ab, breite, alle):
    """Ringe an den Beinen, gezählt von der Hüfte."""
    return lambda p, n: ((np.abs(p[..., 0]) - hx - ab) % alle) < breite


def fangnetz(w: Wesen, m, breit: float, hoch: float) -> None:
    """Ein gespanntes Netz quer vor ihr, auf einem eigenen, sonst verborgenen Knochen."""
    from gestalt import Flosse
    from seide import radnetz
    f = HAARFEIN
    w.k("netz", None, m)
    w.info["verborgen"].append("netz")
    n = 2 * int(round(breit / f / 2))
    blatt = radnetz(n, 15, 23, 0.0, 6)
    bild = blatt.bild()
    h = 2 * int(round(hoch / f / 2))
    bild = bild[(n - h) // 2:(n - h) // 2 + h] if h < n else bild
    aus = np.zeros((n, h, 4), np.uint8)
    da = bild[..., 3] > 92
    for x in range(n):
        for yy in range(h):
            if da[h - 1 - yy, x]:
                aus[x, yy] = (*bild[h - 1 - yy, x, :3], 255)
    w.info.setdefault("flossen", []).append(Flosse("netz", 2, m[2], m[0] - n * f / 2, m[1] - h * f / 2, f, aus, 0.6))


# ------------------------------------------------------------------ die Arten

KLAUE = stoff("#1c1014", dunkel=0.05, hell=0.9, glanz=0.9)
GIFT = stoff("#9fe04a", dunkel=0.45, hell=0.98, glanz=0.9, eigen=0.5)


def auge(schimmer="#7fd6a8", staerke=0.8):
    """Schwarz und nass glänzend; im Dunkeln wirft es das Licht in dieser Farbe zurück."""
    r, g, b = (int(schimmer[i:i + 2], 16) for i in (1, 3, 5))
    return stoff("#121016", dunkel=0.04, hell=0.85, glanz=1.0, schein=(r, g, b, staerke * 0.62))


@art("wald", "Wolfsspinne (Wald)")
def wolfsspinne() -> Wesen:
    """Braun und behaart, mit hellem Streifen über den Rücken; große Augen, die im Dunkeln schimmern; auf dem Hinterleib sitzt ihre Brut."""
    y = 7.4
    b = Bau("spinne_wald", y, [
        Bein((2.9, y - 0.3, 2.8), 33, 15.5, (9.0, 8.6, 7.4), (1.02, 0.90, 0.62, 0.34)),
        Bein((3.4, y - 0.4, 1.0), 68, 14.6, (8.4, 8.0, 6.8), (1.00, 0.86, 0.60, 0.34)),
        Bein((3.4, y - 0.4, -1.0), 108, 13.6, (7.8, 7.4, 6.4), (0.98, 0.84, 0.60, 0.34)),
        Bein((2.8, y - 0.3, -2.8), 146, 17.6, (10.0, 9.8, 8.6), (1.05, 0.92, 0.64, 0.34))])
    braun = stoff("#7a5534", dunkel=0.14, hell=0.88, korn=0.45, zelle=0.7)
    dunkel = stoff("#3a261a", dunkel=0.08, hell=0.74, korn=0.4, zelle=0.7)
    hell = stoff("#cba676", dunkel=0.26, hell=0.97, korn=0.4, zelle=0.7)
    haar = stoff("#a67c52", dunkel=0.2, hell=0.95)
    kb = weich(1.4, ei((0, y, -0.6), (3.7, 2.3, 4.0)), ei((0, y + 0.8, 2.6), (2.5, 2.1, 2.6)))
    streif = lambda p, n: (np.abs(np.abs(p[..., 0]) - 3.1) < 0.5) & (n[..., 1] > -0.1) & (p[..., 2] < 2.6)  # noqa: E731
    b.leib(kb, dunkel.mit(flecken=(wo(mitte(0.85, 0.12), hell), wo(streif, hell), wo(lambda p, n: n[..., 1] < -0.45, braun))))
    pelz(b.w, "leib", (0, y + 0.1, 0.2), (3.6, 2.3, 4.6), 0.9, 2.6, haar, ((0, (-0.5, 0.0, 0.5)), (1, (0.1,)), (2, (-0.55, -0.1))), saat=3)
    augen(b, [(1.05, y + 1.25, 4.95, 0.74), (1.85, y + 2.45, 3.25, 0.70), (0.50, y - 0.25, 5.05, 0.30), (1.55, y - 0.10, 4.75, 0.30)], auge())
    b.kiefer((1.05, y - 0.9, 4.0), 2.9, 1.0, braun, KLAUE, 18, gift=GIFT, saat=4)
    b.taster((2.2, y - 0.8, 3.5), ((0.7, 0.9, 2.7), (-0.2, -3.0, 1.5)), 0.62, braun, dunkel, None, 6)
    b.bein(lambda nr, g: braun.mit(flecken=(wo(ringe(3.0, 2.6, 1.3, 4.2), dunkel), wo(lambda p, n: (n[..., 1] > 0.8), braun.mit(hell=1.0)))) if g < 2 else dunkel, haar, (3.2, 3.2, 2.6), 1.15, saat=11)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.0))
    hl = weich(1.5, ei((0, y + 0.9, -9.6), (4.3, 3.6, 5.8)), ei((0, y + 0.6, -5.4), (2.6, 2.2, 2.4)))
    h(hl, braun.mit(flecken=(wo(mitte(0.75, 0.1, (-9.0, -4.0)), hell), wo(winkelbaender(-9.0, 2.0, 0.8, 0.9, 2.4), hell), wo(mitte(2.5, 0.35, (-14.6, -4.4)), dunkel), wo(lambda p, n: n[..., 1] < -0.4, hell.mit(hell=-0.8)))))
    pelz(b.w, "hinterleib", (0, y + 0.9, -9.6), (4.3, 3.6, 5.8), 1.1, 2.6, haar, saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.7, y + 0.2, -15.0), (v * 0.9, y - 0.1, -16.4), 0.55, 0.3), dunkel)
    brut(b, (0, y + 3.7, -9.2), (3.0, 1.2, 4.2), 15, stoff("#c39a68", dunkel=0.22, hell=0.95, korn=0.3), stoff("#8a6440", dunkel=0.16, hell=0.86, korn=0.3), 5)
    return b.w


def deckel(w) -> None:
    """Die beiden Deckel der Falltür: einer aus Sand (kaum zu sehen: nur sein Rand wirft einen feinen Schatten, hier und da ein Faden) und einer aus Erde und Moos."""
    form = [(0, 0.0), (8.3, 0.0), (8.7, 0.2), (8.0, 0.42), (0, 0.62)]
    t = w.k("tarnung", None, (0, 0.5, -7.5))
    w.info["verborgen"].append("tarnung")
    sandig = stoff("#d0c18e", dunkel=0.46, hell=0.94, korn=1.6, zelle=0.55)
    t(rau(drehkoerper((0, 0, 0), form, 0.08), 0.16, (1.4, 1.0, 1.4), 4), sandig.mit(flecken=(flecken(0.9, 0.80, sandig.mit(hell=0.9), 3), flecken(0.8, 0.82, sandig.mit(hell=-1.0), 8))))
    t(schnitt(drehkoerper((0, 0, 0), [(8.4, 0.0), (9.0, 0.0), (8.9, 0.25), (8.5, 0.25)], 0.08), lambda p: rauschen(p, 1.6, 5) - 0.24), stoff("#ddd2b0", dunkel=0.5, hell=1.0))
    t = w.k("moosdeckel", None, (0, 0.5, -7.5))
    w.info["verborgen"].append("moosdeckel")
    erde = stoff("#6b4b32", dunkel=0.16, hell=0.86, korn=1.0, zelle=0.9)
    moos = stoff("#6f8f3c", dunkel=0.22, hell=0.95, korn=0.9, zelle=0.8)
    t(rau(drehkoerper((0, 0, 0), form, 0.08), 0.25, (1.1, 1.1, 1.1), 9), erde.mit(flecken=(wo(lambda p, n: (n[..., 1] > 0.3) & (rauschen(p, 2.4, 6) > 0.30), moos),)))
    rng = random.Random(12)
    for i in range(34):
        a, r_ = rng.uniform(0, TAU), 7.8 * math.sqrt(rng.random())
        px, pz = math.cos(a) * r_, math.sin(a) * r_
        t(kapsel((px, 0.5, pz), (px + rng.uniform(-0.9, 0.9), rng.uniform(1.6, 3.2), pz + rng.uniform(-0.9, 0.9)), 0.34, 0.16), moos.mit(hell=rng.uniform(-0.6, 0.8)))


@art("wueste", "Vogelspinne (Wüste)")
def vogelspinne() -> Wesen:
    """Groß, dick bepelzt, sandfarben mit rostroten Knien. Sie wartet unter einem Deckel aus Sand."""
    y = 8.2
    b = Bau("spinne_wueste", y, [
        Bein((3.6, y - 0.4, 3.2), 28, 16.0, (9.6, 8.8, 7.8), (1.62, 1.50, 1.22, 0.80), 16),
        Bein((4.0, y - 0.5, 1.1), 64, 15.0, (9.0, 8.2, 7.2), (1.56, 1.45, 1.18, 0.80), 16),
        Bein((4.0, y - 0.5, -1.2), 108, 14.2, (8.6, 7.8, 7.0), (1.54, 1.42, 1.16, 0.80), 16),
        Bein((3.4, y - 0.4, -3.2), 148, 17.6, (10.0, 9.4, 8.6), (1.62, 1.50, 1.22, 0.80), 16)], weit=38)
    sand = stoff("#a9834f", dunkel=0.16, hell=0.94, korn=0.4, zelle=0.7)
    dunkel = stoff("#33241c", dunkel=0.06, hell=0.70, korn=0.4, zelle=0.7)
    rost = stoff("#d0602a", dunkel=0.18, hell=0.95, korn=0.35, zelle=0.7)
    haar = stoff("#d6b27c", dunkel=0.24, hell=0.98)
    rothaar = stoff("#b85a34", dunkel=0.2, hell=0.95)
    kb = weich(1.0, ei((0, y, -0.2), (4.3, 2.4, 4.8)), ei((0, y + 0.7, 2.6), (2.9, 2.0, 2.6)))
    strahl = lambda p, n: (np.cos(np.arctan2(p[..., 0], p[..., 2] + 0.6) * 8.0) > 0.62) & (np.hypot(p[..., 0], p[..., 2] + 0.6) > 1.2) & (n[..., 1] > 0.1)  # noqa: E731
    rand = lambda p, n: ((p[..., 0] / 4.3) ** 2 + ((p[..., 2] + 0.2) / 4.8) ** 2 > 0.74) & (p[..., 2] < 3.4) & (n[..., 1] > -0.2)  # noqa: E731
    b.leib(kb, sand.mit(flecken=(wo(rand, haar), wo(strahl, dunkel), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    for n in ("taster_l", "taster_r", "tasterspitze_l", "tasterspitze_r"):
        del b.w.info["feiner"][n]                                                    # (sie ist groß: Ihre Taster brauchen das nicht)
    b.leib(ei((0, y + 2.45, 3.3), (1.25, 0.75, 0.95)), dunkel)
    pelz(b.w, "leib", (0, y + 0.1, 0.2), (4.2, 2.3, 5.2), 1.2, 2.8, haar, ((0, (-0.6, 0.6)), (1, (0.05,)), (2, (-0.55, -0.1, 0.35))), saat=3)
    augen(b, [(0.52, y + 3.0, 3.95, 0.46), (0.98, y + 2.55, 3.75, 0.36), (0.85, y + 3.0, 3.05, 0.32)], auge("#ffb35a", 0.7))
    b.kiefer((1.35, y + 0.2, 4.2), 3.7, 1.42, sand, KLAUE, 44, 0.4, klauen=1.35, gift=GIFT, saat=4)
    for n in "lr":
        k = b.w.knochen["kiefer_" + n]
        beinhaar(b.w, "kiefer_" + n, float(k.um[0]), float(k.um[0]) + 0.01, float(k.um[1]) - 1.6, float(k.um[2]) + 1.4, 1.4, 1.4, 0.9, 0.0, haar, 5)
    b.taster((2.9, y - 0.5, 4.0), ((0.9, 1.0, 4.2), (-0.2, -4.0, 2.4)), 1.05, sand, dunkel, None, 6)
    b.bein(lambda nr, g: (dunkel if g != 1 else sand).mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0] - 0.4) < 2.3), rost), wo(ringe(3.6, 1.2, 0.8, 5.0), haar))),
           haar, (3.4, 3.6, 3.4), 1.55, tatze=dunkel, saat=21, knick=1.08)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.6))
    hl = weich(1.5, ei((0, y + 1.2, -10.6), (5.2, 4.3, 6.4)), ei((0, y + 0.6, -5.8), (2.6, 2.2, 2.4)))
    h(hl, dunkel.mit(flecken=(wo(lambda p, n: ((p[..., 0] / 2.6) ** 2 + ((p[..., 2] + 11.6) / 3.0) ** 2 < 1.0) & (n[..., 1] > 0.2), rost.mit(hell=-1.0)), flecken(1.2, 0.74, sand, 8))))
    pelz(b.w, "hinterleib", (0, y + 1.2, -10.6), (5.2, 4.3, 6.4), 1.75, 2.8, rothaar, ((0, (-0.7, -0.35, 0.0, 0.35, 0.7)), (1, (-0.3, 0.1, 0.5)), (2, (-0.8, -0.5, -0.2, 0.1, 0.4, 0.7))), saat=7)
    for v in (1, -1):
        h(strang([(v * 0.9, y + 0.6, -16.4), (v * 1.2, y + 0.7, -17.8), (v * 1.4, y + 1.2, -18.8)], 0.62, 0.3), dunkel)
    deckel(b.w)
    b.w.info["schau"] = 1.12
    return b.w


@art("dschungel", "Springspinne (Dschungel)")
def springspinne() -> Wesen:
    """Kurz, kräftig, pelzig, mit zwei riesigen Augen; ihr Hinterleib schillert wie ein Pfauenrad."""
    y = 6.6
    b = Bau("spinne_dschungel", y, [
        Bein((3.6, y - 0.8, 3.0), 30, 10.6, (6.8, 6.0, 5.0), (1.55, 1.40, 1.05, 0.55), 14),
        Bein((3.9, y - 0.9, 1.0), 64, 9.6, (5.8, 5.0, 4.4), (1.25, 1.10, 0.86, 0.50), 14),
        Bein((3.9, y - 0.9, -1.2), 108, 9.4, (5.8, 5.0, 4.4), (1.20, 1.06, 0.84, 0.50), 14),
        Bein((3.4, y - 0.8, -3.2), 146, 11.0, (6.8, 6.0, 5.0), (1.25, 1.10, 0.86, 0.50), 14)], weit=30)
    schwarz = stoff("#23212f", dunkel=0.05, hell=0.80, korn=0.4, zelle=0.7)
    blau = stoff("#2f63d8", dunkel=0.16, hell=0.98, glanz=0.7)
    gruen = stoff("#35c88a", dunkel=0.2, hell=0.98, glanz=0.7)
    rot = stoff("#e0452e", dunkel=0.18, hell=0.98, glanz=0.4)
    gold = stoff("#f2b13c", dunkel=0.25, hell=1.0, glanz=0.4)
    weiss = stoff("#f1efe6", dunkel=0.35, hell=1.0)
    haar = stoff("#6f6a86", dunkel=0.2, hell=0.95)
    kb = weich(1.0, kasten((0, y + 0.6, 0.4), (3.0, 2.1, 3.4), 1.6), ei((0, y, -2.0), (4.0, 2.6, 3.4)))
    b.leib(kb, schwarz.mit(flecken=(wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 2.3) < 0.5) & (n[..., 1] > 0.3), rot), wo(lambda p, n: (np.abs(p[..., 0]) < 0.6) & (n[..., 1] > 0.3) & (p[..., 2] < 2.4), weiss),
                                 wo(lambda p, n: (p[..., 2] > 2.6) & (p[..., 1] < y - 0.6), weiss))))
    pelz(b.w, "leib", (0, y + 0.3, -0.2), (3.9, 2.5, 4.3), 0.8, 2.6, haar, ((0, (-0.6, 0.6)), (1, (-0.1,)), (2, (-0.6, -0.2))), saat=3)
    aug = auge("#58f0c0", 0.85)
    ring_ = stoff("#e8a13a", dunkel=0.3, hell=1.0)
    for v in (1, -1):
        b.leib(ei((v * 1.55, y + 0.95, 3.7), (1.62, 1.62, 0.9)), ring_)
    augen(b, [(1.55, y + 0.95, 4.35, 1.34), (3.05, y + 1.5, 2.9, 0.72), (2.7, y + 2.55, 0.6, 0.55)], aug)
    b.kiefer((1.0, y - 1.3, 3.5), 2.0, 0.95, gruen, KLAUE, 8, 0.2, klauen=0.8, gift=None, saat=4)
    b.taster((2.5, y - 1.4, 3.3), ((0.4, 0.2, 2.2), (-0.9, -2.0, 0.9)), 0.92, weiss, weiss, None, 6)
    pelz(b.w, "leib", (0, y - 1.3, 4.6), (2.6, 1.0, 0.8), 1.0, 5.0, weiss, ((2, (0.0,)),), saat=9)
    b.bein(lambda nr, g: schwarz.mit(flecken=(wo(ringe(3.6, 1.6, 1.0, 3.4), rot if nr == 1 else weiss), wo(lambda p, n: (n[..., 1] > 0.8), schwarz.mit(hell=1.2)))), haar, (3.0, 3.2, 2.6), 1.0, saat=31)
    h = b.k("hinterleib", "leib", (0, y - 0.2, -4.6))
    hl = weich(1.0, ei((0, y + 0.9, -9.4), (4.0, 3.3, 5.0)), ei((0, y, -5.6), (2.2, 1.8, 1.8)))

    def rad(p):                                                                     # das Pfauenrad: Streifen und Bögen
        return p[..., 0], p[..., 2] + 9.4
    h(hl, rot.mit(flecken=(
        wo(lambda p, n: n[..., 1] < -0.1, schwarz),
        wo(lambda p, n: (np.abs(np.hypot(rad(p)[0] * 1.15, rad(p)[1]) - 3.7) < 0.45), gold),
        wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 1.15) < 0.55) & (np.abs(rad(p)[1]) < 3.2), blau),
        wo(lambda p, n: (np.abs(p[..., 0]) < 0.62) & (np.abs(rad(p)[1]) < 3.0), gruen),
        wo(lambda p, n: (np.hypot(np.abs(p[..., 0]) - 2.4, rad(p)[1] + 1.6) < 0.8) | (np.hypot(np.abs(p[..., 0]) - 2.4, rad(p)[1] - 1.2) < 0.7), blau),
        wo(lambda p, n: p[..., 2] < -13.0, schwarz))))
    pelz(b.w, "hinterleib", (0, y + 0.9, -9.4), (4.0, 3.3, 5.0), 0.8, 2.4, weiss, ((0, (-0.5, 0.5)), (1, (0.0,)), (2, (-0.5, 0.0, 0.4))), saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.6, y + 0.3, -14.0), (v * 0.7, y + 0.2, -15.2), 0.5, 0.3), schwarz)
    b.w.info["schau"] = 0.78
    return b.w


@art("schnee", "Schneespinne")
def schneespinne() -> Wesen:
    """Weiß wie frischer Schnee, mit langem Winterfell bis über die Füße und eisblauen Augen."""
    y = 7.6
    b = Bau("spinne_schnee", y, [
        Bein((3.0, y - 0.3, 2.8), 32, 14.8, (8.8, 8.4, 7.2), (1.15, 1.02, 0.80, 0.55)),
        Bein((3.4, y - 0.4, 1.0), 68, 14.0, (8.2, 7.8, 6.8), (1.12, 0.98, 0.78, 0.55)),
        Bein((3.4, y - 0.4, -1.0), 108, 13.0, (7.6, 7.2, 6.4), (1.10, 0.96, 0.76, 0.55)),
        Bein((2.9, y - 0.3, -2.8), 146, 16.6, (9.6, 9.2, 8.2), (1.18, 1.04, 0.82, 0.55))])
    weiss = stoff("#e9f1f7", dunkel=0.40, hell=1.0, korn=0.35, zelle=0.7, kuehl=250)
    blau = stoff("#7fb6dc", dunkel=0.28, hell=0.98, korn=0.3, zelle=0.7, kuehl=250)
    tief = stoff("#3f6f9c", dunkel=0.16, hell=0.9, korn=0.3, kuehl=260)
    haar = stoff("#f3f8fc", dunkel=0.52, hell=1.0, kuehl=250)
    kb = weich(1.4, ei((0, y, -0.6), (3.8, 2.4, 4.0)), ei((0, y + 0.8, 2.6), (2.6, 2.1, 2.6)))
    b.leib(kb, weiss.mit(flecken=(wo(mitte(0.7, 0.1, (-9, 2.6)), blau), wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 2.5) < 0.45) & (n[..., 1] > 0.1) & (p[..., 2] < 2.0), blau))))
    pelz(b.w, "leib", (0, y + 0.1, 0.2), (3.7, 2.4, 4.7), 1.6, 3.0, haar, ((0, (-0.55, 0.0, 0.55)), (1, (0.1,)), (2, (-0.6, -0.2, 0.2))), saat=3)
    augen(b, [(1.05, y + 1.2, 4.95, 0.76), (1.90, y + 2.35, 3.25, 0.62), (0.50, y - 0.25, 5.0, 0.30), (1.55, y - 0.10, 4.7, 0.30)], auge("#8fe0ff", 0.95))
    b.kiefer((1.05, y - 0.9, 4.0), 2.8, 1.02, weiss, tief.mit(glanz=0.9), 18, gift=stoff("#a8ecff", dunkel=0.5, hell=1.0, glanz=0.9, eigen=0.5), saat=4)
    b.taster((2.2, y - 0.8, 3.5), ((0.7, 0.9, 2.7), (-0.2, -3.0, 1.5)), 0.72, weiss, blau, None, 6)
    b.bein(lambda nr, g: weiss.mit(flecken=(wo(ringe(3.0, 2.6, 1.1, 4.2), blau),)), haar, (3.4, 3.8, 5.0), 1.75, tatze=tief, saat=41)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.0))
    hl = weich(1.5, ei((0, y + 1.1, -9.6), (4.6, 3.9, 5.7)), ei((0, y + 0.6, -5.4), (2.6, 2.2, 2.4)))

    def flocke(p, n):                                                               # eine sechsarmige Schneeflocke
        x, z = p[..., 0], p[..., 2] + 9.6
        r, w = np.hypot(x, z), np.arctan2(x, z)
        q = np.abs(((w + math.pi / 6) % (math.pi / 3)) - math.pi / 6) * r
        zacke = (np.abs(q - np.maximum(0, (r % 1.6) * 0.9 - 0.3)) < 0.32) & (r > 1.4)
        return (n[..., 1] > 0.1) & (r < 3.7) & ((q < 0.34) | zacke)
    h(hl, weiss.mit(flecken=(wo(flocke, tief), wo(lambda p, n: n[..., 1] < -0.45, blau))))
    pelz(b.w, "hinterleib", (0, y + 1.1, -9.6), (4.6, 3.9, 5.7), 2.0, 3.0, haar, ((0, (-0.8, -0.4, 0.0, 0.4, 0.8)), (1, (-0.5, -0.2)), (2, (-0.8, -0.5, -0.2, 0.1, 0.4, 0.7))), saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.7, y + 0.2, -15.0), (v * 0.9, y - 0.1, -16.4), 0.55, 0.3), blau)
    return b.w


@art("sumpf", "Jagdspinne (Sumpf)")
def jagdspinne() -> Wesen:
    """Flach und langbeinig, mit zwei hellen Bändern an den Flanken: Sie läuft übers Wasser."""
    y = 5.6
    b = Bau("spinne_sumpf", y, [
        Bein((2.7, y - 0.2, 2.8), 38, 18.6, (10.0, 9.6, 8.4), (0.98, 0.84, 0.58, 0.30), 30),
        Bein((3.1, y - 0.3, 1.0), 70, 18.2, (9.8, 9.2, 8.2), (0.96, 0.82, 0.56, 0.30), 30),
        Bein((3.1, y - 0.3, -1.0), 106, 17.0, (9.0, 8.6, 7.8), (0.92, 0.80, 0.56, 0.30), 30),
        Bein((2.6, y - 0.2, -2.8), 140, 20.4, (10.8, 10.4, 9.2), (1.00, 0.86, 0.60, 0.30), 30)], weit=40)
    braun = stoff("#4b3a22", dunkel=0.08, hell=0.78, korn=0.4, zelle=0.7)
    dunkel = stoff("#241c14", dunkel=0.05, hell=0.64, korn=0.4, zelle=0.7)
    creme = stoff("#e2cf8e", dunkel=0.28, hell=0.98, korn=0.3, zelle=0.7)
    oliv = stoff("#6d6a2c", dunkel=0.14, hell=0.86, korn=0.4, zelle=0.7)
    haar = stoff("#8a7a48", dunkel=0.2, hell=0.92)
    kb = weich(1.4, ei((0, y, -0.6), (3.5, 1.9, 4.0)), ei((0, y + 0.5, 2.6), (2.4, 1.8, 2.5)))
    band = lambda hw: (lambda p, n: (np.abs(np.abs(p[..., 0]) - hw(p)) < 0.62) & (n[..., 1] > -0.5))  # noqa: E731
    b.leib(kb, braun.mit(flecken=(wo(band(lambda p: 2.7 - np.maximum(0, p[..., 2]) * 0.28), creme), wo(mitte(0.4), oliv), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    pelz(b.w, "leib", (0, y, 0.0), (3.4, 1.9, 4.5), 0.7, 2.2, haar, ((0, (-0.5, 0.5)), (1, (0.1,)), (2, (-0.4,))), saat=3)
    augen(b, [(0.95, y + 0.8, 4.75, 0.62), (1.70, y + 1.8, 3.35, 0.58), (0.45, y - 0.45, 4.8, 0.30), (1.4, y - 0.4, 4.5, 0.30)], auge("#c8f07a", 0.85))
    b.kiefer((0.95, y - 0.7, 4.0), 2.4, 0.86, oliv, KLAUE, 20, gift=GIFT, saat=4)
    b.taster((2.0, y - 0.6, 3.5), ((0.9, 0.6, 2.9), (0.1, -2.4, 1.8)), 0.52, braun, dunkel, None, 6)
    b.bein(lambda nr, g: (braun if g < 2 else oliv).mit(flecken=(wo(ringe(3.0, 3.0, 0.9, 5.0), creme.mit(hell=-1.2)), wo(lambda p, n: n[..., 1] > 0.8, oliv))), haar, (2.4, 2.4, 2.6), 0.85, dornen=dunkel, saat=51)
    h = b.k("hinterleib", "leib", (0, y + 0.1, -4.0))
    hl = weich(1.4, ei((0, y + 0.5, -10.6), (3.5, 2.6, 6.6)), ei((0, y + 0.3, -5.4), (2.2, 1.7, 2.2)))
    seite = lambda p, n: (np.abs(np.abs(p[..., 0]) - 2.75 * np.sqrt(np.maximum(0.05, 1 - ((p[..., 2] + 10.4) / 7.0) ** 2))) < 0.6) & (n[..., 1] > -0.5)  # noqa: E731
    punkte = lambda p, n: (np.hypot(np.abs(p[..., 0]) - 1.15, ((p[..., 2] + 5.0) % 2.0) - 1.0) < 0.42) & (n[..., 1] > 0.3) & (p[..., 2] < -7.0) & (p[..., 2] > -15.4)  # noqa: E731
    h(hl, braun.mit(flecken=(wo(seite, creme), wo(punkte, creme), wo(mitte(0.45, 0.1, (-12.0, -4.0)), oliv), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    pelz(b.w, "hinterleib", (0, y + 0.5, -10.6), (3.5, 2.6, 6.6), 0.75, 2.2, haar, ((0, (-0.5, 0.0, 0.5)), (1, (0.1,)), (2, (-0.5, 0.0, 0.5))), saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.6, y, -16.8), (v * 0.8, y - 0.2, -18.2), 0.5, 0.28), dunkel)
    b.w.info["schau"] = 1.06
    return b.w


@art("wiese", "Wespenspinne (Wiese)")
def wespenspinne() -> Wesen:
    """Gelb, schwarz und weiß gestreift: Sie baut die größten Netze."""
    y = 7.2
    b = Bau("spinne_wiese", y, [
        Bein((1.9, y - 0.1, 1.9), 26, 15.0, (9.4, 8.8, 7.8), (0.72, 0.62, 0.44, 0.26), 24),
        Bein((2.2, y - 0.2, 0.7), 58, 14.2, (9.0, 8.4, 7.4), (0.70, 0.60, 0.44, 0.26), 24),
        Bein((2.2, y - 0.2, -0.6), 112, 10.4, (6.2, 5.8, 5.4), (0.66, 0.56, 0.42, 0.26), 20),
        Bein((1.9, y - 0.1, -1.7), 150, 15.4, (9.0, 8.8, 7.8), (0.70, 0.60, 0.44, 0.26), 24)])
    gelb = stoff("#f4cf2c", dunkel=0.3, hell=1.0, korn=0.15, glanz=0.35)
    schwarz = stoff("#1d1814", dunkel=0.04, hell=0.75, korn=0.2, glanz=0.35)
    weiss = stoff("#f5f1e2", dunkel=0.4, hell=1.0, korn=0.15, glanz=0.2)
    silber = stoff("#b9b6ae", dunkel=0.28, hell=1.0, korn=0.35, zelle=0.6)
    haar = stoff("#dcdad2", dunkel=0.4, hell=1.0)
    kb = weich(1.0, ei((0, y, -0.4), (2.5, 1.6, 2.7)), ei((0, y + 0.3, 1.7), (1.7, 1.4, 1.7)))
    b.leib(kb, silber.mit(flecken=(wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 1.1) < 0.3) & (n[..., 1] > 0.2), schwarz),)))
    pelz(b.w, "leib", (0, y, 0.2), (2.4, 1.5, 3.0), 0.8, 3.6, haar, ((0, (-0.5, 0.5)), (1, (0.1,)), (2, (-0.5, 0.1))), saat=3)
    augen(b, [(0.52, y + 0.95, 3.10, 0.42), (0.55, y + 0.10, 3.25, 0.38), (1.30, y + 0.70, 2.55, 0.34)], auge("#ffe08a", 0.7))
    b.kiefer((0.72, y - 0.6, 2.6), 1.9, 0.68, gelb.mit(hell=-1.2), KLAUE, 12, 0.3, klauen=0.7, gift=GIFT, saat=4)
    b.taster((1.5, y - 0.5, 2.3), ((0.6, 0.4, 2.0), (0.0, -1.9, 1.3)), 0.40, gelb.mit(hell=-1), schwarz, None, 6)
    b.bein(lambda nr, g: gelb.mit(hell=-1.3).mit(flecken=(wo(ringe(2.0, 1.4, 1.5, 3.2), schwarz),)), haar, (1.6, 1.8, 1.8), 0.6, dornen=schwarz, saat=61)
    h = b.k("hinterleib", "leib", (0, y + 0.4, -2.8))
    m = (0, y + 1.6, -9.2)
    hl = weich(1.2, ei(m, (4.4, 4.0, 6.4)), ei((0, y + 1.0, -4.0), (2.3, 1.9, 1.8)))
    z = lambda p: p[..., 2] + 2.8 - 0.10 * p[..., 0] ** 2  # noqa: E731
    h(hl, gelb.mit(flecken=(
        wo(lambda p, n: (p[..., 2] > -5.0) & (n[..., 1] > -0.6), silber),
        wo(lambda p, n: ((z(p) + 0.3) % 2.6 < 0.62) & (n[..., 1] > -0.55), schwarz),
        wo(lambda p, n: ((z(p) - 0.32) % 2.6 < 0.72) & (n[..., 1] > -0.55), weiss),
        wo(lambda p, n: (n[..., 1] <= -0.55) & (np.abs(p[..., 0]) < 1.5), schwarz))))
    for v in (1, -1):
        h(kapsel((v * 0.5, y + 0.2, -14.4), (v * 0.6, y - 0.4, -15.4), 0.5, 0.3), schwarz)
    # das Fangnetz, das sie zwischen den Vorderbeinen spannt
    fangnetz(b.w, (0, 11.0, 12.3), 15.8, 11.4)
    b.w.info["schau"] = 0.96
    return b.w


@art("bluete", "Krabbenspinne (Blüten)")
def krabbenspinne() -> Wesen:
    """Rosa und weiß wie eine Kirschblüte, die vorderen Beine weit ausgebreitet: Sie sitzt zwischen den Blumen und wartet."""
    y = 5.4
    b = Bau("spinne_bluete", y, [
        Bein((2.7, y - 0.1, 2.4), 52, 15.6, (9.2, 8.0, 6.4), (1.18, 1.02, 0.66, 0.32), 30),
        Bein((3.0, y - 0.2, 1.0), 76, 15.8, (9.2, 8.0, 6.4), (1.14, 1.00, 0.66, 0.32), 30),
        Bein((2.9, y - 0.3, -0.8), 112, 8.6, (5.0, 4.4, 4.2), (0.78, 0.66, 0.48, 0.30), 18),
        Bein((2.4, y - 0.3, -2.2), 144, 9.0, (5.2, 4.6, 4.4), (0.80, 0.68, 0.48, 0.30), 18)])
    rosa = stoff("#f6b6cf", dunkel=0.36, hell=1.0, korn=0.2, glanz=0.25)
    weiss = stoff("#fdf3f5", dunkel=0.5, hell=1.0, korn=0.15, glanz=0.25)
    pink = stoff("#e2558f", dunkel=0.24, hell=0.98, korn=0.2, glanz=0.25)
    gruen = stoff("#c7dc8f", dunkel=0.34, hell=1.0, korn=0.2)
    kb = weich(1.0, ei((0, y, -0.2), (3.2, 2.0, 3.2)), ei((0, y + 0.5, 1.9), (2.4, 1.7, 1.7)))
    b.leib(kb, rosa.mit(flecken=(wo(mitte(0.8, 0.1), weiss), wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 2.0) < 0.5) & (n[..., 1] > 0.0), pink))))
    for v in (1, -1):
        b.leib(kugel((v * 0.9, y + 1.0, 3.3), 0.62), weiss)
        b.leib(kugel((v * 2.0, y + 1.5, 2.5), 0.66), weiss)
    augen(b, [(0.9, y + 1.1, 3.75, 0.46), (2.05, y + 1.6, 2.95, 0.52)], auge("#ffd0ea", 0.7))
    b.kiefer((0.75, y - 0.5, 3.0), 1.7, 0.74, weiss, pink.mit(glanz=0.9, hell=-2), 12, 0.3, klauen=0.72, gift=GIFT, saat=4)
    b.taster((1.6, y - 0.5, 2.8), ((0.5, 0.3, 1.9), (-0.2, -1.6, 1.0)), 0.44, rosa, pink, None, 6)
    b.bein(lambda nr, g: (weiss if g else rosa).mit(flecken=(wo(ringe(2.7, 3.0, 1.0, 4.4), pink), wo(lambda p, n: n[..., 1] < -0.6, gruen))) if nr < 3 else gruen.mit(flecken=(wo(ringe(2.7, 1.8, 0.8, 3.2), rosa),)),
           None, saat=71, dornen=None)
    for nr in (1, 2):                                                               # Fangdornen innen an den großen Beinen
        be = b.beine[nr - 1]
        for v, n in SEITEN:
            sz = b.w.knochen[f"m_{n}{nr}"].szene
            for i in range(4):
                x = v * (be.huefte[0] + be.lang[0] + 1.4 + i * 1.7)
                sz(kapsel((x, y - 0.3, be.huefte[2] + 0.5), (x + v * 0.4, y - 1.0, be.huefte[2] + 1.9), 0.3, 0.16), pink)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -2.8))
    hl = weich(1.6, ei((0, y + 1.4, -8.6), (5.6, 3.9, 4.6)), ei((0, y + 0.8, -5.0), (3.4, 2.8, 3.0)), ei((3.4, y + 2.2, -9.6), (2.0, 1.8, 2.0)), ei((-3.4, y + 2.2, -9.6), (2.0, 1.8, 2.0)))
    h(hl, weiss.mit(flecken=(
        wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 1.2 + (p[..., 2] + 8.6) * 0.42) < 0.55) & (n[..., 1] > 0.05), pink),
        wo(lambda p, n: (np.hypot(np.abs(p[..., 0]) - 3.6, p[..., 2] + 9.6) < 1.3) & (n[..., 1] > 0.0), rosa),
        wo(lambda p, n: (np.abs(p[..., 0]) < 0.4) & (n[..., 1] > 0.3), gruen), wo(lambda p, n: n[..., 1] < -0.3, rosa))))
    b.w.info["schau"] = 0.86
    return b.w


@art("dunkel", "Weberknecht (Dunkelwald)")
def weberknecht() -> Wesen:
    """Ein kleiner Leib hoch oben auf acht endlosen, haardünnen Beinen."""
    y = 21.0
    b = Bau("spinne_dunkel", y, [
        Bein((2.2, y - 0.5, 1.7), 32, 25.0, (15.0, 16.5, 21.0), (0.62, 0.52, 0.40, 0.22), 14),
        Bein((2.6, y - 0.6, 0.6), 66, 29.0, (18.0, 19.5, 24.0), (0.62, 0.52, 0.40, 0.22), 16),
        Bein((2.6, y - 0.6, -0.7), 108, 24.0, (14.5, 16.0, 20.5), (0.62, 0.52, 0.40, 0.22), 14),
        Bein((2.1, y - 0.5, -1.8), 146, 27.0, (17.0, 18.0, 22.0), (0.62, 0.52, 0.40, 0.22), 16)], weit=66)
    grau = stoff("#8a7560", dunkel=0.14, hell=0.92, korn=0.8, zelle=0.8)
    dunkel = stoff("#33261f", dunkel=0.06, hell=0.70, korn=0.5, zelle=0.7)
    rost = stoff("#b8622c", dunkel=0.2, hell=0.95, korn=0.4)
    kb = weich(1.2, ei((0, y, 0.6), (2.9, 2.0, 3.0)), ei((0, y + 0.4, -2.2), (3.3, 2.5, 3.4)))
    sattel = lambda p, n: (np.abs(p[..., 0]) < 1.7 + 0.5 * np.sin(p[..., 2] * 1.6)) & (n[..., 1] > 0.05) & (p[..., 2] < 1.6)  # noqa: E731
    b.leib(kb, grau.mit(flecken=(wo(mitte(0.35, 0.0, (-5, 1.4)), rost), wo(sattel, dunkel), wo(quer(0, 1.3, 0.3, 0.1), grau.mit(hell=-1.4)), wo(lambda p, n: n[..., 1] < -0.35, grau.mit(hell=1.2)))))
    b.leib(ei((0, y + 2.4, 0.9), (0.9, 0.9, 0.8)), dunkel)
    augen(b, [(0.72, y + 2.75, 1.15, 0.52)], auge("#ff9a4a", 0.95))
    b.kiefer((0.6, y - 0.6, 2.8), 1.5, 0.52, rost, KLAUE, 24, 0.2, klauen=0.6, gift=None, saat=4)
    b.taster((1.3, y - 0.5, 2.6), ((0.7, 0.2, 2.2), (0.2, -2.0, 1.6)), 0.34, grau, dunkel, None, 6)
    b.bein(lambda nr, g: dunkel.mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0]) < 0.9) | (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0] - v.lang[1]) < 0.8), rost), wo(ringe(2.4, 5.0, 0.8, 7.0), grau))), None, knick=1.35, saat=81)
    h = b.k("hinterleib", "leib", (0, y, -3.0))
    h(ei((0, y + 0.2, -4.4), (2.7, 2.0, 1.9)), grau.mit(flecken=(wo(quer(0, 1.3, 0.35, 0.1), dunkel),)))
    b.w.info["schau"] = 2.1
    return b.w


def weberbein():
    """Ein Bein, das der Weberknecht zurückgelassen hat: Es liegt am Boden und zuckt."""
    from bewegung import Clip
    w = Wesen("weberbein", weit=40, fein=0.5, verborgen=[], einzeln=[])
    dunkel = stoff("#33261f", dunkel=0.06, hell=0.70, korn=0.5, zelle=0.7)
    rost = stoff("#b8622c", dunkel=0.2, hell=0.95, korn=0.4)
    a = w.k("eins", None, (0, 0.7, -14.0))
    a(kapsel((0, 0.7, -14.0), (0, 0.7, -1.0), 0.62, 0.52), dunkel)
    a(kugel((0, 0.7, -14.2), 0.9), rost)
    b = w.k("zwei", "eins", (0, 0.7, -1.0))
    b(kapsel((0, 0.7, -1.0), (0, 0.7, 13.0), 0.52, 0.40), dunkel)
    b(kugel((0, 0.7, -1.0), 0.8), rost)
    c = w.k("drei", "zwei", (0, 0.7, 13.0))
    c(kapsel((0, 0.7, 13.0), (0, 0.7, 29.0), 0.40, 0.22), dunkel)
    c(kugel((0, 0.7, 13.0), 0.62), rost)

    def zucken(h):
        t = h.t
        k = 0.55 + 0.45 * math.sin(2 * math.pi * t / h.dauer * 3) * math.sin(2 * math.pi * t / h.dauer * 2 + 0.7)
        z = math.sin(2 * math.pi * t / h.dauer * 9) * 3.0
        h.schieb("eins", 0, 0.4 + 0.6 * k, 0)
        h.dreh("eins", -30 * k + z, 0, 0)
        h.dreh("zwei", 74 * k - z, 6 * k, 0)
        h.dreh("drei", 58 * k + z * 1.5, -4 * k, 0)
    return w, [Clip("ruhe", 60, True, zucken)]


@art("brutling", "Junges der Wolfsspinne")
def brutling() -> Wesen:
    """Kaum so groß wie eine Hand: großer Kopf, dünne Beine – einfach gebaut, denn es kommen immer viele."""
    y = 7.0
    b = Bau("spinne_brutling", y, [
        Bein((2.6, y - 0.4, 2.4), 32, 13.6, (7.8, 7.6, 6.4), (1.10, 0.95, 0.75, 0.55), 18),
        Bein((3.0, y - 0.5, 0.9), 68, 12.8, (7.4, 7.0, 6.0), (1.05, 0.92, 0.75, 0.55), 18),
        Bein((3.0, y - 0.5, -0.9), 108, 12.0, (7.0, 6.6, 5.8), (1.05, 0.90, 0.75, 0.55), 18),
        Bein((2.5, y - 0.4, -2.4), 146, 14.6, (8.2, 8.0, 7.0), (1.10, 0.95, 0.75, 0.55), 18)], fein=1.0)
    b.w.info["feiner"] = {}
    hell = stoff("#c39a68", dunkel=0.22, hell=0.95, korn=0.3)
    dunkel = stoff("#6d4c30", dunkel=0.14, hell=0.84, korn=0.3)
    b.leib(weich(1.4, ei((0, y, -0.4), (3.4, 2.4, 3.6)), ei((0, y + 0.6, 2.6), (2.7, 2.3, 2.6))), hell.mit(flecken=(wo(mitte(0.9), dunkel),)))
    augen(b, [(1.25, y + 1.2, 4.6, 0.95)], auge("#7fd6a8", 0.8))
    b.kiefer((1.0, y - 0.9, 3.9), 1.8, 0.95, dunkel, KLAUE, 18, saat=4)
    b.taster((2.2, y - 0.8, 3.5), ((0.7, 0.6, 1.8), (-0.2, -2.0, 1.2)), 0.6, dunkel, dunkel, None, 6)
    b.bein(lambda nr, g: hell if g != 1 else dunkel, saat=11)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -3.6))
    h(weich(1.2, ei((0, y + 1.0, -8.2), (4.2, 3.7, 4.8)), ei((0, y + 0.4, -4.6), (2.4, 2.0, 2.0))), hell.mit(flecken=(wo(winkelbaender(-9.0, 2.6, 1.1, 0.9, 3.0), dunkel),)))
    b.w.info["schau"] = 0.9
    return b.w


@art("hoehle", "Höhlenspinne")
def hoehlenspinne() -> Wesen:
    """Klein, flink und giftig: nachtblau, mit leuchtenden Tupfen; an ihrem Faden kommt sie von der Decke."""
    y = 6.4
    b = Bau("spinne_hoehle", y, [
        Bein((2.2, y - 0.2, 2.2), 30, 14.2, (8.8, 8.4, 7.2), (0.80, 0.70, 0.48, 0.26), 22),
        Bein((2.5, y - 0.3, 0.8), 64, 13.4, (8.4, 7.8, 6.8), (0.78, 0.68, 0.46, 0.26), 22),
        Bein((2.5, y - 0.3, -0.8), 110, 12.2, (7.6, 7.0, 6.2), (0.76, 0.66, 0.46, 0.26), 22),
        Bein((2.1, y - 0.2, -2.1), 150, 15.4, (9.2, 8.8, 7.8), (0.82, 0.70, 0.48, 0.26), 22)])
    blau = stoff("#1f3a4d", dunkel=0.06, hell=0.80, korn=0.35, zelle=0.7, glanz=0.35)
    dunkel = stoff("#121c28", dunkel=0.03, hell=0.62, korn=0.3, glanz=0.4)
    hell = stoff("#4f8ca0", dunkel=0.18, hell=0.95, korn=0.3, glanz=0.3)
    licht = stoff("#66f0e0", dunkel=0.55, hell=1.0, eigen=0.75)
    haar = stoff("#5b8fa4", dunkel=0.2, hell=0.95)
    kb = weich(1.0, ei((0, y, -0.4), (2.8, 1.8, 3.1)), ei((0, y + 0.5, 2.0), (2.0, 1.6, 2.0)))
    b.leib(kb, blau.mit(flecken=(wo(mitte(0.5), hell), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    pelz(b.w, "leib", (0, y, 0.1), (2.7, 1.8, 3.5), 0.6, 2.2, haar, ((0, (-0.5, 0.5)), (1, (0.1,)), (2, (-0.4,))), saat=3)
    augen(b, [(0.60, y + 1.05, 3.65, 0.46), (0.62, y + 0.10, 3.85, 0.40), (1.50, y + 0.65, 3.15, 0.42), (1.35, y + 1.85, 2.5, 0.36)], auge("#ff4a3c", 1.0))
    b.kiefer((0.80, y - 0.6, 3.1), 2.2, 0.76, blau, KLAUE, 16, 0.3, klauen=0.95, gift=GIFT, saat=4)
    b.taster((1.7, y - 0.5, 2.8), ((0.6, 0.6, 2.3), (0.0, -2.2, 1.4)), 0.46, blau, dunkel, None, 6)
    b.bein(lambda nr, g: blau.mit(flecken=(wo(ringe(2.2, 2.4, 0.9, 4.0), hell), wo(lambda p, n: n[..., 1] < -0.6, dunkel))), haar, (1.8, 1.8, 1.8), 0.7, saat=91)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -3.1))
    m = (0, y + 1.2, -8.0)
    hl = weich(1.2, ei(m, (3.7, 3.3, 4.9)), ei((0, y + 0.5, -4.4), (2.0, 1.7, 1.8)))
    tupfen = lambda p, n: (np.hypot(np.abs(p[..., 0]) - 1.5, ((p[..., 2] + 4.4) % 2.1) - 1.05) < 0.52) & (n[..., 1] > 0.2) & (p[..., 2] > -12.4) & (p[..., 2] < -4.6)  # noqa: E731
    h(hl, blau.mit(flecken=(wo(tupfen, licht), wo(mitte(0.5, 0.1), hell), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    pelz(b.w, "hinterleib", m, (3.7, 3.3, 4.9), 0.7, 2.2, haar, ((0, (-0.5, 0.0, 0.5)), (1, (0.1,)), (2, (-0.5, 0.0, 0.5))), saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.5, y + 0.3, -12.4), (v * 0.6, y, -13.6), 0.45, 0.26), dunkel)
    b.w.info["schau"] = 0.86
    return b.w


@art("witwe", "Schwarze Witwe")
def witwe() -> Wesen:
    """Blankschwarz, mit prallem, kugelrundem Hinterleib und der blutroten Sanduhr."""
    y = 7.4
    b = Bau("spinne_witwe", y, [
        Bein((2.0, y - 0.1, 2.0), 24, 17.0, (11.0, 9.6, 8.6), (0.74, 0.64, 0.46, 0.24), 24),
        Bein((2.3, y - 0.2, 0.8), 60, 13.4, (8.6, 7.4, 6.8), (0.72, 0.62, 0.44, 0.24), 22),
        Bein((2.3, y - 0.2, -0.6), 112, 10.4, (6.4, 5.6, 5.4), (0.68, 0.58, 0.42, 0.24), 20),
        Bein((2.0, y - 0.1, -1.8), 154, 17.4, (11.0, 9.8, 8.6), (0.74, 0.64, 0.46, 0.24), 24)])
    schwarz = stoff("#17141b", dunkel=0.03, hell=0.82, glanz=1.0)
    rot = stoff("#e3201b", dunkel=0.2, hell=0.98, glanz=0.9, eigen=0.18)
    haar = stoff("#3a3440", dunkel=0.1, hell=0.8)
    kb = weich(1.0, ei((0, y, -0.4), (2.6, 1.7, 2.8)), ei((0, y + 0.3, 1.8), (1.8, 1.5, 1.8)))
    b.leib(kb, schwarz)
    augen(b, [(0.55, y + 0.85, 3.25, 0.40), (0.55, y + 0.05, 3.45, 0.36), (1.35, y + 0.60, 2.75, 0.36), (1.30, y - 0.1, 2.85, 0.32)], auge("#ff3a2a", 1.0))
    b.kiefer((0.74, y - 0.6, 2.8), 2.0, 0.68, schwarz, KLAUE.mit(hell=1.0), 14, 0.3, klauen=0.95, gift=GIFT, saat=4)
    b.taster((1.5, y - 0.5, 2.5), ((0.6, 0.5, 2.1), (0.0, -2.0, 1.3)), 0.40, schwarz, schwarz, None, 6)
    b.bein(lambda nr, g: schwarz.mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0]) < 0.6), schwarz.mit(hell=1.6)),)), haar, (0.9, 1.0, 1.4), 0.5, saat=101)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -2.8))
    m = (0, y + 2.4, -8.8)
    hl = weich(1.0, ei(m, (5.6, 5.4, 6.0)), ei((0, y + 0.7, -3.8), (1.7, 1.5, 1.6)))
    uhr = lambda p, n: (np.abs(p[..., 0]) < 0.45 + np.abs(p[..., 2] + 8.8) * 0.72) & (np.abs(p[..., 2] + 8.8) < 2.6) & (n[..., 1] < -0.5)  # noqa: E731
    tropfen = lambda p, n: (np.abs(p[..., 0]) < 0.35 + 0.75 * (((p[..., 2] + 3.0) % 2.4) / 2.4)) & (((p[..., 2] + 3.0) % 2.4) < 1.7) & (n[..., 1] > 0.1) & (p[..., 2] < -5.4)  # noqa: E731
    h(hl, schwarz.mit(flecken=(wo(uhr, rot), wo(tropfen, rot))))
    for v in (1, -1):
        h(kapsel((v * 0.5, y + 0.2, -13.6), (v * 0.6, y - 0.5, -14.6), 0.5, 0.3), schwarz)
    b.w.info["schau"] = 1.0
    return b.w


@art("tiefe", "Geißelspinne (Tiefe)")
def geisselspinne() -> Wesen:
    """Flach wie ein Blatt, mit dornigen Fangarmen; das vorderste Beinpaar sind endlose Fühler, mit denen sie im Dunkeln tastet."""
    y = 4.8
    b = Bau("spinne_tiefe", y, [
        Bein((3.6, y + 0.1, 2.6), 40, 34.0, (12.0, 16.0, 20.0), (0.52, 0.42, 0.30, 0.18), 60),
        Bein((4.6, y - 0.1, 1.0), 66, 18.6, (10.4, 10.0, 8.6), (0.92, 0.76, 0.50, 0.26), 34),
        Bein((4.7, y - 0.1, -0.8), 98, 19.2, (10.8, 10.2, 8.8), (0.94, 0.78, 0.50, 0.26), 34),
        Bein((3.8, y - 0.1, -2.4), 130, 18.8, (10.6, 10.2, 8.8), (0.92, 0.76, 0.50, 0.26), 34)], weit=52, fuehler=("l1", "r1"))
    grau = stoff("#4a4148", dunkel=0.08, hell=0.82, korn=0.6, zelle=0.8)
    dunkel = stoff("#211b24", dunkel=0.03, hell=0.62, korn=0.4)
    bleich = stoff("#b7a48c", dunkel=0.22, hell=0.96, korn=0.4)
    licht = stoff("#49d6e6", dunkel=0.5, hell=1.0, eigen=0.7)
    kb = weich(1.0, ei((2.2, y, 0.2), (3.4, 1.4, 3.6)), ei((-2.2, y, 0.2), (3.4, 1.4, 3.6)), ei((0, y + 0.3, 1.4), (3.0, 1.4, 3.0)))
    rand = lambda p, n: (((np.abs(p[..., 0]) - 2.2) / 3.4) ** 2 + ((p[..., 2] - 0.2) / 3.6) ** 2 > 0.66) & (n[..., 1] > -0.3)  # noqa: E731
    b.leib(kb, grau.mit(flecken=(wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 2.4) < 0.4) & (np.abs(p[..., 2] - 0.2) < 1.4) & (n[..., 1] > 0.4), licht), wo(mitte(0.3), dunkel), wo(rand, bleich.mit(hell=-1.0)), flecken(1.5, 0.66, dunkel, 4))))
    augen(b, [(0.45, y + 1.7, 3.8, 0.40), (3.3, y + 1.3, 2.4, 0.44)], auge("#49e0ff", 1.0))
    b.kiefer((0.7, y - 0.1, 4.0), 1.5, 0.66, dunkel, KLAUE, 50, 0.2, klauen=0.7, gift=None, saat=4)
    # die Fangarme: zwei Glieder mit langen Dornen
    for v, n in SEITEN:
        a, m, e = (v * 2.6, y + 0.1, 3.6), (v * 7.6, y + 1.4, 7.6), (v * 2.4, y + 0.6, 13.2)
        eins = b.k("taster_" + n, "leib", a)
        eins(weich(0.5, kapsel(a, m, 0.95, 1.05), kugel(m, 1.15)), grau.mit(flecken=(wo(lambda p, q: q[..., 1] > 0.7, bleich.mit(hell=-0.6)),)))
        zwei = b.k("tasterspitze_" + n, "taster_" + n, m)
        zwei(kapsel(m, e, 0.98, 0.55), grau.mit(flecken=(wo(lambda p, q: q[..., 1] > 0.7, bleich.mit(hell=-0.6)),)))
        zwei(strang([e, (v * 0.9, y + 0.5, 15.0), (v * 0.1, y + 0.3, 14.6)], 0.5, 0.16), KLAUE)
        for i in range(5):
            t = 0.16 + i * 0.18
            p = tuple(m[j] + (e[j] - m[j]) * t for j in range(3))
            l = 2.6 - abs(i - 2) * 0.4
            zwei(kapsel(p, (p[0] - v * l * 0.75, p[1] + 0.2, p[2] - l * 0.55), 0.40, 0.14), bleich if i % 2 else dunkel)
        for i in range(3):
            t = 0.35 + i * 0.25
            p = tuple(a[j] + (m[j] - a[j]) * t for j in range(3))
            eins(kapsel(p, (p[0] - v * 1.0, p[1] + 0.3, p[2] + 1.8), 0.36, 0.14), dunkel)
    b.bein(lambda nr, g: (dunkel if nr == 1 else grau).mit(flecken=(wo(ringe(4.0, 2.2, 1.0, 4.2 if nr > 1 else 3.0), bleich if nr > 1 else grau),)), None, saat=111)
    h = b.k("hinterleib", "leib", (0, y + 0.1, -3.0))
    m = (0, y + 0.3, -8.6)
    hl = weich(1.0, ei(m, (4.2, 1.7, 5.6)), ei((0, y + 0.1, -4.2), (2.0, 1.2, 1.6)))
    h(hl, grau.mit(flecken=(wo(lambda p, n: (np.hypot(np.abs(p[..., 0]) - 1.9, ((p[..., 2] + 4.0) % 1.9) - 0.95) < 0.36) & (n[..., 1] > 0.3) & (p[..., 2] < -5.0) & (p[..., 2] > -12.4), licht), wo(quer(0, 1.9, 0.42, 0.0), dunkel), wo(lambda p, n: (np.abs(p[..., 0]) > 3.2), bleich.mit(hell=-1)))))
    b.w.info["schau"] = 1.25
    return b.w


# ------------------------------------------------------------------ Ansehen

def ruhe(w):
    h = Haltung(w)
    stelle(h)
    return h


def main() -> None:
    from ansehen import bogen, portrait, wiese
    from gestalt import netz
    was, aus, wer = sys.argv[1], sys.argv[2], [a for a in sys.argv[3:] if a[0] != "-"] or list(ARTEN)
    ohne_ = [a[1:] for a in sys.argv[3:] if a[0] == "-"]                            # „-brut“: ohne diesen Knochen
    bilder, namen, wi = [], [], wiese()
    for n in wer:
        f, titel = ARTEN[n]
        w = f()
        nz = netz(w, w.info["fein"])
        h = ruhe(w)
        print(n, len(nz.flaechen), "Vierecke", nz.textur.size, len(w.knochen), "Knochen, Fuß fehlt", round(h.fehlt, 2), flush=True)
        p = h.pose()
        g = w.info.get("schau", 1.0)
        if was == "schau":
            for yaw, pitch, t in ((32, 16, titel), (205, 24, ""), (0, 74, "")):
                bilder.append(portrait(nz, (620, 460), yaw, pitch, p, hoehe=15 * g, dist=3.9 * g, boden=wi, ss=2, glut=0.0, ohne=[o for o in ohne_ if o in w.knochen]))
                namen.append(t)
        else:
            for yaw, pitch, glut in ((14, 6, 0.0), (62, 12, 0.0), (24, 8, 1.0)):
                bilder.append(portrait(nz, (620, 460), yaw, pitch, p, hoehe=15 * g, dist=2.2 * g, boden=wi, ss=2, glut=glut, licht=1.0 if glut == 0 else 0.35, ohne=[o for o in ohne_ if o in w.knochen]))
                namen.append(titel)
    bogen(bilder, 3, aus, namen)


if __name__ == "__main__":
    main()
