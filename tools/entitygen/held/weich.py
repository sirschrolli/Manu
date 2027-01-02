"""
Vorschau mit weichen Gliedern (wie ``client/moves/SoftCube`` im Spiel) und 60 Bildern je Sekunde, aus dem Ordner tools:

    python3 -m entitygen.held.weich bogen AUS.jpg STIL CLIP[,CLIP…] [YAW] [BILDER]
    python3 -m entitygen.held.weich film AUS.mp4 STIL
"""
from __future__ import annotations

import math
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from ..stage import _L0, _L1, Stage, euler
from . import body
from .moves import RATE, qslerp
from .rig import DRIVEN, PIVOTS, matrix, quat

#: Glied: (Knochen, Teil der Skin, Mitte x im Glied, oberes Ende, Gelenke [(Kind, Höhe, Reichweite)])
GLIEDER = (("arm_r", "arm_r", 0.0, -2.0, (("forearm_r", 4.0, 2.7),)), ("arm_l", "arm_l", 0.0, -2.0, (("forearm_l", 4.0, 2.7),)),
           ("thigh_r", "leg_r", 0.0, 0.0, (("shin_r", 5.0, 2.7), ("foot_r", 10.0, 1.4))), ("thigh_l", "leg_l", 0.0, 0.0, (("shin_l", 5.0, 2.7), ("foot_l", 10.0, 1.4))))
SKIN = np.asarray(body.texture())


def lagen(pose: dict) -> dict:
    """Haltung (Drehung im Elternknochen, Versatz) → Lage jedes Knochens im Raum."""
    w = {}
    for b in DRIVEN:
        parent, pivot = PIVOTS[b]
        r, o = pose[b]
        pr, pp = (np.eye(3), np.zeros(3)) if parent is None else w[parent]
        w[b] = (pr @ r, pp + pr @ (np.array(pivot, float) + (0 if o is None else np.asarray(o, float))))
    return w


def _ax(a, w):
    x, y, z = a
    c, s, k = math.cos(w), math.sin(w), 1 - math.cos(w)
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def ringe(lo, hi, gelenke):
    out = [lo]
    for _, y0, h in gelenke:
        for i in range(8):
            y = y0 - h + 2 * h * i / 7
            if out[-1] + .01 < y < hi - .01:
                out.append(y)
    return out + [hi]


def biege(lo, hi, gelenke, drehungen):
    """Je Ring: (Höhe, Mitte, Lage) im Raum des Glieds."""
    turn, shift, info = [np.eye(3)], [np.zeros(3)], []
    for (_, y, _), r in zip(gelenke, drehungen):
        d = r @ np.array([0., 1., 0.])
        s = math.hypot(d[0], d[2])
        th = math.atan2(s, d[1])
        n = np.array([d[0] / s, 0, d[2] / s]) if s > 1e-4 else np.array([0, 0, -1.])
        a = np.cross([0, 1, 0], n)
        q = quat(_ax(a, th).T @ r)
        q = np.asarray(q)
        tw = 2 * math.atan2(q[1], q[3]) if len(q) == 4 else 0.0
        tw = (tw + math.pi) % (2 * math.pi) - math.pi
        p = np.array([0, y, 0.])
        info.append((th, n, a, tw))
        shift.append(shift[-1] + turn[-1] @ (p - r @ p))
        turn.append(turn[-1] @ r)
    out = []
    for y in ringe(lo, hi, gelenke):
        stueck, fertig = 0, None
        for k, (_, y0, h) in enumerate(gelenke):
            if y >= y0 + h - 1e-3:
                stueck = k + 1
                continue
            t = (y - y0 + h) / (2 * h)
            if t <= 0:
                break
            th, n, a, tw = info[k]
            c = np.array([0, y0 - h, 0.])
            if th < .02:
                c[1] += 2 * h * t
            else:
                rad = h / math.tan(th / 2)
                c = c + np.array([0, rad * math.sin(th * t), 0]) + n * rad * (1 - math.cos(th * t))
            fertig = (y, turn[k] @ c + shift[k], turn[k] @ _ax(a, th * t) @ _ax((0, 1, 0), tw * t))
            break
        out.append(fertig or (y, turn[stueck] @ np.array([0, y, 0.]) + shift[stueck], turn[stueck]))
    return out


def quader(size, uv, lo, hi, rr, R, P, sicht, drehen, ecken, uvs, licht):
    """Seiten und Deckel eines gebogenen Quaders (Breite, Höhe, Tiefe) in der Skin bei uv."""
    w, h, t = size
    u0, v0 = uv
    seiten = (((-w / 2, -t / 2), (w / 2, -t / 2), u0 + t, w, (0, 0, -1)), ((w / 2, -t / 2), (w / 2, t / 2), u0 + t + w, t, (1, 0, 0)),
              ((w / 2, t / 2), (-w / 2, t / 2), u0 + 2 * t + w, w, (0, 0, 1)), ((-w / 2, t / 2), (-w / 2, -t / 2), u0, t, (-1, 0, 0)))
    raum = [(y, P + R @ c, R @ o) for y, c, o in rr]
    for (ax, az), (bx, bz), us, breit, n in seiten:
        for (y1, c1, o1), (y2, c2, o2) in zip(raum, raum[1:]):
            pts = np.array([c1 + o1 @ [ax, 0, az], c1 + o1 @ [bx, 0, bz], c2 + o2 @ [bx, 0, bz], c2 + o2 @ [ax, 0, az]])
            nn = (o1 + o2) @ np.array(n, float)
            nn /= np.linalg.norm(nn)
            ecken.append(pts), licht.append(nn)
            uvs.append([(us, v0 + t + y1 - lo), (us + breit, v0 + t + y1 - lo), (us + breit, v0 + t + y2 - lo), (us, v0 + t + y2 - lo)])
    for (y, c, o), n, us in ((raum[0], -1, u0 + t), (raum[-1], 1, u0 + t + w)):
        ecken.append(np.array([c + o @ [-w / 2, 0, t / 2], c + o @ [w / 2, 0, t / 2], c + o @ [w / 2, 0, -t / 2], c + o @ [-w / 2, 0, -t / 2]]))
        licht.append(o @ np.array([0, n, 0.])), uvs.append([(us, v0), (us + w, v0), (us + w, v0 + t), (us, v0 + t)])


def zeichne(st: Stage, pose: dict, waffe: str, at=(0.0, 0.0), yaw: float = 0.0, hoch: float = 0.0):
    """pose: {Knochen: (Drehung 3×3 im Elternknochen, Versatz)}. Gibt (Schattenflächen, malen(), Klinge) zurück."""
    w = lagen(pose)
    ecken, uvs, licht = [], [], []
    # Kopf
    R, P = w["head"]
    quader((8, 8, 8), (0, 0), -8, 0, [(-8, np.array([0, -8., 0]), np.eye(3)), (0, np.zeros(3), np.eye(3))], R, P, None, None, ecken, uvs, licht)
    # Leib: im Raum der Brust, die Hüfte biegt ihn an der Taille
    R, P = w["chest"]
    top = -9.0
    rel = R.T @ w["hips"][0]
    rr = [(y, c, o) for y, c, o in biege(0, 12, (("hips", 9.0, 2.6),), [rel])]
    quader((8, 12, 4), (16, 16), 0, 12, rr, R, P + R @ np.array([0, top, 0]), None, None, ecken, uvs, licht)
    for knochen, teil, _, lo, gelenke in GLIEDER:
        R, P = w[knochen]
        r = [np.asarray(pose[g][0]) for g, _, _ in gelenke]
        quader((4, 12, 4), body.PARTS[teil][1], lo, lo + 12, biege(lo, lo + 12, gelenke, r), R, P, None, None, ecken, uvs, licht)
    m, foot = euler(0, yaw, 0), np.array([0.0, 24.0, 0.0])

    def ort(pts):
        return (np.asarray(pts) - foot) @ m.T + foot + np.array([at[0], -hoch, at[1]])
    co = ort(np.array(ecken))
    nn = np.array(licht) @ m.T
    lit = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, nn @ _L0) + np.maximum(0, nn @ _L1)))
    turn, pos = w["weapon_r"]

    def malen():
        st._emit(co, np.array(uvs, float), lit[:, None] * np.ones(3), SKIN, None)
        return body.waffe(st, waffe, turn, pos, ort)
    tip = float(getattr(body.SPITZE, waffe))
    klinge = (ort(np.array([pos + turn @ np.array([0, tip * 0.45, 0])]))[0], ort(np.array([pos + turn @ np.array([0, tip, 0])]))[0])
    return [co], malen, klinge


class Vorrat:
    """Die Haltungen aller Bewegungen, als Quaternionen (wie im Spiel)."""

    def __init__(self, alle):
        self.clips = {c.name: c for c in alle}
        self.posen = {}

    def bei(self, name: str, t: float) -> dict:
        c = self.clips[name]
        if name not in self.posen:
            out = []
            for p in c.poses():
                p.pop("_world", None)
                out.append({b: (np.asarray(quat(r)), np.zeros(3) if o is None else np.asarray(o, float)) for b, (r, o) in p.items()})
            self.posen[name] = out
        posen = self.posen[name]
        f, n = t * RATE, len(posen)
        if c.loop:
            f %= n
            i, j = int(f), (int(f) + 1) % n
        else:
            f = min(max(f, 0.0), n - 1.0)
            i = min(int(f), n - 1)
            j = min(i + 1, n - 1)
        vor = posen[(i - 1) % n if c.loop else max(0, i - 1)]
        nach = posen[(j + 1) % n if c.loop else min(n - 1, j + 1)]
        return kurve(vor, posen[i], posen[j], nach, f - int(f))


def kurve(a: dict, b: dict, c: dict, d: dict, k: float) -> dict:
    """Zwischen b und c auf einer weichen Kurve, wie RulerMotion.Clip.curve im Spiel."""
    w = (-0.5 * k ** 3 + k * k - 0.5 * k, 1.5 * k ** 3 - 2.5 * k * k + 1, -1.5 * k ** 3 + 2 * k * k + 0.5 * k, 0.5 * k ** 3 - 0.5 * k * k)
    out = {}
    for n in b:
        q = [x[n][0] for x in (a, b, c, d)]
        q[0] = q[0] if q[0] @ q[1] >= 0 else -q[0]
        q[2] = q[2] if q[2] @ q[1] >= 0 else -q[2]
        q[3] = q[3] if q[3] @ q[2] >= 0 else -q[3]
        m = sum(x * y for x, y in zip(q, w))
        out[n] = (m / np.linalg.norm(m), sum(x[n][1] * y for x, y in zip((a, b, c, d), w)))
    return out


def misch(a: dict, b: dict, k: float) -> dict:
    return {n: (qslerp(a[n][0], b[n][0], k), a[n][1] * (1 - k) + b[n][1] * k) for n in a}


def als_matrix(p: dict) -> dict:
    return {b: (matrix(q), o) for b, (q, o) in p.items()}


FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def bogen(aus: str, vorrat: Vorrat, namen: list, yaw: float = 28.0, n: int = 9, w: int = 210, h: int = 230, von: float = 0.0, bis: float | None = None, waffe: str = "schwert"):
    font = ImageFont.truetype(FONT, 13)
    im = Image.new("RGB", (n * w, len(namen) * h))
    for y, name in enumerate(namen):
        c = vorrat.clips[name]
        ende = c.t if bis is None else min(bis, c.t)
        for x in range(n):
            t = von + (ende - von) * x / (n if c.loop else n - 1)
            st = Stage(w, h, ss=2)
            st.camera(yaw=yaw, pitch=8, dist=5.6, target=(0, 9, 0), fov=30)
            s, malen, _ = zeichne(st, als_matrix(vorrat.bei(name, t)), waffe if name.startswith("schwert") else "faust")
            st.floor(size=8.0, shadows=np.concatenate(s))
            malen()
            p = st.image()
            ImageDraw.Draw(p).text((4, 3), f"{name} {t:.1f}", font=font, fill=(255, 230, 170))
            im.paste(p, (x * w, y * h))
    im.save(aus, quality=90)
    print(im.size)
