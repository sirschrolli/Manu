"""
Schrolli als Sternenwesen (seine vierte Gestalt, seit 2.0): nur noch Licht, Flügel und Augen. Ein Leib aus Nacht und Sternen, auf dem ein Sternbild leuchtet, in der Brust ein Stern als
Herz, unterhalb der Hüfte ein Schweif wie bei einem Kometen; zwölf Schwingen aus Licht mit einem Auge in jeder Feder, Flammen statt Haaren, drei Bahnen, auf denen Welten und Augen kreisen.

    python3 -B -m tools.entitygen.rulers.stern [schau=AUS.jpg]

Die Knochen heißen wie bei ihm selbst (schrolli.py); so gelten alle seine Bewegungen auch hier (CreatorPose). Ausgabe: creator/stern.mesh.
"""
from __future__ import annotations

import math
import sys

import numpy as np

from ..geometry import Model
from ..stage import euler
from . import schrolli as S
from . import voxelnetz as V
from .rig import quat
from .schoepfer_dinge import _kapsel, _rgb, _stufen, lagen, rauschen

NACHT = _rgb("#03040f", "#0a0c2c", "#1b1a5c", "#43309a", "#8a4cc8", "#e08ce8")
GLUT = _rgb("#2a50d8", "#4a9cff", "#9ce4ff", "#f0ffff")
EIS = _rgb("#2a6ad8", "#58b4ff", "#a8ecff", "#ffffff")
FEDER = _rgb("#ffffff", "#d8fbff", "#86e2ff", "#5a9cff", "#9a6cff", "#f08cf0")
#: die vorderen Schwingen wie bei seinen anderen Gestalten, dahinter drei Paare, die noch größer sind (Oberarm, Unterarm, Hand, Hand- und Armschwingen mit Länge, Breite)
VORN = {k: (a * 1.05, b * 1.05, c * 1.05, n, l * 1.12, m, q * 1.08, w * 1.06) for k, (a, b, c, n, l, m, q, w) in S.WINGS.items()}
HINTEN = {4: (11.5, 15.0, 8.6, 8, 33.0, 7, 20.0, 4.9), 5: (11.0, 14.0, 8.0, 8, 31.0, 7, 18.5, 4.7), 6: (9.0, 11.5, 7.0, 7, 26.0, 6, 15.5, 4.4)}
WURZELN = {**S.ROOTS, 4: (1.2, -6.4, 3.4), 5: (1.4, -4.4, 3.7), 6: (1.2, -2.4, 3.5)}
RUHE = {**S.REST, 4: ((0, -14, -84), 0.02), 5: ((0, -16, -36), 0.05), 6: ((0, -16, 12), 0.10)}
SCHWEIF = 10


def _ell(p, m, r):
    """Abstand zu einem Ellipsoid (ungefähr)."""
    q = (p - np.array(m, float)) / np.array(r, float)
    k = np.linalg.norm(q, axis=-1)
    return (k - 1) * min(r)


def _naht(a, b, k=1.0):
    """Weicher Übergang zweier Körper."""
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


class Wesen:
    def __init__(self):
        self.knochen, self.nr, self.flaechen = [], {}, []
        self.nacht = set()                                                                            # Knochen, die aus Nacht sind (das Spiel füllt sie mit Sternen, die in der Tiefe stehen)
        m = Model("stern", 64, 64)
        S.skeleton(m)
        self.geruest = m

    def bein(self, name: str, eltern: str | None = None, ort=(0.0, 0.0, 0.0), dreh=(0.0, 0.0, 0.0)) -> int:
        """Ein Knochen; was schon im Gerüst steht, übernimmt Ort und Ruhedrehung von dort."""
        if name in self.nr:
            return self.nr[name]
        b = self.geruest.bones.get(name)
        if b is not None and eltern is None:
            e = b.parent.name if b.parent is not None else None
            vater = self.bein(e) if e is not None else -1
            ort, dreh = b.pivot, b.rotation
        else:
            vater = self.nr[eltern] if eltern is not None else -1
        self.nr[name] = len(self.knochen)
        self.knochen.append((name, vater, tuple(float(v) for v in ort), tuple(quat(euler(*dreh)))))
        return self.nr[name]

    def leib(self, name: str, lo, hi, koerper, f: float = 0.5, saat: int = 0, linien=(), licht=None):
        """Ein Stück Nacht mit Sternen. ``koerper(p)`` liefert den Abstand (voll, wo er negativ ist); ``linien``: Strecken des Sternbilds [(a, b, Dicke)], ihre Enden sind Sterne;
        ``licht(p)``: wie viel Licht vom Herzen (oder aus den Händen) hier ankommt (0–1)."""
        nr = self.bein(name)
        n = [int(round((h - l) / f)) for l, h in zip(lo, hi)]
        ecken = [l + (np.arange(k) + 0.5) * f for l, k in zip(lo, n)]
        p = np.stack(np.meshgrid(*ecken, indexing="ij"), -1)
        d = koerper(p)
        voll = d <= 0
        nebel = rauschen(voll.shape, 9.0 / f * 0.5, 40 + saat, 4)
        zart = rauschen(voll.shape, 3.4 / f * 0.5, 70 + saat, 3)
        k = np.clip((nebel - 0.30) * 1.7 + (zart - 0.5) * 0.6, 0, 1)
        h = np.zeros(voll.shape) if licht is None else np.clip(licht(p), 0, 1)
        h = np.clip(h * (0.80 + 0.5 * (zart - 0.5) + 0.3 * (nebel - 0.5)), 0, 1)
        farbe = _stufen(np.clip(0.12 + 0.88 * k ** 1.15, 0, 1), NACHT)
        farbe = farbe * (1 - h[..., None]) + _stufen(h, GLUT) * h[..., None]
        glanz = np.clip(0.30 + 0.45 * k ** 1.4 + 0.8 * h, 0, 1)
        stern = np.random.default_rng(900 + saat).random(voll.shape)
        an = stern > 0.988
        farbe = np.where(an[..., None], _stufen((stern - 0.988) / 0.012, EIS[1:]), farbe)
        glanz = np.where(an, 1.0, glanz)
        haut = d > -0.95 * f * 1.6
        for a, b, dicke in linien:
            q = _kapsel(p, a, b, 0.0, 0.0)
            l = haut & (q < dicke)
            farbe = np.where(l[..., None], EIS[3] * 0.9 + EIS[2] * 0.1, farbe)
            glanz = np.where(l, 1.0, np.where(haut & (q < dicke + 0.8), np.maximum(glanz, 0.5), glanz))
        mitte = tuple((l + l + k_ * f) / 2 for l, k_ in zip(lo, n))
        self.flaechen += V.gitter(voll, np.clip(farbe, 0, 1), np.clip(glanz, 0, 1), f, mitte=mitte, knochen=nr)
        self.nacht.add(nr)

    def voxel(self, name: str, lo, hi, koerper, f: float = 0.5):
        """Etwas mit eigenen Farben: ``koerper(p)`` liefert (voll, Farbe, Leuchten)."""
        nr = self.nr[name]
        n = [int(round((h - l) / f)) for l, h in zip(lo, hi)]
        p = np.stack(np.meshgrid(*[l + (np.arange(k) + 0.5) * f for l, k in zip(lo, n)], indexing="ij"), -1)
        voll, farbe, glanz = koerper(p)
        self.flaechen += V.gitter(voll, np.clip(farbe, 0, 1), np.clip(glanz, 0, 1), f, mitte=tuple((l + l + k * f) / 2 for l, k in zip(lo, n)), knochen=nr, schatten=False)

    def blatt(self, name: str, p, a, b, bild, glanz, beide: bool = True):
        """Ein flaches Bild aus Licht: Ecke, Kante der Spalten, Kante der Zeilen."""
        nr = self.nr[name]
        p, a, b = (np.array(v, float) for v in (p, a, b))
        n = np.cross(a, b)
        n /= np.linalg.norm(n)
        for weg in (1, -1) if beide else (1,):
            self.flaechen.append(V.Flaeche(p.copy(), a.copy(), b.copy(), n * weg, bild, glanz, nr))


# =============================================================================================
# Bilder aus Licht
# =============================================================================================

def _auge(u, v, iris, offen=1.0):
    """Ein Auge, u/v in −1…1: (Deckung, Farbe, Leuchten)."""
    lid = np.clip(1 - np.abs(u) ** 1.7, 0, 1) ** 0.8 * offen
    drin = np.abs(v) <= lid
    r = np.hypot(u * 1.55, v)
    farbe = np.ones((*u.shape, 3)) * np.array([0.90, 0.97, 1.0])
    farbe = np.where((r < 0.74)[..., None], _stufen(np.clip(r / 0.74, 0, 1), iris), farbe)
    farbe = np.where((np.hypot(u * 4.2, v) < 0.62)[..., None], np.array([0.01, 0.01, 0.05]), farbe)
    farbe = np.where((np.hypot(u * 1.55 - 0.24, v + 0.30) < 0.15)[..., None], 1.0, farbe)
    return drin, farbe


IRIS = (_rgb("#ffe9a0", "#ffb42a", "#e0480c", "#5a1002"), _rgb("#d8ffff", "#3ad8f0", "#1274d8", "#0a1c6a"), _rgb("#ffe0ff", "#f070e8", "#9a28d0", "#300a6a"))


def feder(ln: float, w: float, saat: int, auge: bool, res: int = 4):
    """Eine Feder aus Licht, nach unten hängend: [Zeile, Spalte]. Der Kiel und die Äste sind fest, dazwischen ist sie nur Schein; nahe der Spitze sitzt ein Auge."""
    h, b = int(round(ln * res)), max(5, int(round(w * res)) | 1)
    y, x = np.meshgrid((np.arange(h) + 0.5) / h, ((np.arange(b) + 0.5) / b - 0.5) * 2, indexing="ij")
    rng = np.random.default_rng(saat)
    breit = np.clip(np.interp(y, (0, 0.05, 0.22, 0.60, 0.86, 0.95, 1.0), (0.30, 0.52, 0.84, 1.0, 0.92, 0.66, 0.12)), 0, 1)
    drin = np.abs(x) <= breit
    ast = (y * h * 0.50 - np.abs(x) * b * 0.42) % 3.0
    kiel = np.abs(x) * b / 2 < 0.62
    farbe = _stufen(np.clip(y * 1.02 + np.abs(x) * 0.10 - 0.04, 0, 1), FEDER)
    rand = drin & (np.abs(x) > breit - 2.4 / b)
    stark = 0.13 + 0.13 * (ast < 1.0) + 0.07 * np.sin(y * 9.0) ** 2 + 0.10 * y
    stark = np.where(rand, 0.46 + 0.20 * y, stark)
    stark = np.where(kiel, 0.90 - 0.2 * y, stark)
    fest = kiel & (y < 0.93)
    funke = (rng.random(y.shape) > 0.994) & drin
    stark = np.where(funke, 1.0, stark)
    farbe = np.where((kiel | funke)[..., None], 1.0, farbe)
    deckt = np.where(fest & drin, 1.0, 0.0)
    if auge:
        hoch = w * 0.62 / ln
        u, v = x / 0.86, (y - 0.80) / hoch
        innen, f2 = _auge(v * 1.0, u * 1.0, IRIS[saat % 3], 0.95)                                    # (hochkant: Es schaut aus der Feder)
        hof = np.hypot(u, v) < 1.28
        farbe = np.where((hof & drin)[..., None], np.array([0.72, 0.95, 1.0]), farbe)
        stark = np.where(hof & drin, 0.55, stark)
        farbe = np.where(innen[..., None], f2, farbe)
        stark = np.where(innen, 1.0, stark)
        deckt = np.where(innen, 1.0, np.where(hof, 0.0, deckt))
    stark = np.where(drin, stark, 0.0)
    return np.dstack([np.clip(farbe * 0.92, 0, 1), np.where(drin, deckt, 0.0)]), np.dstack([np.clip(farbe, 0, 1), np.clip(stark, 0, 1)])


def flamme(ln: float, w: float, saat: int, res: int = 4):
    h, b = int(round(ln * res)), max(3, int(round(w * res)) | 1)
    y, x = np.meshgrid((np.arange(h) + 0.5) / h, ((np.arange(b) + 0.5) / b - 0.5) * 2, indexing="ij")
    k = 1 - y                                                                                         # Zeile 0 ist oben: dort ist sie spitz
    breit = np.sin(np.clip(k, 0, 1) * 1.9) ** 0.8 * (0.35 + 0.65 * k ** 0.0) * np.clip((1 - k) * 2.4, 0, 1) ** 0.6 + 0.16 * (y > 0.7)
    breit = np.clip(np.interp(y, (0, 0.2, 0.55, 0.85, 1.0), (0.06, 0.34, 0.80, 1.0, 0.72)), 0, 1)
    drin = np.abs(x + 0.18 * np.sin(y * 7 + saat)) <= breit
    heiss = np.clip(y * 1.15 - np.abs(x) / np.maximum(breit, 0.05) * 0.30, 0, 1)
    farbe = _stufen(heiss, _rgb("#a070ff", "#5a9cff", "#86e2ff", "#e8ffff", "#ffffff"))
    stark = np.where(drin, 0.30 + 0.65 * heiss, 0.0)
    return np.dstack([farbe, np.where(drin & (heiss > 0.62), 1.0, 0.0)]), np.dstack([farbe, stark])


def _scheibe(n: int, fn):
    v, u = np.meshgrid((np.arange(n) + 0.5) / n * 2 - 1, (np.arange(n) + 0.5) / n * 2 - 1, indexing="ij")
    farbe, stark = fn(u, v)
    return np.dstack([farbe, np.zeros((n, n))]), np.dstack([np.clip(farbe, 0, 1), np.clip(stark, 0, 1)])


def strahlen(n: int = 60):
    """Der Schein eines Sterns: acht lange, acht kurze Strahlen (kein Kreuz: alle verschieden lang)."""
    def fn(u, v):
        r, w = np.hypot(u, v), np.degrees(np.arctan2(v, u)) % 360
        stark = np.clip(1 - r * 2.0, 0, 1) ** 1.4
        for i in range(14):
            l = (0.98, 0.62, 0.84, 0.50, 0.92, 0.58, 0.78)[i % 7]
            ab = np.abs((w - i * 360 / 14 + 180) % 360 - 180)
            stark = np.maximum(stark, np.clip(1 - r / l, 0, 1) ** 0.9 * np.clip(1 - ab * np.maximum(r, 0.06) / 1.6, 0, 1))
        return _stufen(np.clip(1.05 - r * 1.1, 0, 1), _rgb("#6a7cff", "#7cd4ff", "#e0fbff", "#ffffff")), stark
    return _scheibe(n, fn)


def galaxie(n: int = 84):
    """Was über seiner Linken schwebt: eine ganze Galaxie."""
    rng = np.random.default_rng(4)
    koerner = rng.random((n, n))

    def fn(u, v):
        r, w = np.hypot(u, v), np.arctan2(v, u)
        arm = 0.5 + 0.5 * np.cos(2 * w - 9.5 * np.sqrt(np.maximum(r, 1e-4)) + 0.8)
        dicht = np.clip(1 - r, 0, 1) ** 1.1 * (0.22 + 0.95 * arm ** 2.2) + np.exp(-(r / 0.13) ** 2) * 1.3
        stern = (koerner > 0.93) & (r < 0.98) & (arm > 0.25)
        farbe = _stufen(np.clip(1.1 - r * 1.15, 0, 1), _rgb("#5a3cff", "#b46cff", "#ff9ce0", "#ffe0b0", "#ffffff"))
        farbe = np.where(stern[..., None], 1.0, farbe)
        return farbe, np.where(stern, np.clip(0.55 + 0.45 * (1 - r), 0, 1), np.clip(dicht, 0, 1)) * (r < 1)
    return _scheibe(n, fn)


# =============================================================================================
# Der Leib
# =============================================================================================

def bauen() -> Wesen:
    W = Wesen()
    for b in ("hips", "belly", "chest", "neck", "head", "arm_r", "forearm_r", "hand_r", "weapon_r", "arm_l", "forearm_l", "hand_l", "weapon_l"):
        W.bein(b)
    spiegel = lambda p: p * np.array([1.0, 1.0, 1.0]) if p is None else np.concatenate([np.abs(p[..., :1]), p[..., 1:]], -1)

    def hips(p):
        q = spiegel(p)
        d = _naht(_ell(p, (0, 0.2, 0.0), (4.2, 3.0, 2.9)), _kapsel(q, (1.6, 1.5, 0), (1.2, 5.0, 0.6), 2.5, 2.0), 1.4)
        return d
    herzlicht = lambda ort, weit, mal=1.0: (lambda p: mal * np.exp(-np.linalg.norm((p - np.array(ort, float)) / weit, axis=-1) ** 2))
    W.leib("hips", (-6, -3.5, -5), (6, 8, 5), hips, saat=1, licht=herzlicht((0, -6, -2), 7.0, 0.5), linien=[((0, -3.4, -3.0), (0, 1.0, -3.1), 0.45), ((-3.4, -0.8, -2.0), (0, 1.0, -3.1), 0.4), ((3.4, -0.8, -2.0), (0, 1.0, -3.1), 0.4)])

    def belly(p):
        q = spiegel(p)
        d = _ell(p, (0, -2.4, 0.1), (4.15, 4.6, 2.75))
        for y0 in (-4.6, -2.6, -0.6):                                                                   # Bauchmuskeln
            d = _naht(d, _ell(q, (1.15, y0, -2.35), (1.15, 1.0, 0.95)), 0.35)
        return _naht(d, _kapsel(q, (3.4, -4.2, 0.2), (3.0, 0.4, 0.2), 1.35, 1.2), 0.8)
    W.leib("belly", (-6, -7, -5), (6, 2.5, 5), belly, saat=2, licht=herzlicht((0, -6.5, -2.5), 6.0, 0.85), linien=[((0, -6.5, -3.2), (0, 1.6, -3.1), 0.42)])

    def chest(p):
        q = spiegel(p)
        d = _ell(p, (0, -3.2, 0.3), (5.2, 4.9, 3.25))
        d = _naht(d, _kapsel(q, (1.5, -4.4, -2.25), (4.1, -5.2, -1.7), 1.75, 1.75), 0.5)
        d = _naht(d, _kapsel(q, (0.9, -7.5, 0.6), (5.4, -6.6, 0.3), 1.45, 1.7), 0.9)
        d = _naht(d, _kapsel(q, (3.2, -2.2, 1.0), (5.0, -5.4, 0.9), 2.0, 2.1), 0.9)
        return np.maximum(d, -(np.hypot(p[..., 0], p[..., 1] + 3.9) - 1.75) - (p[..., 2] > -1.6) * 9)     # die Höhle, in der das Herz brennt
    W.leib("chest", (-8.5, -10, -5.5), (8.5, 2, 5.5), chest, saat=3, licht=herzlicht((0, -3.9, -2.6), 4.6, 1.25), linien=[
        ((0, -1.6, -3.4), (0, 1.6, -3.0), 0.42), ((-1.7, -5.2, -3.9), (-5.9, -6.4, -1.9), 0.42), ((1.7, -5.2, -3.9), (5.9, -6.4, -1.9), 0.42), ((0, -6.2, -3.3), (0, -8.8, -1.4), 0.42),
        ((-5.9, -6.4, 2.2), (0, -5.0, 3.6), 0.42), ((5.9, -6.4, 2.2), (0, -5.0, 3.6), 0.42), ((0, -5.0, 3.6), (0, 1.5, 3.0), 0.42)])
    W.leib("neck", (-3, -3, -3), (3, 2.5, 3), lambda p: _kapsel(p, (0, -2.0, -0.1), (0, 2.0, 0.2), 1.75, 2.1), saat=4, licht=herzlicht((0, 3.0, -2.0), 4.0, 0.8), linien=[((0, 1.5, -2.0), (0, -2.0, -1.8), 0.4)])

    # ------------------------------------------------------------------ Kopf: ein Antlitz aus Nacht, in dem nur die Augen brennen
    def head(p):
        q = spiegel(p)
        d = _ell(p, (0, -4.3, 0.1), (3.15, 3.65, 3.45))
        d = _naht(d, _kapsel(q, (0.5, -0.7, -2.35), (2.0, -2.2, -1.0), 1.15, 1.2), 0.9)                 # Kiefer
        d = _naht(d, _kapsel(q, (0.0, -4.75, -3.0), (2.2, -4.95, -2.2), 0.62, 0.55), 0.5)              # Brauen
        d = _naht(d, _kapsel(p, (0, -4.2, -3.15), (0, -2.75, -3.75), 0.42, 0.58), 0.35)               # Nase
        d = _naht(d, _kapsel(q, (1.5, -2.9, -2.35), (2.4, -3.2, -1.3), 0.75, 0.7), 0.5)                 # Wangen
        d = _naht(d, _kapsel(p, (0, 0.1, -2.7), (0, 1.5, -2.5), 1.25, 0.35), 0.6)                       # Kinn und Bart aus Licht
        return np.maximum(d, -(_ell(q, (1.42, -3.95, -3.3), (1.02, 0.42, 0.9))))
    W.leib("head", (-4.5, -9, -5), (4.5, 2.5, 5), head, f=0.4, saat=5, licht=lambda p: 0.55 * np.exp(-((p[..., 1] - 2.0) / 2.6) ** 2) + 0.7 * np.exp(-((p[..., 1] + 8.6) / 2.4) ** 2)
           + 0.45 * np.exp(-((np.abs(p[..., 0]) - 1.4) ** 2 + (p[..., 1] + 3.95) ** 2) / 1.6) * (p[..., 2] < 0), linien=[((0, -8.0, -1.6), (0, -7.0, -2.9), 0.36)])

    def augen(p):
        q = spiegel(p)
        voll = _ell(q, (1.42, -3.95, -2.9), (1.0, 0.44, 0.5)) <= 0
        kern = _ell(q, (1.35, -3.95, -3.2), (0.42, 0.40, 0.9)) <= 0
        return voll, np.where(kern[..., None], 1.0, np.array([0.62, 0.95, 1.0])), np.ones(voll.shape)
    W.voxel("head", (-3, -5, -4.2), (3, -3, -2.0), augen, f=0.2)
    # das dritte Auge auf der Stirn steht hochkant; es öffnet sich (Knochen auge_stirn)
    W.bein("auge_stirn", "head", (0, -6.05, -3.05))

    def stirn(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        drin, farbe = _auge(y / 1.15, x / 0.62, IRIS[0], 1.0)
        voll = drin & (np.abs(z) < 0.35 * np.sqrt(np.clip(1 - (y / 1.2) ** 2, 0, 1)) + 0.1) & (np.abs(y) < 1.15)
        return voll, farbe, np.ones(voll.shape)
    W.voxel("auge_stirn", (-0.8, -1.3, -0.5), (0.8, 1.3, 0.5), stirn, f=0.2)
    # Flammen statt Haaren
    W.bein("flames", "head", (0, -6.3, 0.5))
    for i in range(18):
        w = i * 20
        ort = euler(0, w, 0) @ np.array([0, 0, -2.75])
        hinten = 0.5 - 0.5 * math.cos(math.radians(w))                                                  # hinten sind sie lang
        b = W.bein(f"flame{i}b", "flames", ort, (-14 - 22 * hinten, 0, 0))
        del b
        ln, br = 6.0 + 7.5 * hinten + 1.9 * (i % 3), 3.1
        bild, glanz = flamme(ln, br, i)
        W.blatt(f"flame{i}b", (-br / 2, -ln + 0.5, 0), (br, 0, 0), (0, ln, 0), bild, glanz)
        bild, glanz = flamme(ln * 0.8, br * 0.8, i + 50)
        W.blatt(f"flame{i}b", (0, -ln * 0.8 + 0.5, -br * 0.4), (0, 0, br * 0.8), (0, ln * 0.8, 0), bild, glanz)

    # ------------------------------------------------------------------ Arme
    for s, sx in (("r", -1), ("l", 1)):
        def arm(p, sx=sx):
            d = _naht(_ell(p, (0.15 * sx, 0.2, 0), (2.35, 2.5, 2.35)), _kapsel(p, (0, 1.0, 0), (0, 7.0, 0), 1.75, 1.35), 0.8)
            d = _naht(d, _ell(p, (0, 3.9, -0.75), (1.45, 2.3, 1.35)), 0.5)
            return _naht(d, _ell(p, (0.1 * sx, 3.6, 0.85), (1.4, 2.4, 1.25)), 0.5)
        W.leib(f"arm_{s}", (-3.5, -3, -3.5), (3.5, 9, 3.5), arm, saat=10 + sx, licht=herzlicht((-3.0 * sx, 0.0, -1.5), 5.0, 0.7), linien=[((0.6 * sx, -1.6, -1.9), (0.3 * sx, 7.0, -1.5), 0.42)])

        def unterarm(p, sx=sx):
            d = _kapsel(p, (0, 0, 0), (0, 6.6, 0), 1.45, 1.05)
            d = _naht(d, _ell(p, (0.25 * sx, 1.9, 0), (1.75, 2.5, 1.65)), 0.6)
            ring = np.maximum(np.abs(p[..., 1] - 5.0) - 0.5, np.hypot(p[..., 0], p[..., 2]) - 1.75)
            return np.minimum(d, ring)
        W.leib(f"forearm_{s}", (-3, -2, -3), (3, 8, 3), unterarm, saat=20 + sx, licht=herzlicht((0, 9.0, 0), 5.5, 0.95), linien=[((0.2 * sx, 0.0, -1.6), (0, 6.4, -1.3), 0.42), ((-1.8, 5.0, -1.2), (1.8, 5.0, -1.2), 0.5), ((-1.8, 5.0, 1.2), (1.8, 5.0, 1.2), 0.5)])
        # Hände: rechts eine Faust, links Faust oder offene Hand
        faust = lambda p: np.minimum(_naht(_ell(p, (0, 1.35, 0), (1.45, 1.55, 1.75)), _kapsel(p, (0, -0.4, 0), (0, 0.6, 0), 1.0, 1.2), 0.5), _kapsel(p, (-0.9 * sx, 0.7, -1.2), (-0.9 * sx, 2.1, -1.0), 0.6, 0.5))
        W.bein(f"fist_{s}", f"hand_{s}")
        W.leib(f"fist_{s}", (-2.4, -1.6, -2.4), (2.4, 3.2, 2.4), faust, f=0.4, saat=30 + sx, licht=lambda p: np.full(p.shape[:3], 0.85), linien=[((-1.4, 2.4, -1.0), (1.4, 2.4, -1.0), 0.35)])
        if s == "l":
            W.bein("open_l", "hand_l")

            def offen(p):
                d = _ell(p, (0, 1.5, 0), (0.75, 1.6, 1.55))
                for i, z in enumerate((-1.25, -0.42, 0.42, 1.2)):
                    d = np.minimum(d, _kapsel(p, (0, 2.6, z), (-0.3, (4.9, 5.3, 5.1, 4.4)[i], z * 1.25), 0.42, 0.30))
                return np.minimum(d, _kapsel(p, (-0.3, 1.0, -1.3), (-1.0, 2.7, -2.3), 0.48, 0.34))
            W.leib("open_l", (-2, -1.2, -3.2), (2, 6, 2.6), offen, f=0.3, saat=41, licht=lambda p: np.full(p.shape[:3], 0.85), linien=[((-0.5, 1.5, 0), (-0.8, 1.5, 0), 0.5)])

    # ------------------------------------------------------------------ das Herz: ein Stern
    W.bein("herz", "chest", (0, -3.9, -2.35))

    def herz(p):
        r = np.linalg.norm(p, axis=-1)
        g = rauschen(r.shape, 4.0, 8, 2)
        return r < 1.45 + 0.35 * (g - 0.5), _stufen(np.clip(1.35 - r / 1.5 + (g - 0.5) * 0.9, 0, 1), _rgb("#7ce0ff", "#d8ffff", "#ffffff")), np.ones(r.shape)
    W.voxel("herz", (-2, -2, -2), (2, 2, 2), herz, f=0.25)
    W.bein("herz_strahl", "herz", (0, 0, -1.9))
    bild, glanz = strahlen()
    W.blatt("herz_strahl", (-7.5, -7.5, 0), (15, 0, 0), (0, 15, 0), bild, glanz)

    # ------------------------------------------------------------------ der Schweif: von der Hüfte abwärts löst er sich in Sterne auf
    vater, ort = "hips", (0.0, 3.6, 0.4)
    for i in range(SCHWEIF):
        u = i / (SCHWEIF - 1)
        b = f"schweif{i}"
        W.bein(b, vater, ort, (7.0 if i else 4.0, 0, 0))
        r0, r1 = (3.5 * (1 - u) ** 0.9 + 0.35), (3.5 * max(0.0, 1 - u - 1 / (SCHWEIF - 1)) ** 0.9 + 0.35)
        ln = 4.4
        rng = np.random.default_rng(300 + i)

        def stueck(p, r0=r0, r1=r1, u=u, i=i, rng=rng):
            x, y, z = p[..., 0], p[..., 1], p[..., 2]
            t = np.clip(y / ln, 0, 1)
            w, q = np.arctan2(z, x), np.hypot(x, z)
            r = r0 + (r1 - r0) * t
            dicht = rng.random(x.shape)
            loest = np.clip((u + t / SCHWEIF) * 1.25 - 0.22, 0, 1)
            kern = (q < r) & (dicht > loest * 0.92)
            wirbel = np.zeros(x.shape, bool)
            for j in range(3):                                                                      # drei Bänder winden sich darum
                ziel = (i + t) * 0.95 + j * 2 * np.pi / 3
                wirbel |= (np.abs((w - ziel + np.pi) % (2 * np.pi) - np.pi) * q < 0.85 * (1 - 0.5 * u)) & (q < r + 1.5 * (1 - 0.5 * u)) & (q > r - 0.5) & (dicht > loest * 0.55)
            voll = (kern | wirbel) & (y > -0.6) & (y <= ln + 0.01)
            nebel = rauschen(x.shape, 7.0, 500 + i, 3)
            k = np.clip((nebel - 0.34) * 1.7 + u * 0.35, 0, 1)
            farbe = np.where(wirbel[..., None], _stufen(np.clip(0.95 - u * 0.75 + (dicht - 0.5) * 0.4, 0, 1), EIS), _stufen(k, NACHT))
            funke = dicht > 0.975
            farbe = np.where(funke[..., None], 1.0, farbe)
            return voll, farbe, np.where(funke, 1.0, np.where(wirbel, 0.95, 0.18 + 0.6 * k ** 1.4 + 0.3 * u))
        W.voxel(b, (-6, -0.5, -6), (6, ln, 6), stueck, f=0.5)
        vater, ort = b, (0.0, ln, 0.0)

    # ------------------------------------------------------------------ zwölf Schwingen
    for k, masse in {**VORN, **HINTEN}.items():
        for s, sx in (("r", -1), ("l", 1)):
            schwinge(W, k, s, sx, masse)

    # ------------------------------------------------------------------ der Speer: ein Strahl, an der Spitze ein Stern
    W.bein("spear", "weapon_r")

    def schaft(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        q = np.hypot(x, z)
        w = np.degrees(np.arctan2(z, x))
        voll = (q < 0.62) & (y < 24) & (y > -30)
        ring = (q < 1.05) & (np.abs((y + 3) % 9 - 4.5) < 0.45) & (np.abs(y) < 22)
        wind = (q < 0.95) & (np.abs((w + y * 24) % 180 - 90) < 24) & (y < 22) & (y > -28)
        ende = (q < 1.3 * np.clip(1 - np.abs(y - 24.5) / 2.2, 0, 1))
        hell = np.where(ring | ende, 1.0, np.where(wind, 0.75, 0.25))
        return voll | ring | wind | ende, _stufen(hell, EIS), np.where(hell > 0.5, 1.0, 0.6)
    W.voxel("spear", (-1.5, -30, -1.5), (1.5, 27, 1.5), schaft, f=0.3)

    def klinge(p):
        x, y, z = np.abs(p[..., 0]), p[..., 1], np.abs(p[..., 2])
        t = np.clip((-28 - y) / 22.0, 0, 1)
        breite = np.interp(t, (0, 0.10, 0.30, 0.55, 1.0), (1.0, 3.0, 2.5, 2.1, 0.05))
        blatt = (x < breite) & (z < 0.62 * (1 - x / np.maximum(breite, 0.05)) + 0.16) & (y < -28) & (y > -50)
        spalt = (x < 0.34) & (y < -33) & (y > -43)
        fluegel = np.zeros(x.shape, bool)
        for a, b, r in (((1.0, -29.0), (6.2, -35.5), 0.95), ((1.0, -28.0), (5.4, -30.6), 0.75), ((0.8, -27.2), (4.4, -26.6), 0.6)):
            q = np.stack([x, y], -1)
            ab = np.array(b) - np.array(a)
            tt = np.clip(((q - np.array(a)) @ ab) / (ab @ ab), 0, 1)
            fluegel |= (np.linalg.norm(q - np.array(a) - tt[..., None] * ab, axis=-1) < r * (1 - 0.8 * tt)) & (z < 0.45)
        stern = np.sqrt(x ** 2 + (y + 28.6) ** 2 + (z * 1.2) ** 2) < 1.9
        schneide = blatt & (x > breite - 0.75)
        voll = (blatt & ~spalt) | fluegel | stern
        farbe = np.where((schneide | stern)[..., None], 1.0, _stufen(np.clip(0.35 + 0.5 * t + 0.2 * (x / 3), 0, 1), EIS))
        return voll, farbe, np.where(schneide | stern, 1.0, np.where(fluegel, 0.85, 0.7))
    W.voxel("spear", (-7.2, -50.4, -1.8), (7.2, -25.2, 1.8), klinge, f=0.3)

    # ------------------------------------------------------------------ die Galaxie über seiner Linken
    W.bein("orb", "hips", (7.97, -6.0, 0.0))
    bild, glanz = galaxie()
    W.blatt("orb", (-7.0, 0, -7.0), (14, 0, 0), (0, 0, 14), bild, glanz)
    W.blatt("orb", (-6.0, -0.45, -6.0), (12, 0, 0), (0, 0, 12), bild, glanz)
    W.blatt("orb", (-5.0, 0.45, -5.0), (10, 0, 0), (0, 0, 10), bild, glanz)
    W.voxel("orb", (-1.2, -1.2, -1.2), (1.2, 1.2, 1.2), lambda p: (np.linalg.norm(p, axis=-1) < 1.05, np.ones(p.shape), np.ones(p.shape[:3])), f=0.3)
    W.bein("orb_ring", "orb")
    ringe(W, "orb_ring", 8.4, 0.5, 20, EIS[1])

    # ------------------------------------------------------------------ drei Bahnen: Welten und Augen kreisen um ihn
    for j, (r, dinge) in enumerate(((27.0, "wawawa"), (34.0, "aawaaw"), (41.0, "wawaawaw"))):
        W.bein(f"wheel{j + 1}", "hips", (0, 0, 0), ((78, 0, 15), (84, 0, -17), (3, 0, 0))[j])
        W.bein(f"wheel{j + 1}t", f"wheel{j + 1}")
        ringe(W, f"wheel{j + 1}t", r, 0.42, 48, EIS[1] if j != 1 else np.array([0.72, 0.5, 1.0]))
        for i, was in enumerate(dinge):
            w = 2 * math.pi * (i + 0.17 * j) / len(dinge)
            n = f"bahn{j + 1}_{i}"
            W.bein(n, f"wheel{j + 1}t", (math.cos(w) * r, math.sin(w) * r, 0), (0, 0, math.degrees(w) + 90))
            if was == "w":
                kugel(W, n, (1.9, 2.5, 2.2, 3.0)[(i + j) % 4], (i * 3 + j) % 5)
            else:
                W.bein(f"auge_b{j + 1}{i}", n)
                W.voxel(f"auge_b{j + 1}{i}", (-4.4, -2.8, -2.0), (4.4, 2.8, 2.0), augapfel(4.1, 2.5, 1.7, IRIS[(i + j) % 3]), f=0.4)
    return W


def augapfel(rx: float, ry: float, rz: float, iris):
    def fn(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        drin, farbe = _auge(x / rx, y / ry, iris, 1.0)
        lid = np.clip(1 - np.abs(x / rx) ** 1.7, 0, 1) ** 0.8 * ry
        voll = drin & (np.abs(z) < rz * np.sqrt(np.clip(1 - (x / rx) ** 2 - (y / ry) ** 2 * 0.8, 0, 1)) + 0.12)
        saum = voll & (np.abs(y) > lid - 0.34)
        return voll, np.where(saum[..., None], np.array([0.62, 0.92, 1.0]), farbe), np.ones(voll.shape)
    return fn


def kugel(W: Wesen, name: str, r: float, art: int):
    farben = (_rgb("#1a2a7a", "#2e6ad0", "#7cc8ff", "#f0ffff"), _rgb("#6a1c0c", "#c8501c", "#f0a050", "#ffe8b8"), _rgb("#2a0a5a", "#7a2cc0", "#d878f0", "#ffe0ff"), _rgb("#0a4a4a", "#1c9a8a", "#7cf0c8", "#f0fff0"),
              _rgb("#5a4a1a", "#c8a048", "#f4dc90", "#fffbe0"))[art]

    def fn(p):
        q = np.linalg.norm(p, axis=-1)
        g = rauschen(q.shape, 7.0, 60 + art, 3)
        streifen = 0.5 + 0.5 * np.sin(p[..., 1] * 2.6 + (g - 0.5) * 5)
        k = np.clip(0.25 + 0.5 * streifen + (g - 0.5) * 0.9, 0, 1)
        return q < r, _stufen(k, farben), 0.35 + 0.45 * k
    W.voxel(name, (-r - 0.25,) * 3, (r + 0.25,) * 3, fn, f=0.5)


def ringe(W: Wesen, name: str, r: float, dick: float, teile: int, farbe):
    """Ein dünner Reif aus Licht: kurze Blätter, in der Ebene und quer dazu."""
    n = 6
    v, u = np.meshgrid((np.arange(n) + 0.5) / n * 2 - 1, (np.arange(4) + 0.5) / 4, indexing="ij")
    stark = np.clip(1.1 - np.abs(v) ** 1.0 * 1.1, 0, 1)
    f = np.ones((*v.shape, 3)) * farbe * 0.6 + 0.4
    bild, glanz = np.dstack([f, np.zeros(v.shape)]), np.dstack([f, stark])
    for i in range(teile):
        a, b = 2 * math.pi * i / teile, 2 * math.pi * (i + 1) / teile
        p0, p1 = np.array([math.cos(a), math.sin(a), 0]) * r, np.array([math.cos(b), math.sin(b), 0]) * r
        m = (p0 + p1) / np.linalg.norm(p0 + p1)
        W.blatt(name, p0 - m * dick, p1 - p0, m * 2 * dick, bild, glanz)
        W.blatt(name, p0 - np.array([0, 0, dick]), p1 - p0, (0, 0, 2 * dick), bild, glanz)


def schwinge(W: Wesen, k: int, s: str, sx: int, masse):
    l1, l2, l3, np_, lp, ns, ls, w = masse
    x, y, z = WURZELN[k]
    (rx, ry, rz), falte = RUHE[k]
    a, b, c = f"w{k}_{s}", f"w{k}_{s}_b", f"w{k}_{s}_c"
    b_ = b
    W.bein(a, "chest", (x * sx, y, z), (rx, ry * sx, rz * sx))
    lage = lagen_der_schwinge(k, sx, falte, np_, ns)
    W.bein(b, a, (l1 * sx, 0, 0), lage[b])
    W.bein(c, b, (l2 * sx, 0, 0), lage[c])
    g = l1 / 8.6
    # der Knochen der Schwinge: ein Ast aus Nacht, an jedem Gelenk ein Auge
    for bone, ln, r0, r1 in ((a, l1, 1.25, 1.0), (b, l2, 1.0, 0.75), (c, l3, 0.75, 0.25)):
        def ast(p, ln=ln, r0=r0 * g ** 0.5, r1=r1 * g ** 0.5):
            return _kapsel(p, (0, 0, 0), (ln * sx, 0, 0), r0, r1)
        lo, hi = sorted((-1.5 * sx, (ln + 1.0) * sx))
        W.leib(bone, (lo, -2, -2), (hi, 2, 2), ast, f=0.5, saat=100 + k * 3 + (sx > 0), linien=[((0, 0, -0.9), (ln * sx, 0, -0.6), 0.45)],
               licht=lambda p, b=bone: np.full(p.shape[:3], {a: 0.55, b_: 0.42, c: 0.34}[b]))
    for i in range(np_):
        u = i / (np_ - 1)
        n = f"w{k}_{s}_p{i}"
        W.bein(n, c, (sx * (-0.2 + l3 * 0.98 * u), 0.5 * g, 0.55 - 0.15 * i), lage[n])
        ln, br = lp * (0.70 + 0.30 * math.sin(math.pi * (0.16 + 0.60 * u))), w * (1.10 - 0.16 * u) * 1.18
        bild, glanz = feder(ln, br, k * 100 + i, True)
        W.blatt(n, (-br / 2, -0.4, 0), (br, 0, 0), (0, ln, 0), bild, glanz)
    for i in range(ns):
        u = i / (ns - 1)
        n = f"w{k}_{s}_s{i}"
        W.bein(n, b, (sx * (0.2 + (l2 - 0.6) * u), 0.6 * g, 0.55 - 0.14 * i), lage[n])
        ln, br = ls * (0.80 + 0.20 * u), w * 1.10
        bild, glanz = feder(ln, br, k * 100 + 40 + i, i % 2 == 1)
        W.blatt(n, (-br / 2, -0.4, 0), (br, 0, 0), (0, ln, 0), bild, glanz)
    for i in range(4):
        u = i / 3
        n = f"schulter{k}{s}{i}"
        W.bein(n, a, (sx * (1.6 + (l1 - 2.2) * u), 0.5 * g, 0.5 - 0.16 * i), (-3, 7 * sx, sx * (20 - 22 * u)))
        ln, br = ls * (0.50 + 0.30 * u), w
        bild, glanz = feder(ln, br, k * 100 + 70 + i, False)
        W.blatt(n, (-br / 2, -0.4, 0), (br, 0, 0), (0, ln, 0), bild, glanz)
    # Deckfedern: zwei Reihen kurzer Federn über den Kielen
    for bone, ln, zahl in ((a, l1, 4), (b, l2, 5), (c, l3, 3)):
        for reihe, (hoch, weit) in enumerate(((0.44, 0.0), (0.27, 0.5))):
            for i in range(zahl):
                u = (i + 0.5 * reihe + 0.3) / zahl
                n = f"deck_{bone}_{reihe}{i}"
                neig = {a: 12 - 12 * u, b: 2 - 8 * u, c: -10 - 46 * u}[bone]
                l = ls * hoch
                br = ln / zahl * 1.45
                W.bein(n, bone, (sx * ln * min(1.0, u), 0.3 * g, -0.75 - 0.25 * reihe), (0, 0, sx * neig))
                bild, glanz = feder(l, br, k * 100 + 80 + i + 7 * reihe, False)
                W.blatt(n, (-br / 2, -0.5, 0), (br, 0, 0), (0, l, 0), bild, glanz)
    for bone, groesse, iris in ((b, 1.0, k % 3), (c, 1.25, (k + 1) % 3)):
        n = f"auge_{bone}"
        q = groesse * g ** 0.6
        W.bein(n, bone, (0, 0.1, -0.6))
        W.voxel(n, (-3.0 * q, -2.0 * q, -1.6 * q), (3.0 * q, 2.0 * q, 1.6 * q), augapfel(2.7 * q, 1.7 * q, 1.5 * q, IRIS[iris]), f=0.4 * q)


def lagen_der_schwinge(k: int, sx: int, falte: float, np_: int, ns: int) -> dict:
    """Wie S.wing_pose, für beliebig viele Federn."""
    s = "l" if sx > 0 else "r"
    out = {f"w{k}_{s}_b": (0, 0, sx * (26 + 98 * falte)), f"w{k}_{s}_c": (0, 0, -sx * (20 + 122 * falte))}
    for i in range(np_):
        u = i / (np_ - 1)
        out[f"w{k}_{s}_p{i}"] = (-3.0, 7.0 * sx, -sx * ((4.0 + 74.0 * u ** 0.9) * (1 - falte) + (-50.0 + 7.0 * u) * falte))
    for i in range(ns):
        u = i / (ns - 1)
        out[f"w{k}_{s}_s{i}"] = (-3.0, 7.0 * sx, -sx * ((-7.0 + 10.0 * u) * (1 - falte) + (20.0 + 4.0 * u) * falte))
    return out


# =============================================================================================
# Vorschau und Ausgabe
# =============================================================================================

def vorschau(W: Wesen, aus: str, blicke=((24, 6, 9.0), (-150, 10, 9.0)), groesse=(900, 900), ziel=(0, 0.6, 0), haltung=None):
    """Wie im Spiel: erst der feste Leib, dann alles Licht darüber (es hellt auf)."""
    from pathlib import Path

    from PIL import Image

    from .. import stage as st
    eigen = Path("/tmp/vs/schrolli/render.c")
    if eigen.exists():
        st._SRC = eigen
    plaetze, bild, glanz = V.packen(W.flaechen, 512)
    lage = lagen(W.knochen, haltung)
    bilder = []
    for yaw, pitch, dist in blicke:
        s = st.Stage(*groesse, ss=2, sky=((4, 5, 18), (16, 14, 44)))
        s.camera(yaw=yaw, pitch=pitch, dist=dist, target=ziel)
        co, uv, nn = [], [], []
        for f, (u, v, w, h) in zip(W.flaechen, plaetze):
            r, t = lage[f.knochen]
            co.append(np.array([f.p, f.p + f.a, f.p + f.a + f.b, f.p + f.b]) @ r.T + t)
            uv.append([(u, v), (u + w, v), (u + w, v + h), (u, v + h)])
            nn.append(r @ f.n)
        co, uv, nn = np.array(co), np.array(uv, float), np.array(nn)
        auge = s.target - s.cam.T @ np.array([0, 0, s.dist])
        vorn = np.einsum("ni,ni->n", nn, co.mean(axis=1) - auge) < 0
        licht = np.ones((len(co), 3)) * 0.85
        s._emit(co[vorn], uv[vorn], licht[vorn], bild, None)
        leuchtet = np.array([f.glanz[..., 3].max() > 0.1 for f in W.flaechen]) & vorn
        s._emit(co[leuchtet], uv[leuchtet], np.ones((int(leuchtet.sum()), 3)), glanz, None, blend=1, opacity=0.8)
        bilder.append(s.image())
    o = Image.new("RGB", (groesse[0] * len(bilder), groesse[1]))
    for i, b in enumerate(bilder):
        o.paste(b, (i * groesse[0], 0))
    o.save(aus, quality=90)


def bildnis(groesse: int = 448):
    """Kopf und Schultern auf durchsichtigem Grund (für seine Leiste)."""
    from PIL import Image

    from .. import stage as st
    W = bauen()
    nah = {n for n in W.nr if n in ("head", "neck", "chest", "arm_r", "arm_l", "herz", "herz_strahl", "auge_stirn", "flames") or n.startswith("flame")}
    teile = [f for f in W.flaechen if W.knochen[f.knochen][0] in nah]
    plaetze, bild, glanz = V.packen(teile, 512)
    lage = lagen(W.knochen, {"head": euler(6, 0, 0)})
    s = st.Stage(groesse, groesse, ss=2, sky=((6, 10, 30), (10, 16, 44)))
    s.camera(yaw=20, pitch=2, dist=1.75, target=(0.0, -15.6, 0.0))
    co, uv, nn = [], [], []
    for f, (u, v, w, h) in zip(teile, plaetze):
        r, t = lage[f.knochen]
        co.append(np.array([f.p, f.p + f.a, f.p + f.a + f.b, f.p + f.b]) @ r.T + t)
        uv.append([(u, v), (u + w, v), (u + w, v + h), (u, v + h)])
        nn.append(r @ f.n)
    co, uv, nn = np.array(co), np.array(uv, float), np.array(nn)
    auge = s.target - s.cam.T @ np.array([0, 0, s.dist])
    vorn = np.einsum("ni,ni->n", nn, co.mean(axis=1) - auge) < 0
    s._emit(co[vorn], uv[vorn], np.ones((int(vorn.sum()), 3)), bild, None)
    fest = (s.z > 0).copy()
    s._emit(co[vorn], uv[vorn], np.ones((int(vorn.sum()), 3)), glanz, None, blend=1, opacity=0.9)
    img = s.image().convert("RGBA")
    hell = np.asarray(img.convert("L")).astype(float)
    alpha = np.asarray(Image.fromarray((fest * 255).astype(np.uint8)).resize((groesse, groesse), Image.LANCZOS)).astype(float)
    img.putalpha(Image.fromarray(np.maximum(alpha, np.clip((hell - 40) * 3.0, 0, 255)).astype(np.uint8)))
    return img


def main(was):
    W = bauen()
    aus = next((w[6:] for w in was if w.startswith("schau=")), None)
    if aus:
        vorschau(W, aus)
        print(len(W.flaechen), "Flächen,", len(W.knochen), "Knochen")
        return
    print(V.schreiben("stern", W.knochen, W.flaechen, breite=512, nacht=W.nacht))


if __name__ == "__main__":
    main(sys.argv[1:])
