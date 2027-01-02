"""
Iridias Beute (Java 2.0): die Schuppenklinge (eine Scheibe aus ihrem Flügel in goldgetupftem Blei, am Heft ihre Mähne), die Farben der kleinen Falter und die Bilder der Gegenstände.

    python3 iridia_beute.py klinge                beast/iridia_klinge.beast samt Texturen
    python3 iridia_beute.py farben                textures/entity/beast/iridia_kleiner_<0-6>.png (und _glow)
    python3 iridia_beute.py bilder                textures/item/iridia_*.png, textures/gui/iridia/schlag.png
    python3 iridia_beute.py schau AUS.png         alles auf einen Blick
"""
from __future__ import annotations

import math
import random
import sys
from dataclasses import replace
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.dont_write_bytecode = True

from formen import ei, kapsel, kugel, rau, strang, weich, wo  # noqa: E402
from gestalt import Wesen  # noqa: E402
from iridia import FELL_HELL, GELENK, GLUTFELL, GOLD, GOLDFELL, KLAUE, KLAUENSPITZE, PANZER, RUBIN, TUERKIS, Haut, buschel, mandelauge  # noqa: E402
from iridia_fluegel import HINTEN, JE, VORN, Form, fertig, male, spline, tafel  # noqa: E402

WURZEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"
FAUST = 24.0                                                                                        # (die Mitte der Faust: im Spiel der Nullpunkt des Modells)

# ---------------------------------------------------------------------------------------------
# Die Klinge
# ---------------------------------------------------------------------------------------------

SCHEIBE = Form("klinge", (-6.0, 0.0),
               [(0, 6, 1), (16, 9.5), (40, 14.0), (68, 17.0), (94, 15.5), (114, 8.0), (128, -6, 1), (112, -10.5), (88, -10.0), (60, -8.0), (30, -7.0), (0, -5.5, 1)],
               (9.0, 5.0, 1.5, -2.5), (0.22, 0.38, 0.52, 0.66, 0.79, 0.90),
               ((0.0, "#3a1a7e"), (0.16, "#4a34d8"), (0.34, "#2170f6"), (0.50, "#16b2ee"), (0.64, "#1ee0c4"), (0.76, "#a2f27a"), (0.86, "#ffdc4e"), (0.94, "#ff9232"), (1.0, "#f43a58")),
               (30.0, 2.0, 6.2, 6.0), 2.0)
LANG = 29.0 / 128.0                                                                                 # von den Maßen der Scheibe auf die der Klinge
ANSATZ = FAUST + 6.2


def _ort(x: float, z: float) -> tuple:
    return 0.0, ANSATZ + x * LANG, z * LANG * 1.06


def klinge():
    """(Wesen, [Haut]): Die Spitze zeigt nach oben, die Schneide nach vorn."""
    rng = random.Random(3)
    w = Wesen("iridia_klinge", weit=40, verborgen=[], einzeln=[], spinne={}, fein=0.5, feiner={}, hoch=FAUST)
    k = w.k("griff", None, (0, FAUST, 0))
    k.raum_hinweis = ((-7, FAUST - 9, -8), (7, ANSATZ + 32, 8))
    # der Griff: schwarzer Panzer in Ringen, dazwischen Gold; unten ein Auge als Knauf
    for i in range(7):
        y = FAUST - 5.0 + i * 1.55
        k(ei((0, y, 0), (1.05 + 0.10 * (i % 2), 0.95, 1.25 + 0.10 * (i % 2))), PANZER if i % 2 == 0 else GELENK)
    for y in (FAUST - 5.9, FAUST + 5.0):
        k(ei((0, y, 0), (1.5, 0.62, 1.7)), GOLD, wichtig=1.5)
    k(weich(0.6, kugel((0, FAUST - 7.3, 0), 1.55), ei((0, FAUST - 8.6, 0), (0.7, 1.2, 0.7))), GOLD)
    for v in (1, -1):
        mandelauge(k, (v * 1.35, FAUST - 7.3, 0), (1.25, 0.95, 0.7), (v, 0.0, 0.0), 90 if v > 0 else -90)
    # die Mähne am Heft, darüber ein Paar Zangen als Parierstange
    for i in range(20):
        a = TAU_ * (i + rng.uniform(-0.2, 0.2)) / 20
        buschel(k, (0.9 * math.cos(a), ANSATZ - 1.3, 1.2 * math.sin(a)), (math.cos(a) * 0.9, 0.35 + rng.uniform(-0.2, 0.3), math.sin(a)), rng.uniform(2.2, 3.4), 0.55, FELL_HELL if i % 2 else GOLDFELL, GLUTFELL)
    for v in (1, -1):
        punkte = [(0, ANSATZ - 0.6, v * 1.2), (0, ANSATZ - 0.9, v * 3.4), (0, ANSATZ + 0.7, v * 5.2), (0, ANSATZ + 2.9, v * 5.7)]
        k(strang(punkte, 0.85, 0.30), KLAUE.mit(flecken=(wo(lambda p, n: p[..., 1] > ANSATZ + 1.9, KLAUENSPITZE),)), wichtig=1.4)
        k(kugel((v * 1.0, ANSATZ + 0.1, 0), 0.9), RUBIN, wichtig=2)
    # die Fassung: Blei ringsum, darauf Lichtperlen
    rand = spline(SCHEIBE.rand, 10)
    p3 = [np.array(_ort(x, z)) for x, z in rand]
    for a, b in zip(p3, p3[1:]):
        if np.linalg.norm(b - a) > 1e-3:
            k(kapsel(tuple(a), tuple(b), 0.46, 0.46), PANZER)
    weg = np.cumsum([0.0] + [float(np.linalg.norm(b - a)) for a, b in zip(p3, p3[1:])])
    for s in np.arange(1.2, weg[-1], 1.9):
        i = min(int(np.searchsorted(weg, s)), len(p3) - 1)
        if p3[i][1] > ANSATZ + 2.5:
            k(kugel(tuple(p3[i]), 0.52), TUERKIS if int(s / 1.9) % 3 else GOLD, wichtig=2)
    # zwei Streben halten die Scheibe
    for z0, z1, x1 in ((3.4, 6.0, 52), (-2.6, -2.0, 60)):
        k(strang([_ort(0, z0), _ort(x1 * 0.5, (z0 + z1) / 2 + 1.2), _ort(x1, z1)], 0.34, 0.16), PANZER)
    # das Glas
    d = male(SCHEIBE, 5)
    d["perle"] &= False
    farbe, glut, augen = fertig(d)
    h = Haut("haut")
    zelle = 8.0
    hh, b = farbe.shape[:2]
    nummer = {}

    def punkt(i, j):
        if (i, j) not in nummer:
            u, q = min(i * zelle, b / JE), min(j * zelle, hh / JE)
            p = np.array(_ort(d["x0"] + u, d["z1"] - q))
            h.punkte.append([("griff", p, 1.0)])
            h.uv.append((u * JE, q * JE))
            h.bausch.append(0.0)
            nummer[i, j] = len(h.punkte) - 1
        return nummer[i, j]
    for i in range(int(math.ceil(b / JE / zelle))):
        for j in range(int(math.ceil(hh / JE / zelle))):
            if (farbe[int(j * zelle * JE):int((j + 1) * zelle * JE), int(i * zelle * JE):int((i + 1) * zelle * JE), 3] > 0).any():
                h.vierecke.append((punkt(i, j), punkt(i + 1, j), punkt(i + 1, j + 1), punkt(i, j + 1)))
    h.bild, h.glut, h.augen = farbe, glut, augen
    return w, [h]


TAU_ = 2 * math.pi

# ---------------------------------------------------------------------------------------------
# Die Farben der kleinen Falter: Sie werden, was sie als Raupe gefressen haben
# ---------------------------------------------------------------------------------------------

FARBEN = (
    ("bunt", None, None, ("#ffe27a", "#f0304e", "#1a1040")),
    ("rose", ("#5a0e3a", "#a81c62", "#e63a84", "#ff78aa", "#ffb0c8", "#ffe0e4"), ("#7a1038", "#c8285a", "#f45a7a", "#ff96a0", "#ffc8c0", "#fff0e2"), ("#fff0e8", "#ff5a8a", "#4a0a2e")),
    ("sonne", ("#7e3a04", "#cc6c08", "#f89c16", "#ffca3a", "#ffe87e", "#fff8cc"), ("#8a3206", "#dc6a10", "#fa9a22", "#ffc244", "#ffe492", "#fffade"), ("#fffbe0", "#ff8a1c", "#5a2404")),
    ("himmel", ("#0e2a70", "#1c58bc", "#3090ec", "#62c0fa", "#a4e4ff", "#e6faff"), ("#102f80", "#2468cc", "#3ca2f0", "#74ccfc", "#b4ecff", "#f0fcff"), ("#f0fcff", "#2a7ae0", "#0a1a48")),
    ("wald", ("#0c3a1c", "#1c6e2e", "#3ca63c", "#7ecf40", "#c4ea5e", "#f8faa8"), ("#14401a", "#2a7c2e", "#56b43c", "#94d84a", "#d0ee70", "#fafcc0"), ("#fafcc0", "#e8a824", "#123012")),
    ("nacht", ("#1a0a3c", "#3e1a80", "#6c32c4", "#9c58f2", "#caa0ff", "#f2e2ff"), ("#200c48", "#4c2092", "#7e3cd0", "#ac6cf6", "#d4b0ff", "#f8ecff"), ("#f2e2ff", "#f05ac8", "#14062e")),
    ("schnee", ("#6a7aa2", "#9cb2d2", "#c8daee", "#e8f2fc", "#ffffff", "#fff6dc"), ("#7486ac", "#a8bcd8", "#d0e0f2", "#eef6fe", "#ffffff", "#fff2cc"), ("#ffffff", "#7ac0f0", "#3a4a72")),
)


def _stufen(farben):
    return tuple((i / (len(farben) - 1), f) for i, f in enumerate(farben))


def kleiner(nr: int):
    """(Farbe, Leuchten) der Flügel des kleinen Falters, halb so fein wie die der großen."""
    _, v, h, pfau = FARBEN[nr]
    f, g, _, _ = tafel(VORN if v is None else replace(VORN, farben=_stufen(v)), HINTEN if h is None else replace(HINTEN, farben=_stufen(h)), pfau)

    def halb(a):
        im = Image.fromarray(a, "RGBA")
        return im.resize((im.width // 2, im.height // 2), Image.BOX)
    return halb(f), halb(g)


# ---------------------------------------------------------------------------------------------
# Die Bilder der Gegenstände (32 × 32)
# ---------------------------------------------------------------------------------------------

def _hart(im: Image.Image, ab: int = 110, satt: float = 1.08, plus: float = 10) -> Image.Image:
    a = np.asarray(im).astype(np.float32).copy()
    d = np.maximum(a[..., 3:] / 255.0, 0.35)
    a[..., :3] = np.clip(128 + (a[..., :3] / d * 1.0 - 128) * satt + plus, 0, 255)
    a[..., 3] = np.where(a[..., 3] > ab, 255, 0)
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def _umriss(im: Image.Image, farbe=(20, 12, 32, 255)) -> Image.Image:
    a = np.asarray(im).copy()
    v = a[..., 3] > 0
    r = np.zeros_like(v)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        r |= np.roll(v, (dy, dx), (0, 1))
    a[r & ~v] = farbe
    return Image.fromarray(a, "RGBA")


def fluegelpaar(nr: int | None, gross: int, klappe: float = 1.0) -> Image.Image:
    """Beide Flügelpaare von oben, Kopf nach oben (``nr`` None: Iridias eigene)."""
    f, _, _, orte = tafel() if nr is None else (*_gross(nr), None, _orte())
    q = Image.new("RGBA", (272, 460))
    for n in ("hinten", "vorn"):
        sp, ze, x0, z1, b, h = orte[n]
        q.alpha_composite(Image.fromarray(f[ze:ze + h, sp:sp + b], "RGBA"), (int((x0 + 2) * 2), int((84 - z1) * 2)))
    b, h = int(gross * 272 / 460 * klappe), gross
    r = q.resize((b, h), Image.BOX)
    aus = Image.new("RGBA", (b * 2, h))
    aus.alpha_composite(r, (b, 0))
    aus.alpha_composite(r.transpose(Image.FLIP_LEFT_RIGHT), (0, 0))
    return aus


_ORTE = None


def _orte():
    global _ORTE
    if _ORTE is None:
        _ORTE = tafel()[3]
    return _ORTE


def _gross(nr: int):
    _, v, h, pfau = FARBEN[nr]
    f, g, _, _ = tafel(VORN if v is None else replace(VORN, farben=_stufen(v)), HINTEN if h is None else replace(HINTEN, farben=_stufen(h)), pfau)
    return f, g


def _mitte(im: Image.Image, seite: int = 32) -> Image.Image:
    k = im.getbbox()
    im = im.crop(k)
    aus = Image.new("RGBA", (seite, seite))
    aus.alpha_composite(im, ((seite - im.width) // 2, (seite - im.height) // 2))
    return aus


def bild_fluegel() -> Image.Image:
    """Iridias Flügel: beide Paare, in der Mitte die goldene Schließe."""
    im = _hart(fluegelpaar(None, 30, 0.86))
    aus = Image.new("RGBA", (32, 32))
    aus.alpha_composite(im, ((32 - im.width) // 2, 1))
    p = aus.load()
    for y, x0, x1, c in ((9, 15, 16, "#8a5a14"), (10, 14, 17, "#f0c04a"), (11, 14, 17, "#ffe9a0"), (12, 14, 17, "#f0c04a"), (13, 15, 16, "#8a5a14")):
        for x in range(x0, x1 + 1):
            p[x, y] = (*(int(c[i:i + 2], 16) for i in (1, 3, 5)), 255)
    p[15, 11] = p[16, 11] = (255, 60, 110, 255)
    return _umriss(aus)


def bild_falter(nr: int) -> Image.Image:
    im = _hart(fluegelpaar(nr, 24, 0.92))
    aus = Image.new("RGBA", (32, 32))
    aus.alpha_composite(im, ((32 - im.width) // 2, 4))
    p = aus.load()
    for y in range(8, 19):
        for x in (15, 16):
            p[x, y] = (54, 36, 84, 255) if (y % 3) else (224, 168, 60, 255)
    for x, y in ((14, 6), (13, 5), (12, 4), (17, 6), (18, 5), (19, 4)):
        p[x, y] = (224, 180, 90, 255)
    p[11, 3] = p[20, 3] = (80, 232, 224, 255)
    return _umriss(aus.rotate(-14, Image.NEAREST))


def _gestalt(art: str, blick: dict) -> Image.Image:
    """Ein Bild einer Gestalt auf leerem Grund."""
    import iridia_schau as s
    from gestalt import netz
    import iridia_raupe as rp
    R = s.drehung
    if art == "raupe":
        w, pose = rp.raupe(), {"k3": (R(-14), None, None), "k2": (R(-22), None, None), "k1": (R(-18), None, None), "kopf": (R(44), None, None), "k6": (R(-16), None, None), "k7": (R(14), None, None), "k8": (R(12), None, None)}
    else:
        w, pose = rp.puppe(18), {}
    nz = netz(w, 1.0)

    def bild(f):
        return np.asarray(s.falterbild(nz, [], pose, groesse=(480, 480), himmel=(f, f), boden=False, **blick).convert("RGB")).astype(int)
    a, b = bild((255, 0, 255)), bild((0, 255, 0))
    frei = np.abs(a - b).sum(axis=2) > 130
    return Image.fromarray(np.dstack((np.where(frei[..., None], 0, (a + b) // 2), np.where(frei, 0, 255))).astype(np.uint8), "RGBA")


def bild_raupe() -> Image.Image:
    im = _gestalt("raupe", dict(yaw=62, pitch=10, dist=15.5, ziel=(0.0, 30.0, 0.0), fov=40.0))
    im = im.crop(im.getbbox())
    g = 30 / max(im.size)
    return _umriss(_mitte(_hart(im.resize((max(1, int(im.width * g)), max(1, int(im.height * g))), Image.BOX), plus=16)))


def bild_puppe() -> Image.Image:
    im = _gestalt("puppe", dict(yaw=12, pitch=2, dist=13.0, ziel=(0.0, 60.0, 0.0), fov=40.0))
    im = im.crop(im.getbbox())
    g = 30 / max(im.size)
    return _umriss(_mitte(_hart(im.resize((max(1, int(im.width * g)), max(1, int(im.height * g))), Image.BOX), plus=10)))


def bild_ei() -> Image.Image:
    """Ein schillerndes Ei auf einem Blatt."""
    p = np.zeros((32, 32, 4), np.uint8)
    for y in range(32):
        for x in range(32):
            u, v = (x - 15.5) / 7.2, (y - 13.0) / 9.6
            vv = v * (1.0 + 0.10 * v)
            r = u * u * (1 + 0.16 * v) + vv * vv
            if r < 1.0:
                t = (0.5 + 0.5 * v + 0.12 * math.sin(x * 0.9 + y * 0.5)) % 1.0
                f = np.array([_c(s) for s in ("#5a34d8", "#2f8af2", "#22d4cc", "#a8f08a", "#ffd65a", "#ff8a5a")], float)
                i = min(4.999, max(0.0, t * 5))
                c = f[int(i)] + (f[int(i) + 1] - f[int(i)]) * (i - int(i))
                rippe = 0.86 if int(round(math.degrees(math.asin(max(-1, min(1, u / max(0.2, math.sqrt(max(0.0, 1 - vv * vv)))))) / 24))) % 2 else 1.06
                hell = (1.12 - 0.42 * max(0.0, u * 0.6 + v * 0.5)) * rippe
                c = c * hell
                if (x - 12) ** 2 + (y - 7.5) ** 2 < 3.2:
                    c = np.array([255, 255, 255.0])
                p[y, x] = (*np.clip(c, 0, 255).astype(int), 255)
    for y in range(20, 31):                                                                         # das Blatt
        for x in range(1, 31):
            u, v = (x - 15.5) / 14.6, (y - 25.0 + 2.2 * math.cos(x * 0.16)) / 4.6
            if u * u + v * v < 1.0 and p[y, x, 3] == 0:
                ader = abs(v) < 0.14 or (x + int(abs(v) * 5)) % 6 == 0
                p[y, x] = (*(_c("#a4e05a") if ader else _c("#4c9a2e") if v < 0.35 else _c("#2f6c20")), 255)
    return _umriss(Image.fromarray(p, "RGBA"))


def _c(s):
    return np.array([int(s[i:i + 2], 16) for i in (1, 3, 5)])


def bild_schuppe() -> Image.Image:
    """Drei Schuppen aus ihrem Flügel, wie Dachziegel übereinander."""
    aus = Image.new("RGBA", (32, 32))
    for (mx, my, dreh, farben) in ((20.5, 11.5, 24, ("#4a34d8", "#2f8af2", "#8ae8ff")), (11.0, 13.0, -20, ("#c02a9a", "#ff5ab4", "#ffd0ec")), (16.0, 19.5, 4, ("#0fa89a", "#2fe0c0", "#f4ffc0"))):
        q = np.zeros((32, 32, 4), np.uint8)
        for y in range(32):
            for x in range(32):
                u, v = (x - 15.5) / 6.4, (y - 15.5) / 9.4
                w = math.sqrt(max(0.0, 1 - (max(0.0, v)) ** 2.4)) if v > 0 else math.sqrt(max(0.0, 1 - min(1.0, abs(v)) ** 1.5)) * 0.9 + 0.1 * (1 + v)
                if abs(v) < 1 and abs(u) < w:
                    a, b, c = (_c(s).astype(float) for s in farben)
                    t = (v + 1) / 2
                    f = a + (b - a) * min(1, t * 1.7) if t < 0.6 else b + (c - b) * (t - 0.6) / 0.4
                    f = f * (0.86 if int((u + 1) * 4.5) % 2 else 1.08)
                    if abs(u) > w - 0.2 and v > -0.6:
                        f = c
                    q[y, x] = (*np.clip(f, 0, 255).astype(int), 255)
        im = _umriss(Image.fromarray(q, "RGBA").rotate(dreh, Image.NEAREST))
        aus.alpha_composite(im.crop((0, 0, 32, 32)), (0, 0)) if False else aus.alpha_composite(_schieb(im, int(mx - 15.5), int(my - 15.5)))
    return aus


def _schieb(im, dx, dy):
    q = Image.new("RGBA", im.size)
    q.paste(im, (dx, dy))
    return q


def bild_klinge() -> Image.Image:
    """Die Klinge schräg wie jedes Schwert: aus ihrer eigenen Scheibe."""
    d = male(SCHEIBE, 5)
    d["perle"] &= False
    f, _, _ = fertig(d)
    im = Image.fromarray(f, "RGBA")
    lang = 29
    im = im.resize((lang, max(1, int(im.height * lang / im.width * 1.25))), Image.BOX)
    q = Image.new("RGBA", (64, 64))
    q.alpha_composite(im, (28, 32 - im.height // 2 - 1))
    q = q.resize((256, 256), Image.NEAREST).rotate(45, Image.BICUBIC).resize((64, 64), Image.BOX)
    q = _hart(q)
    aus = Image.new("RGBA", (32, 32))
    aus.alpha_composite(q.crop((20, 12, 52, 44)))
    p = aus.load()
    for i, c in enumerate(("#f0c04a", "#2a1c40", "#5c4a88", "#2a1c40", "#5c4a88", "#f0c04a")):       # Griff
        for x, y in ((3 + i, 28 - i), (4 + i, 28 - i)):
            p[x, y] = (*_c(c), 255)
    for x, y, c in ((2, 29, "#ffb43a"), (3, 29, "#f0c04a"), (2, 30, "#8a5a14"), (6, 20, "#ffe9a0"), (7, 21, "#f0c04a"), (8, 22, "#e8632a"), (10, 24, "#e8632a"), (11, 25, "#f0c04a"), (12, 26, "#ffe9a0"), (5, 19, "#ff7a3a"),
                    (13, 27, "#ff7a3a"), (9, 21, "#ffe9a0"), (11, 23, "#ffe9a0"), (8, 23, "#f0c04a"), (9, 24, "#f0c04a")):
        p[x, y] = (*_c(c), 255)
    return _umriss(aus)


def bild_schlag() -> Image.Image:
    """Die drei Flügelschläge neben dem Fadenkreuz: 9 × 9, links da, rechts verbraucht."""
    aus = Image.new("RGBA", (18, 9))
    k = _hart(fluegelpaar(None, 9, 0.78))
    k = k.resize((9, 9), Image.NEAREST) if k.width != 9 else k
    aus.alpha_composite(k, (0, 0))
    a = np.asarray(k).copy()
    g = a[..., :3].mean(axis=2, keepdims=True) * 0.35
    a[..., :3] = g
    a[..., 3] = np.where(a[..., 3] > 0, 150, 0)
    aus.alpha_composite(Image.fromarray(a, "RGBA"), (9, 0))
    return aus


BILDER = {"iridia_wings": bild_fluegel, "iridia_blade": bild_klinge, "iridia_scale": bild_schuppe, "little_iridia_egg": bild_ei, "little_iridia_caterpillar": bild_raupe, "little_iridia_chrysalis": bild_puppe,
          **{f"little_iridia_{FARBEN[i][0]}": (lambda i=i: bild_falter(i)) for i in range(len(FARBEN))}}


def main() -> None:
    was = sys.argv[1]
    if was == "klinge":
        from ausgeben import schreibe
        from bewegung import Clip
        w, h = klinge()

        def ruhe(x):
            x.glut = 0.85 + 0.15 * x.welle(1.0)
        r = schreibe(w, [Clip("ruhe", 60, True, ruhe)], "iridia_klinge", (0.5, 1.0, 1.0), blick={"griff": (0.0, 0.0)}, haeute=h)
        print("Klinge", r["vierecke"], r["bytes"] // 1024, "KB")
    elif was == "farben":
        for i in range(len(FARBEN)):
            f, g = kleiner(i)
            z = WURZEL / "textures/entity/beast"
            f.save(z / f"iridia_kleiner_{i}.png", optimize=True)
            g.save(z / f"iridia_kleiner_{i}_glow.png", optimize=True)
            print(FARBEN[i][0], f.size, (z / f"iridia_kleiner_{i}.png").stat().st_size)
    elif was == "bilder":
        for n, f in BILDER.items():
            f().save(WURZEL / f"textures/item/{n}.png", optimize=True)
        bild_schlag().save(WURZEL / "textures/gui/iridia/schlag.png", optimize=True)
        print(len(BILDER), "Bilder")
    elif was == "schau":
        g = Image.new("RGBA", (1340, 560), (139, 139, 139, 255))
        for i, (n, f) in enumerate(BILDER.items()):
            g.alpha_composite(f().resize((160, 160), Image.NEAREST), (10 + (i % 8) * 166, 10 + (i // 8) * 170))
        g.alpha_composite(bild_schlag().resize((18 * 8, 72), Image.NEAREST), (10, 360))
        from gestalt import netz
        import iridia_schau as s
        w, h = klinge()
        nz = netz(w, 0.5)
        for i, (yaw, d) in enumerate(((90, 3.6), (60, 3.6), (0, 3.6))):
            im = s.falterbild(nz, h, {}, groesse=(200, 200), yaw=yaw, pitch=4, dist=d, ziel=(0.0, FAUST + 14, 0.0), boden=False, fov=40.0)
            g.paste(im.convert("RGB"), (420 + i * 210, 350))
        g.convert("RGB").save(sys.argv[2])


if __name__ == "__main__":
    main()
