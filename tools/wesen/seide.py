"""
Spinnenseide (2.0, Teil 7): der Faden, an dem Spinnen hängen, die Radnetze, die Fangbälle und das Gespinst um einen eingesponnenen Spieler. Alles gezeichnet, nichts kopiert.

    python3 seide.py            schreibt nach src/main/resources/assets/kingdomsatwar/textures/entity/seide/
    python3 seide.py schau AUS.jpg
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ZIEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar/textures/entity/seide"
S = 4                                                                                # so viel feiner wird gemalt, dann verkleinert


class Blatt:
    """Ein durchsichtiges Bild, auf das Fäden gezogen werden."""

    def __init__(self, b, h, samen=7):
        self.b, self.h = b * S, h * S
        self.a = np.zeros((self.h, self.b), float)
        self.l = np.ones((self.h, self.b), float)
        self.r = np.random.default_rng(samen)
        self.y, self.x = np.mgrid[0:self.h, 0:self.b] + 0.5

    def strich(self, p, q, dick=0.5, kraft=1.0, hell=1.0):
        """Ein Faden von p nach q (Bildpunkte), {@code dick} breit."""
        p, q = np.array(p, float) * S, np.array(q, float) * S
        d = q - p
        n = max(1e-6, float(d @ d))
        rand = dick * S * 1.6 + 2
        x0, x1 = int(max(0, min(p[0], q[0]) - rand)), int(min(self.b, max(p[0], q[0]) + rand))
        y0, y1 = int(max(0, min(p[1], q[1]) - rand)), int(min(self.h, max(p[1], q[1]) + rand))
        if x1 <= x0 or y1 <= y0:
            return
        X, Y = self.x[y0:y1, x0:x1], self.y[y0:y1, x0:x1]
        t = np.clip(((X - p[0]) * d[0] + (Y - p[1]) * d[1]) / n, 0, 1)
        weg = np.hypot(X - p[0] - t * d[0], Y - p[1] - t * d[1])
        a = np.clip(1.15 - weg / (dick * S * 0.5 + 0.5), 0, 1) * kraft
        alt = self.a[y0:y1, x0:x1]
        self.l[y0:y1, x0:x1] = np.where(a > alt, hell, self.l[y0:y1, x0:x1])
        self.a[y0:y1, x0:x1] = np.maximum(alt, a)

    def bogen(self, p, q, hang, dick=0.5, kraft=1.0, hell=1.0, n=6):
        """Ein durchhängender Faden: {@code hang} zieht seine Mitte dorthin."""
        p, q, m = np.array(p, float), np.array(q, float), np.array(hang, float)
        alt = p
        for i in range(1, n + 1):
            t = i / n
            neu = p + (q - p) * t + m * 4 * t * (1 - t)
            self.strich(alt, neu, dick, kraft, hell)
            alt = neu

    def tau(self, p, gross=1.0, kraft=1.0):
        """Ein Tautropfen."""
        p = np.array(p, float) * S
        w = np.hypot(self.x - p[0], self.y - p[1]) / (gross * S)
        a = np.clip(1.2 - w, 0, 1) * kraft
        self.l = np.where(a > 0.35, 1.0, self.l)
        self.a = np.maximum(self.a, a)

    def bild(self, farbe=(232, 236, 240), dunkel=(168, 174, 184)):
        b, h = self.b // S, self.h // S
        a = self.a.reshape(h, S, b, S).mean((1, 3))
        l = (self.l * self.a).reshape(h, S, b, S).sum((1, 3)) / np.maximum(1e-6, self.a.reshape(h, S, b, S).sum((1, 3)))
        c = np.array(dunkel)[None, None] * (1 - l[..., None]) + np.array(farbe)[None, None] * l[..., None]
        out = np.zeros((h, b, 4), np.uint8)
        out[..., :3] = np.clip(c, 0, 255)
        out[..., 3] = np.clip(a * 255, 0, 255)
        return out


def faden():
    """Ein kurzes Stück Faden, das sich der Länge nach wiederholt: drei feine Stränge, umeinander gedreht."""
    f = Blatt(8, 32, 3)
    for k in range(3):
        alt = None
        for i in range(-2, 35):
            w = 2 * math.pi * (i / 32 + k / 3)
            p = (4 + 0.75 * math.sin(w), i)
            if alt:
                f.strich(alt, p, 0.72, 0.95, 0.72 + 0.28 * (math.cos(w) > 0))
            alt = p
    return f.bild()


def radnetz(n=128, speichen=17, samen=5, loch=0.0, ringe=15):
    """Ein Radnetz: Speichen, eine Fangspirale mit Tautropfen, in der Mitte das dichte Zickzackband (wie es Wespenspinnen weben)."""
    f = Blatt(n, n, samen)
    r = f.r
    m = np.array([n / 2, n * 0.47])
    w = np.sort((np.arange(speichen) + r.uniform(-0.22, 0.22, speichen)) / speichen * 2 * math.pi)
    aussen = []
    for a in w:
        ri = np.array([math.cos(a), math.sin(a)])
        # bis an den Rand des Bildes
        t = min((n - 1.5 - m[0]) / ri[0] if ri[0] > 0 else (m[0] - 1.5) / max(1e-6, -ri[0]), (n - 1.5 - m[1]) / ri[1] if ri[1] > 0 else (m[1] - 1.5) / max(1e-6, -ri[1]))
        t *= r.uniform(0.94, 1.0)
        aussen.append(t)
        f.strich(m, m + ri * t, 0.62, 0.92)
    # der Rahmen zwischen den Enden der Speichen
    for i in range(speichen):
        j = (i + 1) % speichen
        p = m + np.array([math.cos(w[i]), math.sin(w[i])]) * aussen[i]
        q = m + np.array([math.cos(w[j]), math.sin(w[j])]) * aussen[j]
        f.bogen(p, q, (m - (p + q) / 2) * 0.10, 0.8, 0.95)
    for k in range(ringe):
        rad = 0.13 + 0.80 * (k + 0.5) / ringe
        for i in range(speichen):
            if r.random() < loch * (0.4 + rad):
                continue
            j = (i + 1) % speichen
            ri, rj = rad + 0.80 / ringe * i / speichen, rad + 0.80 / ringe * (i + 1) / speichen
            p = m + np.array([math.cos(w[i]), math.sin(w[i])]) * aussen[i] * ri
            q = m + np.array([math.cos(w[j]), math.sin(w[j])]) * aussen[j] * rj
            f.bogen(p, q, (m - (p + q) / 2) * 0.09, 0.46, 0.80, 0.8, 4)
            if r.random() < 0.20:
                f.tau((p + q) / 2 + (m - (p + q) / 2) * 0.09, r.uniform(0.5, 0.95), 0.95)
    # die Nabe
    for k in range(3):
        for i in range(speichen):
            j = (i + 1) % speichen
            f.strich(m + np.array([math.cos(w[i]), math.sin(w[i])]) * (2 + 2.2 * k), m + np.array([math.cos(w[j]), math.sin(w[j])]) * (2 + 2.2 * k), 0.5, 0.9)
    return f


def netz():
    f = radnetz()
    n = 128
    # das Zickzackband
    x = n / 2
    for hin in (-1, 1):
        alt = None
        for i in range(12):
            p = (x + (3.4 if i % 2 else -3.4) * (1 - i / 16), n * 0.47 + hin * (7 + i * 2.6))
            if alt:
                f.strich(alt, p, 1.5, 0.95)
            alt = p
    return f.bild()


def fetzen():
    """Ein altes, zerrissenes Netz, flach am Boden: die klebrige Stelle, die ein Fangball hinterlässt."""
    f = radnetz(96, 13, 11, 0.42, 9)
    r = f.r
    for _ in range(26):
        a, b = r.uniform(0, 2 * math.pi), r.uniform(0.1, 0.9)
        p = np.array([48 + math.cos(a) * 44 * b, 46 + math.sin(a) * 42 * b])
        f.bogen(p, p + r.uniform(-20, 20, 2), r.uniform(-5, 5, 2), 0.6, 0.7, 0.7)
    return f.bild()


def ball():
    """Ein Knäuel klebriger Seide."""
    f = Blatt(32, 32, 9)
    r = f.r
    for i in range(90):
        a, b = r.uniform(0, 2 * math.pi), r.uniform(0, 2 * math.pi)
        u, v = 13.4 * math.sqrt(r.random()), 13.4 * math.sqrt(r.random())
        f.bogen((16 + math.cos(a) * u, 16 + math.sin(a) * u), (16 + math.cos(b) * v, 16 + math.sin(b) * v), r.uniform(-3, 3, 2), r.uniform(0.6, 1.3), 1.0, r.uniform(0.0, 1.0), 4)
    for _ in range(14):
        a = r.uniform(0, 2 * math.pi)
        f.strich((16 + math.cos(a) * 11, 16 + math.sin(a) * 11), (16 + math.cos(a) * r.uniform(14, 16), 16 + math.sin(a) * r.uniform(14, 16)), 0.5, 0.8)
    return f.bild((240, 242, 244), (150, 156, 166))


def gespinst():
    """Das Gespinst um einen Eingesponnenen: Lagen über Lagen, nach allen Seiten kachelbar."""
    n = 64
    f = Blatt(n, n, 21)
    r = f.r
    for i in range(150):
        a = r.normal(0.0, 0.42) + (math.pi if r.random() < 0.5 else 0.0)
        p = r.uniform(0, n, 2)
        l = r.uniform(16, 44)
        q = p + np.array([math.cos(a), math.sin(a)]) * l
        h = r.uniform(-3, 3, 2)
        d, k, g = r.uniform(0.5, 1.7), r.uniform(0.55, 1.0), r.uniform(0.0, 1.0)
        for dx in (-n, 0, n):
            for dy in (-n, 0, n):
                f.bogen(p + (dx, dy), q + (dx, dy), h, d, k, g, 4)
    f.a = np.maximum(f.a, 0.30)
    return f.bild((238, 240, 243), (146, 152, 163))


def kokon():
    """Fest eingesponnen: breite Lagen aus vielen Fäden, schräg übereinander gewickelt; nach allen Seiten kachelbar."""
    n = 96
    f = Blatt(n, n, 33)
    r = f.r
    f.a[:] = 0.66
    f.l[:] = 0.02
    for i in range(54):
        a = (0.30 if i % 2 else -0.26) + r.normal(0.0, 0.10)
        p = r.uniform(0, n, 2)
        l, breit, hang = r.uniform(90, 150), r.uniform(2.8, 5.6), r.uniform(-5, 5)
        d = np.array([math.cos(a), math.sin(a)])
        quer = np.array([-d[1], d[0]])
        faeden = int(breit / 0.8)
        for k in range(faeden):
            u = (k + 0.5) / faeden * 2 - 1
            g = 1.0 - 0.75 * abs(u) ** 1.5 - r.uniform(0.0, 0.25)
            v = r.normal(0.0, 0.5)
            for dx in (-2 * n, -n, 0, n):
                for dy in (-n, 0, n):
                    s = p + (dx, dy) + quer * (u * breit / 2 + v * 0.3)
                    e = s + d * l + quer * v
                    if max(s[0], e[0]) < -4 or min(s[0], e[0]) > n + 4 or max(s[1], e[1]) < -8 or min(s[1], e[1]) > n + 8:
                        continue
                    alt = s
                    for m in range(1, 6):
                        t = m / 5
                        neu = s + (e - s) * t + quer * hang * 4 * t * (1 - t)
                        ueber(f, alt, neu, 0.95, 0.97, max(0.12, g))
                        alt = neu
    return f.bild((255, 254, 249), (164, 167, 174))


def ueber(f, p, q, dick, kraft, hell):
    """Ein Faden, der über allem liegt, was schon da ist."""
    p, q = np.array(p, float) * S, np.array(q, float) * S
    d = q - p
    n = max(1e-6, float(d @ d))
    rand = dick * S * 1.6 + 2
    x0, x1 = int(max(0, min(p[0], q[0]) - rand)), int(min(f.b, max(p[0], q[0]) + rand))
    y0, y1 = int(max(0, min(p[1], q[1]) - rand)), int(min(f.h, max(p[1], q[1]) + rand))
    if x1 <= x0 or y1 <= y0:
        return
    X, Y = f.x[y0:y1, x0:x1], f.y[y0:y1, x0:x1]
    t = np.clip(((X - p[0]) * d[0] + (Y - p[1]) * d[1]) / n, 0, 1)
    weg = np.hypot(X - p[0] - t * d[0], Y - p[1] - t * d[1])
    a = np.clip(1.15 - weg / (dick * S * 0.5 + 0.5), 0, 1)
    f.l[y0:y1, x0:x1] = f.l[y0:y1, x0:x1] * (1 - a) + hell * a
    f.a[y0:y1, x0:x1] = np.maximum(f.a[y0:y1, x0:x1], a * kraft)


def schleier(b=480, h=270):
    """Was man selbst sieht, wenn man eingesponnen ist: Von allen Rändern ziehen sich Fäden herein, die Mitte bleibt frei."""
    f = Blatt(b, h, 41)
    r = f.r
    r_ = np.maximum(np.abs(f.x / S / b * 2 - 1) ** 2.4 + np.abs(f.y / S / h * 2 - 1) ** 2.4, 1e-6) ** (1 / 2.4)
    dunst = np.clip((r_ - 0.60) / 0.52, 0, 1) ** 1.5 * 0.86
    f.a = dunst.copy()
    f.l[:] = 0.30

    def rand_():
        u = r.uniform(0, 2 * (b + h))
        return np.array([u, -3.0]) if u < b else np.array([b + 3.0, u - b]) if u < b + h else np.array([u - b - h, h + 3.0]) if u < 2 * b + h else np.array([-3.0, u - 2 * b - h])
    mitte = np.array([b / 2, h / 2])
    for i in range(520):
        p = rand_()
        for _ in range(20):
            q = rand_()
            t = float(np.clip((mitte - p) @ (q - p) / max(1e-6, (q - p) @ (q - p)), 0, 1))
            nah = p + (q - p) * t - mitte
            if np.hypot(nah[0] / b, nah[1] / h) * 2 > r.uniform(0.50, 1.0) and np.hypot(*(q - p)) > 40:
                break
        else:
            continue
        durch = (mitte - (p + q) / 2) * r.uniform(-0.10, 0.12)
        dick = r.choice([0.55, 0.8, 1.2, 1.9], p=[0.4, 0.34, 0.2, 0.06])
        alt = p
        for k in range(1, 13):
            t = k / 12
            neu = p + (q - p) * t + durch * 4 * t * (1 - t)
            ueber(f, alt, neu, dick, r.uniform(0.66, 0.96) if k == 1 else 0.86, r.uniform(0.45, 1.0))
            alt = neu
    f.a *= np.clip((r_ - 0.34) / 0.34, 0, 1) ** 0.8
    return f.bild((244, 246, 248), (150, 156, 166))


def ranke():
    """Eine Ranke mit kleinen Blättern (der Faden der Geckos), der Länge nach wiederholt."""
    f = Blatt(16, 32, 9)
    alt = None
    for i in range(-2, 35):
        p = (8 + 0.9 * math.sin(2 * math.pi * i / 32), i)
        if alt:
            f.strich(alt, p, 1.7, 1.0, 0.45 + 0.25 * (math.sin(2 * math.pi * i / 8) > 0))
        alt = p
    for y, s in ((4, 1), (12, -1), (20, 1), (28, -1)):
        x = 8 + 0.9 * math.sin(2 * math.pi * y / 32)
        for k in range(5):
            f.strich((x + s * (1.0 + k), y - 0.6 * k), (x + s * (1.6 + k), y - 0.6 * k - 0.3), (0.8, 1.5, 1.8, 1.3, 0.7)[k], 1.0, 0.95 - 0.08 * k)
    return f.bild((150, 186, 92), (74, 92, 44))


def alle():
    return {"faden": faden(), "netz": netz(), "fetzen": fetzen(), "ball": ball(), "gespinst": gespinst(), "kokon": kokon(), "schleier": schleier(), "ranke": ranke()}


def main() -> None:
    bilder = alle()
    if len(sys.argv) > 2 and sys.argv[1] == "schau":
        z = 5
        breit = sum(b.shape[1] * z + 12 for b in bilder.values())
        out = Image.new("RGB", (breit, 128 * z + 12), (70, 84, 66))
        x = 6
        for b in bilder.values():
            im = Image.fromarray(b, "RGBA").resize((b.shape[1] * z, b.shape[0] * z), Image.NEAREST)
            out.paste(im, (x, 6), im)
            x += im.width + 12
        out.save(sys.argv[2], quality=88)
        return
    ZIEL.mkdir(parents=True, exist_ok=True)
    for name, b in bilder.items():
        Image.fromarray(b, "RGBA").save(ZIEL / f"{name}.png", optimize=True)
        print(name, b.shape)


if __name__ == "__main__":
    main()
