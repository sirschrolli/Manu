"""
Iridia ansehen, ohne das Spiel: der Leib wie alle Wesen (ansehen.Buehne), darüber die gläsernen Flügel, von hinten nach vorn gemischt, und das bunte Licht, das durch sie auf den Boden fällt.

    python3 iridia_schau.py AUS.jpg NAME …
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
sys.path.insert(0, str(Path(__file__).resolve().parent))
from ansehen import _L0, _L1, Buehne, bogen, drehung, lagen  # noqa: E402,F401
from gestalt import ecken, netz  # noqa: E402

R = drehung


def haut_ecken(h, lg, wind=0.0):
    """Wie drache.haut_ecken: wo die Haut in dieser Haltung liegt."""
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


def ins_bild(p, yaw=0.0, scale=1.0, hoch=0.0, at=(0.0, 0.0)):
    y = drehung(0, yaw, 0)
    p = p * scale @ y.T
    p = p + np.array([at[0], hoch, at[1]])
    return np.stack([p[..., 0], 24.0 - p[..., 1], -p[..., 2]], -1)


def glas(b: Buehne, haeute, lg, yaw=0.0, scale=1.0, hoch=0.0, at=(0.0, 0.0), wind=0.0, licht=1.0, glut=1.0, deckung=1.0, augen=1.0):
    """Die Glasflügel: von hinten nach vorn."""
    for_ = []
    for h in haeute:
        p, uv = haut_ecken(h, lg, wind)
        for_.append((ins_bild(p, yaw, scale, hoch, at), uv, h))
    q = np.concatenate([a for a, _, _ in for_])
    uv = np.concatenate([u for _, u, _ in for_]).astype(np.float64)
    eye = b.target - b.cam.T @ np.array([0, 0, b.dist])
    d = np.linalg.norm(q.mean(axis=1) - eye, axis=1)
    o = np.argsort(-d)
    n = np.cross(q[:, 2] - q[:, 0], q[:, 3] - q[:, 1])
    n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
    hell = np.maximum(np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, n @ _L0) + np.maximum(0, n @ _L1))), np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, -n @ _L0) + np.maximum(0, -n @ _L1)))) * licht
    g = haeute[0].glut.copy()
    g[..., 3] = np.clip(g[..., 3] * glut, 0, 255).astype(np.uint8)
    b._emit(q[o].astype(np.float64), uv[o], hell[o][:, None] * np.ones(3), haeute[0].bild, g, blend=1, opacity=deckung)
    if augen > 1.0:                                                                 # die Augen glühen auf
        b._emit(q[o].astype(np.float64), uv[o], np.ones((len(o), 3)), haeute[0].augen, None, blend=2, opacity=min(1.0, augen - 1.0))


def buntes_licht(tex: np.ndarray, size: float, haeute, lg, yaw=0.0, scale=1.0, hoch=0.0, at=(0.0, 0.0), staerke=0.75, sonne=(0.18, 0.10)):
    """Was durch die Flügel auf den Boden fällt: ihr Bild, weich, auf die Bodentextur (size Blöcke im Quadrat) gelegt."""
    import cv2
    n = tex.shape[0]
    half = size * 8.0
    farbe = np.zeros((n, n, 3), np.float32)
    maske = np.zeros((n, n), np.float32)
    for h in haeute:
        p, uv = haut_ecken(h, lg)
        q = ins_bild(p, yaw, scale, hoch, at)
        b = h.bild.astype(np.float32)
        for ecke, u in zip(q, uv):
            hh = 24.0 - ecke[:, 1]
            ziel = np.stack([(ecke[:, 0] + hh * sonne[0] + half) / (2 * half) * n, (ecke[:, 2] + hh * sonne[1] + half) / (2 * half) * n], -1).astype(np.float32)
            x0, y0 = np.floor(ziel.min(axis=0)).astype(int)
            x1, y1 = np.ceil(ziel.max(axis=0)).astype(int) + 1
            x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, n), min(y1, n)
            if x1 <= x0 or y1 <= y0:
                continue
            m = cv2.getPerspectiveTransform(u.astype(np.float32), ziel - np.array([x0, y0], np.float32))
            w = cv2.warpPerspective(b, m, (x1 - x0, y1 - y0), flags=cv2.INTER_NEAREST, borderMode=cv2.BORDER_CONSTANT, borderValue=(0, 0, 0, 0))
            k = np.zeros((y1 - y0, x1 - x0), np.uint8)
            cv2.fillConvexPoly(k, np.round(ziel - np.array([x0, y0])).astype(np.int32), 1)
            da = (k > 0) & (w[..., 3] > 26)
            farbe[y0:y1, x0:x1][da] = w[da][:, :3]
            maske[y0:y1, x0:x1][da] = 1.0
    f = n / 340.0
    farbe, m2 = cv2.GaussianBlur(farbe, (0, 0), f), cv2.GaussianBlur(maske, (0, 0), f)
    aus = tex.astype(np.float32).copy()
    licht = farbe / 255.0
    grund = aus[..., :3] * (1 - 0.62 * m2[..., None])
    aus[..., :3] = grund + (aus[..., :3] * 0.5 + 70) * licht * staerke * m2[..., None] * 1.5
    return np.clip(aus, 0, 255).astype(np.uint8)


def schimmer(im: Image.Image, staerke=0.35, ab=150, weit=9) -> Image.Image:
    """Ein sanftes Leuchten um alles Helle (nur für die Schaubilder; im Spiel zeichnet es ein eigener Lichtschein)."""
    import cv2
    a = np.asarray(im.convert("RGB")).astype(np.float32)
    h = np.clip((a.max(axis=2, keepdims=True) - ab) / (255 - ab), 0, 1) * np.clip((a.max(axis=2, keepdims=True) - a.min(axis=2, keepdims=True)) / 110.0, 0, 1)
    g = cv2.GaussianBlur(a * h, (0, 0), weit)
    return Image.fromarray(np.clip(255 - (255 - a) * (255 - g * staerke) / 255, 0, 255).astype(np.uint8))


# ------------------------------------------------------------------ Haltungen des Falters

def fluegelstand(vorn=0.0, hinten=None, pfeil=0.0, biege=0.0, biege_h=None, dreh=0.0):
    """Flügel: vorn/hinten = Hebung (Grad), pfeil = nach vorn (+) oder hinten, biege = Spitze hebt sich, dreh = Anstellung."""
    hinten = vorn if hinten is None else hinten
    biege_h = biege if biege_h is None else biege_h
    p = {}
    for v, n in ((1, "l"), (-1, "r")):
        p["vf_" + n] = (drehung(0, -v * pfeil, v * vorn) @ drehung(dreh), None, None)
        p["hf_" + n] = (drehung(0, -v * pfeil * 0.4, v * hinten) @ drehung(dreh * 0.6), None, None)
        p["vf2_" + n] = (drehung(0, 0, v * biege), None, None)
        p["hf2_" + n] = (drehung(0, 0, v * biege_h), None, None)
    return p


def aufgerichtet(steil=58.0, **k):
    """Die Kampfhaltung: der Leib steht, der Kopf sieht nach vorn, die Sicheln greifen vor, der Hinterleib schwingt unter ihr nach vorn."""
    p = fluegelstand(**k)
    p["leib"] = (drehung(-steil), None, None)
    p["kopf"] = (drehung(steil * 0.92), None, None)
    for i in range(1, 6):
        p[f"hinter{i}"] = (drehung(6.0 + 3.0 * i), None, None)
    p["dorn"] = (drehung(18.0), None, None)
    for v, n in ((1, "l"), (-1, "r")):
        p["b1o_" + n] = (drehung(-34.0, 0, v * 16), None, None)
        p["b1u_" + n] = (drehung(-38.0), None, None)
        p["b1f_" + n] = (drehung(46.0), None, None)
        p["b2o_" + n] = (drehung(18.0, 0, v * 14), None, None)
        p["b2u_" + n] = (drehung(20.0), None, None)
        p["b3o_" + n] = (drehung(34.0, 0, v * 8), None, None)
        p["b3u_" + n] = (drehung(22.0), None, None)
    return p


def falterbild(nz, haeute, pose, groesse=(700, 620), yaw=0.0, pitch=8.0, dist=17.0, ziel=(0.0, 64.0, 0.0), himmel=((112, 168, 220), (206, 226, 214)), boden=True, hoch=0.0, ss=2, size=26.0, licht=1.0,
               glut=1.0, wind=0.0, tex=None, fov=34.0):
    from ansehen import wiese
    lg = lagen(nz.wesen, pose)
    b = Buehne(*groesse, ss=ss, sky=himmel)
    b.camera(yaw=0, pitch=pitch, dist=dist, target=(ziel[0], 24.0 - ziel[1], -ziel[2]), fov=fov)
    if boden:
        q, _, _ = b.stellen(nz, pose, yaw=yaw, hoch=hoch)
        t = wiese(farbe=(104, 142, 62)) if tex is None else tex
        t = buntes_licht(t, size, haeute, lg, yaw, hoch=hoch)
        b.boden([q], size=size, tex=t)
    b.zeige(nz, pose, yaw=yaw, hoch=hoch, licht=licht, glut=glut)
    if haeute:
        glas(b, haeute, lg, yaw, hoch=hoch, wind=wind, licht=licht, glut=glut)
    return b.image()


if __name__ == "__main__":
    import iridia
    aus, was = sys.argv[1], sys.argv[2:] or ["falter"]
    bilder = []
    if "falter" in was:
        w, h = iridia.falter()
        nz = netz(w, 1.0)
        print("falter", len(nz.flaechen), "Vierecke", len(h[0].vierecke), "je Haut,", len(w.knochen), "Knochen")
        flach = fluegelstand(12, 8, biege=8)
        bilder += [falterbild(nz, h, flach, yaw=0, pitch=62, dist=19), falterbild(nz, h, flach, yaw=28, pitch=12, dist=17),
                   falterbild(nz, h, aufgerichtet(vorn=8, hinten=4, biege=6), yaw=0, pitch=4, dist=18, ziel=(0, 58, 0)),
                   falterbild(nz, h, aufgerichtet(vorn=14, hinten=10, biege=6), yaw=32, pitch=6, dist=15, ziel=(0, 60, 0))]
    bogen(bilder, 2, aus)
