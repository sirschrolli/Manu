"""
Die Kolosse der Schöpfung (seit 2.0): steinerne Wächter am Rand von Schrollis Hof, vierzig Blöcke hoch, beide Hände auf dem Knauf eines Schwerts. Im Kampf erwachen sie. Hier wird ihr
Leib geformt (Flügelhelm, Brustpanzer mit Sonne, langes Gewand in Falten, Schwingen aus Stein); bewegt werden sie im Spiel (CreatorColossusRenderer).

    python3 -B -m tools.entitygen.rulers.koloss [schau=AUS.jpg]

Maße: eine Einheit ist ein halber Block, die Füße stehen auf y = 0, oben ist −y, vorn −z, links +x.
"""
from __future__ import annotations

import math
import sys

import numpy as np

from ..stage import euler
from . import voxelnetz as V
from .rig import quat
from .schoepfer_dinge import _kapsel, _rgb, _stufen, lagen, rauschen, spiegeln

STEIN = _rgb("#6f6c78", "#9c98a2", "#c9c5c8", "#e9e6e2", "#fbfaf6")
GOLD = _rgb("#6a4208", "#a8741a", "#dba638", "#f6d878", "#fff6d0")
LICHT = np.array([1.0, 0.95, 0.78])
SCHULTER, HUEFTE, HALS = (14.0, -53.0, 1.0), (0.0, -36.0, 0.0), (0.0, -58.5, 0.5)
OBER, UNTER = 14.0, 13.0


class Leib:
    def __init__(self, f: float):
        self.f = f
        self.knochen, self.flaechen = [], []

    def teil(self, name, eltern, ort, lo, hi, koerper, q=(0.0, 0.0, 0.0, 1.0), f=None):
        """``koerper(p)`` liefert (voll, gold, licht): wo Stein ist, wo er vergoldet ist, wo er glüht, wenn er erwacht."""
        f = f or self.f
        nr = len(self.knochen)
        self.knochen.append((name, eltern, tuple(ort), tuple(q)))
        n = [int(round((h - l) / f)) for l, h in zip(lo, hi)]
        ecken = [np.asarray(l) + (np.arange(k) + 0.5) * f for l, k in zip(lo, n)]
        p = np.stack(np.meshgrid(*ecken, indexing="ij"), -1)
        voll, gold, licht = koerper(p)
        korn = rauschen(voll.shape, 7.0 / f * 0.75, 11 + nr)
        fein = np.random.default_rng(nr).random(voll.shape)
        y = p[..., 1]
        hell = 0.62 + 0.42 * (korn - 0.5) + 0.10 * (fein - 0.5)
        hell = hell - 0.20 * np.clip(rauschen(voll.shape, 3.0 / f, 77 + nr) - 0.60, 0, 1) * 2.0                 # Flechten und Verwitterung
        farbe = np.where(gold[..., None], _stufen(0.58 + 0.5 * (korn - 0.5) + 0.12 * (fein - 0.5), GOLD), _stufen(np.clip(hell, 0, 1), STEIN))
        # feine Risse, die glühen, wenn er erwacht
        r1 = np.abs(rauschen(voll.shape, 8.0 / f, 31 + nr) - 0.5)
        riss = (r1 < 0.012) & ~gold
        glanz = np.where(licht, 1.0, np.where(riss, 0.85, 0.0))
        farbe = np.where(licht[..., None], LICHT, np.where(riss[..., None], farbe * 0.72 + LICHT * 0.10, farbe))
        mitte = tuple((l + l + k * f) / 2 for l, k in zip(lo, n))
        self.flaechen += V.gitter(voll, np.clip(farbe, 0, 1), glanz, f, mitte=mitte, knochen=nr)
        return nr


def bauen(f: float = 0.9):
    L = Leib(f)
    nichts = lambda s: np.zeros(s, bool)

    # ------------------------------------------------------------------ Gewand und Füße
    def gewand(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        t = np.clip(-y / 36.0, 0, 1)
        w = np.degrees(np.arctan2(z, x))
        falte = np.sin(np.radians(w * 11.0) + 0.6 * np.sin(y * 0.16)) * (1.5 - 1.1 * t) + 0.5 * np.sin(np.radians(w * 23.0)) * (1 - t)
        rx, rz = 15.0 - 5.6 * t ** 0.8 + falte, 12.0 - 5.2 * t ** 0.8 + falte
        d = np.sqrt((x / np.maximum(1, rx)) ** 2 + (z / np.maximum(1, rz)) ** 2)
        voll = (d < 1) & (y <= 0) & (y > -37)
        # vorn eine Bahn mit Goldsaum, darauf eine Sonne
        bahn = (np.abs(x) < 5.4 - t * 1.4) & (z < 0) & (d < 1.10) & (y > -35) & (y < -2.0 - np.abs(x) * 0.7)
        saum = bahn & ((np.abs(x) > 4.3 - t * 1.4) | (y > -3.6 - np.abs(x) * 0.7))
        ds = np.hypot(x, y + 17)
        sonne = bahn & ((ds < 2.0) | (ds < 4.0) & (np.abs(np.degrees(np.arctan2(y + 17, x)) % 45 - 22.5) < 9))
        fuss = np.zeros(x.shape, bool)
        for s in (-1, 1):
            fuss |= _kapsel(p, (s * 6.0, -2.0, -6), (s * 6.8, -1.6, -15.5), 3.2, 2.3) < 0
        fuss &= y <= 0
        rand = voll & (y > -2.4) & (d > 0.84)
        guertel = (y < -33.5) & (y > -37.5) & (np.hypot(x / 10.6, z / 8.0) < 1)
        schnalle = (np.hypot(x, y + 35.5) < 2.9) & (z < -6) & (z > -9.4)
        return voll | bahn | fuss | guertel | schnalle, saum | sonne | rand | guertel & ((y < -36.4) | (y > -34.4)) | schnalle & (np.hypot(x, y + 35.5) > 1.8) | fuss & (z < -14.4), schnalle & (np.hypot(x, y + 35.5) <= 1.8)
    becken = L.teil("becken", -1, (0, 0, 0), (-18, -38, -18), (18, 0, 16), gewand)

    # ------------------------------------------------------------------ Brust
    def brust(p):
        x, y, z = p[..., 0], p[..., 1] - 36.0, p[..., 2]                                             # (wieder in Maßen des ganzen Leibs)
        t = np.clip((-y - 36.0) / 20.0, 0, 1)
        rx, rz = 9.4 + 4.6 * np.sin(t * 1.7), 6.6 + 1.6 * np.sin(t * 2.6)
        leib = (np.sqrt((x / rx) ** 2 + (z / rz) ** 2) < 1) & (y < -35.5) & (y > -57.0)
        for s in (-1, 1):                                                                            # Brustmuskeln des Panzers, darunter der Bauch
            leib |= _kapsel(p, (s * 4.0, -14.6, -5.6), (s * 7.6, -15.8, -4.4), 3.9, 3.5) < 0
            for k in range(3):
                leib |= _kapsel(p, (s * 1.9, -3.4 - k * 3.3, -6.3), (s * 3.9, -3.4 - k * 3.3, -5.7), 1.55, 1.4) < 0
        kragen = (np.hypot(x / 9.5, z / 7.2) < 1) & (np.hypot(x / 7.0, z / 5.2) > 1) & (y < -55.0) & (y > -59.5 + 0.35 * np.abs(x))
        nacken = (np.hypot(x / 5.2, (z - 0.5) / 4.8) < 1) & (y < -55) & (y > -60)
        ds = np.hypot(x, p[..., 1] + 14.8)
        a = np.degrees(np.arctan2(p[..., 1] + 14.8, x))
        zeichen = (z < -7.0) & (z > -10.6) & ((ds < 2.3) | (ds < 5.2) & (np.abs(a % 30 - 15) < 7.5 - ds))
        kante = leib & (((y > -37.4)) | (np.abs(np.abs(x) - 0.0) < 0.5) & (z < -5.8) & (y > -44))
        return leib | kragen | nacken | zeichen, zeichen & (ds >= 1.5) | kragen & (y < -57.2 + 0.35 * np.abs(x)) | kante, zeichen & (ds < 1.5)
    brust_ = L.teil("brust", becken, HUEFTE, (-15, -24, -11), (15, 1.5, 10), brust)

    # ------------------------------------------------------------------ Kopf: Helm mit Visier, Kamm und Schwingen
    def kopf(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        schaedel = (np.sqrt((x / 5.0) ** 2 + ((y + 6.4) / 6.6) ** 2 + ((z + 0.2) / 5.7) ** 2) < 1)
        kinn = (_kapsel(p, (0, -2.4, -2.4), (0, -0.6, -4.2), 3.3, 1.9) < 0)
        kamm = (np.abs(x) < 0.95) & (np.hypot(y + 7.0, z - 0.6) < 10.4) & (np.hypot(y + 7.0, z - 0.6) > 5.8) & (y < -6.2 + 0.9 * np.maximum(0, z)) & (z > -5.5)
        # das Gesicht: ein Schlitz quer für die Augen, einer hinab
        vorn = (z < -2.6) & schaedel
        schlitz = vorn & ((np.abs(y + 6.9 + np.abs(x) * 0.16) < 0.72) & (np.abs(x) > 0.9) & (np.abs(x) < 3.9))
        nase = vorn & (np.abs(x) < 0.55) & (y > -6.0) & (y < -1.6)
        reif = schaedel & (np.abs(y + 9.0) < 0.75)
        brauen = (z < -3.6) & (np.sqrt((x / 5.5) ** 2 + ((y + 6.4) / 6.9) ** 2 + ((z + 0.2) / 6.3) ** 2) < 1) & (np.abs(y + 8.3 - np.abs(x) * 0.22) < 0.62)
        fl = np.zeros(x.shape, bool)
        for s in (-1, 1):                                                                            # Schwingen am Helm: je vier Federn
            for k in range(4):
                fl |= _kapsel(p, (s * 4.8, -7.6 + k * 1.15, 0.2 + k * 0.3), (s * (7.4 - k * 0.5), -17.4 + k * 3.7, 4.6 + k * 0.7), 0.95, 0.42) < 0
        voll = schaedel | kinn | kamm | brauen | fl
        return voll, kamm & (np.hypot(y + 7.0, z - 0.6) > 9.3) | reif | brauen | fl & (y < -13.0), schlitz | nase
    L.teil("kopf", brust_, tuple(np.array(HALS) - np.array(HUEFTE)), (-9, -19, -8), (9, 1.8, 13), kopf, f=f * 0.84)

    # ------------------------------------------------------------------ Arme (die linke Seite; die rechte ist ihr Spiegelbild)
    def ober(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        arm = _kapsel(p, (0, 0, 0), (0, OBER, 0), 3.5, 2.9) < 0
        d = np.sqrt((x / 6.6) ** 2 + ((y + 0.2) / 6.0) ** 2 + (z / 6.4) ** 2)
        platte = np.zeros(x.shape, bool)
        gold = np.zeros(x.shape, bool)
        for k in range(3):                                                                           # drei Schuppen übereinander
            r = 1.0 - k * 0.0
            zone = (d < r + 0.02) & (d > 0.70) & (y < 1.6 + k * 2.3) & (y > -6.4 + k * 2.6) & (x > -3.5 + k * 0.6)
            s = (np.sqrt(((x + 0.4 * k) / (6.9 - 0.5 * k)) ** 2 + ((y - 1.9 * k) / 5.8) ** 2 + (z / (6.6 - 0.35 * k)) ** 2) < 1) & (y < 0.9 + k * 2.6) & (x > -3.2)
            platte |= s
            gold |= s & (y > -0.3 + k * 2.6)
        reif = (np.hypot(x, z) < 3.9) & (np.abs(y - 10.6) < 0.9)
        return arm | platte | reif, gold | reif, nichts(x.shape)

    def unter(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        arm = _kapsel(p, (0, 0, 0), (0, UNTER - 1, 0), 3.0, 2.3) < 0
        schiene = (np.hypot(x / 3.9, z / 3.7) < 1) & (y > 2.2) & (y < 11.6)
        rille = schiene & (np.abs(np.degrees(np.arctan2(z, x)) % 60 - 30) < 6)
        kappe = np.sqrt(x ** 2 + y ** 2 + (z - 1.0) ** 2) < 3.9
        faust = (np.maximum(np.maximum(np.abs(x) / 2.9, np.abs(y - UNTER) / 2.8), np.abs(z) / 3.1) < 1) & (np.abs(x) + np.abs(y - UNTER) + np.abs(z) < 7.2)
        return arm | schiene | kappe | faust, schiene & ((y < 3.3) | (y > 10.5)) | kappe & (np.hypot(x, y) < 1.7) & (z > 3), rille & (y > 3.3) & (y < 10.5) & (np.abs(y - 7) < 2.0)

    for s, e in ((1, "l"), (-1, "r")):
        sp = (lambda fn: fn) if s > 0 else (lambda fn: (lambda p: fn(p * np.array([-1.0, 1.0, 1.0]))))
        o = L.teil("ober_" + e, brust_, (s * SCHULTER[0], SCHULTER[1] - HUEFTE[1], SCHULTER[2]), (-8, -7, -8), (8, 18, 8), sp(ober))
        L.teil("unter_" + e, o, (0, OBER, 0), (-5, -5, -5), (5, 17.5, 6), sp(unter))

    # ------------------------------------------------------------------ das Schwert: Griff im Ursprung, die Klinge zeigt nach +y
    def schwert(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        griff = (np.hypot(x, z) < 1.15) & (y > -8.5) & (y < 6.0)
        knauf = np.sqrt(x ** 2 + (y + 9.8) ** 2 + z ** 2) < 2.5
        breit = 4.3 - 0.9 * np.clip((y - 8) / 48.0, 0, 1)
        spitze = np.clip((y - 50.0) / 11.0, 0, 1)
        breit = breit * (1 - spitze)
        klinge = (y > 6) & (y < 61) & (np.abs(x) < breit) & (np.abs(z) < 1.45 * (1 - np.abs(x) / np.maximum(0.3, breit)) ** 0.6 + 0.25)
        kehle = klinge & (np.abs(x) < 0.8) & (y > 9) & (y < 44)
        parier = (np.abs(y - 6.0 + 0.10 * np.abs(x)) < 1.35 - 0.05 * np.abs(x)) & (np.abs(x) < 11.0) & (np.abs(z) < 1.5)
        enden = np.sqrt((np.abs(x) - 11.0) ** 2 + (y - 4.9) ** 2 + z ** 2) < 1.9
        stein = np.sqrt(x ** 2 + (y - 6.0) ** 2 + (np.abs(z) - 1.2) ** 2) < 1.7
        ring = griff & (np.abs((y + 1.2) % 3.6 - 1.8) < 0.5)
        schrift = kehle & (np.sin(y * 1.9) > -0.1)
        return griff | knauf | klinge | parier | enden | stein, knauf | parier | enden | ring | klinge & (np.abs(x) > breit - 0.9) & (y > 8), schrift | stein | knauf & (np.abs(x) < 1.0) & (np.abs(y + 9.8) < 1.0)
    L.teil("schwert", -1, (0, -46.0, -15.0), (-13.5, -13, -3.6), (13.5, 61.2, 3.6), schwert, f=f * 0.9)

    # ------------------------------------------------------------------ Schwingen aus Stein: je zwei Lagen Federn
    for s, e in ((1, "l"), (-1, "r")):
        def schwinge(p, s=s):
            p = p * np.array([float(s), 1.0, 1.0])
            x, y, z = p[..., 0], p[..., 1], p[..., 2]
            voll, gold = np.zeros(x.shape, bool), np.zeros(x.shape, bool)
            voll |= _kapsel(p, (0, 0, 0), (9.0, -9.0, 2.0), 2.7, 2.2) < 0
            voll |= _kapsel(p, (9.0, -9.0, 2.0), (17.0, -5.0, 3.0), 2.2, 1.5) < 0
            gold |= (_kapsel(p, (9.0, -9.0, 2.0), (17.0, -5.0, 3.0), 2.2, 1.5) < 0) & (z < 1.6)
            for lage, (n, von, lang, tief) in enumerate(((9, 0.0, 40.0, 3.4), (8, 0.06, 22.0, 1.7))):
                for k in range(n):
                    u = von + (1 - von) * k / (n - 1)
                    if u < 0.52:
                        q = np.array([0, 0, 0]) + (np.array([9.0, -9.0, 2.0])) * (u / 0.52)
                    else:
                        q = np.array([9.0, -9.0, 2.0]) + np.array([8.0, 4.0, 1.0]) * ((u - 0.52) / 0.48)
                    w = math.radians(86.0 - 30.0 * u)
                    l = lang * (0.62 + 0.42 * u)
                    e_ = q + np.array([math.cos(w) * l, math.sin(w) * l, 0.0])
                    a, b = np.array([*q[:2], tief]), np.array([*e_[:2], tief + 0.8])
                    ab = b - a
                    t = np.clip(((p - a) @ ab) / (ab @ ab), 0, 1)
                    quer = (x - a[0]) * -ab[1] / np.linalg.norm(ab[:2]) + (y - a[1]) * ab[0] / np.linalg.norm(ab[:2])
                    breite = 2.5 * (1 - np.clip((t - 0.80) / 0.20, 0, 1) ** 1.6)
                    feder = (np.abs(quer) < breite) & (np.abs(z - tief - 0.8 * t - 0.35 * (k % 2)) < 0.85) & (t > 0) & (t < 1)
                    voll |= feder
                    gold |= feder & (np.abs(quer) < 0.5) & (t < 0.94)
            return voll, gold, nichts(x.shape)
        lo, hi = ((-3.5, -12.5, -1.6), (44, 40, 6.2)) if s > 0 else ((-44, -12.5, -1.6), (3.5, 40, 6.2))
        L.teil("schwinge_" + e, brust_, (s * 4.5, -15.0, 6.5), lo, hi, schwinge)
    return L.knochen, L.flaechen


# =============================================================================================

def _faerben(stein, gold, licht):
    """Andere Höfe, anderer Stein: nach der Helligkeit umgefärbt."""
    def fn(bild, glanz):
        for im in (bild, glanz):
            a = im[..., :3].astype(float) / 255
            hell = a @ np.array([0.35, 0.50, 0.15])
            gelb = (a[..., 0] - a[..., 2]) > 0.16
            leuchtet = glanz[..., 3] > 200
            neu = np.where(gelb[..., None], _stufen(hell, gold), _stufen(hell, stein))
            neu = np.where(leuchtet[..., None], licht, neu)
            im[..., :3] = np.round(np.clip(neu, 0, 1) * 255).astype(np.uint8)
        return bild, glanz
    return fn


FORMEN = {"_1": lambda a, b: (a, b),
          "_2": _faerben(_rgb("#0a0716", "#1c1434", "#33275a", "#57458c", "#8c78c4"), _rgb("#2a1a5a", "#5a3aa8", "#9068e0", "#c8b0ff", "#f4ecff"), np.array([0.82, 0.72, 1.0])),
          "_3": _faerben(_rgb("#140a08", "#2a1712", "#45271c", "#6b3d28", "#94583a"), _rgb("#5a2204", "#a84c0a", "#ee8a1c", "#ffc850", "#fff0b0"), np.array([1.0, 0.72, 0.28]))}


def arme(schulter, griff, hinten):
    """Zwei Gelenke: dreht Ober- und Unterarm so, dass die Faust am Griff liegt (Drehungen 3×3, im Raum des Leibs)."""
    d = np.array(griff, float) - np.array(schulter, float)
    weit = min(np.linalg.norm(d), (OBER + UNTER) * 0.998)
    n = d / np.linalg.norm(d)
    c = np.clip((OBER ** 2 + weit ** 2 - UNTER ** 2) / (2 * OBER * weit), -1, 1)
    h = np.array(hinten, float)
    h = h - n * (h @ n)
    h /= np.linalg.norm(h)
    ellbogen = np.array(schulter) + n * OBER * c + h * OBER * math.sqrt(1 - c * c)

    def zeig(v, h):
        y = v / np.linalg.norm(v)
        z = h - y * (h @ y)
        z /= np.linalg.norm(z)
        return np.stack([np.cross(y, z), y, z], 1)
    return zeig(ellbogen - np.array(schulter), h), zeig(np.array(griff) - ellbogen, h)


def haltung(k, griff=(0, -46, -15), klinge=(0.0, 1.0, 0.0), brust=(0, 0, 0), kopf=(0, 0, 0), weit=0.0):
    """Ruhelage (für die Vorschau): beide Fäuste am Griff."""
    rb = euler(*brust)
    hueft = np.array(HUEFTE)
    out = {"brust": rb, "kopf": euler(*kopf)}
    y = np.array(klinge, float) / np.linalg.norm(klinge)
    x = np.array([1.0, 0, 0]) - y * y[0]
    x /= np.linalg.norm(x)
    rs = np.stack([x, y, np.cross(x, y)], 1)
    for s, e, am in ((1, "l", -2.4), (-1, "r", 2.4)):
        sch = np.array([s * SCHULTER[0], SCHULTER[1] - HUEFTE[1], SCHULTER[2]])
        ziel = rb.T @ (np.array(griff) + rs @ np.array([0, am, 0]) - hueft)
        o, u = arme(sch, ziel, (s * 0.8, 0.5, 0.6))
        out["ober_" + e], out["unter_" + e] = o, o.T @ u
        out["schwinge_" + e] = euler(0, s * (18 + 30 * weit), s * -24 * weit)
    return out, (np.array(griff, float), rs)


def main(was):
    bild = next((w.split("=")[1] for w in was if w.startswith("schau=")), None)
    k, f = bauen()
    if not bild:
        print("koloss", V.schreiben("koloss", k, f, FORMEN))
        return
    from PIL import Image
    teile = []
    for i, (blicke, kw) in enumerate(((((18, 6), (115, 6)), {}), (((200, 8),), {}), (((25, 4),), dict(griff=(2, -74, -4), klinge=(0.15, -0.9, 0.55), brust=(-10, 14, 0), weit=1.0)),
                                      (((70, 10),), dict(griff=(0, -40, -26), klinge=(0.0, 0.42, -1.0), brust=(34, 0, 0), kopf=(-14, 0, 0), weit=0.6)))):
        dreh, (ort, rs) = haltung(k, **kw)
        l = lagen(k, dreh)
        nr = [n for n, *_ in k].index("schwert")
        l[nr] = (rs, ort)
        V.schau(f, f"/tmp/vs/schrolli/_k{i}.jpg", blicke, 620, 15.5 if i < 2 else 19.0, ziel=(0, -38, -8), lagen=l)
        teile.append(Image.open(f"/tmp/vs/schrolli/_k{i}.jpg"))
    b = Image.new("RGB", (sum(t.width for t in teile[:2]), 1240))
    x = 0
    for t in teile[:2]:
        b.paste(t, (x, 0)); x += t.width
    x = 0
    for t in teile[2:]:
        b.paste(t, (x, 620)); x += t.width
    b.save(bild, quality=88)
    print(len(f), "Flächen")


if __name__ == "__main__":
    main(sys.argv[1:])
