"""
Iridia auf ihrer Riesenwiese: setzt die Wesen (Netze, Glasflügel) in das Bild einer Bühne aus tools/schoepfung – mit Tiefe, Schatten und dem bunten Licht, das durch die Flügel fällt.
Nur für Schaubilder (Kostproben, Bestiarium); im Spiel macht das Minecraft.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.path.insert(0, str(Path(__file__).resolve().parent))
from ansehen import Buehne, lagen  # noqa: E402
from iridia_schau import glas, haut_ecken, ins_bild  # noqa: E402

E = 16.0


def _s(v):
    """Welt (Blöcke) → Schaubühne (Richtung)."""
    v = np.asarray(v, float)
    return np.stack([v[..., 0], -v[..., 1], -v[..., 2]], -1)


class Ding:
    def __init__(self, nz, haeute=None, pose=None, ort=(0, 0, 0), yaw=0.0, gross=1.0, wind=0.0, glut=1.0, ohne=(), augen=1.0):
        self.nz, self.haeute, self.pose, self.ort, self.yaw, self.gross, self.wind, self.glut, self.ohne, self.augen = nz, haeute, pose or {}, ort, yaw, gross, wind, glut, ohne, augen
        self.lg = lagen(nz.wesen, self.pose)

    def lage(self):
        return dict(yaw=self.yaw, scale=self.gross, hoch=self.ort[1] * E, at=(self.ort[0] * E, self.ort[2] * E))


class Licht(Buehne):
    """Die Sonne als Kamera: gleichgerichtete Strahlen."""

    def richte(self, sonne, mitte, weit):
        d = -_s(np.asarray(sonne, float) / np.linalg.norm(sonne))
        h = np.array([0.0, 0.0, 1.0]) if abs(d[2]) < 0.9 else np.array([1.0, 0.0, 0.0])
        u = np.cross(h, d)
        u /= np.linalg.norm(u)
        self.achsen = np.stack([u, np.cross(d, u), d])
        self.mitte = np.array([mitte[0] * E, 24.0 - mitte[1] * E, -mitte[2] * E])
        self.je = self.W / (weit * E)
        self.target, self.cam, self.dist = self.mitte, self.achsen, 4000.0

    def project(self, p):
        q = (p - self.mitte) @ self.achsen.T
        return np.stack([self.W / 2 + q[..., 0] * self.je, self.H / 2 + q[..., 1] * self.je, 1.0 / (q[..., 2] + 4000.0)], -1)


def hintergrund(buehne, auge, ziel, licht: dict, w=960, h=540, feld=64.0, ss=2):
    """Die leere Bühne aus diesem Blick: Bild, Tiefe, Strahlen (für Filme mit fester Kamera nur einmal)."""
    from schoepfung.blick import tiefe
    from schoepfung.grund import UNTEN, WEIT
    W, H = w * ss, h * ss
    bild = np.asarray(buehne.sehen(auge, ziel, w=W, h=H, feld=feld, **licht)).astype(np.float32)
    return (bild, *tiefe(buehne.v, auge, ziel, W, H, feld, (WEIT + 0.5, -UNTEN + 1.0, WEIT + 0.5)))


def szene(buehne, auge, ziel, dinge, licht: dict, w=960, h=540, feld=64.0, ss=2, bloom=0.5, schatten=0.50, datei=None, mitte=None, weit=44.0, helligkeit=1.0, grund=None) -> Image.Image:
    W, H = w * ss, h * ss
    bild, t, d, (vorn, rechts, oben) = hintergrund(buehne, auge, ziel, licht, w, h, feld, ss) if grund is None else grund
    sonne = np.array(licht.get("sonne", (0.35, 0.75, 0.35)), float)
    # ---- Schatten und buntes Licht auf der Wiese
    if dinge:
        m = np.mean([(x.ort[0], x.ort[1] + 3, x.ort[2]) for x in dinge], axis=0) if mitte is None else mitte
        fest, bunt = Licht(1400, 1400, ss=1), Licht(1400, 1400, ss=1)
        for l_ in (fest, bunt):
            l_.richte(sonne, m, weit)
            l_.rgb[:] = 255.0
        for x in dinge:
            q, n, uv = fest.stellen(x.nz, x.pose, ohne=x.ohne, **x.lage())
            fest._emit(q.astype(np.float64), uv.astype(np.float64), np.ones((len(q), 3)), np.asarray(x.nz.textur), None)
            if x.haeute:
                for ha in x.haeute:
                    p, u = haut_ecken(ha, x.lg, x.wind)
                    bunt._emit(ins_bild(p, **x.lage()).astype(np.float64), u.astype(np.float64), np.ones((len(p), 3)), ha.bild, None)
        gut = t < 1e8
        P = (np.array(auge, float) + d * np.where(gut, t, 0)[..., None])
        S = np.stack([P[..., 0] * E, 24.0 - P[..., 1] * E, -P[..., 2] * E], -1)
        pr = fest.project(S.reshape(-1, 3)).reshape(H, W, 3)
        i, j = np.clip(pr[..., 1].astype(int), 0, 1399), np.clip(pr[..., 0].astype(int), 0, 1399)
        drin = gut & (pr[..., 0] > 1) & (pr[..., 0] < 1398) & (pr[..., 1] > 1) & (pr[..., 1] < 1398)
        im_schatten = drin & (fest.z[i, j] > pr[..., 2] * 1.0006)
        durch = drin & (bunt.z[i, j] > pr[..., 2] * 1.0006)
        import cv2
        s1 = cv2.GaussianBlur(im_schatten.astype(np.float32), (0, 0), 1.6 * ss)
        s2 = cv2.GaussianBlur(durch.astype(np.float32), (0, 0), 1.0 * ss)
        fa = np.where(durch[..., None], bunt.rgb[i, j], 0.0)
        fa = cv2.GaussianBlur(fa.astype(np.float32), (0, 0), 1.0 * ss) / np.maximum(s2[..., None], 0.05) / 255.0
        bild = bild * (1 - s2[..., None]) + bild * (0.36 + 1.05 * fa) * s2[..., None] + 46 * fa * s2[..., None]
        bild = bild * (1 - (1 - schatten) * s1[..., None])
    # ---- die Wesen davor, dazwischen, dahinter
    b = Buehne(W, H, ss=1)
    b.rgb[:] = bild
    b.z[:] = np.where(t < 1e8, 1.0 / (np.maximum(t, 0.01) * E), 0.0)
    b.cam = np.stack([_s(rechts), -_s(oben), _s(vorn)])
    b.dist = 200.0
    a = np.array([auge[0] * E, 24.0 - auge[1] * E, -auge[2] * E])
    b.target = a + b.cam[2] * b.dist
    b.f = H * 0.5 / math.tan(math.radians(feld) / 2)
    vorher = b.rgb.copy()
    for x in sorted(dinge, key=lambda x: -np.linalg.norm(np.array(x.ort) - np.array(auge))):
        b.zeige(x.nz, x.pose, glut=x.glut, ohne=x.ohne, licht=helligkeit, **x.lage())
        if x.haeute:
            glas(b, x.haeute, x.lg, wind=x.wind, glut=x.glut, licht=helligkeit, augen=x.augen, **x.lage())
    a_ = np.clip(b.rgb, 0, 255)
    if bloom:
        import cv2
        neu = np.abs(b.rgb - vorher).max(axis=2, keepdims=True) > 2
        mx, mn = a_.max(axis=2, keepdims=True), a_.min(axis=2, keepdims=True)
        hell = np.clip((mx - 150) / 105, 0, 1) * np.clip((mx - mn) / 120, 0, 1) * neu
        for r, s in ((5 * ss, 0.55), (16 * ss, 0.45)):
            a_ = 255 - (255 - a_) * (255 - cv2.GaussianBlur((a_ * hell).astype(np.float32), (0, 0), r) * bloom * s) / 255
    if ss > 1:
        a_ = a_.reshape(h, ss, w, ss, 3).mean(axis=(1, 3))
    im = Image.fromarray(np.clip(a_, 0, 255).astype(np.uint8))
    if datei:
        im.save(datei, quality=93)
    return im
