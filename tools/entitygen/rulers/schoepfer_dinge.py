"""
Was Schrolli der Schöpfer im Kampf aus Licht und Welten formt (Vorschau 30): die Weltkugel, wenn sie riesig wird, und die Hände aus Licht. Ausgabe wie er selbst (creator/<name>.mesh).

    python3 -B -m tools.entitygen.rulers.schoepfer_dinge [welt] [hand] [schau=AUS.jpg]
"""
from __future__ import annotations

import math
import sys

import numpy as np

from ..stage import euler
from . import voxelnetz as V
from .rig import quat


def rauschen(shape, weite: float, saat: int, stufen: int = 4) -> np.ndarray:
    """Weiches Rauschen im Raum (0–1), ``weite``: Zellen je Welle."""
    out = np.zeros(shape)
    summe = 0.0
    for s in range(stufen):
        k = 2.0 ** s / weite
        rng = np.random.default_rng(saat * 101 + s)
        g = rng.random([int(math.ceil(n * k)) + 3 for n in shape])
        ecken = [np.arange(n) * k for n in shape]
        i = [np.floor(e).astype(int) for e in ecken]
        f = [(e - j)[...] for e, j in zip(ecken, i)]
        f = [x * x * (3 - 2 * x) for x in f]
        teil = 0
        for dx in (0, 1):
            for dy in (0, 1):
                for dz in (0, 1):
                    w = (f[0] if dx else 1 - f[0])[:, None, None] * (f[1] if dy else 1 - f[1])[None, :, None] * (f[2] if dz else 1 - f[2])[None, None, :]
                    teil = teil + w * g[np.ix_(i[0] + dx, i[1] + dy, i[2] + dz)]
        out += teil * 0.5 ** s
        summe += 0.5 ** s
    return out / summe


def _rgb(*hexe) -> np.ndarray:
    return np.array([[int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)] for h in hexe])


def _stufen(k: np.ndarray, farben: np.ndarray) -> np.ndarray:
    """Farbverlauf: k 0–1 durch die Farben."""
    n = len(farben) - 1
    t = np.clip(k, 0, 1) * n
    i = np.minimum(t.astype(int), n - 1)
    f = (t - i)[..., None]
    return farben[i] * (1 - f) + farben[i + 1] * f


# =============================================================================================
# Die Welt: Meere, Länder, Berge, Eis, Wolken – und Risse, in denen sie glüht
# =============================================================================================

def welt(r: int = 24) -> tuple[list, list]:
    n = 2 * (r + 4) + 1
    g = np.arange(n) - n // 2
    x, y, z = np.meshgrid(g, g, g, indexing="ij")
    d = np.sqrt(x * x + y * y + z * z)
    hoehe = rauschen((n, n, n), 19.0, 7, 4)
    grob = rauschen((n, n, n), 8.0, 11, 3)
    land = hoehe > 0.515
    berg = np.clip((hoehe - 0.56) * 7 + (grob - 0.5) * 1.3, 0, 1) * land
    radius = r + land * 0.9 + berg * 2.4
    voll = d <= radius
    breite = np.abs(y) / r
    eis = breite + (grob - 0.5) * 0.35 > 0.84
    farbe = _stufen(np.clip((hoehe - 0.30) / 0.215, 0, 1), _rgb("#06204e", "#0d3a7c", "#1b62ae", "#3a93cf", "#7fd0e2"))
    gruen = _stufen(np.clip((hoehe - 0.515) * 9 + (grob - 0.5) * 0.9, 0, 1), _rgb("#d8c684", "#7fae4a", "#4c8a36", "#33692c", "#5d6a3a"))
    trocken = _stufen(np.clip((hoehe - 0.515) * 8 + (grob - 0.5), 0, 1), _rgb("#ecd9a0", "#d9b46c", "#c08a48", "#9a6a3c"))
    wueste = np.clip(1 - np.abs(breite - 0.30) * 6 + (grob - 0.5) * 2, 0, 1)[..., None]
    farbe = np.where(land[..., None], gruen * (1 - wueste) + trocken * wueste, farbe)
    farbe = np.where((berg > 0.35)[..., None], _stufen(np.clip((berg - 0.35) * 1.8, 0, 1), _rgb("#6a6258", "#8d867c", "#c9c6c4", "#ffffff")), farbe)
    farbe = np.where(eis[..., None], _stufen(grob, _rgb("#b8dcf0", "#e6f5fc", "#ffffff")), farbe)
    # Risse: die Ränder von Schollen auf der Kugel
    rng = np.random.default_rng(5)
    p = rng.normal(size=(46, 3))
    p /= np.linalg.norm(p, axis=1, keepdims=True)
    richtung = np.stack([x, y, z], -1) / np.maximum(d, 1e-6)[..., None]
    nah = np.sort(np.einsum("xyzk,pk->xyzp", richtung, p), axis=-1)[..., -2:]
    riss = np.clip(1 - (nah[..., 1] - nah[..., 0]) / 0.020, 0, 1) * (d > r - 3)
    farbe = np.where((riss > 0.25)[..., None], _stufen(riss, _rgb("#3a1206", "#c8420a", "#ffa62a", "#fff2b0")), farbe)
    glanz = riss ** 0.7
    flaechen = V.gitter(voll, farbe, glanz, 1.0, knochen=0)
    # Wolken: eine dünne Schale, die sich für sich dreht
    wolken = rauschen((n, n, n), 15.0, 23, 4) + 0.10 * np.sin(y * 0.55)
    schale = (d > r + 2.6) & (d <= r + 3.9) & (wolken > 0.615)
    flaechen += V.gitter(schale, np.broadcast_to(np.array([1.0, 1.0, 1.0]), (*schale.shape, 3)) * (0.90 + 0.10 * np.clip((wolken - 0.615) * 9, 0, 1))[..., None], np.zeros(schale.shape), 1.0, knochen=1, schatten=False)
    # der goldene Ring, den sie trägt, solange sie über seiner Hand wächst
    m = 2 * 39 + 1
    h = np.arange(m) - m // 2
    a, c = np.meshgrid(h, h, indexing="ij")
    q = np.hypot(a, c)
    ring = np.zeros((m, 3, m), bool)
    w = np.degrees(np.arctan2(c, a)) % 30
    ring[:, 1, :] = (q > 32.5) & (q < 37.5)
    ring[:, 0, :] = ring[:, 2, :] = (np.abs(q - 35) < 1.1) | (q > 32.5) & (q < 37.5) & (np.abs(w - 15) < 2.0)
    gold = np.broadcast_to(_stufen(np.clip((q - 32.5) / 5, 0, 1), _rgb("#c8861e", "#ffd868", "#fff6cc", "#ffd868", "#b87414"))[:, None], (m, 3, m, 3))
    flaechen += V.gitter(ring, gold, np.full(ring.shape, 0.55), 1.0, knochen=2)
    ruhe = (0.0, 0.0, 0.0, 1.0)
    return [("kugel", -1, (0, 0, 0), ruhe), ("wolken", 0, (0, 0, 0), ruhe), ("ring", -1, (0, 0, 0), ruhe)], flaechen


# =============================================================================================
# Die Hand aus Licht: ein Panzerhandschuh, Handgelenk oben, Finger nach unten, die Handfläche vorn (−z)
# =============================================================================================
FINGER = ((-7.3, 20.5, 8.6, 6.8, 5.6), (-2.5, 21.6, 10.2, 7.8, 6.2), (2.4, 21.2, 9.6, 7.4, 6.0), (7.0, 19.8, 7.8, 5.8, 5.0))
HELL, GOLD, TIEF = _rgb("#fff6d8", "#ffffff", "#ffe9a8"), _rgb("#a8660e", "#e8a82e", "#ffd868", "#fff4c4"), _rgb("#7a4406")


def _kapsel(p, a, b, ra, rb, flach=1.0):
    """Abstand zu einer Kapsel zwischen a und b (Radien ra, rb; in z um ``flach`` gedrückt)."""
    s = np.array([1.0, 1.0, 1.0 / flach])
    a, b = np.array(a, float) * s, np.array(b, float) * s
    q = p * s
    ab = b - a
    t = np.clip(((q - a) @ ab) / max(1e-9, ab @ ab), 0, 1)
    return np.linalg.norm(q - a - t[..., None] * ab, axis=-1) - (ra + (rb - ra) * t)


def _raster(lo, hi, feinheit=1.0):
    n = [int(round((h - l) / feinheit)) for l, h in zip(lo, hi)]
    achsen = [lo[i] + (np.arange(n[i]) + 0.5) * feinheit for i in range(3)]
    return np.stack(np.meshgrid(*achsen, indexing="ij"), -1), [(l + n[i] * feinheit / 2) if i < 0 else lo[i] + n[i] * feinheit / 2 for i, l in enumerate(lo)]


def _licht(p, ruecken, kante, stein=None):
    """Farbe und Leuchten: innen warmes Licht, auf dem Rücken goldene Platten mit dunklen Kanten, Steine himmelblau."""
    korn = np.sin(p[..., 0] * 1.7 + p[..., 1] * 0.9) * np.cos(p[..., 1] * 1.3 - p[..., 2] * 1.1) * 0.5 + 0.5
    farbe = _stufen(0.45 + 0.30 * korn, HELL)
    platte = _stufen(0.62 + 0.22 * korn, GOLD)
    farbe = np.where(ruecken[..., None], platte, farbe)
    glanz = np.where(ruecken, 0.50, 0.80)
    farbe = np.where(kante[..., None], GOLD[0] * 0.9, farbe)
    glanz = np.where(kante, 0.30, glanz)
    if stein is not None:
        farbe = np.where(stein[..., None], np.array([0.62, 0.90, 1.0]), farbe)
        glanz = np.where(stein, 1.0, glanz)
    return farbe, glanz


def hand(f: float = 0.75) -> tuple[list, list]:
    knochen, flaechen = [], []
    ruhe = np.array([0.0, 0.0, 0.0, 1.0])

    def teil(name, eltern, ort, q, lo, hi, koerper):
        nr = len(knochen)
        knochen.append((name, eltern, tuple(ort), tuple(q)))
        p, mitte = _raster(lo, hi, f)
        voll, farbe, glanz = koerper(p)
        flaechen.extend(V.gitter(voll, farbe, glanz, f, mitte=mitte, knochen=nr))
        return nr

    def handteller(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        d = np.minimum.reduce([_kapsel(p, (-5.6, 5, 0), (-6.6, 18.5, 0), 4.6, 4.4, 0.80), _kapsel(p, (-1.9, 4, 0), (-2.3, 19.5, 0), 4.4, 4.3, 0.82), _kapsel(p, (1.9, 4, 0), (2.3, 19.2, 0), 4.4, 4.3, 0.82),
                               _kapsel(p, (5.2, 5, 0), (6.4, 17.8, 0), 4.5, 4.1, 0.80), _kapsel(p, (0, -3, 0), (0, 5, 0), 6.2, 5.6, 0.80)])
        voll = d <= 0
        ballen = _kapsel(p, (-7.0, 7.0, -2.2), (-3.6, 12.0, -2.6), 3.6, 2.6)                          # Daumenballen
        voll |= ballen <= 0
        # der Handrücken: eine gewölbte Platte, fünf Rippen wie eine Schwinge, in der Mitte ein Stein
        platte = (np.hypot(x / 8.6, (y - 11.5) / 9.5) < 1) & (z > 0) & (d <= 1.15)
        rippe = np.zeros(x.shape, bool)
        for x1, y1, *_ in FINGER:                                                                   # vom Stein zu jedem Knöchel
            t = np.clip(((x * x1) + (y - 9) * (y1 - 10)) / (x1 * x1 + (y1 - 10) ** 2), 0, 1)
            rippe |= np.hypot(x - t * x1, y - 9 - t * (y1 - 10)) < 0.85 - 0.25 * t
        platte2 = rippe & (z > 0) & (d <= 1.9)
        stein = (np.hypot(x, y - 8.5) < 2.3) & (z > 0) & (d <= 2.6)
        voll = voll | platte | platte2 | (np.hypot(x, y - 8.5) < 3.2) & (z > 0) & (d <= 1.9) | stein
        kante = platte & (np.hypot(x / 8.6, (y - 11.5) / 9.5) > 0.90) | (np.hypot(x, y - 8.5) < 3.2) & (z > 0) & (np.hypot(x, y - 8.5) > 2.3)
        falte = (z < -2.2) & ((np.abs(y - 15.6 - 0.12 * x) < 0.45) | (np.abs(y - 11.5 + 0.35 * x) < 0.45)) & (np.abs(x) < 8)
        return (voll, *_licht(p, (z > 0.2) & (d > -1.2), kante | falte, stein))

    hand_ = teil("hand", -1, (0, 0, 0), ruhe, (-15, -6, -9), (15, 24, 9), handteller)
    for i, (x0, y0, a, b, c) in enumerate(FINGER):
        r = 2.55 if i < 3 else 2.25
        vater = hand_
        ort = (x0, y0, 0.0)
        drehung = quat(euler(-8.0, 0.0, (4.5, 1.2, -1.8, -5.5)[i]))
        for j, ln in enumerate((a, b, c)):
            dick = r * (1.0, 0.94, 0.86)[j]

            def glied(p, ln=ln, dick=dick, j=j):
                x, y, z = p[..., 0], p[..., 1], p[..., 2]
                d = _kapsel(p, (0, 0, 0), (0, ln, 0), dick, dick * (0.96 if j < 2 else 0.70), 0.94)
                voll = d <= 0
                schiene = (z > 0.3) & (d <= 0.95) & (y > 1.0) & (y < ln - 0.9)
                spitze = (z > 0.0) & (d <= 1.5) & (np.abs(x) < 0.75) & (y > 1.6) & (y < ln - 1.4)
                gelenk = (np.sqrt(x * x + y * y + (z - 0.4) ** 2) < dick * 1.16) & (z > -0.4)
                kante = schiene & ((y < 1.8) | (y > ln - 1.7)) | gelenk & (np.abs(y) > dick * 0.86)
                falte = (z < -0.8) & (np.abs(y - ln * 0.02) < 0.42)
                # (auf den Fingern nur ein goldener Grat und goldene Knöchel: Ganz vergoldet sah die Faust aus wie ein Fass)
                return (voll | schiene | spitze | gelenk, *_licht(p, (z > 0.2) & ((np.abs(x) < 0.85) | gelenk), kante | falte))
            vater = teil(f"f{i}{'abc'[j]}", vater, ort, drehung, (-4.5, -3.75, -4.5), (4.5, ln + 4.5, 4.5), glied)
            ort, drehung = (0.0, ln, 0.0), quat(euler((-14.0, -12.0)[min(j, 1)], 0.0, 0.0))
    vater, ort, drehung = hand_, (-8.0, 6.5, -1.2), quat(euler(-16.0, -28.0, 46.0))
    for j, (ln, dick) in enumerate(((8.4, 3.0), (7.0, 2.7), (5.6, 2.4))):
        def daumen(p, ln=ln, dick=dick, j=j):
            x, y, z = p[..., 0], p[..., 1], p[..., 2]
            d = _kapsel(p, (0, 0, 0), (0, ln, 0), dick, dick * (0.94 if j < 2 else 0.72))
            schiene = (z > 0.3) & (d <= 0.95) & (y > 1.0) & (y < ln - 0.9)
            kante = schiene & ((y < 1.8) | (y > ln - 1.7))
            return (d <= 0) | schiene, *_licht(p, z > 0.2, kante)
        vater = teil(f"t{'abc'[j]}", vater, ort, drehung, (-4.5, -3.75, -4.5), (4.5, ln + 4.5, 4.5), daumen)
        ort, drehung = (0.0, ln, 0.0), quat(euler(-10.0, 0.0, -18.0 if j == 0 else -10.0))

    # die Stulpe: ein Reif mit zwölf Federn, die nach oben stehen; darüber drei Ringe, in denen der Arm zu Licht vergeht
    def stulpe(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        q = np.hypot(x, z * 1.15)
        w = np.degrees(np.arctan2(z * 1.15, x))
        reif = (q > 6.2) & (q < 8.4) & (y > -5.2) & (y < -1.2)
        wulst = (q > 6.2) & (q < 9.2) & ((np.abs(y + 1.5) < 0.9) | (np.abs(y + 5.2) < 0.9))
        u = np.clip((-5.0 - y) / 9.0, 0, 1)
        feder = (np.abs((w + 15) % 30 - 15) < 11.5 * (1 - u ** 1.6)) & (q > 7.0 + 3.6 * u) & (q < 8.6 + 3.8 * u) & (y <= -5.0) & (y > -14.0)
        schaft = feder & (np.abs((w + 15) % 30 - 15) < 1.8)
        stein = wulst & (np.abs((w + 15) % 30 - 15) < 4.5) & (np.abs(y + 1.5) < 0.9) & (q > 8.2)
        return (reif | wulst | feder, *_licht(p, reif | wulst, schaft, stein))
    teil("stulpe", hand_, (0, -2.0, 0), ruhe, (-13.5, -15, -13.5), (13.5, 0, 13.5), stulpe)
    for k, (r, hoch) in enumerate(((9.5, -17.0), (8.0, -23.0), (6.2, -28.0))):
        def ring(p, r=r):
            q, w = np.hypot(p[..., 0], p[..., 2]), np.degrees(np.arctan2(p[..., 2], p[..., 0]))
            voll = (np.abs(q - r) < 0.95) & (np.abs(p[..., 1]) < 0.9) | (np.abs(q - r) < 1.7) & (np.abs(p[..., 1]) < 1.6) & ((w % 45) < 8)
            return (voll, *_licht(p, np.zeros(q.shape, bool), np.zeros(q.shape, bool)))
        teil(f"ring{k}", hand_, (0, hoch, 0), ruhe, (-12, -3, -12), (12, 3, 12), ring)
    return knochen, flaechen


def spiegeln(knochen, flaechen):
    """Aus der rechten wird die linke Hand."""
    k = [(n, e, (-p[0], p[1], p[2]), (q[0], -q[1], -q[2], q[3])) for n, e, p, q in knochen]
    f = []
    for x in flaechen:
        p, a, n = x.p.copy(), x.a.copy(), x.n.copy()
        b = x.b.copy()
        p[0] *= -1
        for v in (a, b, n):
            v[0] *= -1
        f.append(V.Flaeche(p, a, b, n, x.bild, x.glanz, x.knochen))
    return k, f


def lagen(knochen, dreh=None) -> list:
    """Wo jeder Knochen liegt (für die Vorschau); ``dreh``: Name → Drehung 3×3 zusätzlich."""
    out = []
    for name, eltern, ort, q in knochen:
        x, y, z, w = q
        r = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        if dreh and name in dreh:
            r = r @ dreh[name]
        p = np.array(ort, float)
        if eltern >= 0:
            er, ep = out[eltern]
            p, r = ep + er @ p, er @ r
        out.append((r, p))
    return out


# =============================================================================================

def _faerben(ziel, staerke: float = 1.0):
    """Färbt Gold und Licht in die Farben der anderen Gestalten um (nach der Helligkeit, Himmelblau bleibt)."""
    def fn(bild, glanz):
        for im in (bild, glanz):
            a = im[..., :3].astype(float) / 255
            hell = a @ np.array([0.35, 0.50, 0.15])
            blau = a[..., 2] > a[..., 0] + 0.1
            neu = _stufen(hell, ziel)
            im[..., :3] = np.where(blau[..., None], im[..., :3], np.round(np.clip(neu * staerke + a * (1 - staerke), 0, 1) * 255)).astype(np.uint8)
        return bild, glanz
    return fn


FORMEN = {"_1": lambda a, b: (a, b), "_2": _faerben(_rgb("#1c0c48", "#4a28a0", "#8a5ce8", "#c8b0ff", "#ffffff")), "_3": _faerben(_rgb("#4a0a02", "#b83206", "#ff8a1c", "#ffd060", "#fffbe0")),
          "_4": _faerben(_rgb("#06123c", "#1c4ab0", "#4aa8ff", "#a8ecff", "#ffffff"))}


def main(was):
    bild = next((w.split("=")[1] for w in was if w.startswith("schau=")), None)
    was = [w for w in was if "=" not in w] or ["welt", "hand"]
    if "welt" in was:
        k, f = welt()
        if bild:
            V.schau(f, bild, ((24, 14), (150, 10), (-80, -30)), 620, 9.0, lagen=lagen(k, {"ring": euler(20, 0, 14)}))
        else:
            print("welt", V.schreiben("welt", k, f))
    if "hand" in was:
        k, f = hand()
        if bild:
            V.schau(f, bild, ((24, 10), (160, 10), (-70, 10)), 620, 8.0, ziel=(0, 8, 0), lagen=lagen(k))
        else:
            print("hand_r", V.schreiben("hand_r", k, f, FORMEN))                                    # (der Daumen sitzt rechts außen: seine Rechte)
            print("hand_l", V.schreiben("hand_l", *spiegeln(k, f), FORMEN))


if __name__ == "__main__":
    main(sys.argv[1:])
