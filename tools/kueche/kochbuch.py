"""
kochbuch.py – zeichnet das aufgeschlagene Kochbuch (textures/gui/kitchen/cookbook.png), doppelt so fein wie die übrigen Fenster: zwei Pergamentseiten in einem
Ledereinband mit Messingecken, Lesezeichen für die Gruppen, das Gemälde, vor dem sich das Gericht dreht, Rahmen, Knöpfe, Häkchen und Pfeile.

    kochbuch.py [--schau AUS.png]

Alle Maße in Punkten des Fensters (zwei Bildpunkte je Punkt); dieselben stehen in client/kitchen/CookbookArt.java.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))
D = 2
ROOT = Path(__file__).resolve().parent.parent.parent
ZIEL = ROOT / "src/main/resources/assets/kingdomsatwar/textures/gui/kitchen/cookbook.png"
BREIT, HOCH = 512, 512          # Punkte

BUCH_W, BUCH_H = 396, 230
SEITE_L, SEITE_R, SEITE_O, SEITE_W, SEITE_H = 10, 200, 7, 186, 214


def rauschen(h: int, w: int, zelle: float, saat: int) -> np.ndarray:
    """Weiches Rauschen 0–1."""
    r = np.random.default_rng(saat)
    gh, gw = int(h / zelle) + 3, int(w / zelle) + 3
    g = r.random((gh, gw)).astype(np.float32)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32) / zelle
    y0, x0 = y.astype(int), x.astype(int)
    fy, fx = y - y0, x - x0
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[y0, x0] * (1 - fx) + g[y0, x0 + 1] * fx) * (1 - fy) + (g[y0 + 1, x0] * (1 - fx) + g[y0 + 1, x0 + 1] * fx) * fy


def wolken(h, w, zelle, saat, lagen=4):
    s, a, n = 0, 1.0, 0
    for i in range(lagen):
        s = s + rauschen(h, w, max(1.0, zelle / 2 ** i), saat + i * 17) * a
        n += a
        a *= 0.55
    return s / n


def hexv(s):
    return np.array([int(s[i:i + 2], 16) for i in (1, 3, 5)], np.float32)


def verlauf(t, *farben):
    """Farbe aus einer Reihe von Farben, t von 0 bis 1."""
    f = np.stack([hexv(c) for c in farben])
    t = np.clip(t, 0, 1) * (len(f) - 1)
    i = np.minimum(t.astype(int), len(f) - 2)
    return f[i] * (1 - (t - i))[..., None] + f[i + 1] * (t - i)[..., None]


def abstand_rechteck(h, w, x0, y0, x1, y1, r):
    """Vorzeichenbehafteter Abstand zum abgerundeten Rechteck (innen negativ), Bildpunkte."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32) + 0.5
    dx = np.abs(x - (x0 + x1) / 2) - (x1 - x0) / 2 + r
    dy = np.abs(y - (y0 + y1) / 2) - (y1 - y0) / 2 + r
    return np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - r


class Blatt:
    def __init__(self, w, h):
        self.w, self.h = w * D, h * D
        self.a = np.zeros((self.h, self.w, 4), np.float32)

    def leg(self, maske, farbe):
        """Legt Farbe (Feld h×w×3 oder „#rrggbb“) mit der Deckung maske (0–1) darüber."""
        f = hexv(farbe) if isinstance(farbe, str) else farbe
        m = np.clip(maske, 0, 1)[..., None]
        alt = self.a[..., 3:4] / 255.0
        neu = m + alt * (1 - m)
        self.a[..., :3] = np.where(neu > 0, (f * m + self.a[..., :3] * alt * (1 - m)) / np.maximum(neu, 1e-6), 0)
        self.a[..., 3:4] = neu * 255

    def mal(self, maske, faktor):
        self.a[..., :3] *= 1 + (np.clip(maske, 0, 1) * (faktor - 1))[..., None]

    def bild(self):
        return Image.fromarray(np.clip(np.rint(self.a), 0, 255).astype(np.uint8), "RGBA")


TINTE = "#4a321c"


def zug(w, h, malen, dick=1.0, weich=0.0):
    """Eine Maske aus Linien, vierfach fein gezeichnet: malen(d, m) mit m Bildpunkten je Punkt."""
    f = 4
    im = Image.new("L", (w * D * f, h * D * f), 0)
    malen(ImageDraw.Draw(im), D * f)
    im = im.resize((w * D, h * D), Image.LANCZOS)
    if weich:
        im = im.filter(ImageFilter.GaussianBlur(weich))
    return np.asarray(im).astype(np.float32) / 255


def kurve(d, m, punkte, dick, voll=255):
    """Eine weiche Linie durch die Punkte (Catmull-Rom), dick in Punkten."""
    p = [punkte[0]] + list(punkte) + [punkte[-1]]
    aus = []
    for i in range(1, len(p) - 2):
        a, b, c, e = (np.array(q, float) for q in p[i - 1:i + 3])
        for t in np.linspace(0, 1, 14, endpoint=False):
            aus.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - e) * t * t + (3 * b - a - 3 * c + e) * t ** 3))
    aus.append(np.array(p[-1], float))
    n = len(aus)
    for i in range(n - 1):
        di = dick(i / (n - 1)) if callable(dick) else dick
        a, b = aus[i] * m, aus[i + 1] * m
        d.line([tuple(a), tuple(b)], fill=voll, width=max(1, int(round(di * m))))
        r = di * m / 2
        d.ellipse([b[0] - r, b[1] - r, b[0] + r, b[1] + r], fill=voll)


# ================================================================== das Buch

def pergament(h, w, saat):
    """Pergament: warm, mit Fasern und Flecken."""
    t = wolken(h, w, 60, saat, 5) * 0.75 + wolken(h, w, 7, saat + 50, 2) * 0.25
    f = verlauf(np.clip((t - 0.28) * 2.0, 0, 1), "#d9bf8f", "#e8d3a6", "#f0dfb8", "#f5e8c8")
    fasern = rauschen(h, w, 1.0, saat + 3)
    lang = np.asarray(Image.fromarray((rauschen(h, w, 1.3, saat + 9) * 255).astype(np.uint8)).resize((w, h // 6 + 1)).resize((w, h), Image.BICUBIC)).astype(np.float32) / 255
    return f * (0.97 + 0.045 * fasern + 0.03 * (lang - 0.5))[..., None]


def buch() -> Image.Image:
    b = Blatt(BUCH_W, BUCH_H)
    h, w = b.h, b.w
    # der Einband: rotbraunes Leder mit Prägung, Naht und dunklem Rand
    d = abstand_rechteck(h, w, 0, 0, w, h, 9 * D)
    leder = verlauf(np.clip((wolken(h, w, 16, 3, 4) - 0.3) * 2.2, 0, 1), "#3a1c10", "#5a2c18", "#74391f", "#8a4a2a")
    leder *= (0.9 + 0.2 * rauschen(h, w, 1.6, 8))[..., None]
    b.leg(np.clip(0.5 - d, 0, 1), leder)
    b.mal(np.clip(1.6 - np.abs(d + 1.2), 0, 1), 0.45)                                        # Umriss
    b.mal(np.clip(1.0 - np.abs(d + 3.4) / 1.2, 0, 1), 1.35)                                  # Lichtkante
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    naht = np.abs(d + 5.4 * D / 2 + 3) < 0.9
    stich = ((x + y) % 9) < 5
    b.leg((naht & stich) * 0.75, "#d8b070")
    # der Buchrücken in der Mitte
    ruecken = np.clip(1 - np.abs(x - w / 2) / (7 * D), 0, 1)
    b.mal(ruecken * (d < -1), 0.72)
    # Messingecken mit Niet
    for ex, ey in ((0, 0), (1, 0), (0, 1), (1, 1)):
        cx, cy = (x if ex == 0 else w - 1 - x), (y if ey == 0 else h - 1 - y)
        ecke = (cx + cy < 26 * D / 1.6) & (d < 0) & (np.hypot(cx - 13 * D, cy - 13 * D) > 7.5 * D)
        ton = np.clip(0.62 + 0.3 * np.sin((cx - cy) * 0.12) + (rauschen(h, w, 2.0, 21) - 0.5) * 0.35, 0, 1)
        b.leg(ecke * 1.0, verlauf(ton, "#6a4412", "#a97a22", "#e0b548", "#fbe7a0"))
        rand = ecke & ~((cx + cy < 26 * D / 1.6 - 2.2) & (d < -1.6) & (np.hypot(cx - 13 * D, cy - 13 * D) > 7.5 * D + 1.6))
        b.mal(rand, 0.55)
        niet = np.hypot(cx - 4.6 * D, cy - 4.6 * D)
        b.leg(np.clip(2.6 - niet, 0, 1), "#7a5216")
        b.leg(np.clip(1.5 - np.hypot(cx - 4.4 * D, cy - 4.4 * D), 0, 1), "#fff0b8")
    # die Seitenstapel: feine Kanten links, rechts und unten
    for k in range(4, -1, -1):
        for lx0, lx1 in ((SEITE_L - 1 - k * 0.8, SEITE_L + SEITE_W), (SEITE_R, SEITE_R + SEITE_W + 1 + k * 0.8)):
            dk = abstand_rechteck(h, w, lx0 * D, (SEITE_O - 0.5 + k * 0.4) * D, lx1 * D, (SEITE_O + SEITE_H + 0.5 + k * 0.7) * D, 2 * D)
            b.leg(np.clip(0.5 - dk, 0, 1), "#%02x%02x%02x" % tuple(int(v) for v in (hexv("#cbb283") * (1.0 - 0.10 * (k % 2)) * (1 - 0.03 * k))))
            b.mal(np.clip(1 - np.abs(dk + 0.6), 0, 1), 0.72)
    # die beiden Seiten
    p = pergament(h, w, 40)
    for links in (True, False):
        x0 = (SEITE_L if links else SEITE_R) * D
        x1 = x0 + SEITE_W * D + (4 * D if links else 0)
        x0 -= 0 if links else 4 * D
        ds = abstand_rechteck(h, w, x0, SEITE_O * D, x1, (SEITE_O + SEITE_H) * D, 3 * D)
        b.leg(np.clip(0.5 - ds, 0, 1), p)
        innen = np.clip(0.5 - ds, 0, 1)
        # zum Rand hin gebräunt, zum Falz hin dunkel, mit einem Licht auf der Wölbung
        b.mal(innen * np.clip(1 + (ds + (rauschen(h, w, 11, 5) - 0.5) * 18) / 22, 0, 1) ** 1.6, 0.80)
        falz = np.clip(1 - np.abs(x - w / 2) / (17 * D), 0, 1)
        b.mal(innen * falz ** 1.8, 0.58)
        woelb = np.exp(-((np.abs(x - w / 2) - 34 * D) / (15 * D)) ** 2)
        b.a[..., :3] = np.where(innen[..., None] > 0.5, np.minimum(b.a[..., :3] * (1 + 0.035 * woelb)[..., None], 255), b.a[..., :3])
    b.mal(np.clip(1.3 - np.abs(x - w / 2 + 0.5), 0, 1) * ((y > SEITE_O * D) & (y < (SEITE_O + SEITE_H) * D)), 0.55)
    # Spuren aus der Küche: ein Weinglasrand, Fettflecken
    for cx, cy, r, s, f in ((346, 196, 11, 0.16, "#7a2434"), (40, 208, 5, 0.12, "#a8742a"), (47, 214, 2.4, 0.13, "#a8742a"), (182, 16, 3.4, 0.10, "#a8742a")):
        rr = np.hypot(x / D - cx, y / D - cy) + (rauschen(h, w, 14, 77) - 0.5) * 1.4
        ring = np.clip(1.1 - np.abs(rr - r) / (0.9 if r > 6 else r), 0, 1) if r > 6 else np.clip(1.4 - rr / r, 0, 1)
        b.leg(ring * s * (0.6 + 0.8 * rauschen(h, w, 20, 78)), f)
    # Zierlinien und Ranken in Tinte
    def ranken(d_, m):
        for x0 in (SEITE_L, SEITE_R):
            mi = x0 + SEITE_W / 2
            if x0 == SEITE_L:
                for s in (-1, 1):
                    kurve(d_, m, [(mi + s * 6, 27.4), (mi + s * 30, 26.6), (mi + s * 60, 27.6), (mi + s * 82, 27.0)], lambda t: 0.75 - 0.5 * t)
                    kurve(d_, m, [(mi + s * 6, 27.4), (mi + s * 12, 24.6), (mi + s * 17, 25.4), (mi + s * 15.6, 27.2)], 0.45)
                d_.polygon([((mi) * m, 24.6 * m), ((mi + 3.2) * m, 27.4 * m), (mi * m, 30.2 * m), ((mi - 3.2) * m, 27.4 * m)], fill=255)
        for ex, ey, sx, sy in ((SEITE_L + 5, SEITE_O + SEITE_H - 5, 1, -1), (SEITE_R + SEITE_W - 5, SEITE_O + SEITE_H - 5, -1, -1)):
            kurve(d_, m, [(ex, ey + sy * 24), (ex + sx * 0.6, ey + sy * 10), (ex + sx * 3, ey + sy * 3), (ex + sx * 10, ey + sy * 0.6), (ex + sx * 24, ey)], lambda t: 0.35 + 0.5 * math.sin(math.pi * t))
            kurve(d_, m, [(ex + sx * 3, ey + sy * 3), (ex + sx * 7.5, ey + sy * 7), (ex + sx * 5.4, ey + sy * 10.4), (ex + sx * 3.4, ey + sy * 8.6)], 0.5)
    b.leg(zug(BUCH_W, BUCH_H, ranken) * 0.62, TINTE)
    return b.bild()


# ================================================================== Gemälde

RAHMEN_W, RAHMEN_H = 86, 76


def gemaelde() -> tuple[Image.Image, Image.Image]:
    """(Rahmen aus vergoldetem Holz – innen leer –, Hintergrund in Grau, wird je Welt gefärbt)."""
    b = Blatt(RAHMEN_W, RAHMEN_H)
    h, w = b.h, b.w
    d = abstand_rechteck(h, w, 0, 0, w, h, 2 * D)
    innen = abstand_rechteck(h, w, 6 * D, 6 * D, w - 6 * D, h - 6 * D, 1 * D)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    tiefe = np.clip(-d / (6 * D), 0, 1)
    profil = 0.45 + 0.4 * np.sin(tiefe * math.pi * 2.0 - 0.7) + 0.18 * (y < x * h / w) - 0.06
    schnitz = 0.10 * np.sin(x * 0.55) * (np.minimum(y, h - y) < 6 * D) + 0.10 * np.sin(y * 0.55) * (np.minimum(x, w - x) < 6 * D)
    ton = np.clip(profil + schnitz + (rauschen(h, w, 2.0, 5) - 0.5) * 0.22, 0, 1)
    b.leg(np.clip(0.5 - d, 0, 1) * np.clip(0.5 + innen, 0, 1), verlauf(ton, "#4a2c0c", "#8a5c1a", "#c8962e", "#f0cc62", "#fff2b8"))
    b.mal(np.clip(1.4 - np.abs(d + 0.9), 0, 1), 0.4)
    b.mal(np.clip(1.4 - np.abs(innen - 0.9), 0, 1), 0.4)
    for ex, ey in ((0, 0), (1, 0), (0, 1), (1, 1)):
        cx, cy = (x if ex == 0 else w - 1 - x) - 4.2 * D, (y if ey == 0 else h - 1 - y) - 4.2 * D
        r = np.hypot(cx, cy)
        a = np.arctan2(cy, cx)
        form = r - (3.6 * D + 0.9 * D * np.cos(a * 4))
        b.leg(np.clip(0.5 - form, 0, 1), verlauf(np.clip(0.85 - r / (6 * D) + 0.2 * np.cos(a * 4), 0, 1), "#6a4412", "#b8862a", "#f4d878", "#fffbe0"))
        b.mal(np.clip(1.2 - np.abs(form + 0.8), 0, 1), 0.5)
    g = Blatt(RAHMEN_W, RAHMEN_H)
    # ein dunkler Raum mit Licht von links oben und ein Tisch
    licht = np.exp(-(((x / w - 0.30) / 0.55) ** 2 + ((y / h - 0.28) / 0.5) ** 2))
    wand = 0.26 + 0.62 * licht + (wolken(h, w, 26, 91, 4) - 0.5) * 0.35
    tisch = y > h * 0.66
    maser = np.asarray(Image.fromarray((rauschen(h, 24, 2.2, 14) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)).astype(np.float32) / 255
    brett = 0.58 - 0.30 * (y - h * 0.66) / (h * 0.34) + (maser - 0.5) * 0.22 - 0.22 * (np.abs((y - h * 0.66) - h * 0.15) < 0.9)
    kante = np.clip(1.3 - np.abs(y - h * 0.66), 0, 1)
    ton = np.where(tisch, brett * (0.55 + 0.6 * np.exp(-((x / w - 0.42) / 0.5) ** 2)), wand)
    ton = ton + kante * 0.25
    schatten = np.exp(-(((x / w - 0.52) / 0.30) ** 2 + ((y / h - 0.80) / 0.07) ** 2))
    ton = ton * (1 - 0.45 * schatten)
    grau = np.clip(ton, 0.04, 1.0) * 255
    g.leg(np.clip(0.5 - innen + 2, 0, 1), np.repeat(grau[..., None], 3, -1).astype(np.float32))
    return b.bild(), g.bild()


# ================================================================== Lesezeichen, Knöpfe, Marken

TAB_W, TAB_H = 30, 17


def lesezeichen(farbe: str, zustand: int) -> Image.Image:
    """Ein Stoffstreifen, der links aus dem Buch schaut; zustand 0 ruhig, 1 darüber, 2 gewählt."""
    b = Blatt(TAB_W, TAB_H)
    h, w = b.h, b.w
    d = abstand_rechteck(h, w, 0.5, 0.5, w + 20, h - 0.5, 3 * D)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    f = hexv(farbe)
    gewebe = 0.9 + 0.08 * ((x.astype(int) + y.astype(int)) % 2) + 0.12 * (rauschen(h, w, 5, 3) - 0.5)
    licht = 1.12 - 0.30 * (y / h) + 0.10 * np.sin(x * 0.1)
    c = np.clip(f * (gewebe * licht)[..., None] * (0.86, 1.05, 1.18)[zustand], 0, 255)
    b.leg(np.clip(0.5 - d, 0, 1), c)
    b.mal(np.clip(1.5 - np.abs(d + 1.0), 0, 1), 0.42)
    naht = (np.abs(d + 3.0 * D / 1.6 + 1) < 0.8) & ((x + y) % 7 < 4)
    b.leg(naht * 0.55, "#f4e2b0")
    return b.bild()


KNOPF_W, KNOPF_H = 78, 18


def knopf(zustand: int) -> Image.Image:
    """Der große Knopf: ein rotes Band aus Leder mit Goldkante; zustand 0 ruhig, 1 darüber, 2 geht nicht."""
    b = Blatt(KNOPF_W, KNOPF_H)
    h, w = b.h, b.w
    d = abstand_rechteck(h, w, 0, 0, w, h, 4 * D)
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    ton = 0.72 - 0.42 * y / h + (wolken(h, w, 10, 31 + zustand, 3) - 0.5) * 0.3 + 0.12 * (y < 5)
    farben = (("#4a100c", "#8a2418", "#b83a24", "#dc6a40"), ("#6a1a10", "#a83420", "#dc5a34", "#ff9a60"), ("#3a332c", "#5a5046", "#746858", "#8c8070"))[zustand]
    b.leg(np.clip(0.5 - d, 0, 1), verlauf(np.clip(ton, 0, 1), *farben))
    b.mal(np.clip(1.6 - np.abs(d + 1.0), 0, 1), 0.35)
    gold = ("#e0b548", "#ffe28a", "#8a7c66")[zustand]
    b.leg(np.clip(1.1 - np.abs(d + 5.0), 0, 1) * 0.9, gold)
    for cx in (7.5 * D, w - 7.5 * D):
        r = np.abs(x - cx) + np.abs(y - h / 2)
        b.leg(np.clip(4.2 - r, 0, 1), gold)
    return b.bild()


FELD = 34


def feld(art: int) -> Image.Image:
    """Der Platz eines Gerichts auf der linken Seite: 0 leer (nur ein Hauch), 1 darüber, 2 gewählt."""
    b = Blatt(FELD, FELD)
    h, w = b.h, b.w
    d = abstand_rechteck(h, w, 1, 1, w - 1, h - 1, 4 * D)
    if art == 0:
        b.leg(np.clip(1.0 - np.abs(d + 1.0), 0, 1) * 0.16, TINTE)
        b.leg(np.clip(0.5 - d, 0, 1) * 0.05, "#8a5a20")
    elif art == 1:
        b.leg(np.clip(0.5 - d, 0, 1) * 0.30, "#fff4c8")
        b.leg(np.clip(1.3 - np.abs(d + 1.0), 0, 1) * 0.55, TINTE)
    else:
        b.leg(np.clip(0.5 - d, 0, 1) * 0.42, "#ffe9a0")
        y, x = np.mgrid[0:h, 0:w].astype(np.float32)
        ton = np.clip(0.6 + 0.35 * np.sin((x - y) * 0.14), 0, 1)
        b.leg(np.clip(2.1 - np.abs(d + 1.8), 0, 1), verlauf(ton, "#7a5216", "#c8962e", "#f8dc7c", "#fff6cc"))
        b.leg(np.clip(0.9 - np.abs(d + 0.2), 0, 1) * 0.8, "#4a2c0c")
        b.leg(np.clip(0.9 - np.abs(d + 4.0), 0, 1) * 0.35, "#4a2c0c")
    return b.bild()


def marke(art: str) -> Image.Image:
    """Kleine Zeichen, 9 × 9 Punkte: haken, kreuz, stern, stern_leer, links, rechts, schloss."""
    b = Blatt(9, 9)
    farbe = {"haken": "#2f7a2a", "kreuz": "#a8281a", "stern": "#e0a21e", "stern_leer": TINTE, "links": TINTE, "rechts": TINTE, "links2": "#b0401e", "rechts2": "#b0401e"}.get(art, TINTE)

    def stern(d, m, r1, r2, voll=255):
        p = []
        for i in range(10):
            r = r1 if i % 2 == 0 else r2
            a = math.radians(-90 + i * 36)
            p.append(((4.5 + math.cos(a) * r) * m, (4.7 + math.sin(a) * r) * m))
        d.polygon(p, fill=voll)

    def f(d, m):
        if art == "haken":
            kurve(d, m, [(1.2, 5.0), (3.4, 7.2), (5.4, 3.6), (8.0, 1.0)], lambda t: 1.5 - 0.5 * abs(t - 0.4))
        elif art == "kreuz":
            kurve(d, m, [(1.6, 1.6), (4.6, 4.4), (7.4, 7.4)], 1.4)
            kurve(d, m, [(7.4, 1.4), (4.4, 4.6), (1.6, 7.6)], 1.4)
        elif art in ("links", "links2"):
            d.polygon([(6.6 * m, 1.0 * m), (6.6 * m, 8.0 * m), (1.8 * m, 4.5 * m)], fill=255)
        elif art in ("rechts", "rechts2"):
            d.polygon([(2.4 * m, 1.0 * m), (2.4 * m, 8.0 * m), (7.2 * m, 4.5 * m)], fill=255)
        elif art == "stern":
            stern(d, m, 4.3, 1.9)
        elif art == "stern_leer":
            stern(d, m, 4.3, 1.9)
            stern(d, m, 3.0, 1.2, 0)
    if art == "schloss":
        def buegel(d, m):
            d.arc([2.4 * m, 0.8 * m, 6.6 * m, 6.0 * m], 180, 360, fill=255, width=int(1.2 * m))
            d.rectangle([2.4 * m, 3.2 * m, 3.6 * m, 4.6 * m], fill=255)
            d.rectangle([5.4 * m, 3.2 * m, 6.6 * m, 4.6 * m], fill=255)
        rand = zug(9, 9, lambda d, m: d.rounded_rectangle([0.8 * m, 3.8 * m, 8.2 * m, 8.8 * m], 1.0 * m, fill=255))
        b.leg(zug(9, 9, buegel), "#5a4a38")
        b.leg(rand, "#4a2c0c")
        b.leg(zug(9, 9, lambda d, m: d.rounded_rectangle([1.5 * m, 4.5 * m, 7.5 * m, 8.1 * m], 0.6 * m, fill=255)), "#d8a53a")
        b.leg(zug(9, 9, lambda d, m: d.rectangle([1.8 * m, 4.6 * m, 7.2 * m, 5.4 * m], fill=255)), "#f8dc7c")
        b.leg(zug(9, 9, lambda d, m: d.rectangle([4.1 * m, 5.6 * m, 4.9 * m, 7.4 * m], fill=255)), "#4a2c0c")
        return b.bild()
    if art == "stern":
        b.leg(zug(9, 9, lambda d, m: stern(d, m, 4.5, 2.3)), "#6a3c08")
        b.leg(zug(9, 9, lambda d, m: stern(d, m, 3.5, 1.6)), farbe)
        b.leg(zug(9, 9, lambda d, m: stern(d, m, 1.9, 0.9)), "#fff0a8")
        return b.bild()
    b.leg(zug(9, 9, f), farbe)
    return b.bild()


def blaettern(rechts: bool, an: bool) -> Image.Image:
    """Der Pfeil zum Umblättern, 20 × 11: ein geschwungener Federstrich."""
    b = Blatt(20, 11)

    def f(d, m):
        kurve(d, m, [(2, 6.6), (6, 4.2), (10, 6.8), (14.4, 5.4)], lambda t: 0.7 + 0.9 * t)
        d.polygon([(13.0 * m, 1.6 * m), (19.0 * m, 5.2 * m), (13.8 * m, 9.6 * m), (14.8 * m, 5.6 * m)], fill=255)
    maske = zug(20, 11, f)
    if not rechts:
        maske = maske[:, ::-1]
    b.leg(maske * (0.95 if an else 0.75), "#b0401e" if an else TINTE)
    return b.bild()


BAND_W, BAND_H = 15, 30


def band(art: int) -> Image.Image:
    """Das Lesebändchen für Lieblingsgerichte: 0 nicht gewählt (blass), 1 darüber, 2 Lieblingsgericht (rot mit goldenem Stern)."""
    b = Blatt(BAND_W, BAND_H)
    h, w = b.h, b.w
    y, x = np.mgrid[0:h, 0:w].astype(np.float32) + 0.5
    lang = (0.74, 0.86, 1.0)[art] * h
    kerbe = lang - np.clip(1 - np.abs(x - w / 2) / (w / 2 - 2), 0, 1) * 4.5 * D
    innen = (x > 2) & (x < w - 2) & (y < kerbe)
    f = hexv(("#a89a80", "#c86a4c", "#b0241c")[art])
    ton = 0.86 + 0.20 * np.sin(x / w * math.pi) + 0.08 * (rauschen(h, w, 4, 9) - 0.5) - 0.10 * y / h
    b.leg(innen * (0.75 if art == 0 else 1.0), np.clip(f * ton[..., None], 0, 255))
    rand = innen & ~((x > 3.4) & (x < w - 3.4) & (y < kerbe - 1.6))
    b.mal(rand, 0.6)
    b.a[: h] = b.a[: h]
    stern_ = np.asarray(marke("stern" if art == 2 else "stern_leer")).astype(np.float32)
    oy, ox = int(lang * 0.42) - 9, w // 2 - 9
    al = stern_[..., 3:4] / 255 * (1.0 if art == 2 else 0.6)
    b.a[oy:oy + 18, ox:ox + 18, :3] = b.a[oy:oy + 18, ox:ox + 18, :3] * (1 - al) + stern_[..., :3] * al
    return b.bild()


def linie() -> Image.Image:
    """Die Zierlinie zwischen den Abschnitten rechts, 172 × 7."""
    b = Blatt(172, 7)

    def f(d, m):
        for s in (-1, 1):
            kurve(d, m, [(86 + s * 5, 3.5), (86 + s * 30, 3.0), (86 + s * 60, 3.8), (86 + s * 84, 3.4)], lambda t: 0.75 - 0.5 * t)
        d.polygon([(86 * m, 1.0 * m), (88.6 * m, 3.5 * m), (86 * m, 6.0 * m), (83.4 * m, 3.5 * m)], fill=255)
    b.leg(zug(172, 7, f) * 0.6, TINTE)
    return b.bild()


def suche() -> Image.Image:
    """Das Suchfeld, 104 × 13: eine hellere Vertiefung mit Lupe."""
    b = Blatt(104, 13)
    d = abstand_rechteck(b.h, b.w, 0.5, 0.5, b.w - 0.5, b.h - 0.5, 4 * D)
    b.leg(np.clip(0.5 - d, 0, 1) * 0.55, "#fff8e0")
    b.leg(np.clip(1.2 - np.abs(d + 1.0), 0, 1) * 0.6, TINTE)

    def f(d_, m):
        d_.ellipse([3.0 * m, 2.6 * m, 8.6 * m, 8.2 * m], outline=255, width=int(1.1 * m))
        kurve(d_, m, [(7.8, 7.6), (10.4, 10.4)], 1.6)
    b.leg(zug(104, 13, f) * 0.85, TINTE)
    return b.bild()


# ================================================================== Zeichen der Gruppen (aus Formen, wie die Speisen)

def zeichen():
    """Zeichen für die Lesezeichen und die Minispiele, je 28 × 28 Bildpunkte (14 Punkte)."""
    import tafel
    tafel.laden()
    import bild
    from geschirr import GUSS, HOLZ, HOLZ_DUNKEL, HOLZ_HELL, SILBER, GOLD, rundbrett, brett, pfanne, schuessel, fluessig
    from speisen import kapsel, kasten, ei, kugel, walze, ring, vieleck, stern, bluete, laib, stoff, spiess, drehkoerper, strang, halbraum, schnitt, ohne, gedreht, topf, gewellt, rauschen as rau
    from szene import Szene
    M = (8, 0, 8)
    aus = {}

    def z(name, bau, neigung=30, drehung=0):
        sz = Szene()
        bau(sz)
        aus[name] = bild.zeichne(sz, groesse=28, neigung=neigung, drehung=drehung)
    leder = stoff("#a8482a", dunkel=0.14, hell=0.95, glanz=0.4)
    seite = stoff("#f4e6c2", dunkel=0.4, hell=1.0)
    gruen = stoff("#4f9a30", dunkel=0.16, hell=0.98, glanz=0.5, kuehl=140)

    def alle(s):
        s(kasten((8, 1.0, 8), (7.4, 0.7, 5.4), 0.4), leder)
        for k in (-1, 1):
            s(gedreht(kasten((8 + k * 3.5, 2.4, 8), (3.4, 0.8, 4.8), 0.3), (8, 2.2, 8), z=k * 7), seite.mit(muster=lambda p, n: np.where((np.abs((p[..., 2] % 1.6) - 0.8) < 0.22) & (n[..., 1] > 0.6), -4.0, 0.0)))
    z("alle", alle, 48)

    def kochbar(s):
        schuessel(s, 6.0, 4.4, stoff("#c26a3c", dunkel=0.16, hell=0.96, glanz=0.5), None, None)
        fluessig(s, 3.6, 5.0, stoff("#e8a040", dunkel=0.2, hell=1.0, glanz=0.7))
        s(strang([(3.4, 7.2, 10.5), (6.4, 5.6, 12.4), (13.4, 12.4, 9.4)], 1.05), gruen, wichtig=4)
    z("kochbar", kochbar, 26)
    z("lieblings", lambda s: stern(s, (8, 4, 8), 7.4, 3.4, stoff("#f0b428", dunkel=0.2, hell=1.0, glanz=0.8, kuehl=15)) if False else s(vieleck((8, 2, 8), [(math.cos(math.radians(-90 + i * 36)) * (7.2 if i % 2 == 0 else 3.2), math.sin(math.radians(-90 + i * 36)) * (7.2 if i % 2 == 0 else 3.2)) for i in range(10)], 1.5, 0.6), stoff("#f0b428", dunkel=0.2, hell=1.0, glanz=0.8, kuehl=15)), 74)
    z("einfach", lambda s: laib(s, (8, 0, 8), 7.0, 4.6, 5.2, stoff("#c8873a", dunkel=0.16, hell=0.97, korn=0.4), schnitte=2), 34)

    def oberwelt(s):
        s(kasten((8, 3.4, 8), (4.9, 3.4, 4.9), 0.2), stoff("#8a5a34", dunkel=0.16, hell=0.92, korn=1.4, zelle=1.1))
        s(kasten((8, 7.4, 8), (5.0, 1.2, 5.0), 0.2), stoff("#62a83a", dunkel=0.2, hell=0.98, korn=1.0, zelle=1.0, kuehl=120))
    z("overworld", oberwelt, 30, 45)

    def flamme(s, a="#e8481c", b="#ffc83c"):
        s(drehkoerper((8, 0, 8), [(0, 0), (3.6, 0.6), (4.9, 3.8), (3.4, 7.4), (2.4, 10.0), (0.4, 14.4)], 0.3), stoff(a, dunkel=0.3, hell=1.0, eigen=0.7))
        s(drehkoerper((8, 0, 10.6), [(0, 0.4), (2.0, 0.8), (2.8, 3.0), (1.6, 5.6), (0.2, 8.4)], 0.3), stoff(b, dunkel=0.5, hell=1.0, eigen=0.9), wichtig=2)
        s(drehkoerper((11.6, 0, 9.0), [(0, 1), (1.6, 2), (1.9, 4.6), (0.3, 9.2)], 0.2), stoff(a, dunkel=0.3, hell=1.0, eigen=0.7))
    z("nether", flamme, 8)

    def ende(s):
        s(kugel((8, 6, 8), 6.0), stoff("#2f8a78", dunkel=0.12, hell=0.98, glanz=0.9, kuehl=200))
        s(ei((8, 6.4, 12.6), (2.8, 3.4, 1.6)), stoff("#102c28", dunkel=0.05, hell=0.5), wichtig=2)
        s(ei((7.2, 7.8, 14.0), (0.8, 0.9, 0.4)), stoff("#d8fff0", dunkel=0.6, hell=1.0), wichtig=3)
    z("end", ende, 12)

    def schatten(s):
        s(schnitt(walze((8, 1.6, 8), 7.0, 1.4, 0.5), lambda p: 6.0 - np.hypot(p[..., 0] - 11.0, p[..., 2] - 6.4)), stoff("#c8ccf4", dunkel=0.2, hell=1.0, glanz=0.5, kuehl=250))
    z("shadow", schatten, 76)
    z("fae", lambda s: [s(ei((8 + math.cos(math.radians(a)) * 4.1, 1.8, 8 + math.sin(math.radians(a)) * 4.1), (2.9, 1.2, 2.9)), stoff("#f08cc0", dunkel=0.26, hell=1.0, kuehl=310)) for a in range(-90, 270, 72)] + [s(kugel((8, 2.8, 8), 2.0), stoff("#ffd84a", dunkel=0.3, hell=1.0))], 72)

    def meer(s):
        for i in range(7):
            a = math.radians(-60 + i * 20 - 90)
            s(kapsel((8, 1.4, 13.6), (8 + math.cos(a) * 11.0, 1.8, 13.6 + math.sin(a) * 11.0), 0.7, 1.7), stoff("#5cc8c0", dunkel=0.2, hell=1.0, glanz=0.6, kuehl=200).mit(hell=(i % 2) * 1.0 - 0.4))
        s(kasten((8, 1.4, 13.8), (2.6, 1.0, 1.2), 0.5), stoff("#3a9a98", dunkel=0.16, hell=0.95))
    z("sea", meer, 74)

    def abgrund(s):
        s(strang([(8 + math.cos(t) * (0.6 + t * 0.52), 1.8, 8 + math.sin(t) * (0.6 + t * 0.52)) for t in np.linspace(0, 11.5, 40)], 1.0), stoff("#c23ac0", dunkel=0.2, hell=1.0, glanz=0.6, kuehl=290))
    z("abyss", abgrund, 78)

    def krone(s):
        s(ohne(walze((8, 2.6, 8), 6.0, 2.4, 0.2), walze((8, 3.2, 8), 5.0, 4)), stoff("#f0c040", dunkel=0.18, hell=1.0, glanz=0.9, kuehl=15))
        for i in range(8):
            a = math.radians(i * 45 + 90)
            m = (8 + math.cos(a) * 5.5, 5.0, 8 + math.sin(a) * 5.5)
            s(kapsel(m, (m[0], 8.4, m[2]), 1.3, 0.3), stoff("#f0c040", dunkel=0.18, hell=1.0, glanz=0.9, kuehl=15))
            s(kugel((m[0], 9.0, m[2]), 0.85), stoff("#d8303c", dunkel=0.2, hell=1.0, glanz=0.8) if i % 2 == 0 else stoff("#3c78d8", dunkel=0.2, hell=1.0, glanz=0.8))
    z("legend", krone, 24)

    # die Minispiele
    def ruehren(s):
        y, r = topf(s, 5.4, 5.0, GUSS)
        fluessig(s, y, r, stoff("#d8803a", dunkel=0.18, hell=1.0, glanz=0.6))
        s(kapsel((6.4, 5.0, 8.6), (12.6, 15.0, 5.0), 0.8), HOLZ_HELL, wichtig=2)
    z("stir", ruehren, 28)
    z("heat", lambda s: flamme(s, "#f0641c", "#ffe060"), 8)

    def wenden(s):
        pfanne(s, 5.6, m=(6.6, 0, 9))
        s(walze((6.6, 5.4, 8.6), 4.0, 0.7, 0.4), stoff("#e8a840", dunkel=0.2, hell=1.0, korn=0.4), wichtig=2)
    z("flip", wenden, 28)

    def schneiden(s):
        brett(s, 7.2, 5.2, 1.0, HOLZ)
        s(gedreht(kasten((8, 2.4, 7.4), (5.6, 0.3, 1.5), 0.2), (8, 2.4, 7.4), y=28), SILBER)
        s(gedreht(kasten((14.6, 2.4, 7.4), (2.2, 0.6, 0.8), 0.3), (8, 2.4, 7.4), y=28), HOLZ_DUNKEL)
        s(kapsel((3.6, 1.9, 11.2), (8.8, 1.9, 11.8), 1.0, 0.5), stoff("#e8782a", dunkel=0.2, hell=1.0))
    z("chop", schneiden, 46)

    # die zwölf Spiele der Burgküche (2.0)
    from buehnen import grillstueck, ofenstueck, bund
    from teile import TEILE, spiess_
    from speisen import weich

    def dazu(s, sz, mass=1.0, ort=(8, 0, 8)):
        """Eine fertige kleine Szene, verkleinert an ihren Platz gestellt."""
        for t in sz.teile:
            f = t.form
            s(lambda p, f=f: f(((p - np.array(ort, np.float32)) / mass + np.array((8, 0, 8), np.float32)).astype(np.float32)) * mass, t.stoff, wichtig=t.wichtig)

    def grillen(s):
        for i in range(6):
            s(kapsel((0.8, 1.6, 2.6 + i * 2.2), (15.2, 1.6, 2.6 + i * 2.2), 0.55), GUSS.mit(hell=1.6))
        for x in (1.2, 14.8):
            s(kapsel((x, 1.6, 2.0), (x, 1.6, 14.2), 0.75), GUSS.mit(hell=0.8))
        for i in range(5):
            s(kugel((2.8 + i * 2.6, -0.6, 8 + (i % 2) * 3.4 - 1.7), 1.3), stoff("#ff8a28", dunkel=0.4, hell=1.0, eigen=0.9))
        s(weich(0.8, ei((7.0, 3.4, 8.4), (5.0, 1.5, 3.6)), ei((10.4, 3.4, 7.0), (2.8, 1.4, 2.8))), stoff("#a8582c", dunkel=0.18, hell=0.98, glanz=0.6, korn=0.4).mit(
            flecken=((lambda p, n: (n[..., 1] > 0.4) & (np.abs(((p[..., 0] + p[..., 2] * 0.5) % 2.8) - 1.4) < 0.42), stoff("#4a2010", dunkel=0.1, hell=0.6)),)), wichtig=2)
    z("grill", grillen, 52)

    def kessel(s):
        y, r = topf(s, 7.0, 6.6, GUSS)
        fluessig(s, y, r, stoff("#c8702c", dunkel=0.18, hell=1.0, glanz=0.6))
        for x, zz, g in ((5.4, 9.6, 2.3), (10.4, 6.4, 1.7), (10.6, 11.0, 1.2)):
            s(kugel((x, y + 0.2, zz), g), stoff("#f0b060", dunkel=0.3, hell=1.0, glanz=1.0), wichtig=2)
    z("surge", kessel, 40)

    def schieber(s):
        s(kasten((8, 1.0, 5.6), (4.8, 0.5, 4.6), 0.6), HOLZ_HELL)
        s(kapsel((8, 1.0, 10.0), (8, 1.0, 20.4), 0.85), HOLZ)
        s(laib(s, (8, 1.4, 5.4), 3.9, 2.8, 3.0, stoff("#c8873a", dunkel=0.16, hell=0.97, korn=0.4), schnitte=2)) if False else laib(s, (8, 1.4, 5.4), 3.9, 2.8, 3.0, stoff("#c8873a", dunkel=0.16, hell=0.97, korn=0.4), schnitte=2)
    z("shove", schieber, 50, 38)

    def drehen(s):
        for x in (1.4, 14.6):
            s(kapsel((x, 0, 8), (x, 8.8, 8), 0.75), GUSS.mit(hell=1.0))
        s(kapsel((-0.4, 8.6, 8), (16.6, 8.6, 8), 0.6), GUSS.mit(hell=2.0))
        s(weich(1.2, ei((9.4, 8.6, 8), (3.4, 3.3, 3.0)), ei((6.0, 8.6, 8), (2.4, 2.2, 2.2))), stoff("#a4481c", dunkel=0.2, hell=1.0, glanz=0.9))
        s(kapsel((4.0, 9.4, 8), (2.4, 10.0, 8), 0.7, 0.85), stoff("#ead9bc", dunkel=0.34, hell=1.0), wichtig=2)
        for i, (x, h) in enumerate(((5.4, 3.0), (8.2, 4.4), (11.0, 3.2))):
            s(drehkoerper((x, 0, 8.6), [(0, 0), (1.4, 0.4), (1.5, 1.6), (0.2, h)], 0.2), stoff("#ff8a24" if i != 1 else "#ffc838", dunkel=0.4, hell=1.0, eigen=0.9))
    z("turn", drehen, 14)

    def rollen(s):
        s(ei((8, 0.5, 8), (7.2, 1.0, 5.8)), stoff("#f2dcae", dunkel=0.3, hell=1.0, kuehl=20))
        s(gedreht(kapsel((3.4, 2.6, 8), (12.6, 2.6, 8), 1.9), (8, 2.6, 8), y=32), HOLZ, wichtig=2)
        for k in (-1, 1):
            s(gedreht(kapsel((8 + k * 6.2, 2.6, 8), (8 + k * 8.0, 2.6, 8), 0.75), (8, 2.6, 8), y=32), HOLZ_DUNKEL, wichtig=2)
    z("roll", rollen, 48)

    def mahlen(s):
        s(walze((8, 1.8, 8), 7.2, 1.8, 0.4), stoff("#8c8c92", dunkel=0.14, hell=0.96, korn=0.8, zelle=0.9))
        s(walze((8, 5.0, 8), 6.2, 1.6, 0.4), stoff("#b0b0b4", dunkel=0.16, hell=0.98, korn=0.8, zelle=0.9))
        s(walze((8, 6.7, 8), 1.5, 0.3), stoff("#2c2c30", dunkel=0.05, hell=0.4), wichtig=2)
        s(kapsel((11.6, 6.4, 10.0), (11.6, 11.4, 10.0), 0.8), HOLZ, wichtig=2)
        s(ei((3.4, 0.8, 13.6), (3.0, 1.1, 2.0)), stoff("#f8f4ea", dunkel=0.5, hell=1.0))
    z("grind", mahlen, 32)

    def stampfen(s):
        s(drehkoerper((8, 0, 8), [(0, 0), (4.9, 0), (4.4, 6), (3.6, 10.4), (0, 10.4)], 0.2), HOLZ_HELL.mit(
            muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 6)) < 0.2, -2.6, 0.0),
            flecken=((lambda p, n: (np.abs(p[..., 1] - 1.8) < 0.65) | (np.abs(p[..., 1] - 7.8) < 0.65), GUSS.mit(hell=1.0)),)))
        s(walze((8, 10.9, 8), 3.9, 0.6, 0.2), HOLZ)
        s(kapsel((8, 11, 8), (8, 18.0, 8), 0.7), HOLZ_DUNKEL)
        s(kapsel((5.8, 17.4, 8), (10.2, 17.4, 8), 0.6), HOLZ_DUNKEL)
        s(ei((13.0, 1.4, 11.6), (2.6, 1.5, 1.9)), stoff("#ffe07a", dunkel=0.3, hell=1.0, glanz=0.6))
    z("churn", stampfen, 14)

    def filet(s):
        s(weich(0.8, ei((7.0, 1.5, 9.0), (5.6, 1.4, 2.6)), ei((3.4, 1.4, 9.0), (2.4, 1.2, 1.9))), stoff("#7ab0c8", dunkel=0.2, hell=1.0, glanz=0.9, kuehl=205))
        for k in (-1, 1):
            s(gedreht(ei((14.0, 1.4, 9.0 + k * 1.5), (2.2, 0.8, 1.1)), (14.0, 1.4, 9.0 + k * 1.5), y=-k * 32), stoff("#5a90ac", dunkel=0.2, hell=0.96))
        s(kugel((2.8, 2.6, 9.6), 0.6), stoff("#101820", dunkel=0.05, hell=0.5), wichtig=3)
        s(gedreht(kasten((8.4, 3.8, 4.6), (5.0, 0.3, 1.4), 0.2), (8, 3.8, 5), y=24), SILBER, wichtig=2)
        s(gedreht(kasten((15.0, 3.8, 4.6), (2.0, 0.6, 0.8), 0.3), (8, 3.8, 5), y=24), HOLZ_DUNKEL, wichtig=2)
    z("fillet", filet, 58)

    def herz(s):
        teig_ = stoff("#8a4a20", dunkel=0.16, hell=0.96, korn=0.5)
        punkte = [(math.sin(t) ** 3 * 7.4, -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) * 0.45) for t in np.linspace(0, 2 * math.pi, 28, endpoint=False)]
        s(vieleck((8, 1.2, 8), punkte, 1.0, 0.5), teig_)
        for i in range(0, 28, 1):
            x, y = punkte[i]
            s(kugel((8 + x * 0.86, 2.4, 8 + y * 0.86 - 0.1), 0.55), stoff("#fff6e8", dunkel=0.5, hell=1.0))
        s(kugel((8, 2.8, 7.4), 1.9), stoff("#d8242c", dunkel=0.2, hell=1.0, glanz=1.0), wichtig=2)
    z("decorate", herz, 76)

    def schichten(s):
        s(kasten((6.4, 3.6, 8.6), (4.2, 3.6, 4.2), 0.7), stoff("#9cd4f0", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=210))
        s(gedreht(kasten((12.2, 2.4, 10.8), (2.5, 2.4, 2.5), 0.6), (12.2, 2.4, 10.8), y=24), stoff("#c4e8fa", dunkel=0.3, hell=1.0, glanz=1.0, kuehl=210))
        s(ei((8.4, 7.4, 8.4), (3.0, 1.5, 2.8)), stoff("#ffffff", dunkel=0.6, hell=1.0))
    z("layer", schichten, 30, 40)

    def auslesen(s):
        s(weich(0.6, kugel((6.8, 6.0, 8), 5.0), kugel((9.4, 6.0, 8), 4.9)), stoff("#d83a2c", dunkel=0.16, hell=1.0, glanz=0.9))
        s(kapsel((8.0, 10.4, 8), (8.6, 13.4, 8), 0.55), HOLZ_DUNKEL, wichtig=2)
        s(gedreht(ei((11.0, 12.4, 8), (2.4, 0.5, 1.2)), (11.0, 12.4, 8), z=20), gruen, wichtig=2)
        s(kugel((5.8, 6.4, 12.6), 1.5), stoff("#3a1410", dunkel=0.05, hell=0.5), wichtig=2)
        s(strang([(5.8, 6.4, 13.4), (4.4, 7.4, 14.6), (3.2, 6.8, 15.0), (2.4, 8.4, 15.0)], 0.85), stoff("#b4d84a", dunkel=0.24, hell=1.0), wichtig=3)
    z("sort", auslesen, 10)

    def kraeuter(s):
        for i, (dx, h) in enumerate(((-3.6, 11.0), (-1.4, 13.0), (0.8, 12.4), (2.8, 13.4), (4.6, 10.6))):
            s(kapsel((8 + dx * 0.25, 2.6, 8), (8 + dx, h, 8 + (i % 2) * 0.8), 0.4), stoff("#4a8a30", dunkel=0.2, hell=1.0))
            for k in range(4):
                t = 0.4 + k * 0.19
                for q in (-1, 1):
                    s(gedreht(ei((8 + dx * t + q * 1.1, 2.6 + (h - 2.6) * t, 8.4 + (i % 2) * 0.8), (1.5, 0.8, 0.7)), (8 + dx * t + q * 1.1, 2.6 + (h - 2.6) * t, 8.4), z=q * 32), gruen.mit(hell=(i % 3) - 1.0))
        s(kapsel((6.6, 4.4, 8.6), (9.4, 4.4, 8.6), 0.8), stoff("#d8b878", dunkel=0.3, hell=1.0), wichtig=3)
    z("herbs", kraeuter, 10)
    return aus


GRUPPEN = ("alle", "kochbar", "lieblings", "einfach", "overworld", "nether", "end", "shadow", "fae", "sea", "abyss", "legend")
FARBEN = {"alle": "#8a5a2c", "kochbar": "#4c8a3a", "lieblings": "#b03a2c", "einfach": "#b88a3c", "overworld": "#5c8a3c", "nether": "#94301c", "end": "#8a6cb8", "shadow": "#3c3c78",
          "fae": "#d070a4", "sea": "#2c8a90", "abyss": "#5c2470", "legend": "#c89a2c"}
SPIELE = ("stir", "heat", "flip", "chop", "grill", "surge", "shove", "turn", "roll", "grind", "churn", "fillet", "decorate", "layer", "sort", "herbs")


def symbole(zei) -> None:
    klein = Image.new("RGBA", (256, 128))
    for i, g in enumerate(GRUPPEN + SPIELE):
        klein.paste(zei[g], ((i % 8) * 30, (i // 8) * 30))
    klein.save(ZIEL.with_name("cookbook_icons.png"), optimize=True)


def main() -> None:
    if "--symbole" in sys.argv:                 # nur die kleinen Zeichen
        symbole(zeichen())
        return
    blatt = Image.new("RGBA", (BREIT * D, HOCH * D))
    orte = {}

    def leg(name, im, x, y):
        blatt.paste(im, (x * D, y * D))
        orte[name] = (x, y, im.width / D, im.height / D)
    leg("buch", buch(), 0, 0)
    rahmen, grund = gemaelde()
    leg("rahmen", rahmen, 400, 0)
    leg("grund", grund, 400, 78)
    for i, g in enumerate(GRUPPEN):
        for z in range(3):
            leg(f"tab_{g}_{z}", lesezeichen(FARBEN[g], z), z * (TAB_W + 1), 234 + i * (TAB_H + 1))
    zei = zeichen()

    for z in range(3):
        leg(f"knopf_{z}", knopf(z), 190, 234 + z * (KNOPF_H + 1))
        leg(f"feld_{z}", feld(z), 270 + z * (FELD + 1), 234)
        leg(f"band_{z}", band(z), 380 + z * (BAND_W + 1), 234)
    for i, m in enumerate(("haken", "kreuz", "stern", "stern_leer", "links", "rechts", "schloss", "links2", "rechts2")):
        leg(f"marke_{m}", marke(m), 270 + i * 10, 272)
    for i, (r, a) in enumerate(((False, False), (True, False), (False, True), (True, True))):
        leg(f"blatt_{i}", blaettern(r, a), 270 + i * 21, 284)
    leg("linie", linie(), 190, 298)
    leg("suche", suche(), 190, 308)
    ZIEL.parent.mkdir(parents=True, exist_ok=True)
    blatt.save(ZIEL, optimize=True)
    # weich vergrößert (das Pergament hat keine Kanten, die springen dürften); die kleinen Zeichen liegen für sich und bleiben scharf
    Path(str(ZIEL) + ".mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n', encoding="utf8")
    symbole(zei)
    if "--schau" in sys.argv:
        g = Image.new("RGBA", blatt.size, (70, 90, 70, 255))
        g.alpha_composite(blatt)
        g.convert("RGB").save(sys.argv[sys.argv.index("--schau") + 1])
    print(ZIEL.name, blatt.size)


if __name__ == "__main__":
    main()
