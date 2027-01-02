"""
buehnen.py – die Bühnen der zwölf neuen Minispiele (2.0 Vorschau 10): je Spiel ein Bild des Tisches aus der Nähe und alles, was sich darauf bewegt, gemalt aus denselben
Formen wie die Speisen (malen.py). Alles kommt auf ein Blatt je Spiel (textures/gui/kitchen/stage_<spiel>.png, zwei Bildpunkte je Fensterpunkt), und die Lage der Stücke
steht danach in client/kitchen/StageArt.java – beides schreibt dieses Werkzeug, damit es immer zusammenpasst.

    buehnen.py schau AUS.png SPIEL…        ein Bogen zum Ansehen
    buehnen.py setzen [SPIEL…]             Blätter und Java schreiben
"""
from __future__ import annotations

import json
import math
import random
import sys
import time
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from malen import beschnitten, male, sparsam  # noqa: E402
import tische  # noqa: E402
from tische import *  # noqa: E402,F401,F403
from tische import _v  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
ZIEL = ROOT / "src/main/resources/assets/kingdomsatwar/textures/gui/kitchen"
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/client/kitchen/StageArt.java"
LAGE = Path(__file__).resolve().parent / "buehnen.json"
B, H = 284, 150                      # die Bühne in Fensterpunkten
MOEBEL = EICHE.mit(muster=dielen(3.4, 0, 1.0, 0.12))


@dataclass
class Stueck:
    """Ein Bild auf dem Blatt; {@code anker}: der Punkt, an dem das Spiel es anfasst (in Bildpunkten)."""
    bild: Image.Image
    anker: tuple[float, float]


@dataclass
class Blatt:
    name: str
    stuecke: dict = field(default_factory=dict)

    def grund(self, sz: Szene, je: float, mitte, neigung: float, **k) -> None:
        self.stuecke["stage"] = Stueck(male(sz, B * 2, H * 2, je, mitte, neigung, umriss=False, **k).convert("RGB").convert("RGBA"), (0, 0))

    def stueck(self, name: str, sz: Szene, je: float, neigung: float, anker=(8, 0, 8), gross=(260, 220), nach=None, **k) -> None:
        """Ein bewegliches Stück: gemalt wie auf der Bühne; der Ort {@code anker} wird sein Anfasspunkt."""
        im = male(sz, gross[0], gross[1], je, anker, neigung, **k)
        if nach is not None:
            im = nach(im)
        im, (l, o) = beschnitten(im)
        self.stuecke[name] = Stueck(im, (gross[0] / 2 - l, gross[1] / 2 - o))

    def bild(self, name: str, im: Image.Image, anker=None) -> None:
        self.stuecke[name] = Stueck(im.convert("RGBA"), anker or (im.width / 2, im.height / 2))

    def packen(self) -> tuple[Image.Image, dict]:
        """Alles auf ein Blatt: Regale, große Stücke zuerst, mit zwei Punkten Abstand (die Ränder laufen beim Verkleinern nicht ineinander)."""
        reihe = sorted(self.stuecke.items(), key=lambda s: (-s[1].bild.height, -s[1].bild.width))
        for w, h in ((576, 512), (1024, 512), (1024, 1024), (1024, 1536), (2048, 1024), (2048, 2048)):
            x = y = hoch = 0
            lage, ok = {}, True
            for name, s in reihe:
                bw, bh = s.bild.width + 4, s.bild.height + 4
                if x + bw > w:
                    x, y, hoch = 0, y + hoch, 0
                if y + bh > h or bw > w:
                    ok = False
                    break
                lage[name] = (x + 2, y + 2)
                x, hoch = x + bw, max(hoch, bh)
            if ok:
                break
        else:
            raise SystemExit(f"{self.name}: passt auf kein Blatt")
        unten = min(h, (y + hoch + 7) // 8 * 8)
        aus = Image.new("RGBA", (w, unten), (0, 0, 0, 0))
        for name, s in self.stuecke.items():
            aus.paste(s.bild, lage[name])
        teile = {n: (*lage[n], s.bild.width, s.bild.height, round(s.anker[0], 1), round(s.anker[1], 1)) for n, s in self.stuecke.items()}
        return aus, {"w": w, "h": unten, "teile": teile}


SPIELE = {}


def spiel(name):
    def deco(f):
        SPIELE[name] = f
        return f
    return deco


def ort(xg: float, yg: float, h: float, je: float, mitte, neigung: float) -> tuple[float, float]:
    """Welcher Ort auf der Ebene y = h liegt unter dem Fensterpunkt (xg, yg)?"""
    a = math.radians(neigung)
    v = -(yg * 2 - H) * je
    return mitte[0] + (xg * 2 - B) * je, mitte[2] + ((h - mitte[1]) * math.cos(a) - v) / math.sin(a)


def tischplatte(sz, y, x0=-10, x1=26, z0=-6, z1=22, s=EICHE, breite=3.6, richtung=0):
    sz(kasten(((x0 + x1) / 2, y - 0.8, (z0 + z1) / 2), ((x1 - x0) / 2, 0.8, (z1 - z0) / 2)), s.mit(muster=dielen(breite, richtung, 1.0, 0.11), korn=0.5, zelle=0.35))


def steine(sz, x0, x1, y, z, hoch=1.3, tief=1.6, lang=4.0, saat=1, s=STEIN, rund=0.35):
    """Eine Reihe behauener Steine entlang x."""
    rng = random.Random(saat)
    x = x0
    while x < x1:
        l = lang * rng.uniform(0.8, 1.2)
        sz(huckelig(kasten((x + l / 2, y, z), (l / 2 - 0.1, hoch, tief), rund), 0.14, 1.0, saat + int(x * 3)), s.mit(hell=rng.uniform(-1.2, 0.6), korn=1.4, zelle=0.45))
        x += l


def kohlen(sz, n, x0, x1, z0, z1, y, saat=3, r0=0.55, r1=1.0, glut=0.62):
    rng = random.Random(saat)
    for i in range(n):
        x, z, r = rng.uniform(x0, x1), rng.uniform(z0, z1), rng.uniform(r0, r1)
        if rng.random() < glut:
            s = GLUT.mit(korn=2.6, zelle=0.45, hell=rng.uniform(-1.2, 1.4), flecken=((lambda p, n, k=i: rauschen(p, 0.5, k) > 0.66, KOHLE),))
        else:
            s = KOHLE.mit(korn=1.6, zelle=0.4, flecken=((lambda p, n, k=i: rauschen(p, 0.45, k) > 0.72, GLUT.mit(hell=1.0)),
                                                       (lambda p, n, k=i: (n[..., 1] > 0.5) & (rauschen(p, 0.5, k + 3) > 0.62), ASCHE)))
        yy = y + rng.random() * 0.5
        sz(gedreht(kasten((x, yy, z), (r, r * 0.6, r * 0.75), 0.3), (x, yy, z), x=rng.uniform(-30, 30), y=rng.uniform(0, 180), z=rng.uniform(-30, 30)), s)


def flammenbild(w: int, h: int, saat: int, farben=("#ffffff", "#fff3a0", "#ffc23c", "#ff7d1c", "#c8320c")) -> Image.Image:
    """Eine Flamme als Bild: Zungen, die nach oben spitz zulaufen, innen hell, außen rot, am Rand durchsichtig."""
    from kochbuch import verlauf, wolken
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    rng = np.random.default_rng(saat)
    t = 1 - (y + 0.5) / h                                   # 0 unten, 1 oben
    feld = np.zeros((h, w), np.float32)
    for i in range(5):
        cx = w * (0.5 + (i - 2) * 0.15 + rng.uniform(-0.04, 0.04))
        hoch = (1.0, 0.74, 0.62, 0.5, 0.42)[(i * 2) % 5] * rng.uniform(0.9, 1.05)
        wackel = np.sin(t * rng.uniform(5, 8) + rng.uniform(0, 6)) * w * 0.06 * t
        breite = w * 0.20 * np.clip(1 - t / hoch, 0, 1) ** 0.75 * (0.55 + 0.45 * np.clip(t * 6, 0, 1))
        d = 1 - np.abs(x - cx - wackel) / np.maximum(breite, 1e-3)
        feld = np.maximum(feld, np.where((t < hoch) & (breite > 0.3), d, 0))
    feld = feld * (0.85 + 0.3 * wolken(h, w, w / 5, saat))
    c = verlauf(1 - np.clip(feld * (1.15 - 0.55 * t), 0, 1), *farben)
    a = np.clip(feld * 3.2, 0, 1) * np.clip(t * 10 + 0.3, 0, 1)
    return Image.fromarray(np.dstack([c, a * 255]).clip(0, 255).astype(np.uint8), "RGBA")


def wolkenbild(w: int, h: int, saat: int, farbe="#ffffff", dicht=1.0) -> Image.Image:
    """Ein Dampf- oder Rauchwölkchen, weich auslaufend."""
    from kochbuch import hexv, wolken
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    r = np.hypot((x + 0.5 - w / 2) / (w / 2), (y + 0.5 - h / 2) / (h / 2))
    n = wolken(h, w, w / 3, saat)
    a = np.clip((1.0 - r) * 1.7 - (1 - n) * 0.9, 0, 1) * dicht
    c = hexv(farbe) * (0.82 + 0.25 * n[..., None])
    return Image.fromarray(np.dstack([c, a * 255]).clip(0, 255).astype(np.uint8), "RGBA")


# ================================================================== Grill

GAR = {"roh": stoff("#d86a62", dunkel=0.24, hell=0.98, glanz=0.8, korn=0.7, zelle=0.6, kuehl=350),
       "gar": stoff("#a2622c", dunkel=0.16, hell=0.95, glanz=0.8, korn=0.9, zelle=0.6, kuehl=10),
       "schwarz": stoff("#3a2a22", dunkel=0.07, hell=0.6, glanz=0.25, korn=1.2, zelle=0.5)}
FETT = {"roh": stoff("#f3ddd0", dunkel=0.36, hell=1.0, glanz=0.8, kuehl=350), "gar": stoff("#e2b066", dunkel=0.26, hell=1.0, glanz=0.8, kuehl=20),
        "schwarz": stoff("#54392a", dunkel=0.1, hell=0.7, glanz=0.2)}
KNOCHEN_ = stoff("#ead9bc", dunkel=0.34, hell=1.0, glanz=0.4, kuehl=40)


def rostmarken(s, art, winkel=0.0):
    if art == "roh":
        return s
    dunkel = stoff("#4a2814", dunkel=0.08, hell=0.6, glanz=0.4) if art == "gar" else KOHLE
    c, sn = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))
    return s.mit(flecken=((lambda p, n: (n[..., 1] > 0.25) & (np.abs(((p[..., 0] * c + p[..., 2] * sn) / 1.42) % 1.0 - 0.5) < 0.13), dunkel),) + s.flecken)


def grillstueck(form: str, art: str) -> Szene:
    sz, fl, fe = Szene(), GAR[art], FETT[art]
    if form == "steak":
        f = weich(1.0, ei((7.2, 0.9, 7.6), (3.0, 1.0, 2.1)), ei((9.6, 0.9, 8.6), (2.0, 0.95, 1.6)))
        sz(huckelig(f, 0.1, 0.8, 3), rostmarken(fl.mit(flecken=((lambda p, n: (np.abs(np.sin(p[..., 0] * 1.1 + p[..., 2] * 0.7) + rauschen(p, 1.2, 4) - 0.5) < 0.12), fe),)), art))
        sz(huckelig(schnitt(dicker(f, 0.26), kasten((8, 1.0, 5.6), (6, 0.8, 1.6))), 0.08, 0.7), fe)
        sz(kapsel((10.6, 1.4, 7.2), (12.4, 1.5, 6.4), 0.42), KNOCHEN_)
    elif form == "sausage":
        for z, d in ((6.6, 0.3), (9.4, -0.3)):
            sz(strang([(4.4, 1.1, z + d), (6.6, 1.25, z - d * 0.6), (9.4, 1.25, z - d * 0.6), (11.6, 1.1, z + d)], 1.12, 1.0), rostmarken(fl.mit(hell=0.4), art, 12))
            for x in (4.0, 12.0):
                sz(kugel((x, 1.1, z + d), 0.42), fl.mit(hell=-1.2))
    elif form == "fish":
        haut = {"roh": stoff("#93a2ac", dunkel=0.2, hell=1.0, glanz=0.9, kuehl=250), "gar": stoff("#b98a4a", dunkel=0.18, hell=0.98, glanz=0.8, kuehl=20), "schwarz": GAR["schwarz"]}[art]
        bauch = {"roh": stoff("#dfe3e2", dunkel=0.34, hell=1.0, glanz=0.9, kuehl=230), "gar": stoff("#dfb878", dunkel=0.26, hell=1.0, glanz=0.8), "schwarz": FETT["schwarz"]}[art]
        fisch(sz, (8.0, 0.0, 8.0), 8.4, rostmarken(haut, art, 20), bauch)
    elif form == "skewer":
        sz(kapsel((2.6, 1.2, 8.6), (13.6, 1.2, 7.4), 0.2), HOLZ_HELL)
        gem = [(TOMATE, 1.0), (ZWIEBEL_ROT, 0.8), (KRAUT, 0.9)]
        for i in range(6):
            x = 4.2 + i * 1.62
            z = 8.6 - (x - 2.6) * 0.109
            if i % 2 == 0:
                sz(huckelig(kasten((x, 1.25, z), (0.86, 1.05, 1.2), 0.4), 0.1, 0.6, i), rostmarken(fl, art))
            else:
                st, r = gem[i // 2]
                st = st if art != "schwarz" else GAR["schwarz"].mit(hell=0.8)
                sz(ei((x, 1.25, z), (0.6, r * 1.1, 1.15)), st.mit(hell=-1.0 if art == "gar" else 0.0))
    else:                                                            # Rippchen
        for i in range(5):
            x = 4.4 + i * 1.8
            sz(kapsel((x, 0.9, 5.0), (x + 0.3, 0.9, 11.2), 0.46), KNOCHEN_ if art != "schwarz" else FETT["schwarz"])
        sz(huckelig(weich(0.5, *[kasten((4.4 + i * 1.8, 1.15, 8.0), (0.95, 0.72, 2.3), 0.5) for i in range(5)]), 0.14, 0.8, 5),
           rostmarken(fl.mit(flecken=((lambda p, n: np.abs((p[..., 0] - 3.5) % 1.8) < 0.16, fl.mit(hell=-2.2)),)), art, 90))
    return sz


@spiel("grill")
def _(b: Blatt) -> None:
    je, mitte, neig = 0.052, (8, 12.4, 8.0), 62
    sz = Szene()
    sz(kasten((8, 9.2, 8), (16, 0.6, 8)), KOHLE.mit(hell=-1))
    kohlen(sz, 210, -7, 23, 0.8, 15.2, 10.0)
    steine(sz, -8, 24, 11.4, -0.4, saat=1)
    steine(sz, -8, 24, 11.4, 16.4, saat=2)
    for i in range(23):
        sz(kapsel((-7.6 + i * 1.42, 12.7, 0.2), (-7.6 + i * 1.42, 12.7, 15.8), 0.24), GUSS.mit(hell=0.6))
    for z in (2.0, 14.0):
        sz(kapsel((-9, 12.35, z), (25, 12.35, z), 0.3), GUSS.mit(hell=0.2))
    b.grund(sz, je, mitte, neig, raum=((-10, 8, -4), (26, 14, 20)), schein=(((1, 10, 8), (255, 130, 40), 5.0, 0.35), ((15, 10, 7), (255, 130, 40), 5.0, 0.35)))
    for f in ("steak", "sausage", "fish", "skewer", "ribs"):
        for art, kurz in (("roh", "raw"), ("gar", "done"), ("schwarz", "burnt")):
            b.stueck(f"{f}_{kurz}", grillstueck(f, art), je * 1.36, neig, (8, 1, 8))
    for i in range(3):
        b.bild(f"flare_{i}", flammenbild(96, 108, 11 + i), (48, 100))
    for i in range(2):
        b.bild(f"smoke_{i}", wolkenbild(64, 64, 5 + i, "#d8d4d0", 0.8))
    # die Grillzange (folgt der Maus): zwei Schenkel, vorn offen
    z = Szene()
    for k in (-1, 1):
        z(strang([(8, 1, 8 + k * 0.9), (11.0, 1.2, 8 + k * 1.5), (16.0, 1.6, 8 + k * 0.7), (20.0, 1.8, 8 + k * 0.35)], 0.36, 0.42), ZINN)
        z(ei((8.3, 1, 8 + k * 0.85), (0.9, 0.5, 0.42)), ZINN.mit(hell=-0.6))
    z(kapsel((16.4, 1.7, 8), (20.6, 1.9, 8), 0.72), HOLZ_DUNKEL)
    b.stueck("tongs", Szene([Teil_(t, -38) for t in z.teile]), je, 78, (8, 1, 8), (420, 420))


def Teil_(t, winkel):
    from dataclasses import replace
    return replace(t, form=gedreht(t.form, (8, 1, 8), y=winkel))


# ================================================================== Großer Kessel

@spiel("cauldron")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.0385, 41, (8, 9.2, 7.5)
    def kessel(innen=True):
        prof = [(0, 0), (3.6, 0.2), (6.4, 2.2), (7.6, 5.4), (7.3, 8.6), (6.7, 10.2), (7.3, 11.0), (6.9, 11.5), (6.3, 10.8), (6.2, 8.0), (0, 7.4)]
        return drehkoerper((8, 0, 8), prof, 0.15)
    ringe = lambda p, n: np.where(np.abs(p[..., 1] - 9.0) < 0.35, 1.8, 0.0) + (rauschen(p, 0.5, 3) - 0.5) * 1.4
    sz = Szene()
    # Boden aus Pflastersteinen, Scheite und Glut ringsum
    rng = random.Random(8)
    for i in range(13):
        for j in range(12):
            x, z = -11 + i * 3.0 + (j % 2) * 1.5, -20 + j * 3.4
            sz(huckelig(kasten((x, -0.9, z), (1.4, 0.9, 1.6), 0.4), 0.12, 0.8, i * 9 + j), STEIN_D.mit(hell=rng.uniform(-2.0, -0.2), korn=1.3, zelle=0.4))
    kohlen(sz, 60, 0, 16, 9, 18, 0.2, 5, 0.5, 0.95, 0.75)
    for i, (x, z, w) in enumerate(((1.0, 15.6, 24), (15.0, 15.4, -28), (5.4, 17.6, 6), (11.2, 17.4, -10))):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        sz(kapsel((x - 3 * c, 1.0, z + 3 * s), (x + 3 * c, 1.0, z - 3 * s), 0.95), FICHTE.mit(korn=1.4, zelle=0.4, hell=-0.6, flecken=((lambda p, n, k=i: rauschen(p, 0.7, k) > 0.63, GLUT),)))
    sz(kessel(), GUSS.mit(muster=ringe, hell=0.5))
    for k in (-1, 1):
        sz(gedreht(ring((8 + k * 7.5, 9.6, 8), 1.5, 0.42), (8 + k * 7.5, 9.6, 8), z=90), GUSS.mit(hell=1.4))
    raum = ((-13, -2, -22), (29, 13, 22))
    schein = (((8, 1, 17), (255, 130, 40), 5.0, 0.55), ((1, 1, 15), (255, 120, 30), 4.0, 0.4), ((15, 1, 15), (255, 120, 30), 4.0, 0.4))
    b.grund(sz, je, mitte, neig, raum=raum, schein=schein)
    # die Suppe (hell, wird im Spiel eingefärbt): eine Scheibe mit sanften Wellen
    s = Szene()
    s(ohne(walze((8, 9.4, 8), 6.35, 0.3), walze((8, 30, 8), 0.1, 0.1)), stoff("#d8d8d8", dunkel=0.45, hell=1.0, glanz=0.9, kuehl=0, dreh_dunkel=0, dreh_hell=0, bunt_dunkel=0, bunt_hell=0,
      muster=lambda p, n: np.sin(np.hypot(p[..., 0] - 8, p[..., 2] - 8) * 2.6 + rauschen(p, 2.2, 5) * 5) * 0.8 + (rauschen(p, 1.0, 9) - 0.5) * 1.6 - np.clip(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 5.2, 0, 2) * 2.6))
    b.stueck("soup", s, je, neig, (8, 9.7, 8), (460, 340), umriss=False)
    # der vordere Rand, damit Kelle und Blasen dahinter verschwinden
    r = Szene()
    r(schnitt(kessel(), halbraum((8, 0, 11.0), (0, 0, -1)), halbraum((8, 8.0, 8), (0, -1, 0))), GUSS.mit(muster=ringe, hell=0.5))
    b.stueck("rim", r, je, neig, (8, 9.7, 8), (520, 360), umriss=False, schein=schein)
    # das Paddel: ein langes Rührholz, unten das Blatt (sein Anfasspunkt)
    p = Szene()
    p(gedreht(kasten((8, 1.4, 8), (0.95, 2.0, 0.3), 0.25), (8, 1.4, 8), y=20), HOLZ_HELL)
    p(kapsel((8, 3.0, 8), (12.6, 15.5, 5.0), 0.42, 0.5), HOLZ_HELL)
    b.stueck("paddle", p, je, neig, (8, 0.6, 8), (420, 560))
    # Blasen in drei Größen, dazu das Aufplatzen
    glas = stoff("#e8e8e8", dunkel=0.55, hell=1.0, glanz=1.0, kuehl=0, dreh_dunkel=0, dreh_hell=0, bunt_dunkel=0, bunt_hell=0)
    for i, rr in enumerate((0.55, 0.95, 1.4)):
        q = Szene()
        q(schnitt(ei((8, 0, 8), (rr, rr * 0.92, rr)), halbraum((8, 0, 8), (0, -1, 0))), glas)
        q(ring((8, 0.05, 8), rr * 1.12, 0.13), glas.mit(hell=1.0))
        b.stueck(f"bubble_{i}", q, je, neig, (8, 0.2, 8), umriss=False)
    q = Szene()
    for k in range(9):
        w = k / 9 * math.tau
        q(ei((8 + math.cos(w) * 1.7, 0.4 + (k % 3) * 0.5, 8 + math.sin(w) * 1.7), (0.3, 0.42, 0.3)), glas.mit(hell=1.0))
    q(ring((8, 0.05, 8), 1.2, 0.14), glas.mit(hell=1.0))
    b.stueck("pop", q, je, neig, (8, 0.2, 8), umriss=False)
    for i in range(2):
        b.bild(f"steam_{i}", wolkenbild(88, 80, 15 + i, "#ffffff", 0.75))
    for i in range(3):
        b.bild(f"flame_{i}", flammenbild(72, 84, 31 + i), (36, 80))


# ================================================================== Steinofen

BROT = {"raw": stoff("#ecd9b0", dunkel=0.32, hell=1.0, korn=0.8, zelle=0.5, kuehl=30), "done": stoff("#c98436", dunkel=0.2, hell=0.98, glanz=0.3, korn=0.9, zelle=0.5, kuehl=15)}


def ofenstueck(form: str, art: str) -> Szene:
    sz, s = Szene(), BROT[art]
    mehlig = s.mit(flecken=((lambda p, n: (n[..., 1] > 0.55) & (rauschen(p, 0.9, 6) > 0.60), MEHL),))
    if form == "round":
        laib(sz, (8, 0, 8), 3.9, 3.7, 3.2, mehlig, schnitte=3)
    elif form == "long":
        for i in range(5):
            x = 4.0 + i * 2.0
            sz(ei((x, 1.3, 8 + (0.55 if i % 2 else -0.55)), (1.75, 1.35, 1.5)), s)
        sz(ei((8, 1.0, 8), (5.2, 1.0, 1.4)), s.mit(hell=-0.8))
    elif form == "flat":
        sz(huckelig(kasten((8, 0.4, 8), (4.8, 0.4, 3.2), 0.4), 0.1, 1.0), s)
        sz(huckelig(kasten((8, 0.75, 8), (4.2, 0.22, 2.6), 0.2), 0.08, 0.8), stoff("#f2e6c8", dunkel=0.36, hell=1.0, glanz=0.5) if art == "raw" else stoff("#ecc878", dunkel=0.28, hell=1.0, glanz=0.6))
        rng = random.Random(3)
        for i in range(16):
            x, z = 8 + rng.uniform(-3.9, 3.9), 8 + rng.uniform(-2.3, 2.3)
            sz(gedreht(kasten((x, 1.05, z), (0.5, 0.18, 0.24), 0.1), (x, 1, z), y=rng.uniform(0, 180)), (stoff("#d8604c", dunkel=0.24, hell=1.0), ZWIEBEL_ROT, stoff("#5c8a3a", dunkel=0.2, hell=1.0))[i % 3], wichtig=1.4)
    else:                                                            # Pastete
        sz(walze((8, 1.4, 8), 3.8, 1.4, 0.3), s.mit(hell=-0.4))
        sz(gewellt(walze((8, 2.7, 8), 4.1, 0.42, 0.3), (8, 0, 8), 0.22, 20), s.mit(hell=0.4))
        sz(ei((8, 2.9, 8), (3.3, 0.8, 3.3)), s)
        for k in range(4):
            blatt(sz, (8 + math.cos(k * 1.57) * 1.3, 3.7, 8 + math.sin(k * 1.57) * 1.3), 1.9, 0.9, dreh=k * 90, s=s.mit(hell=0.8))
        sz(kugel((8, 3.8, 8), 0.5), s.mit(hell=-0.8))
    return sz


@spiel("stone_oven")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.0525, 50, (8, 0, 6.4)
    sz = Szene()
    # der Ofenboden aus Tonplatten, nach hinten rußiger
    plat = lambda p, n: np.where(np.minimum(np.abs((p[..., 0] + 60 + np.floor((p[..., 2] + 60) / 3.6) % 2 * 2.2) % 4.4 - 2.2), np.abs((p[..., 2] + 60) % 3.6 - 1.8)) > 0, 0, 0) \
        + np.where((((p[..., 0] + 60 + np.floor((p[..., 2] + 60) / 3.6) % 2 * 2.2) % 4.4) < 0.18) | (((p[..., 2] + 60) % 3.6) < 0.18), -3.0, 0) + (rauschen(p, 2.6, 4) - 0.5) * 2.2 + (rauschen(p, 0.4, 8) - 0.5) * 1.2 - np.clip((3.0 - p[..., 2]) * 0.22, 0, 2.2)
    sz(kasten((8, -0.6, 4), (20, 0.6, 16)), stoff("#b88a62", dunkel=0.16, hell=0.95, kuehl=10, muster=plat))
    # Rückwand aus Ziegeln, gewölbt
    sz(kasten((8, 5, -5.8), (20, 6, 1.0)), mauer(ZIEGEL, 1.7, 3.6, 0.16).mit(hell=-2.2))
    for k in (-1, 1):
        kohlen(sz, 46, 8 + k * 11.4 - 2.6, 8 + k * 11.4 + 2.6, -4.2, 6.0, 0.5, 5 + k, 0.6, 1.1, 0.78)
        for i in range(3):
            z = -2.4 + i * 3.0
            sz(kapsel((8 + k * 9.6, 1.5, z), (8 + k * 14.0, 1.9 + i * 0.3, z + 1.2), 0.85), FICHTE.mit(korn=1.4, zelle=0.4, hell=-1.4, flecken=((lambda p, n, q=i: rauschen(p, 0.7, q) > 0.55, GLUT),)))
    # vorn die Schwelle aus Sandstein mit Mehlstaub, seitlich der Ziegelbogen
    steine(sz, -8, 24, -0.1, 13.2, 0.9, 1.2, 4.6, 3, stoff("#cbb48c", dunkel=0.24, hell=1.0, korn=1.0, zelle=0.5, kuehl=30))
    schein = (((-3.4, 1.6, 2), (255, 140, 50), 6.5, 0.55), ((19.4, 1.6, 2), (255, 140, 50), 6.5, 0.55), ((8, 4, -3), (255, 120, 40), 6, 0.22))
    b.grund(sz, je, mitte, neig, raum=((-12, -1.4, -7), (28, 11, 16)), schein=schein)
    for f in ("round", "long", "flat", "pie"):
        for art in ("raw", "done"):
            b.stueck(f"{f}_{art}", ofenstueck(f, art), je * 1.55, neig, (8, 0, 8), (260, 280))
    # der Brotschieber: Blatt aus hellem Holz, langer Stiel nach unten aus dem Bild
    s = Szene()
    s(vieleck((8, 0.1, 8), [(-3.4, -3.0), (3.4, -3.0), (3.4, 2.4), (1.0, 3.8), (-1.0, 3.8), (-3.4, 2.4)], 0.2, 0.3), HOLZ_HELL.mit(muster=lambda p, n: maserung(1.0, 2)(p, n)))
    s(kasten((8, 0.1, 21), (0.62, 0.35, 10), 0.2), HOLZ_HELL.mit(muster=maserung(1.0, 2)))
    b.stueck("peel", s, je, neig, (8, 0.3, 8), (300, 620))
    # der Kreidekreis: hierher soll das Brot
    for i, farbe in enumerate(((255, 246, 224), (255, 214, 96))):
        y, x = np.mgrid[0:84, 0:140].astype(np.float32)
        d = np.hypot((x - 69.5) / 66, (y - 41.5) / 38)
        from kochbuch import wolken
        a = np.clip(1 - np.abs(d - 0.92) / 0.055, 0, 1) * (0.55 + 0.7 * wolken(84, 140, 9, 3 + i)) + np.clip(0.9 - d, 0, 1) * 0.12
        b.bild(f"mark_{i}", Image.fromarray(np.dstack([np.full((84, 140), c, np.float32) for c in farbe] + [np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA"))
    for i in range(3):
        b.bild(f"flame_{i}", flammenbild(84, 104, 51 + i), (42, 98))


# ================================================================== Drehspieß

@spiel("spit")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.055, 13, (8, 7.2, 8)
    sz = Szene()
    # hinten die Kaminwand, rußig zur Mitte hin
    russ = lambda p, n: -np.clip(4.4 - np.hypot((p[..., 0] - 8) * 0.55, (p[..., 1] - 5) * 0.7), 0, 4.2)
    m = mauer(STEIN, 2.7, 4.6, 0.18)
    sz(kasten((8, 9, -3.4), (20, 14, 1.0)), m.mit(muster=lambda p, n, f=m.muster: f(p, n) + russ(p, n) + (rauschen(p, 0.5, 6) - 0.5) * 1.4))
    # der Boden der Feuerstelle, davor ein Steinkranz
    sz(kasten((8, -1.0, 8), (20, 1.0, 14)), STEIN_D.mit(hell=-1.6, korn=1.6, zelle=0.6))
    kohlen(sz, 90, 0.5, 15.5, 2.6, 10.6, 0.3, 7, 0.5, 1.0, 0.72)
    for i, (x, z, w, h) in enumerate(((4.0, 7.0, 18, 1.3), (12.0, 6.8, -16, 1.3), (8.0, 8.4, 4, 1.5), (6.4, 5.6, -30, 2.2), (10.0, 5.4, 32, 2.2))):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        sz(kapsel((x - 3.4 * c, h - 0.3, z + 3 * s), (x + 3.4 * c, h + 0.3, z - 3 * s), 0.86), FICHTE.mit(korn=1.4, zelle=0.4, hell=-0.8, flecken=((lambda p, n, k=i: rauschen(p, 0.8, k) > 0.60, GLUT), (lambda p, n, k=i: rauschen(p, 0.6, k + 5) > 0.66, KOHLE))))
    steine(sz, -8, 24, 0.7, 14.2, 1.1, 1.4, 3.6, 4)
    # zwei geschmiedete Gabeln
    for x in (-0.6, 16.6):
        sz(kapsel((x, -0.4, 8), (x, 9.6, 8), 0.48), GUSS.mit(hell=1.0))
        for k in (-1, 1):
            sz(strang([(x, 9.4, 8), (x + k * 1.0, 10.2, 8), (x + k * 1.15, 12.0, 8), (x + k * 1.7, 12.6, 8)], 0.42, 0.26), GUSS.mit(hell=1.0))
        sz(ring((x, 6.0, 8), 0.7, 0.24), GUSS.mit(hell=1.6))
        for k in (-1, 1):
            sz(kapsel((x, 1.4, 8), (x + k * 1.8, -0.2, 8.6), 0.4), GUSS.mit(hell=0.6))
    schein = (((8, 1.0, 7), (255, 130, 40), 6.0, 0.7), ((2, 1.0, 7), (255, 120, 30), 5.0, 0.4), ((14, 1.0, 7), (255, 120, 30), 5.0, 0.4))
    b.grund(sz, je, mitte, neig, raum=((-13, -2.2, -5), (29, 24, 17)), schein=schein)
    for i in range(4):
        b.bild(f"flame_{i}", flammenbild(150, 150, 71 + i), (75, 142))
    # die Kurbel (dreht sich vorn rechts mit): ein Rad mit Griff, von der Seite gesehen
    k = Szene()
    k(vereint(kapsel((8, 0.4, 8), (8, 0.4, 12.0), 0.42), walze((8, 0.4, 8), 0.95, 0.5, 0.2)), GUSS.mit(hell=1.6))
    k(walze((8, 1.4, 12.0), 0.8, 1.2, 0.3), HOLZ_HELL)
    b.stueck("crank", k, je, 82, (8, 0.4, 8))
    # der Kreis rechts: Querschnitt mit sechzehn Feldern (ein Feld, wird gedreht und gefärbt) und die Fassung
    n = 160
    y, x = np.mgrid[0:n * 2, 0:n * 2].astype(np.float32)
    x, y = (x - n + 0.5) / 2, (y - n + 0.5) / 2
    r, w = np.hypot(x, y), np.degrees(np.arctan2(x, -y))
    f = (r > 27) & (r < 52) & (np.abs(w) < 10.4)
    hell = 0.80 + 0.2 * np.clip((r - 27) / 25, 0, 1) + (np.abs(w) < 2.0) * 0.03 - (r > 49.5) * 0.18 - (r < 29) * 0.12
    feldbild = np.dstack([np.where(f, hell * 255, 0)] * 3 + [np.where(f, 255, 0)]).astype(np.uint8)
    im = Image.fromarray(feldbild, "RGBA").resize((n, n), Image.Resampling.LANCZOS)
    k_ = im.getchannel("A").getbbox()
    b.bild("wedge", im.crop(k_), (n / 2 - k_[0], n / 2 - k_[1]))
    d = Szene()
    d(ring((8, 0.4, 8), 6.05, 0.42), KUPFER)
    d(ring((8, 0.4, 8), 2.75, 0.3), KUPFER.mit(hell=-0.6))
    d(walze((8, 0.1, 8), 2.7, 0.3), GUSS.mit(hell=0.4))
    b.stueck("dial", d, 0.108, 88, (8, 0.4, 8))


# ================================================================== Teigtisch

HELLHOLZ = stoff("#d9bf92", dunkel=0.28, hell=1.0, kuehl=30)


def mehlstaub(sz, flecke, y):
    for i, (x, z, r) in enumerate(flecke):
        sz(huckelig(ei((x, y, z), (r, 0.10, r * 0.72)), 0.09, 0.55, i), MEHL, kontur=False)


@spiel("dough_table")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 80, (8, 0, 8)
    sz = Szene()
    sz(kasten((8, -0.8, 8), (16, 0.8, 10)), HELLHOLZ.mit(muster=dielen(4.2, 0, 1.0, 0.1), korn=0.5, zelle=0.3))
    rng = random.Random(5)
    mehlstaub(sz, [(8 + rng.gauss(0, 6.4), 8 + rng.gauss(0, 3.8), rng.uniform(0.2, 0.9)) for _ in range(34)], 0.0)
    # links oben die Mehlschüssel, rechts oben Eier und Butter, unten Teigrad und Mehlsieb
    x, z = -3.0, 3.2
    sz(drehkoerper((x, 0, z), [(0, 0), (1.9, 0), (3.1, 2.0), (3.3, 2.6), (2.9, 2.6), (2.6, 1.8), (0, 1.8)], 0.1), TON)
    sz(huckelig(ei((x, 1.8, z), (2.6, 1.0, 2.6)), 0.14, 0.8), MEHL)
    sz(vereint(ei((x + 1.0, 2.8, z + 0.6), (0.9, 0.35, 0.6)), kapsel((x + 1.8, 2.9, z + 1.0), (x + 4.2, 3.4, z + 2.4), 0.3)), HOLZ_HELL)
    for i, (ex, ez) in enumerate(((17.6, 2.4), (19.2, 3.2), (18.0, 4.2))):
        sz(ei((ex, 0.75, ez), (0.98, 0.78, 0.78)), stoff(("#ecd2ac", "#f4e8d4", "#e2bd92")[i], dunkel=0.32, hell=1.0, glanz=0.5))
    sz(gedreht(kasten((18.6, 0.8, 8.2), (1.9, 0.8, 1.1), 0.25), (18.6, 0, 8.2), y=24), stoff("#f4d676", dunkel=0.34, hell=1.0, glanz=0.5))
    sz(kasten((18.6, 0.05, 8.2), (2.6, 0.1, 1.9), 0.1), HOLZ)
    sz(vereint(kapsel((-4.6, 0.6, 13.0), (-1.6, 0.6, 12.0), 0.42)), HOLZ_DUNKEL)
    sz(gedreht(walze((-0.4, 0.5, 11.6), 1.25, 0.12), (-0.4, 0.5, 11.6), x=14), MESSING)
    b.grund(sz, je, mitte, neig, raum=((-9, -1.8, -3), (25, 5, 19)))
    # der Teig als Tuch: Das Spiel schneidet ihn Zeile für Zeile in die gerollte Form
    t = Szene()
    t(huckelig(kasten((8, 0, 8), (9, 0.3, 6)), 0.10, 1.6), stoff("#f0dcae", dunkel=0.32, hell=1.0, glanz=0.15, korn=0.35, zelle=0.4, kuehl=30, muster=lambda p, n: np.where(rauschen(p, 0.8, 12) > 0.74, 0.9, 0)))
    im = male(t, 300, 220, je, (8, 0.3, 8), 88, umriss=False)
    b.bild("dough", im)
    n = Szene()
    n(kapsel((2.6, 1.0, 8), (13.4, 1.0, 8), 1.02), HOLZ_HELL.mit(muster=maserung(1.1, 0)))
    for k in (-1, 1):
        n(vereint(kapsel((8 + k * 6.2, 1.0, 8), (8 + k * 8.2, 1.0, 8), 0.45), kugel((8 + k * 8.3, 1.0, 8), 0.55)), HOLZ_DUNKEL)
        n(gedreht(ring((8 + k * 6.3, 1.0, 8), 0.6, 0.2), (8 + k * 6.3, 1.0, 8), z=90), MESSING)
    b.stueck("pin", n, je, 86, (8, 1, 8), (420, 160))
    b.bild("puff", wolkenbild(72, 72, 4, "#fff8ea", 0.9))


# ================================================================== Mühle

@spiel("mill")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 76, (8, 0, 8)
    sz = Szene()
    tischplatte(sz, 0.0)
    cx, cz = 7.0, 7.2
    # Mahlkranz mit Rinne und Mehlschnauze, darin der Bodenstein
    sz(ohne(walze((cx, 0.8, cz), 5.9, 0.8, 0.2), walze((cx, 1.4, cz), 5.2, 0.9)), EICHE.mit(muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - cz, p[..., 0] - cx) * 9)) < 0.06, -2.6, 0) + maserung(0.8, 1)(p, n)))
    sz(ohne(kasten((cx, 0.55, cz + 6.6), (1.5, 0.55, 1.6), 0.1), kasten((cx, 1.1, cz + 6.4), (1.05, 0.7, 2.0), 0.1)), EICHE.mit(hell=0.3))
    sz(walze((cx, 0.4, cz), 5.2, 0.4), MEHL)
    # rechts der Kornsack, Ähren und die Schaufel
    beutel(sz, stoff("#d8a84a", dunkel=0.24, hell=1.0, korn=1.8, zelle=0.42), (18.4, 0, 3.8), 3.3, 4.6)
    sz.gefaess = None
    for i in range(5):
        aehre(sz, (17.0 + i * 0.75, 0.5, 12.6 + (i % 2) * 0.4), (15.6 + i * 1.0, 0.7, 7.8 + abs(i - 2) * 0.3)) if False else sz(kapsel((17.0 + i * 0.75, 0.4, 13.6 + (i % 2) * 0.4), (15.8 + i * 1.0, 0.6, 9.4 + abs(i - 2) * 0.35), 0.13), STROH)
        for k in range(6):
            t = k / 6
            x, z = 15.8 + i * 1.0 + 0.24 * t, 9.4 + abs(i - 2) * 0.35 + t * 2.2
            for s in (-1, 1):
                sz(ei((x + s * 0.24, 0.65, z), (0.2, 0.2, 0.36)), stoff("#e0b04c", dunkel=0.26, hell=1.0))
    mehlstaub(sz, [(cx + random.Random(i).uniform(-7, 7), 13.4 + random.Random(i + 40).uniform(-0.5, 1.6), random.Random(i + 80).uniform(0.4, 1.3)) for i in range(16)], 0.0)
    b.grund(sz, je, mitte, neig, raum=((-9, -1.8, -4), (25, 8, 20)))
    # der Läuferstein mit Loch und Schärfe (dreht sich), dazu die Kurbel
    s = Szene()
    rillen = lambda p, n: np.where(n[..., 1] > 0.6, np.where(np.abs(np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 4 + np.hypot(p[..., 0] - 8, p[..., 2] - 8) * 0.32)) < 0.10, -2.2, 0), 0) + (rauschen(p, 0.5, 5) - 0.5) * 2.0 + (rauschen(p, 1.7, 8) - 0.5) * 1.4
    s(ohne(walze((8, 1.0, 8), 5.0, 1.0, 0.3), walze((8, 1.8, 8), 1.25, 1.2)), STEIN.mit(muster=rillen, hell=0.6, korn=0))
    s(ohne(walze((8, 1.5, 8), 5.06, 0.32), walze((8, 1.5, 8), 4.86, 1)), GUSS.mit(hell=1.2))
    s(huckelig(walze((8, 1.0, 8), 1.24, 0.5), 0.16, 0.4), stoff("#d8a84a", dunkel=0.24, hell=1.0, korn=1.8, zelle=0.4))
    s(kasten((8, 2.05, 8), (0.34, 0.16, 1.7), 0.1), GUSS.mit(hell=1.0))
    b.stueck("runner", s, je, 88, (8, 2, 8), (300, 300))
    g = Szene()
    g(walze((8, 0.4, 8), 0.95, 0.4, 0.2), GUSS.mit(hell=1.0))
    g(kapsel((8, 0.8, 8), (8, 4.6, 8), 0.62, 0.74), HOLZ_DUNKEL)
    b.stueck("handle", g, je, 70, (8, 0.4, 8))
    for i, r in enumerate((0.9, 1.5, 2.2, 2.9)):
        h = Szene()
        h(huckelig(weich(0.4, ei((8, 0.1, 8), (r, 0.42 + r * 0.32, r * 0.62)), ei((8 + r * 0.2, 0.1, 8.5), (r * 0.7, 0.36, r * 0.5))), 0.14, 0.45, i), MEHL)
        b.stueck(f"flour_{i}", h, je, neig, (8, 0, 8))
    k = Szene()
    k(ei((8, 0.2, 8), (0.22, 0.2, 0.4)), stoff("#e0b04c", dunkel=0.26, hell=1.0, glanz=0.3))
    b.stueck("grain", k, je, 80, (8, 0.2, 8))


# ================================================================== Butterfass

@spiel("churn")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.062, 12, (8, 8.2, 8)
    sz = Szene()
    # die Milchkammer: gekalkte Wand mit Holzsockel, ein Bord mit Käse und Krügen
    putz = stoff("#d8cbb2", dunkel=0.24, hell=1.0, korn=0.9, zelle=1.6, kuehl=40)
    sz(kasten((8, 9, -4), (22, 16, 1.0)), putz.mit(muster=lambda p, n: (rauschen(p, 0.5, 3) - 0.5) * 1.4 - np.clip(np.abs(p[..., 0] - 8) * 0.10 - 0.6, 0, 1.6)))
    sz(kasten((8, 2.4, -2.9), (22, 3.6, 0.5)), EICHE_D.mit(muster=dielen(2.4, 0, 1.0, 0.12)))
    sz(kasten((8, 6.3, -2.7), (22, 0.45, 0.9), 0.15), balken(EICHE, 0))
    sz(kasten((8, -1.0, 6), (22, 1.0, 12)), STEIN_D.mit(hell=0.2, korn=1.4, zelle=0.8))
    dy = -1.9
    sz(kasten((-3.6, 11.4 + dy, -1.4), (4.6, 0.4, 1.9), 0.12), balken(EICHE, 0))
    sz(walze((-6.0, 13.2 + dy, -1.4), 1.7, 1.35, 0.35), KAESE)
    sz(walze((-6.0, 15.4 + dy, -1.4), 1.5, 0.85, 0.3), KAESE_HELL)
    sz(drehkoerper((-2.4, 11.8 + dy, -1.4), [(0, 0), (1.2, 0), (1.7, 1.6), (1.0, 3.3), (1.3, 3.9), (0, 3.9)], 0.1), TON)
    sz(drehkoerper((0.2, 11.8 + dy, -1.3), [(0, 0), (1.0, 0), (1.3, 1.2), (0.8, 2.4), (1.0, 2.8), (0, 2.8)], 0.1), TON.mit(hell=1.0))
    # rechts die Käsepresse, davor eine Milchkanne; links ein Schemel mit Butterform
    for k in (-1, 1):
        sz(kasten((18.6 + k * 2.6, 6.4, 1.2), (0.5, 6.6, 0.8), 0.15), balken(EICHE_D))
    sz(kasten((18.6, 13.2, 1.2), (3.6, 0.7, 1.0), 0.2), balken(EICHE_D, 0))
    sz(kasten((18.6, 2.2, 1.2), (3.4, 0.6, 1.6), 0.2), balken(EICHE, 0))
    sz(ohne(walze((18.6, 4.4, 1.2), 2.0, 1.6, 0.1), walze((18.6, 5.4, 1.2), 1.7, 1.2)), HOLZ_HELL.mit(muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - 1.2, p[..., 0] - 18.6) * 9)) < 0.2, -3, 0)))
    sz(walze((18.6, 6.0, 1.2), 1.6, 0.4, 0.1), HOLZ)
    sz(walze((18.6, 10.0, 1.2), 0.55, 4.0), HOLZ_DUNKEL.mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 5) > 0.2, 1.4, -2.0)))
    sz(kapsel((16.4, 14.6, 1.2), (20.8, 14.6, 1.2), 0.36), HOLZ)
    sz(drehkoerper((14.6, 0, 6.4), [(0, 0), (1.8, 0), (2.0, 0.5), (1.9, 3.6), (1.0, 4.8), (1.2, 5.6), (0, 5.6)], 0.12), ZINN)
    sz(kasten((-1.4, 2.6, 5.0), (2.6, 0.4, 2.0), 0.2), EICHE)
    for k in (-1, 1):
        sz(kapsel((-1.4 + k * 1.9, 2.4, 5.6), (-1.4 + k * 2.4, 0, 6.2), 0.42), EICHE_D)
    sz(huckelig(kasten((-1.4, 3.7, 5.0), (1.6, 0.8, 1.1), 0.3), 0.05, 0.8), stoff("#f4d676", dunkel=0.34, hell=1.0, glanz=0.5))
    # in der Mitte das Fass
    x, z = 7.2, 6.4
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 7)) < 0.10, -2.8, 0.0) + maserung(1.0, 1)(p, n)
    reif = lambda p, n: (np.abs(p[..., 1] - 1.6) < 0.5) | (np.abs(p[..., 1] - 5.6) < 0.45) | (np.abs(p[..., 1] - 9.4) < 0.4)
    sz(drehkoerper((x, 0, z), [(0, 0), (3.7, 0), (3.8, 0.5), (2.7, 10.6), (2.2, 10.6), (2.2, 10.0), (0, 10.0)], 0.12), HOLZ_HELL.mit(muster=dauben, flecken=((reif, GUSS.mit(hell=1.6)),)))
    sz(walze((x, 10.9, z), 2.75, 0.42, 0.15), HOLZ)
    b.grund(sz, je, mitte, neig, raum=((-12, -2.2, -5.2), (28, 26, 14)))
    # der Stampfer (geht im Deckel auf und ab)
    s = Szene()
    s(kapsel((8, -10, 8), (8, 6.4, 8), 0.44), HOLZ)
    s(walze((8, 6.5, 8), 0.95, 0.42, 0.3), HOLZ_DUNKEL)
    s(gedreht(ring((8, 4.4, 8), 0.52, 0.16), (8, 4.4, 8), x=0), MESSING)
    b.stueck("dasher", s, je, neig, (8, 6.5, 8), (80, 560))
    d = Szene()
    d(ohne(walze((8, 0, 8), 2.75, 0.42, 0.15), walze((8, 0, 7), 0.62, 2)), HOLZ)
    b.stueck("lid", schnittszene(d, halbraum((8, 0, 8.0), (0, 0, -1))), je, neig, (8, 0, 8))
    # die Takte: Rahmtropfen in Weiß und Gold, der Zielring
    rahm = stoff("#fdf4e0", dunkel=0.5, hell=1.0, glanz=0.9, kuehl=40)
    for n_, st_ in (("beat", rahm), ("beat_gold", stoff("#f2c24a", dunkel=0.26, hell=1.0, glanz=0.9))):
        q = Szene()
        q(vereint(ei((8, 0.5, 8.5), (1.5, 0.7, 1.4)), kapsel((8, 0.5, 7.6), (8, 0.4, 5.6), 0.86, 0.12)), st_)
        b.stueck(n_, q, 0.074, 88, (8, 0.5, 8.2))
    q = Szene()
    q(ring((8, 0.4, 8), 2.35, 0.36), KUPFER)
    q(ring((8, 0.4, 8), 1.9, 0.12), MESSING)
    b.stueck("target", q, 0.074, 88, (8, 0.4, 8))
    # die Rinne, durch die die Tropfen kommen
    q = Szene()
    q(ohne(kasten((8, 0, 8), (11.6, 0.6, 1.9), 0.5), kapsel((-2.6, 0.75, 8), (18.6, 0.75, 8), 1.15)), EICHE_D.mit(muster=maserung(1.1, 0)))
    b.stueck("track", q, 0.05, 86, (8, 0, 8), (520, 130))
    for i in range(2):
        q = Szene()
        for k in range(7):
            w = math.radians(200 + k * 23)
            r = 1.6 + (k % 3) * 0.5 + i * 0.9
            q(ei((8 + math.cos(w) * r, 8 - math.sin(w) * r, 8), (0.30, 0.38, 0.30)), rahm)
        b.stueck(f"splash_{i}", q, je, 0, (8, 8, 8))


def schnittszene(sz: Szene, mit) -> Szene:
    from dataclasses import replace
    return Szene([replace(t, form=schnitt(t.form, mit)) for t in sz.teile])


# ================================================================== Fischtisch

@spiel("fish_table")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 80, (8, 0, 8)
    schiefer = stoff("#7f8d96", dunkel=0.18, hell=0.96, korn=0.7, zelle=1.6, glanz=0.5, kuehl=250)
    sz = Szene()
    sz(ohne(kasten((8, -0.6, 8), (15.5, 0.6, 7.6), 0.3), kasten((8, 0.1, 8), (14.6, 0.34, 6.7), 0.25)), schiefer.mit(muster=lambda p, n: (rauschen(p, 0.35, 5) - 0.5) * 1.3 - np.clip(1 - np.abs(rauschen(p, 4.0, 9) - 0.5) / 0.05, 0, 1) * 0.9))
    sz(kasten((8, -1.6, 8), (18, 0.6, 9)), EICHE_D.mit(muster=dielen(3.0, 0, 1.0, 0.12)))
    rng = random.Random(9)
    # Wasserperlen, Schuppen, Zitrone, Dill, Salz
    for i in range(46):
        x, z, r = rng.uniform(-6, 22), rng.uniform(1.8, 14.2), rng.uniform(0.1, 0.34)
        sz(ei((x, -0.2, z), (r, r * 0.5, r)), stoff("#cfe4ee", dunkel=0.4, hell=1.0, glanz=1.0, kuehl=230), kontur=False)
    for i in range(18):
        x, z = rng.uniform(-2, 20), rng.uniform(2.2, 13.8)
        sz(gedreht(ei((x, -0.15, z), (0.24, 0.05, 0.2)), (x, 0, z), y=rng.uniform(0, 180)), SILBER.mit(hell=1.0), kontur=False)
    zitronenscheibe(sz, (-4.2, 0.1, 3.8), 1.55, 0.4)
    zitronenscheibe(sz, (-2.6, 0.3, 4.9), 1.55, 0.4, x=12)
    sz(schnitt(ei((-4.6, 0.2, 7.4), (1.7, 1.3, 1.3)), halbraum((0, -0.2, 0), (0, -1, 0))), stoff("#f2cc3a", dunkel=0.26, hell=1.0, glanz=0.6, korn=0.6, zelle=0.3))
    for i in range(4):
        x0, z0 = 18.4 + i * 0.7, 13.4 - i * 0.2
        sz(strang([(x0, 0, z0), (x0 + 0.4, 0.3, z0 - 2.2), (x0 + 1.0, 0.3, z0 - 4.4)], 0.12), KRAUT)
        for k in range(8):
            u = k / 8
            sz(kapsel((x0 + 0.4 * u * 2, 0.25, z0 - 4.4 * u), (x0 + 0.4 * u * 2 + (0.9 if k % 2 else -0.9), 0.3, z0 - 4.4 * u - 0.7), 0.09), KRAUT.mit(hell=0.8))
    sz(ohne(walze((19.4, 0.5, 3.4), 1.9, 0.9, 0.2), walze((19.4, 1.2, 3.4), 1.6, 0.8)), HOLZ)
    sz(huckelig(ei((19.4, 0.8, 3.4), (1.5, 0.4, 1.5)), 0.12, 0.35), SALZ)
    b.grund(sz, je, mitte, neig, raum=((-11, -2.4, -2), (27, 3, 18)))
    # der Fisch: hell gemalt, das Spiel gibt ihm die Farbe seiner Welt; dazu Bauch und Auge in eigenen Farben obenauf
    hell = stoff("#c9ced2", dunkel=0.30, hell=1.0, glanz=0.9, kuehl=230, bunt_dunkel=0.6, dreh_dunkel=4, dreh_hell=2)
    schuppen = lambda p, n: np.where((p[..., 0] > 5.2) & (p[..., 0] < 13.6), np.where(((p[..., 0] * 2.1 + np.floor(p[..., 2] * 2.4) % 2 * 0.5) % 1.0) < 0.16, -1.1, 0.25), 0) + np.clip((p[..., 2] - 8.2) * 0.75, -1.4, 1.6)
    f = Szene()
    koerper = weich(1.1, ei((8.2, 0.7, 8), (5.6, 1.25, 2.35)), ei((3.6, 0.7, 8.05), (2.5, 1.15, 1.75)), ei((12.6, 0.5, 8), (3.0, 0.7, 1.0)))
    f(gedreht(vieleck((16.2, 0.45, 8), [(-1.6, -0.5), (1.9, -2.7), (1.1, 0), (1.9, 2.7), (-1.6, 0.5)], 0.22, 0.2), (16.2, 0.45, 8), x=0), hell.mit(hell=-1.0, muster=lambda p, n: np.sin((p[..., 2] - 8) * 5) * 0.9))
    f(vieleck((8.4, 0.6, 5.7), [(-2.4, 0.9), (-1.2, -1.4), (2.4, -0.3), (3.0, 0.9)], 0.18, 0.2), hell.mit(hell=-1.4, muster=lambda p, n: np.sin(p[..., 0] * 5) * 0.9))
    f(vieleck((9.6, 0.5, 10.4), [(-1.4, -0.8), (0.8, 1.2), (1.8, -0.8)], 0.18, 0.2), hell.mit(hell=-1.0, muster=lambda p, n: np.sin(p[..., 0] * 5) * 0.9))
    f(koerper, hell.mit(muster=schuppen, flecken=((lambda p, n: np.abs(np.hypot(p[..., 0] - 2.6, (p[..., 2] - 8)) - 2.35) < 0.17, hell.mit(hell=-2.6)),)))
    f(gedreht(vieleck((6.2, 1.75, 8.9), [(-0.7, -0.5), (1.9, 0.5), (1.4, 1.3), (-0.5, 0.5)], 0.14, 0.2), (6.2, 1.75, 8.9), y=-12), hell.mit(hell=-1.2, muster=lambda p, n: np.sin((p[..., 2] + p[..., 0] * 0.4) * 6) * 0.9))
    b.stueck("fish", f, je * 0.80, 84, (8, 0.7, 8), (520, 260))
    f = Szene()
    f(kugel((2.5, 1.45, 7.35), 0.52), stoff("#f4f0e4", dunkel=0.4, hell=1.0, glanz=0.9))
    f(kugel((2.46, 1.78, 7.32), 0.30), SCHWARZ)
    b.stueck("eye", f, je * 0.80, 84, (8, 0.7, 8), (520, 260))
    # der Schnitt: ein Tupfer rosa Fleisch (wird entlang der Linie gesetzt), der Strichpunkt der Vorlage, Anfang und Ende
    y, x = np.mgrid[0:16, 0:16].astype(np.float32)
    d = np.hypot(x - 7.5, y - 7.5)
    b.bild("cut", Image.fromarray(np.dstack([np.full((16, 16), 238.0), 128 + 60 * np.clip(1 - d / 5, 0, 1), 112 + 50 * np.clip(1 - d / 5, 0, 1), np.clip((7.2 - d) / 1.4, 0, 1) * 255]).astype(np.uint8), "RGBA"))
    b.bild("dot", Image.fromarray(np.dstack([np.full((12, 12), 255.0), np.full((12, 12), 246.0), np.full((12, 12), 214.0), np.clip((5.2 - np.hypot(x[:12, :12] - 5.5, y[:12, :12] - 5.5)) / 1.4, 0, 1) * 235]).astype(np.uint8), "RGBA"))
    m = Szene()
    m(gedreht(vieleck((8, 0.5, 8), [(-6.2, 0.55), (-5.2, -0.35), (0.4, -0.85), (0.6, 0.75)], 0.10, 0.12), (8, 0.5, 8), y=0), SILBER.mit(hell=0.5, muster=lambda p, n: np.where(p[..., 2] > 8.32, 1.6, 0)))
    m(kapsel((8.8, 0.5, 8.0), (13.2, 0.6, 7.9), 0.62, 0.72), HOLZ_DUNKEL)
    for xx in (9.8, 11.2, 12.6):
        m(kugel((xx, 1.1, 7.95), 0.18), MESSING)
    m = Szene([Teil_(t, 34) for t in m.teile])
    c, s = math.cos(math.radians(34)), math.sin(math.radians(34))
    b.stueck("knife", m, je * 0.9, 84, (8 - 6.2 * c + 0.55 * s, 0.5, 8 + 6.2 * s + 0.55 * c), (640, 420))


# ================================================================== Zuckerbäckertisch

LEBKUCHEN = stoff("#96531f", dunkel=0.16, hell=0.95, korn=0.9, zelle=0.4, kuehl=8)
GUSSWEISS = stoff("#fff8ec", dunkel=0.52, hell=1.0, glanz=0.6, kuehl=40, bunt_dunkel=1.6)
PERLEN = (("cherry", stoff("#d8263a", dunkel=0.18, hell=1.0, glanz=1.0)), ("pistachio", stoff("#6aa63c", dunkel=0.2, hell=1.0, glanz=0.7)), ("almond", stoff("#f0dcb0", dunkel=0.32, hell=1.0, glanz=0.5)),
          ("honey", stoff("#f2a81e", dunkel=0.24, hell=1.0, glanz=1.0)), ("plum", stoff("#7a3a9a", dunkel=0.16, hell=0.98, glanz=1.0)))


@spiel("confectionery")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 80, (8, 0, 8)
    sz = Szene()
    leinen = stoff("#efe6d2", dunkel=0.36, hell=1.0, kuehl=40)
    sz(kasten((8, -0.7, 8), (16, 0.7, 10)), leinen.mit(muster=lambda p, n: (np.sin(p[..., 0] * 9) * np.sin(p[..., 2] * 9)) * 0.35 + (rauschen(p, 3.2, 4) - 0.5) * 1.5, flecken=(
        (lambda p, n: (np.abs(np.abs(p[..., 2] - 8) - 6.3) < 0.22) | (np.abs(np.abs(p[..., 2] - 8) - 5.7) < 0.09), stoff("#b8323a", dunkel=0.22, hell=1.0, muster=lambda p, n: np.sin(p[..., 0] * 9) * 0.5)),)))
    rng = random.Random(12)
    mehlstaub(sz, [(rng.uniform(-5, 21), rng.uniform(1.5, 14.5), rng.uniform(0.25, 0.8)) for _ in range(12)], 0.0)
    # das Blech und das große Lebkuchenherz mit Zuckerguss
    sz(ohne(kasten((8, 0.3, 8), (6.7, 0.42, 5.6), 0.4), kasten((8, 0.75, 8), (6.2, 0.42, 5.1), 0.3)), GUSS.mit(hell=1.6))
    def herz(g, y, dick):
        return weich(0.9, ei((8 - 2.0 * g, y, 6.6), (2.75 * g, dick, 2.7 * g)), ei((8 + 2.0 * g, y, 6.6), (2.75 * g, dick, 2.7 * g)),
                     vieleck((8, y, 8.6), [(-3.9 * g, -1.4 * g), (3.9 * g, -1.4 * g), (0.4 * g, 3.9 * g), (-0.4 * g, 3.9 * g)], dick * 0.7, 0.7))
    sz(huckelig(herz(1.0, 0.95, 0.62), 0.08, 0.5), LEBKUCHEN)
    rand = ohne(schnitt(herz(0.93, 1.45, 0.45), kasten((8, 1.6, 8), (8, 0.34, 8))), herz(0.83, 1.6, 1.4))
    sz(gewellt(rand, (8, 0, 8), 0.10, 34), GUSSWEISS)
    # Schälchen mit Perlen, Honigtopf, Ausstecher
    for i, (x, z) in enumerate(((-3.8, 3.6), (-4.2, 8.0), (-3.6, 12.4), (19.6, 4.0), (19.8, 11.6))):
        sz(drehkoerper((x, 0, z), [(0, 0), (1.2, 0), (2.0, 1.1), (2.05, 1.5), (1.75, 1.5), (1.5, 0.9), (0, 0.9)], 0.08), (TON, HOLZ, ZINN, HOLZ, TON)[i])
        r2 = random.Random(i)
        for k in range(16):
            w, rr = r2.uniform(0, 6.28), 1.25 * math.sqrt(r2.random())
            sz(kugel((x + math.cos(w) * rr, 1.15 + r2.random() * 0.45, z + math.sin(w) * rr), 0.42), PERLEN[i][1])
    sz(ohne(stern_(19.4, 0.5, 8.0, 1.5), stern_(19.4, 0.5, 8.0, 1.24)), KUPFER)
    b.grund(sz, je, mitte, neig, raum=((-9, -1.5, -3), (25, 4, 19)))
    for n_, st_ in PERLEN:
        q = Szene()
        if n_ == "almond":
            q(ei((8, 0.4, 8), (0.62, 0.42, 1.0)), st_)
        elif n_ == "honey":
            q(stern_(8, 0.4, 8, 1.05), st_)
        else:
            q(kugel((8, 0.5, 8), 0.86), st_)
        b.stueck(n_, q, je * 0.86, 78, (8, 0.4, 8))
    # der leere Tupfen (hier fehlt noch etwas) und der Leuchtring
    y, x = np.mgrid[0:56, 0:56].astype(np.float32)
    d = np.hypot(x - 27.5, y - 27.5)
    b.bild("spot", Image.fromarray(np.dstack([np.full((56, 56), 255.0), np.full((56, 56), 244.0), np.full((56, 56), 222.0), (np.clip(1 - np.abs(d - 16) / 1.7, 0, 1) * 0.8 + np.clip(1 - d / 15, 0, 1) * 0.12) * 255]).astype(np.uint8), "RGBA"))
    b.bild("glow", Image.fromarray(np.dstack([np.full((56, 56), 255.0), np.full((56, 56), 232.0), np.full((56, 56), 150.0), np.clip(1 - d / 27, 0, 1) ** 1.5 * 235]).astype(np.uint8), "RGBA"))
    # der Spritzbeutel (Zeiger)
    q = Szene()
    q(kapsel((8.8, 1.0, 8.6), (13.0, 2.0, 12.2), 0.7, 2.1), leinen.mit(muster=lambda p, n: np.sin((p[..., 0] - p[..., 2]) * 4) * 0.7))
    q(kapsel((8.0, 0.8, 8.0), (9.0, 1.0, 8.8), 0.22, 0.72), ZINN)
    q(weich(0.4, ei((14.0, 2.2, 13.0), (1.0, 0.9, 1.0)), ei((14.9, 2.4, 13.9), (1.3, 0.7, 0.9))), leinen.mit(hell=-0.6))
    b.stueck("bag", q, je * 0.9, 78, (8, 0.8, 8), (420, 420))


def stern_(x, y, z, r, h=0.4):
    p = []
    for k in range(10):
        w, rr = math.radians(-90 + k * 36), r if k % 2 == 0 else r * 0.5
        p.append((math.cos(w) * rr, math.sin(w) * rr))
    return vieleck((x, y, z), p, h, 0.12)


# ================================================================== Kühlfass

@spiel("cooling_barrel")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.056, 6, (8, 6.6, 8)
    sz = Szene()
    # der Eiskeller: Bruchsteinwand mit Reif, links Eisblöcke im Stroh, rechts der Salzsack
    m = mauer(STEIN, 2.4, 4.4, 0.2, saat=0.2)
    reif_ = lambda p, n, f=m.muster: f(p, n) + (rauschen(p, 0.5, 4) - 0.5) * 1.6 + np.clip((p[..., 1] - 9.5) * 0.35, 0, 2.2)
    sz(kasten((8, 9, -4), (20, 14, 1.0)), m.mit(muster=reif_, leiter=stoff("#7b8792", dunkel=0.16, hell=1.0, kuehl=250).leiter))
    sz(kasten((8, -1.0, 6), (20, 1.0, 12)), STEIN_D.mit(hell=0.4, korn=1.4, zelle=0.8))
    for x, y, z, w, g in ((-3.6, 1.9, 3.4, 12, 1.9), (0.0, 1.7, 4.6, -10, 1.7), (-2.0, 5.3, 3.4, 26, 1.6)):
        sz(gedreht(kasten((x, y, z), (g, g, g * 0.9), 0.35), (x, y, z), y=w), EIS.mit(muster=lambda p, n: (rauschen(p, 1.0, 5) - 0.5) * 2.2))
    rng = random.Random(4)
    for i in range(46):
        x, z = rng.uniform(-6.4, 2.2), rng.uniform(4.0, 9.0)
        sz(gedreht(kapsel((x - 0.9, 0.2 + rng.random() * 0.5, z), (x + 0.9, 0.3 + rng.random() * 0.5, z), 0.09), (x, 0.3, z), y=rng.uniform(-40, 40)), STROH, kontur=False)
    beutel(sz, SALZ, (18.6, 0, 4.4), 3.2, 5.0)
    sz.gefaess = None
    # das Fass im Schnitt: vorn offen, damit man hineinsieht
    x, z = 8.0, 5.4
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 8)) < 0.10, -2.8, 0.0) + maserung(1.0, 1)(p, n)
    reif = lambda p, n: (np.abs(p[..., 1] - 1.6) < 0.45) | (np.abs(p[..., 1] - 10.8) < 0.45)
    fass = ohne(drehkoerper((x, 0, z), [(0, 0), (5.0, 0), (5.7, 3.2), (5.8, 6.2), (5.4, 12.4), (0, 12.4)], 0.1), kasten((x, 7.4, z + 4), (4.55, 6.4, 7)))
    sz(fass, EICHE.mit(muster=dauben, flecken=((reif, GUSS.mit(hell=1.4)),)))
    b.grund(sz, je, mitte, neig, raum=((-12, -2.2, -5.2), (28, 24, 13)))
    # die Lagen: Eisbrocken und Salz als Bänder (werden bis zur Höhe gezeigt), darüber die Zinnkanne
    e = Szene()
    for i in range(170):
        ex, ey = rng.uniform(-2, 18), rng.uniform(0, 14)
        g = rng.uniform(0.45, 0.95)
        e(gedreht(kasten((ex, ey, 8 + rng.uniform(-0.4, 0.4)), (g, g * 0.8, g * 0.8), 0.22), (ex, ey, 8), x=rng.uniform(0, 90), y=rng.uniform(0, 90), z=rng.uniform(0, 90)), EIS.mit(hell=rng.uniform(-1.4, 0.8)))
    e(kasten((8, 7, 6.6), (12, 9, 0.5)), stoff("#7fb2cc", dunkel=0.2, hell=0.98))
    im = male(e, 164, 226, je, (8, 6.6, 8), 0, umriss=False, raum=((-3, -2, 5.6), (19, 16, 10)))
    b.bild("ice", im)
    s = Szene()
    s(kasten((8, 7, 7.5), (12, 9, 0.6)), stoff("#f4eee6", dunkel=0.44, hell=1.0, kuehl=300, korn=2.6, zelle=0.22, bunt_dunkel=2.0))
    im = male(s, 164, 226, je, (8, 6.6, 8), 0, umriss=False)
    b.bild("salt", im)
    k = Szene()
    k(drehkoerper((8, 0, 8), [(0, 0), (1.9, 0), (2.0, 0.3), (1.9, 8.6), (2.1, 9.0), (0, 9.2)], 0.12), ZINN)
    k(drehkoerper((8, 9.0, 8), [(0, 0), (2.25, 0), (2.25, 0.7), (0.7, 1.1), (0.7, 1.6), (0, 1.7)], 0.12), ZINN.mit(hell=0.8))
    b.stueck("can", k, je, neig, (8, 0, 8), (160, 460))
    frost = Szene()
    frost(huckelig(drehkoerper((8, 0.3, 8), [(0, 0), (2.02, 0), (1.96, 8.0), (0, 8.0)], 0.1), 0.05, 0.5), stoff("#eef8fd", dunkel=0.6, hell=1.0, glanz=0.4, kuehl=230, korn=2.0, zelle=0.35))
    b.stueck("frost", frost, je, neig, (8, 0, 8), (160, 460), umriss=False)
    # zwei Schaufeln (Eis, Salz)
    for n_, st_ in (("scoop_ice", EIS), ("scoop_salt", SALZ)):
        q = Szene()
        q(gedreht(ohne(kapsel((6.0, 8, 8), (9.4, 8, 8), 1.7), kasten((8, 9.6, 8), (6, 1.5, 6))), (8, 8, 8), z=0), KUPFER)
        q(kapsel((10.8, 8.2, 8), (15.0, 8.8, 8), 0.42, 0.5), HOLZ_DUNKEL)
        r2 = random.Random(3)
        for i in range(14):
            ex, ez = r2.uniform(4.9, 10.0), r2.uniform(7.0, 9.0)
            g = 0.62 if n_ == "scoop_ice" else 0.3
            q(gedreht(kasten((ex, 8.2 + r2.random() * 0.5, ez), (g, g * 0.8, g * 0.8), 0.15), (ex, 8.3, ez), x=r2.uniform(0, 90), z=r2.uniform(0, 90)), st_)
        if n_ == "scoop_salt":
            q(huckelig(ei((7.6, 8.1, 8), (2.7, 0.7, 1.3)), 0.12, 0.3), SALZ)
        q = Szene([replace_dreh(t, 24) for t in q.teile])
        b.stueck(n_, q, je, 14, (4.4, 6.9, 8), (420, 260))
    q = Szene()
    q(gedreht(kasten((8, 8, 8), (0.55, 0.45, 0.5), 0.15), (8, 8, 8), x=30, y=20, z=15), EIS)
    b.stueck("bit_ice", q, je, 10, (8, 8, 8))
    q = Szene()
    q(kugel((8, 8, 8), 0.2), SALZ)
    b.stueck("bit_salt", q, je, 10, (8, 8, 8))


def replace_dreh(t, winkel):
    from dataclasses import replace
    return replace(t, form=gedreht(t.form, (8, 8, 8), z=winkel))


# ================================================================== Saftpresse

@spiel("juice_press")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.058, 34, (8, 5.0, 8)
    sz = Szene()
    # Kelterhaus: Bohlenwand, Steinboden; quer die Rutsche von links in den Korb rechts
    sz(kasten((8, 9, -7), (22, 16, 1.0)), EICHE_D.mit(muster=dielen(3.0, 1, 1.0, 0.12), hell=-0.6))
    pflaster = lambda p, n: np.where((((p[..., 0] + 60 + np.floor((p[..., 2] + 60) / 3.0) % 2 * 1.9) % 3.8) < 0.2) | (((p[..., 2] + 60) % 3.0) < 0.2), -3.0, 0) + (rauschen(p, 2.2, 5) - 0.5) * 2 + (rauschen(p, 0.4, 5) - 0.5)
    sz(kasten((8, -1, 6), (22, 1.0, 14)), STEIN_D.mit(muster=pflaster, hell=0.4))
    y0 = 4.2
    sz(ohne(kasten((3.4, y0, 7.0), (13.0, 1.1, 2.6), 0.2), kasten((3.4, y0 + 0.9, 7.0), (13.6, 1.1, 2.1), 0.2)), EICHE.mit(muster=lambda p, n: maserung(1.0, 0)(p, n) + np.where(np.abs((p[..., 0] + 40) % 5.2) < 0.12, -2.6, 0)))
    for x in (-6.4, 2.0, 10.4):
        for z in (4.8, 9.2):
            sz(kasten((x, 1.6, z), (0.6, 1.9, 0.6), 0.12), balken(EICHE_D))
    # der Korb der Presse, das Gestell und der Krug darunter
    x, z = 19.0, 6.6
    for k in (-1, 1):
        sz(kasten((x + k * 5.0, 6.4, z), (0.8, 7.6, 1.0), 0.15), balken(EICHE_D))
    sz(kasten((x, 1.6, z), (5.6, 0.7, 4.2), 0.2), balken(EICHE, 0))
    sz(ohne(walze((x, 4.6, z), 4.0, 2.5, 0.1), walze((x, 5.6, z), 3.5, 2.4)), HOLZ_HELL.mit(muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 10)) < 0.2, -4, 0), flecken=((lambda p, n: (np.abs(p[..., 1] - 3.0) < 0.35) | (np.abs(p[..., 1] - 6.4) < 0.35), GUSS.mit(hell=1.4)),)))
    rng = random.Random(6)
    for i in range(22):
        w, rr = rng.uniform(0, 6.28), 3.0 * math.sqrt(rng.random())
        sz(kugel((x + math.cos(w) * rr, 5.6 + rng.random() * 0.8, z + math.sin(w) * rr), 0.95), (APFEL, stoff("#c8b03a", dunkel=0.2, hell=1.0, glanz=0.7), stoff("#8a2c50", dunkel=0.16, hell=0.98, glanz=0.8))[i % 3])
    # links ein Korb Äpfel vor der Rutsche, vorn Kisten
    for i in range(3):
        kx = -5.4 + i * 5.6
        sz(ohne(kasten((kx, 1.4, 14.2), (2.4, 1.5, 1.9), 0.1), kasten((kx, 2.4, 14.2), (2.1, 1.6, 1.6))), EICHE.mit(muster=lambda p, n: np.where(np.abs((p[..., 1] + 0.3) % 1.1) < 0.14, -3, 0) + maserung(1.0, 0)(p, n)))
        for k in range(9):
            sz(kugel((kx - 1.4 + (k % 3) * 1.4, 2.2 + rng.random() * 0.4, 13.1 + (k // 3) * 1.1), 0.86), (APFEL, stoff("#b8c03c", dunkel=0.2, hell=1.0, glanz=0.7), stoff("#7a2a52", dunkel=0.16, hell=0.98, glanz=0.8))[i])
    b.grund(sz, je, mitte, neig, raum=((-13, -2.2, -8.2), (29, 25, 18)))
    # die Früchte und was nicht hineingehört
    st_ = {"apple": None, "pear": stoff("#c2c23c", dunkel=0.2, hell=1.0, glanz=0.6, korn=0.6, zelle=0.3), "bad": stoff("#7a5a34", dunkel=0.12, hell=0.85, korn=1.4, zelle=0.5, glanz=0.3)}
    q = Szene()
    aepfelchen(q, (8, 1.9, 8), 1.9) if False else (q(ohne(ei((8, 1.8, 8), (1.95, 1.8, 1.95)), kugel((8, 3.9, 8), 0.75)), APFEL), q(kapsel((8, 3.2, 8), (8.3, 4.4, 8), 0.16), HOLZ_DUNKEL), blatt(q, (9.1, 4.0, 8), 1.7, 0.8, dreh=10))
    b.stueck("apple", q, je, neig, (8, 1.8, 8))
    q = Szene()
    q(weich(0.9, ei((8, 1.6, 8), (1.8, 1.65, 1.8)), ei((8, 3.3, 8), (1.05, 1.3, 1.05))), st_["pear"].mit(flecken=((lambda p, n: (n[..., 0] > 0.35) & (p[..., 1] < 2.6), stoff("#d88a3c", dunkel=0.2, hell=1.0, glanz=0.6)),)))
    q(kapsel((8, 4.4, 8), (8.4, 5.4, 8), 0.16), HOLZ_DUNKEL)
    b.stueck("pear", q, je, neig, (8, 1.8, 8))
    q = Szene()
    trauben(q, (8, 0.4, 8), 13, 0.82, None, 3, 1.9)
    b.stueck("grapes", q, je, neig, (8, 1.4, 8))
    q = Szene()
    for i, (bx, bz) in enumerate(((7.1, 8.2), (8.9, 7.7), (8.1, 9.0), (8.0, 7.0), (7.9, 8.0))):
        himbeere(q, (bx, 0.4 + (1.0 if i == 4 else 0), bz), 1.0, stoff(("#c42a44", "#4a2a72", "#c42a44", "#4a2a72", "#d83a50")[i], dunkel=0.16, hell=1.0, glanz=0.7))
    b.stueck("berries", q, je, neig, (8, 1.0, 8))
    q = Szene()
    q(ohne(ei((8, 1.7, 8), (1.95, 1.65, 1.9)), kugel((8, 3.7, 8), 0.8)), st_["bad"].mit(flecken=((lambda p, n: rauschen(p, 1.1, 5) > 0.62, stoff("#4a3420", dunkel=0.08, hell=0.7)),)))
    q(kapsel((8, 3.0, 8), (7.7, 4.0, 8), 0.16), HOLZ_DUNKEL)
    q(strang([(9.2, 2.6, 9.2), (9.9, 3.4, 9.6), (9.7, 4.2, 9.8), (10.5, 4.6, 9.9)], 0.34, 0.3), stoff("#b6d46a", dunkel=0.26, hell=1.0, glanz=0.6))
    q(kugel((10.6, 4.7, 10.0), 0.42), stoff("#8ab04a", dunkel=0.22, hell=1.0, glanz=0.6))
    b.stueck("rotten", q, je, neig, (8, 1.8, 8))
    q = Szene()
    blatt(q, (8, 0.8, 8), 4.4, 2.0, dreh=24, s=stoff("#9a7a2e", dunkel=0.18, hell=0.98, korn=1.0, zelle=0.5))
    blatt(q, (8.8, 1.3, 8.8), 3.6, 1.7, dreh=-30, s=stoff("#b85a24", dunkel=0.18, hell=0.98, korn=1.0, zelle=0.5))
    b.stueck("leaf", q, je, neig, (8, 0.9, 8))
    q = Szene()
    q(strang([(5.4, 0.8, 8.6), (7.6, 1.2, 8.0), (10.8, 0.9, 7.4)], 0.42, 0.24), HOLZ_DUNKEL)
    q(kapsel((7.4, 1.1, 8.0), (8.4, 2.4, 6.6), 0.26, 0.14), HOLZ_DUNKEL)
    q(kapsel((8.8, 1.1, 7.8), (9.8, 1.6, 9.4), 0.24, 0.14), HOLZ_DUNKEL)
    b.stueck("twig", q, je, neig, (8, 1.0, 8))
    q = Szene()
    q(huckelig(ei((8, 1.1, 8), (1.9, 1.15, 1.6)), 0.2, 0.9, 4), STEIN.mit(korn=1.6, zelle=0.4))
    b.stueck("stone", q, je, neig, (8, 1.1, 8))
    # Schraube mit Balken und Druckplatte (senkt sich am Ende), Saftstrahl und Tropfen
    q = Szene()
    q(walze((8, 0, 8), 3.35, 0.6, 0.12), HOLZ_HELL.mit(muster=dielen(2.0, 0, 1.0, 0.12)))
    q(walze((8, 6, 8), 0.8, 6.0), HOLZ_DUNKEL.mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 4.2 + np.arctan2(p[..., 2] - 8, p[..., 0] - 8)) > 0.2, 1.4, -2.4)))
    q(kapsel((2.6, 12.2, 8), (13.4, 12.2, 8), 0.55), HOLZ)
    b.stueck("screw", q, je, neig, (8, 0, 8), (300, 420))
    for n_, f_ in (("drop", "#ffffff"),):
        y, x_ = np.mgrid[0:20, 0:14].astype(np.float32)
        d = np.where(y < 9, np.abs(x_ - 6.5) / np.maximum(0.6 + y * 0.52, 0.1), np.hypot(x_ - 6.5, y - 12) / 6.0)
        b.bild(n_, Image.fromarray(np.dstack([np.full((20, 14), 235.0 + 20 * 0)] * 3 + [np.clip((1.06 - d) * 6, 0, 1) * 255]).astype(np.uint8), "RGBA"))


# ================================================================== Kräutertisch

KRAEUTER = (("mint", "#4aa65a", "breit"), ("lavender", "#8a62c8", "aehre"), ("sage", "#8fa68a", "breit"), ("chamomile", "#f4f0e0", "bluete"), ("rosemary", "#2f6a48", "nadel"), ("rosehip", "#d23a30", "frucht"))


def bund(sz: Szene, m, farbe: str, art: str, gross: float = 1.0, saat: int = 1) -> None:
    """Ein Kräuterbund, kopfüber aufgehängt: oben die Stiele mit Schnur, unten Blätter, Blüten oder Früchte."""
    rng = random.Random(saat)
    x, y, z = m
    stiel = stoff("#6f7f3c" if art != "nadel" else "#6a5a34", dunkel=0.18, hell=0.95)
    laub = stoff(farbe if art in ("breit", "nadel") else "#6a9a4a", dunkel=0.2, hell=1.0, glanz=0.25)
    kopf = stoff(farbe, dunkel=0.24 if art != "bluete" else 0.5, hell=1.0, glanz=0.7 if art == "frucht" else 0.2)
    for i in range(9):
        w = (i - 4) * 0.11 + rng.uniform(-0.04, 0.04)
        l = gross * rng.uniform(5.4, 7.4)
        dx, dz = math.sin(w) * l, rng.uniform(-0.9, 0.9) * gross
        ende = (x + dx, y - math.cos(w) * l, z + dz)
        sz(kapsel((x + dx * 0.02, y + 1.3 * gross, z), ende, 0.13 * gross), stiel)
        for k in range(7):
            u = 0.38 + k * 0.10
            px, py, pz = x + dx * u, y - math.cos(w) * l * u, z + dz * u
            for s in (-1, 1):
                if art == "breit":
                    sz(gedreht(ei((px + s * 0.62 * gross, py - 0.2, pz), (0.72 * gross, 0.36 * gross, 0.16)), (px, py, pz), z=s * -32), laub.mit(hell=rng.uniform(-1.0, 1.0)))
                elif art == "nadel":
                    sz(kapsel((px, py, pz), (px + s * 0.75 * gross, py - 0.55 * gross, pz + rng.uniform(-0.2, 0.2)), 0.12 * gross), laub.mit(hell=rng.uniform(-1.0, 1.2)))
                elif k < 4:
                    sz(gedreht(ei((px + s * 0.5 * gross, py - 0.2, pz), (0.55 * gross, 0.18 * gross, 0.12)), (px, py, pz), z=s * -34), laub.mit(hell=rng.uniform(-1.0, 0.6)))
            if art == "aehre" and k >= 3:
                sz(kugel((px + rng.uniform(-0.2, 0.2), py - 0.3, pz + 0.3), 0.36 * gross), kopf.mit(hell=rng.uniform(-1.2, 1.2)))
        if art == "aehre":
            for k in range(6):
                sz(kugel((ende[0] + rng.uniform(-0.22, 0.22), ende[1] + 0.5 - k * 0.3 * gross, ende[2] + 0.3), 0.36 * gross), kopf.mit(hell=rng.uniform(-1.2, 1.2)))
        elif art == "bluete":
            for k in range(7):
                a = k / 7 * math.tau
                sz(ei((ende[0] + math.cos(a) * 0.55 * gross, ende[1] + math.sin(a) * 0.55 * gross, ende[2] + 0.5), (0.34 * gross, 0.34 * gross, 0.12)), kopf)
            sz(kugel((ende[0], ende[1], ende[2] + 0.62), 0.36 * gross), stoff("#f0b41e", dunkel=0.26, hell=1.0))
        elif art == "frucht":
            for k in range(2):
                sz(ei((ende[0] + rng.uniform(-0.5, 0.5), ende[1] + k * 1.5 * gross, ende[2] + 0.4), (0.52 * gross, 0.7 * gross, 0.52 * gross)), kopf)
    sz(vereint(ring((x, y + 0.2 * gross, z), 0.42 * gross, 0.2 * gross, 1.6), kasten((x, y + 0.2 * gross, z), (0.4 * gross, 0.24 * gross, 0.4 * gross), 0.1)), LEINEN)


@spiel("herb_table")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.060, 12, (8, 7.0, 8)
    sz = Szene()
    # die Kräuterkammer: warme Bohlenwand, oben die Stange mit Haken, unten das Bord mit Kupferkessel über der Glut
    sz(kasten((8, 9, -4), (22, 14, 1.0)), EICHE.mit(muster=lambda p, n: dielen(3.2, 0, 1.0, 0.12)(p, n) - np.clip(np.abs(p[..., 0] - 8) * 0.12 - 0.7, 0, 1.8), hell=-1.0))
    sz(kapsel((-9.6, 14.6, 1.0), (25.6, 14.6, 1.0), 0.5), balken(EICHE_D, 0))
    for x in (-8.2, 24.2):
        sz(kapsel((x, 14.6, 1.0), (x, 14.9, -3.2), 0.42), GUSS.mit(hell=1.0))
    sz(kasten((8, -0.2, 4), (22, 0.7, 7), 0.15), EICHE.mit(muster=dielen(3.0, 1, 1.0, 0.12)))
    sz(kasten((8, -4.0, 10.6), (22, 3.4, 0.4)), EICHE_D.mit(muster=dielen(4.2, 0, 1.0, 0.12)))
    # Kohlenbecken und Kupferkessel in der Mitte
    x, z = 8.0, 5.2
    sz(ohne(drehkoerper((x, 0.5, z), [(0, 0), (1.6, 0), (3.0, 1.4), (3.3, 2.2), (0, 2.2)], 0.1), walze((x, 2.6, z), 2.8, 0.9)), GUSS.mit(hell=0.8))
    kohlen(sz, 24, x - 2.2, x + 2.2, z - 1.4, z + 2.2, 2.0, 5, 0.4, 0.7, 0.8)
    sz(ohne(drehkoerper((x, 3.0, z), [(0, 0), (2.0, 0), (3.4, 1.5), (3.6, 3.0), (3.2, 4.0), (3.5, 4.4), (0, 4.4)], 0.12), walze((x, 7.4, z), 2.9, 1.1)), KUPFER)
    sz(walze((x, 6.5, z), 2.95, 0.2), stoff("#7a2038", dunkel=0.14, hell=0.95, glanz=0.9))
    # Krüge und Gläser auf dem Bord
    sz(drehkoerper((-4.4, 0.5, 4.4), [(0, 0), (1.5, 0), (2.1, 1.9), (1.2, 4.2), (1.6, 5.0), (0, 5.0)], 0.12), TON)
    sz(drehkoerper((-0.4, 0.5, 5.4), [(0, 0), (1.3, 0), (1.35, 2.4), (0, 2.5)], 0.12), ZINN)
    for i, (gx, c) in enumerate(((15.8, "#c8a83a"), (18.6, "#8a5a34"), (21.4, "#a43a30"))):
        sz(walze((gx, 2.2, 4.6), 1.15, 1.7, 0.3), stoff(c, dunkel=0.2, hell=1.0, glanz=0.9, korn=1.8, zelle=0.4))
        sz(walze((gx, 4.2, 4.6), 0.95, 0.42, 0.12), stoff("#b98a55", dunkel=0.24, hell=0.92, korn=0.8, zelle=0.5))
    b.grund(sz, je, mitte, neig, raum=((-13, -7.6, -5.2), (29, 22, 12)), schein=(((8, 2.4, 6), (255, 140, 60), 3.6, 0.5),))
    for i, (n_, farbe, art) in enumerate(KRAEUTER):
        q = Szene()
        bund(q, (8, 12, 8), farbe, art, 1.0, i + 3)
        b.stueck(n_, q, je * 1.22, neig, (8, 13.2, 8), (190, 330), raum=((2, 2, 4), (14, 15, 12)))
        # ein einzelner Zweig: für den Zettel und zum Hineinwerfen
        q = Szene()
        zweig(q, farbe, art)
        b.stueck(n_ + "_sprig", q, 0.105, 8, (8, 8, 8))


def zweig(sz: Szene, farbe: str, art: str) -> None:
    laub = stoff(farbe if art in ("breit", "nadel") else "#6a9a4a", dunkel=0.2, hell=1.0, glanz=0.25)
    kopf = stoff(farbe, dunkel=0.24 if art != "bluete" else 0.5, hell=1.0, glanz=0.7 if art == "frucht" else 0.2)
    sz(strang([(7.4, 4.8, 8), (7.9, 7.4, 8), (8.2, 10.6, 8)], 0.16), stoff("#6f7f3c", dunkel=0.18, hell=0.95))
    if art == "breit":
        for k in range(4):
            for s in (-1, 1):
                sz(gedreht(ei((7.8 + s * 1.0, 6.0 + k * 1.35, 8), (1.0 - k * 0.12, 0.55 - k * 0.05, 0.2)), (7.8, 6.0 + k * 1.35, 8), z=s * 28), laub.mit(hell=(k % 2) * 0.8 - 0.4))
        sz(ei((8.2, 11.2, 8), (0.42, 0.8, 0.2)), laub)
    elif art == "nadel":
        for k in range(9):
            for s in (-1, 1):
                y = 5.4 + k * 0.66
                sz(kapsel((7.6 + k * 0.07, y, 8), (7.6 + k * 0.07 + s * 1.3, y + 0.9, 8), 0.17), laub.mit(hell=(k % 3) * 0.6 - 0.6))
    elif art == "aehre":
        for k in range(8):
            for s in (-1, 1):
                sz(kugel((8.0 + k * 0.03 + s * 0.38, 7.4 + k * 0.52, 8.1), 0.46 - k * 0.025), kopf.mit(hell=((k + s) % 3) * 0.7 - 0.6))
        for s in (-1, 1):
            sz(gedreht(ei((7.7 + s * 0.8, 5.9, 8), (0.9, 0.24, 0.15)), (7.7, 5.9, 8), z=s * 40), laub)
    elif art == "bluete":
        for k in range(9):
            a = k / 9 * math.tau
            sz(gedreht(ei((8.2 + 1.35, 10.2, 8), (0.85, 0.42, 0.14)), (8.2, 10.2, 8), z=math.degrees(a)), kopf)
        sz(kugel((8.2, 10.2, 8.2), 0.75), stoff("#f0b41e", dunkel=0.26, hell=1.0))
        for s in (-1, 1):
            sz(gedreht(ei((7.7 + s * 0.9, 6.6, 8), (0.95, 0.24, 0.15)), (7.7, 6.6, 8), z=s * 40), laub)
    else:
        for dx, dy in ((-0.9, 9.0), (1.0, 9.8), (0.2, 11.0)):
            sz(ei((8.1 + dx, dy, 8.2), (0.72, 0.95, 0.72)), kopf)
            sz(kugel((8.1 + dx, dy - 0.95, 8.3), 0.2), SCHWARZ)
        for s in (-1, 1):
            sz(gedreht(ei((7.7 + s * 0.9, 6.6, 8), (0.95, 0.4, 0.15)), (7.7, 6.6, 8), z=s * 34), laub)


# ================================================================== die vier alten Spiele in neuem Gewand

@spiel("stir")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 78, (8, 0, 8)
    sz = Szene()
    # die Herdplatte aus Eisen mit Ringen, ringsum Ziegel; links ein Brett mit Gemüse, rechts Salz und Pfeffer
    platte = lambda p, n: (rauschen(p, 0.5, 4) - 0.5) * 1.2 + (rauschen(p, 2.6, 7) - 0.5) * 1.8 - np.where(np.abs(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 7.1) < 0.12, 2.6, 0)
    sz(kasten((8, -0.8, 8), (9.4, 0.8, 9), 0.2), GUSS.mit(hell=0.5, muster=platte))
    for x0 in (-6.0, 22.0):
        for i in range(6):
            for j in range(2):
                sz(huckelig(kasten((x0 - 2.3 + j * 4.6 + (i % 2) * 1.1 - 0.5, -0.7, 0.2 + i * 3.1), (2.1, 0.8, 1.36), 0.25), 0.1, 0.8, i * 2 + j), ZIEGEL.mit(hell=random.Random(i * 7 + j + int(x0)).uniform(-1.6, 0.4), korn=1.3, zelle=0.4))
    for x in (-1.5, 17.5):
        sz(kasten((x, 0.0, 8), (0.32, 0.4, 9), 0.1), MESSING)
    y = 0.2
    sz(kasten((-4.6, 0.4, 7.4), (2.7, 0.35, 4.6), 0.4), HOLZ.mit(muster=maserung(1.0, 2)))
    for i, z in enumerate((5.0, 6.7)):
        sz(kapsel((-6.2, 1.5, z + 0.3), (-3.0, 1.4, z), 0.78, 0.4), KAROTTE)
        for k in range(3):
            sz(kapsel((-6.6, 1.5, z + 0.3), (-7.9, 1.9, z - 0.5 + k * 0.8), 0.2), KRAUT)
    sz(ei((-4.6, 1.7, 9.6), (1.3, 1.15, 1.25)), ZWIEBEL)
    for k, (dx, dz) in enumerate(((0, 0), (1.0, 0.4), (0.4, 1.0))):
        sz(ei((-3.2 + dx * 0.9, 1.3, 10.9 + dz * 0.7), (0.6, 0.6, 0.62)), stoff("#efe8da", dunkel=0.36, hell=1.0, kuehl=310))
    for x, z, s_ in ((20.6, 4.4, SALZ), (20.9, 8.6, stoff("#4a3a30", dunkel=0.1, hell=0.8, korn=2.2, zelle=0.3)), (20.4, 12.4, stoff("#b8402a", dunkel=0.18, hell=1.0, korn=1.6, zelle=0.3))):
        sz(drehkoerper((x, 0, z), [(0, 0), (1.1, 0), (1.75, 0.9), (1.8, 1.3), (1.5, 1.3), (1.3, 0.8), (0, 0.8)], 0.08), HOLZ)
        sz(huckelig(ei((x, 0.9, z), (1.35, 0.42, 1.35)), 0.1, 0.3), s_)
    b.grund(sz, je, mitte, neig, raum=((-9, -1.8, -4), (25, 5, 20)))
    # der Kupfertopf von oben: Rand, Innenwand, zwei Henkel
    q = Szene()
    q(ohne(walze((8, 1.4, 8), 5.55, 1.6, 0.25), walze((8, 1.8, 8), 4.95, 3)), KUPFER)
    q(ohne(walze((8, 0.8, 8), 5.0, 1.2), walze((8, 1.0, 8), 4.78, 3)), ZINN.mit(hell=-0.8))
    for k in (-1, 1):
        q(gedreht(ring((8 + k * 6.0, 2.4, 8), 1.15, 0.3), (8 + k * 6.0, 2.4, 8), z=k * 8), MESSING)
        for d in (-0.95, 0.95):
            q(kugel((8 + k * 5.6, 2.4, 8 + d), 0.34), MESSING.mit(hell=1.0))
    b.stueck("pot", q, je, 88, (8, 1.4, 8), (320, 260))
    grau = stoff("#d8d8d8", dunkel=0.45, hell=1.0, glanz=0.9, kuehl=0, dreh_dunkel=0, dreh_hell=0, bunt_dunkel=0, bunt_hell=0)
    q = Szene()
    q(walze((8, 0, 8), 4.95, 0.3), grau.mit(muster=lambda p, n: (rauschen(p, 1.4, 5) - 0.5) * 2.0 + (rauschen(p, 0.4, 9) - 0.5) * 0.9 - np.clip(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 3.9, 0, 2) * 2.4))
    b.stueck("soup", q, je, 90, (8, 0, 8), umriss=False)
    from kochbuch import wolken
    n = 200
    y, x = np.mgrid[0:n, 0:n].astype(np.float32)
    r, w = np.hypot(x - n / 2 + 0.5, y - n / 2 + 0.5) / (n / 2), np.arctan2(y - n / 2 + 0.5, x - n / 2 + 0.5)
    arm = np.clip(1 - np.abs(((w / math.tau * 3 + r * 1.5 + wolken(n, n, 40, 3) * 0.35) % 1.0) - 0.5) / 0.16, 0, 1)
    a = arm * np.clip((0.94 - r) * 5, 0, 1) * np.clip(r * 3.0, 0, 1)
    b.bild("swirl", Image.fromarray(np.dstack([np.full((n, n), 255.0)] * 3 + [a * 120]).astype(np.uint8), "RGBA"))
    # der Kochlöffel (Anfasspunkt: die Kelle), der Punkt, dem er folgt
    q = Szene()
    q(ohne(ei((8, 0.8, 8), (1.55, 0.7, 1.9)), ei((8, 1.35, 8), (1.15, 0.62, 1.45))), HOLZ_HELL)
    q(kapsel((8, 1.0, 6.3), (8, 1.6, -4.0), 0.36, 0.48), HOLZ_HELL)
    b.stueck("spoon", Szene([Teil_(t_, -38) for t_ in q.teile]), je, 80, (8, 0.8, 8), (420, 460))
    for name_, c in (("mark", (255, 250, 226)), ("mark_gold", (255, 206, 84))):
        y, x = np.mgrid[0:44, 0:44].astype(np.float32)
        d = np.hypot(x - 21.5, y - 21.5)
        a = np.clip(1 - d / 21, 0, 1) ** 1.6 * 0.75 + np.clip((8.5 - d) / 1.5, 0, 1) * 0.6 + np.clip(1 - np.abs(d - 12) / 1.5, 0, 1) * 0.55
        b.bild(name_, Image.fromarray(np.dstack([np.full((44, 44), float(v)) for v in c] + [np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA"))


@spiel("heat")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 8, (8, 7.0, 8)
    sz = Szene()
    # die Ofenwand aus Ziegeln mit dem gemauerten Bogen; Mitte des Mauls auf der Bühne bei (118, 92)
    mx, my = 8 + (118 - 142) * 2 * je, 7.0 - (92 - 75) * 2 * je
    maul = vereint(kasten((mx, my - 1.4, 8), (5.4, 2.6, 9)), schnitt(gedreht(walze((mx, my + 0.8, 8), 5.4, 9), (mx, my + 0.8, 8), x=90), halbraum((8, my + 0.4, 8), (0, -1, 0))))
    m = mauer(ZIEGEL, 1.7, 3.9, 0.16)
    sz(ohne(kasten((8, 7, 5.4), (17, 10, 2.6)), maul), m.mit(korn=0))
    steine_ = 13
    for i in range(steine_):
        w = math.pi * (i + 0.5) / steine_
        cx, cy = mx + math.cos(w) * 6.35, my + 0.8 + math.sin(w) * 6.35
        sz(gedreht(kasten((cx, cy, 8.1), (0.95, 0.66, 0.5), 0.16), (cx, cy, 8.1), z=math.degrees(w)), stoff("#b9a684", dunkel=0.2, hell=0.98, korn=1.2, zelle=0.4, kuehl=30).mit(hell=((i * 7) % 5) * 0.3 - 0.8))
    for k in (-1, 1):
        for j in range(3):
            sz(kasten((mx + k * 6.35, my + 0.1 - j * 1.42, 8.1), (0.95, 0.64, 0.5), 0.16), stoff("#b9a684", dunkel=0.2, hell=0.98, korn=1.2, zelle=0.4, kuehl=30).mit(hell=((j * 3 + k) % 4) * 0.4 - 0.9))
    # innen: rußige Wände, Boden aus Platten, die Glut
    sz(kasten((mx, my, -3.4), (7, 7, 0.6)), mauer(ZIEGEL, 1.7, 3.9, 0.16).mit(hell=-3.4))
    sz(kasten((mx, my - 4.6, 2), (6.4, 0.7, 7)), STEIN_D.mit(hell=-0.6, korn=1.5, zelle=0.5))
    kohlen(sz, 60, mx - 4.6, mx + 4.6, -2.0, 1.8, my - 3.6, 8, 0.4, 0.8, 0.75)
    # vorn die Ablage und das Werkzeug
    sz(kasten((8, my - 4.8, 9.2), (17, 0.6, 1.6), 0.15), STEIN.mit(korn=1.3, zelle=0.5))
    sz(kasten((8, my - 8.4, 8.6), (17, 3.0, 0.8)), mauer(STEIN_D, 1.9, 4.4, 0.18))
    schein = (((mx, my - 2.6, 1.5), (255, 130, 40), 4.6, 0.75), ((mx, my - 2.0, 8.0), (255, 130, 40), 4.0, 0.35))
    b.grund(sz, je, mitte, neig, raum=((-9, -4, -4.6), (25, 17, 11.4)), schein=schein)
    for i in range(4):
        b.bild(f"flame_{i}", flammenbild(100, 124, 91 + i), (50, 118))
    # das Thermometer: Kupferfassung mit Glasröhre
    q = Szene()
    q(ohne(kasten((8, 8, 8), (1.25, 6.4, 0.5), 0.5), kasten((8, 8.6, 8.4), (0.55, 5.2, 0.6), 0.3)), KUPFER)
    q(ohne(kugel((8, 2.4, 8.1), 1.35), kugel((8, 2.4, 9.1), 0.95)), KUPFER)
    for i in range(6):
        q(kasten((9.0, 3.8 + i * 1.9, 8.5), (0.26, 0.09, 0.1)), MESSING.mit(hell=1.0))
    b.stueck("thermo", q, je, 0, (8, 8, 8), (120, 340))
    # der Blasebalg, offen und gedrückt
    for n_, auf in (("bellows_open", 1.0), ("bellows_shut", 0.35)):
        q = Szene()
        for k in (-1, 1):
            q(gedreht(kasten((8, 8, 8), (3.6, 0.3, 1.9), 0.25), (4.6, 8, 8), z=k * 13 * auf), HOLZ.mit(muster=maserung(1.0, 0)))
            q(gedreht(kapsel((11.4, 8, 8), (14.2, 8, 8), 0.4), (4.6, 8, 8), z=k * 13 * auf), HOLZ_DUNKEL)
        falten = Szene()
        q(schnitt(ei((8.4, 8, 8), (3.2, 2.0 * auf + 0.25, 1.75)), kasten((8.4, 8, 8), (3.2, 3, 1.7))), stoff("#8a4a2a", dunkel=0.15, hell=0.92, kuehl=5, muster=lambda p, n: np.sin(p[..., 0] * 5) * 1.4))
        q(kapsel((4.4, 8, 8), (1.6, 8, 8), 0.62, 0.36), MESSING)
        b.stueck(n_, q, je, 12, (8, 8, 8), (320, 240))


BRAT = {"pancake": {"roh": stoff("#f2e0b0", dunkel=0.34, hell=1.0, glanz=0.3, kuehl=30), "gar": stoff("#d8983a", dunkel=0.24, hell=1.0, glanz=0.5, korn=1.0, zelle=0.7, kuehl=20), "schwarz": GAR["schwarz"]},
        "fillet": {"roh": stoff("#f0b8a0", dunkel=0.3, hell=1.0, glanz=0.8, kuehl=0), "gar": stoff("#d8a04c", dunkel=0.24, hell=1.0, glanz=0.7, korn=1.0, zelle=0.5, kuehl=20), "schwarz": GAR["schwarz"]},
        "cutlet": {"roh": stoff("#e0c08a", dunkel=0.28, hell=1.0, korn=1.6, zelle=0.35, kuehl=20), "gar": stoff("#c07a28", dunkel=0.2, hell=0.98, glanz=0.5, korn=1.8, zelle=0.35, kuehl=15), "schwarz": GAR["schwarz"].mit(korn=1.8)}}


@spiel("flip")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 14, (8, 7.0, 8)
    sz = Szene()
    # die Kochstelle von vorn: Kacheln, ein Bord mit Töpfen, unten der Herdrand mit dem offenen Feuerloch
    kachel = lambda p, n: np.where((np.abs(((p[..., 0] + 40) % 3.0) - 1.5) > 1.40) | (np.abs(((p[..., 1] + 40) % 3.0) - 1.5) > 1.40), -2.6, (rauschen(np.stack([np.floor((p[..., 0] + 40) / 3.0) * 2.3, np.floor((p[..., 1] + 40) / 3.0) * 3.1, p[..., 2] * 0], -1).astype(np.float32), 1.0, 5) - 0.5) * 1.6)
    ziermuster = lambda p, n: (np.abs(p[..., 1] - 6.5) < 1.42) & (np.abs(np.abs(((p[..., 0] + 40) % 3.0) - 1.5) + np.abs(((p[..., 1] + 40) % 3.0) - 1.5) - 0.8) < 0.16)
    sz(kasten((8, 9, -3.6), (18, 14, 1.0)), stoff("#e4d8c0", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=40, muster=kachel, flecken=((ziermuster, stoff("#3a6a8c", dunkel=0.2, hell=0.95, glanz=0.4)),)))
    # an der Seite hängen Kelle, Schaumlöffel und ein Zopf Knoblauch
    for x, s_ in ((-4.6, KUPFER), (-2.6, ZINN)):
        sz(kapsel((x, 10.6, -2.2), (x, 5.0, -2.2), 0.24), s_)
        sz(schnitt(ei((x, 4.2, -1.8), (1.05, 1.0, 0.9)), halbraum((8, 4.6, 8), (0, 1, 0))), s_)
        sz(kugel((x, 10.7, -2.1), 0.36), GUSS)
    for i in range(7):
        sz(ei((21.0 + (i % 2 - 0.5) * 1.2, 10.4 - i * 0.95, -1.9), (0.8, 0.72, 0.7)), stoff("#efe8da", dunkel=0.36, hell=1.0, kuehl=310))
    # die Herdplatte vorn, darin das Feuerloch unter der Pfanne
    fx = 8 + (122 - 142) * 2 * je
    sz(ohne(kasten((8, 0.6, 4), (18, 1.1, 5.4), 0.15), walze((fx, 1.6, 5.0), 4.4, 1.2)), GUSS.mit(hell=0.7, muster=lambda p, n: (rauschen(p, 0.5, 4) - 0.5) * 1.4))
    sz(kapsel((-10, 0.6, 9.9), (26, 0.6, 9.9), 0.34), MESSING)
    for x in (-4, 20):
        sz(kapsel((x, 0.6, 9.2), (x, 0.6, 9.9), 0.3), MESSING)
    sz(kasten((8, -3.8, 8.6), (18, 3.4, 0.6)), mauer(ZIEGEL, 1.7, 3.9, 0.16))
    kohlen(sz, 40, fx - 3.6, fx + 3.6, 2.0, 8.2, 0.7, 9, 0.4, 0.8, 0.8)
    b.grund(sz, je, mitte, neig, raum=((-10, -7.6, -4.8), (26, 18, 11)), schein=(((fx, 1.6, 6), (255, 130, 40), 4.6, 0.6),))
    # die Pfanne: hinterer Teil (Boden, Rückwand) und vorderer Rand getrennt, damit das Essen darin liegt
    def pfanne_(teil):
        q = Szene()
        k = ohne(drehkoerper((8, 0, 8), [(0, 0), (4.6, 0), (5.7, 1.7), (0, 1.7)], 0.1), drehkoerper((8, 0.35, 8), [(0, 0), (4.4, 0), (5.45, 1.9), (0, 1.9)], 0.05))
        q(schnitt(k, halbraum((8, 0, 10.2), (0, 0, 1 if teil == "back" else -1))), GUSS.mit(hell=0.9, muster=lambda p, n: (rauschen(p, 0.5, 4) - 0.5) * 1.0))
        if teil == "back":
            q(kapsel((13.4, 1.4, 8.4), (22.4, 2.6, 9.6), 0.5, 0.66), GUSS.mit(hell=0.6))
            q(kapsel((18.4, 2.1, 9.1), (23.4, 2.75, 9.75), 0.78, 0.9), HOLZ_DUNKEL)
        return q
    for teil in ("back", "front"):
        b.stueck("pan_" + teil, pfanne_(teil), je, 20, (8, 0.3, 8), (680, 240), umriss=teil == "back")
    for f, arten in BRAT.items():
        for art, kurz in (("roh", "raw"), ("gar", "done"), ("schwarz", "burnt")):
            q, s_ = Szene(), arten[art]
            if f == "pancake":
                q(huckelig(walze((8, 0.5, 8), 3.4, 0.42, 0.35), 0.08, 1.0), s_.mit(flecken=((lambda p, n: (n[..., 1] > 0.5) & (np.hypot(p[..., 0] - 8, p[..., 2] - 8) > 2.9), s_.mit(hell=1.0)),)))
            elif f == "fillet":
                filet(q, (8, 0, 8), 7.0, 3.0, 1.1, s_)
            else:
                q(huckelig(weich(0.8, ei((7.2, 0.6, 8), (2.9, 0.62, 2.4)), ei((9.6, 0.6, 8.4), (2.0, 0.6, 1.8))), 0.16, 0.5), s_)
            b.stueck(f"{f}_{kurz}", q, je, 24, (8, 0.5, 8))
    # die Bräune-Leiste: Messingrahmen, darin der Verlauf von blass über golden bis schwarz
    from kochbuch import verlauf
    w, h = 336, 34
    u = np.linspace(0, 1, w - 16)[None].repeat(h - 16, 0)
    farbe = verlauf(u, "#f0dcb4", "#ecc070", "#d8902c", "#a45a18", "#5a2e14", "#1c1410")
    q = Szene()
    q(ohne(kasten((8, 0.3, 8), (8.4, 0.35, 0.85), 0.25), kasten((8, 0.3, 8), (8.0, 3.0, 0.45), 0.1)), MESSING.mit(hell=-0.8))
    rahmen = male(q, w, h, 0.05, (8, 0.3, 8), 88)
    leiste = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    leiste.paste(Image.fromarray(farbe.astype(np.uint8), "RGB"), (8, 8))
    leiste.alpha_composite(rahmen)
    b.bild("bar", leiste, (0, 0))


@spiel("chop")
def _(b: Blatt) -> None:
    je, neig, mitte = 0.050, 80, (8, 0, 8)
    sz = Szene()
    tischplatte(sz, -0.4, s=EICHE_D)
    # das Hackbrett mit Rillen und Griffloch; ringsum Kräuter, Knoblauch, Schüssel
    kerben = lambda p, n: maserung(1.0, 0)(p, n) - np.where(np.abs(((p[..., 0] * 0.96 + p[..., 2] * 0.3 + rauschen(p, 2.0, 4) * 0.7) % 1.7) - 0.85) < 0.05, 1.5, 0)
    sz(ohne(kasten((7.8, 0.0, 8.4), (8.4, 0.55, 5.4), 0.5), walze((15.0, 0.4, 8.4), 0.7, 2)), HOLZ_HELL.mit(muster=kerben))
    x, z = -3.6, 4.0
    sz(drehkoerper((x, -0.4, z), [(0, 0), (1.8, 0), (2.9, 1.7), (3.0, 2.2), (2.6, 2.2), (2.2, 1.4), (0, 1.4)], 0.1), TON)
    for i in range(12):
        w, rr = random.Random(i).uniform(0, 6.28), 1.8 * math.sqrt(random.Random(i + 50).random())
        sz(tomate_(x + math.cos(w) * rr, 1.5, z + math.sin(w) * rr, 0.62), TOMATE)
    kraeuter(sz, [(-4.6 + (i % 4) * 0.8, 9.6 + (i // 4) * 0.9) for i in range(12)], 0.0, gross=0.8)
    for dx, dz in ((0, 0), (1.3, 0.5), (0.5, 1.4)):
        sz(ei((19.6 + dx, 0.4, 12.0 + dz), (0.9, 0.75, 0.9)), stoff("#efe8da", dunkel=0.36, hell=1.0, kuehl=310))
    b.grund(sz, je, mitte, neig, raum=((-9, -2.2, -4), (25, 4, 20)))
    fj = je
    # was geschnitten wird: 128 Punkte lang (12,8 Einheiten), Anfasspunkt links oben am Anfang
    q = Szene()
    fisch(q, (8.0, 0.0, 8.0), 12.8, stoff("#8fa2ae", dunkel=0.2, hell=1.0, glanz=0.9, kuehl=250), stoff("#e4e6e2", dunkel=0.36, hell=1.0, glanz=0.9, kuehl=230))
    b.stueck("fish", q, fj, neig, (8, 0.6, 8), (320, 200))
    q = Szene()
    q(kapsel((3.0, 1.2, 8), (13.2, 0.9, 8), 1.6, 0.42), KAROTTE.mit(muster=lambda p, n: np.where(np.abs(((p[..., 0] + rauschen(p, 1.0, 3) * 1.2) % 1.5) - 0.75) < 0.07, -2.0, 0)))
    for k in range(5):
        q(kapsel((1.6, 1.2, 8), (0.2 - (k % 2) * 0.5, 1.4, 6.6 + k * 0.7), 0.24, 0.12), KRAUT)
    b.stueck("root", q, fj, neig, (8, 1.0, 8), (320, 160))
    q = Szene()
    lauch = lambda p, n: np.sin((p[..., 2] - 8) * 7) * 0.8
    q(kapsel((2.2, 1.1, 8), (9.0, 1.1, 8), 1.1), stoff("#eaf0d4", dunkel=0.34, hell=1.0, glanz=0.5, muster=lauch, flecken=((lambda p, n: p[..., 0] > 6.4, stoff("#9ac45a", dunkel=0.24, hell=1.0, glanz=0.4, muster=lauch)),)))
    for k in range(5):
        q(gedreht(kasten((11.4, 1.0, 8), (2.8, 0.16, 0.62), 0.15), (8.8, 1.0, 8), y=(k - 2) * 9), stoff("#3f8a3c", dunkel=0.18, hell=0.98, glanz=0.4, muster=lauch).mit(hell=(k % 2) * 0.9 - 0.4))
    b.stueck("green", q, fj, neig, (8, 1.0, 8), (320, 200))
    # das Hackmesser von oben (senkrecht, fällt herab), der Salzstreuer, die Schnittkerbe, das Zeichen
    def klinge(p, n):
        """Blanker Stahl: links der helle Schliff, die Klinge gebürstet mit Lichtstreifen, rechts der dunkle Rücken."""
        u, z = p[..., 0] - 7.36, p[..., 2]
        buerste = (rauschen(np.stack([p[..., 0] * 9, p[..., 1], z * 0.7], -1), 1.0, 5) - 0.5) * 1.5
        licht = 3.0 * np.exp(-((z - 5.6 + u * 1.1) / 0.55) ** 2) + 1.8 * np.exp(-((z - 7.5 + u * 1.1) / 0.24) ** 2) + 1.2 * np.exp(-((z - 9.4 + u * 1.1) / 0.5) ** 2)
        return np.where(u < 0.30, 1.8, np.where(u < 0.37, -2.6, np.where(u > 1.30, -4.2, -1.8 + buerste + licht)))
    q = Szene()
    q(vieleck((8, 0.6, 7.2), [(0.80, -4.6), (0.80, 3.5), (-0.62, 3.5), (-0.64, -1.6), (-0.52, -2.7), (-0.16, -3.7), (0.34, -4.4)], 0.12, 0.05),
      stoff("#98a1ad", dunkel=0.16, hell=0.99, glanz=0.35, kuehl=262, bunt_dunkel=2.2, muster=klinge))
    q(kapsel((8.32, 0.68, 10.7), (8.3, 0.74, 11.5), 0.52, 0.60), MESSING.mit(hell=-0.8))
    q(kapsel((8.3, 0.74, 12.1), (8.2, 0.84, 16.0), 0.60, 0.76), HOLZ_DUNKEL.mit(hell=0.5))
    for zz in (12.7, 14.1, 15.5):
        q(kugel((8.26, 1.44, zz), 0.17), MESSING)
    b.stueck("knife", q, je, 86, (7.6, 0.6, 7.2), (80, 460))
    q = Szene()
    q(drehkoerper((8, 0, 8), [(0, 0), (1.3, 0), (1.5, 0.6), (1.0, 3.2), (0, 3.4)], 0.12), HOLZ_HELL)
    q(drehkoerper((8, 3.2, 8), [(0, 0), (1.12, 0), (1.05, 0.7), (0, 1.2)], 0.1), MESSING)
    b.stueck("shaker", Szene([replace_kopf(t_) for t_ in q.teile]), je, 6, (8, 0.0, 8), (120, 220))
    # der Gewürzmesser rechts: ein Glasrohr in Messing
    q = Szene()
    q(ohne(kasten((8, 8, 8), (0.95, 4.9, 0.4), 0.35), kasten((8, 8, 8.2), (0.58, 4.5, 0.6), 0.1)), MESSING)
    b.stueck("gauge", q, je, 0, (8, 8, 8), (80, 260))


def tomate_(x, y, z, r):
    return ei((x, y, z), (r, r * 0.9, r))


def replace_kopf(t):
    from dataclasses import replace
    return replace(t, form=gedreht(t.form, (8, 2.2, 8), z=152))


# ================================================================== Rahmen, Anzeigen, die Tafel des Ergebnisses

@spiel("ui")
def _(b: Blatt) -> None:
    # der geschnitzte Rahmen um die Bühne (316 × 222 Punkte, die Bühne bei 16, 24)
    je = 0.05
    w, h = 632, 444
    lx, lz = 8 - w / 2 * je, 8 - h / 2 * je
    def pkt(x, y):                                  # Fensterpunkt -> Ort
        return lx + x * 2 * je, lz + y * 2 * je
    sz = Szene()
    x0, z0 = pkt(0, 0)
    x1, z1 = pkt(316, 222)
    a0, c0 = pkt(16, 24)
    a1, c1 = pkt(16 + B, 24 + H)
    aussen = kasten(((x0 + x1) / 2, 0, (z0 + z1) / 2), ((x1 - x0) / 2 - 0.1, 0.9, (z1 - z0) / 2 - 0.1), 0.5)
    fenster = kasten(((a0 + a1) / 2, 0.5, (c0 + c1) / 2), ((a1 - a0) / 2, 3, (c1 - c0) / 2), 0.02)
    sz(ohne(aussen, fenster), EICHE_D.mit(hell=0.5, muster=lambda p, n: maserung(1.2, 0)(p, n) + (rauschen(p, 0.3, 4) - 0.5) * 0.8))
    leiste = ohne(kasten(((a0 + a1) / 2, 0.9, (c0 + c1) / 2), ((a1 - a0) / 2 + 0.34, 0.32, (c1 - c0) / 2 + 0.34), 0.12), fenster)
    sz(leiste, MESSING.mit(hell=-1.4))
    sz(ohne(kasten(((x0 + x1) / 2, 0.86, (z0 + z1) / 2), ((x1 - x0) / 2 - 0.42, 0.2, (z1 - z0) / 2 - 0.42), 0.4), kasten(((x0 + x1) / 2, 0.86, (z0 + z1) / 2), ((x1 - x0) / 2 - 0.62, 2, (z1 - z0) / 2 - 0.62), 0.3)), MESSING.mit(hell=-1.8))
    # Schilder oben und unten: dunkles Leder in Messing
    for (px0, py0, px1, py1) in ((44, 4, 272, 20), (14, 178, 302, 214)):
        s0, t0 = pkt(px0, py0)
        s1, t1 = pkt(px1, py1)
        sz(kasten(((s0 + s1) / 2, 0.9, (t0 + t1) / 2), ((s1 - s0) / 2, 0.22, (t1 - t0) / 2), 0.2), MESSING.mit(hell=-1.6))
        sz(kasten(((s0 + s1) / 2, 1.08, (t0 + t1) / 2), ((s1 - s0) / 2 - 0.16, 0.14, (t1 - t0) / 2 - 0.16), 0.12), stoff("#3a2418", dunkel=0.09, hell=0.7, korn=0.5, zelle=0.9, kuehl=10))
    # Eckbeschläge mit Nägeln
    for ex in (x0 + 0.9, x1 - 0.9):
        for ez in (z0 + 0.9, z1 - 0.9):
            sx, sq = (1 if ex < 8 else -1), (1 if ez < 8 else -1)
            sz(vieleck((ex, 0.95, ez), [(-0.75 * sx, -0.75 * sq), (1.7 * sx, -0.75 * sq), (0.7 * sx, 0.7 * sq), (-0.75 * sx, 1.7 * sq)], 0.26, 0.12), MESSING.mit(hell=-1.8))
            sz(kugel((ex, 1.2, ez), 0.26), GUSS)
    b.bild("panel", male(sz, w, h, je, (8, 0, 8), 89.9), (0, 0))
    # die Tafel, auf der am Ende das Gericht steht: Tischtuch, Kerzen, Kelche, im Hintergrund die Halle
    t = Szene()
    holz = stoff("#5a3a24", dunkel=0.10, hell=0.72, kuehl=10)
    t(kasten((8, 11, -9), (24, 16, 1.0)), mauer(STEIN_D, 2.6, 5.0, 0.18).mit(hell=-1.2))
    for x in (-6.0, 22.0):
        t(gewellt(kasten((x, 11, -7.4), (2.6, 9, 0.4), 0.2), (x, 0, 0), 0.25, 3), stoff("#7a1f2a", dunkel=0.10, hell=0.8, kuehl=350, muster=lambda p, n: np.sin(p[..., 0] * 4) * 1.2))
        t(kasten((x, 4.4, -7.0), (2.2, 0.24, 0.4)), MESSING)
    tuch = stoff("#efe4cc", dunkel=0.34, hell=1.0, kuehl=40)
    t(kasten((8, -0.6, 6), (22, 0.6, 9)), tuch.mit(muster=lambda p, n: (np.sin(p[..., 0] * 9) * np.sin(p[..., 2] * 9)) * 0.3 + (rauschen(p, 3.0, 4) - 0.5) * 1.4))
    t(kasten((8, 0.02, 6.4), (5.6, 0.08, 9)), stoff("#8a2430", dunkel=0.14, hell=0.9, kuehl=350, muster=lambda p, n: np.sin(p[..., 0] * 9) * 0.4, flecken=((lambda p, n: np.abs(np.abs(p[..., 0] - 8) - 5.0) < 0.2, MESSING),)))
    for k in (-1, 1):
        x = 8 + k * 9.0
        t(drehkoerper((x, 0, 2.6), [(0, 0), (1.5, 0), (1.6, 0.3), (0.5, 0.8), (0.42, 3.4), (0.8, 3.8), (1.05, 4.6), (0, 4.6)], 0.1), MESSING)
        t(walze((x, 6.4, 2.6), 0.46, 1.9, 0.1), stoff("#f6ecd2", dunkel=0.45, hell=1.0, kuehl=40))
        t(ei((x, 9.1, 2.6), (0.34, 0.86, 0.34)), stoff("#ffd257", dunkel=0.6, hell=1.0, eigen=1.0, muster=lambda p, n: 3.0 - (p[..., 1] - 8.4) * 2))
        gx = 8 + k * 12.4
        t(drehkoerper((gx, 0, 6.4), [(0, 0), (1.2, 0), (1.25, 0.25), (0.35, 0.6), (0.32, 2.0), (1.1, 2.7), (1.35, 4.8), (1.15, 4.8), (0.9, 3.2), (0, 3.0)], 0.08), ZINN)
    schein = (((-1, 9, 4.0), (255, 190, 110), 5.5, 0.55), ((17, 9, 4.0), (255, 190, 110), 5.5, 0.55))
    b.grund(t, 0.062, (8, 5.0, 5), 20, raum=((-14, -1.4, -10.2), (30, 28, 15.4)), schein=schein)
    b.stuecke["table"] = b.stuecke.pop("stage")
    # Anzeigen: das Messrohr rechts (Punkte bisher), die Leiste der Zeit, Sterne, Ringstück, Zeiger
    q = Szene()
    q(ohne(kasten((8, 8, 8), (0.86, 5.3, 0.4), 0.4), kasten((8, 8, 8.2), (0.5, 4.75, 0.6), 0.2)), KUPFER)
    b.stueck("meter", q, je, 0, (8, 8, 8), (60, 260))
    q = Szene()
    q(ohne(kasten((8, 8, 8), (9.6, 0.36, 0.3), 0.3), kasten((8, 8, 8.2), (9.25, 0.15, 0.6), 0.05)), MESSING)
    b.stueck("time", q, je, 0, (8, 8, 8), (420, 30))
    for n_, s_ in (("gold", stoff("#f4c23c", dunkel=0.26, hell=1.0, glanz=0.9)), ("silver", stoff("#c8ccd6", dunkel=0.3, hell=1.0, glanz=0.9, kuehl=260)), ("bronze", stoff("#b8743c", dunkel=0.2, hell=0.98, glanz=0.8)),
                   ("empty", stoff("#4a3c34", dunkel=0.12, hell=0.6))):
        q = Szene()
        q(stern_(8, 0.2, 8, 1.15, 0.3), s_)
        b.stueck("star_" + n_, q, je, 84, (8, 0.2, 8))
    n = 96
    y, x = np.mgrid[0:n * 2, 0:n * 2].astype(np.float32)
    x, y = (x - n + 0.5) / 2, (y - n + 0.5) / 2
    r, wi = np.hypot(x, y), np.degrees(np.arctan2(x, -y))
    f = (r > 35) & (r < 44) & (np.abs(wi) < 7.4)
    im = Image.fromarray(np.dstack([np.where(f, 255 - np.abs(r - 39.5) * 14, 0)] * 3 + [np.where(f, 255, 0)]).astype(np.uint8), "RGBA").resize((n, n), Image.Resampling.LANCZOS)
    k_ = im.getchannel("A").getbbox()
    b.bild("ring", im.crop(k_), (n / 2 - k_[0], n / 2 - k_[1]))
    q = Szene()
    q(vieleck((8, 0.3, 8), [(-0.75, -1.0), (0.75, -1.0), (0, 0.6)], 0.3, 0.12), stoff("#fff2d0", dunkel=0.5, hell=1.0, glanz=0.6))
    b.stueck("pointer", q, je, 88, (8, 0.3, 8.5))
    y, x = np.mgrid[0:24, 0:24].astype(np.float32)
    dx, dy = np.abs(x - 11.5), np.abs(y - 11.5)
    a = np.clip(1 - (dx * dy) / 7 - (dx + dy) / 15, 0, 1)
    b.bild("spark", Image.fromarray(np.dstack([np.full((24, 24), 255.0), np.full((24, 24), 246.0), np.full((24, 24), 206.0), np.clip(a * 1.5, 0, 1) * 255]).astype(np.uint8), "RGBA"))
    b.bild("puff", wolkenbild(72, 72, 9, "#ffffff", 0.9))
    # das Band für die Güte
    q = Szene()
    rot = stoff("#a32632", dunkel=0.14, hell=0.96, kuehl=350, muster=lambda p, n: np.sin(p[..., 0] * 1.4) * 0.5)
    for k in (-1, 1):
        q(vieleck((8 + k * 9.6, 0.0, 8.7), [(-2.4 * k, -1.5), (1.6 * k, -1.5), (0.6 * k, 0), (1.6 * k, 1.5), (-2.4 * k, 1.5)], 0.14, 0.08), rot.mit(hell=-1.6))
    q(kasten((8, 0.3, 8), (8.4, 0.2, 1.7), 0.1), rot.mit(flecken=((lambda p, n: np.abs(np.abs(p[..., 2] - 8) - 1.38) < 0.09, MESSING),)))
    b.stueck("ribbon", q, je, 86, (8, 0.3, 8), (520, 140))


# ================================================================== Werkzeug

def malen(name: str) -> Blatt:
    b = Blatt(name)
    SPIELE[name](b)
    return b


def main() -> None:
    art, rest = sys.argv[1], sys.argv[2:]
    if art == "schau":
        aus, namen = Path(rest[0]), rest[1:] or list(SPIELE)
        bilder = []
        for n in namen:
            t = time.time()
            im, lage = malen(n).packen()
            g = Image.new("RGBA", im.size, (92, 80, 70, 255))
            g.alpha_composite(im)
            bilder.append(g.convert("RGB"))
            print(n, im.size, len(lage["teile"]), f"{time.time() - t:.0f}s")
        w, h = max(i.width for i in bilder), sum(i.height + 8 for i in bilder)
        bogen = Image.new("RGB", (w, h), (20, 18, 16))
        y = 0
        for i in bilder:
            bogen.paste(i, (0, y))
            y += i.height + 8
        bogen.save(aus)
        print(bogen.size)
    elif art == "setzen":
        alle = json.loads(LAGE.read_text()) if LAGE.exists() else {}
        for n in rest or list(SPIELE):
            t = time.time()
            im, lage = malen(n).packen()
            ziel = ZIEL / f"stage_{n}.png"
            sparsam(im).save(ziel, optimize=True)
            (ZIEL / f"stage_{n}.png.mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')
            alle[n] = lage
            print(n, im.size, f"{ziel.stat().st_size // 1024} KB", f"{time.time() - t:.0f}s")
        LAGE.write_text(json.dumps({n: alle[n] for n in SPIELE if n in alle}, indent=1) + "\n")
        java(alle)


def java(alle: dict) -> None:
    zeilen = ["package io.github.sirschrolli.kingdomsatwar.client.kitchen;", "", "import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;", "import net.minecraft.resources.Identifier;", "",
              "/** Die Bilder auf den Bühnen der Minispiele (2.0) – geschrieben von {@code tools/kueche/buehnen.py}, nicht von Hand ändern. */", "final class StageArt {",
              "    private StageArt() {}"]
    for n in SPIELE:
        if n not in alle:
            continue
        g = n.upper()
        w, h = alle[n]["w"], alle[n]["h"]
        zeilen += ["", f"    static final Identifier {g} = KingdomsAtWar.id(\"textures/gui/kitchen/stage_{n}.png\");"]
        for t, (x, y, bw, bh, ax, ay) in alle[n]["teile"].items():
            zeilen.append(f"    static final StageSprite {g}_{t.upper()} = new StageSprite({g}, {w}, {h}, {x}, {y}, {bw}, {bh}, {ax}f, {ay}f);")
    zeilen += ["}", ""]
    JAVA.write_text("\n".join(zeilen), encoding="utf8")


if __name__ == "__main__":
    main()
