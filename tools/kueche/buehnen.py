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
            b.stueck(f"{f}_{kurz}", grillstueck(f, art), je * 0.92, neig, (8, 1, 8))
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
            b.stueck(f"{f}_{art}", ofenstueck(f, art), je * 0.9, neig, (8, 0, 8), (260, 280))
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
    mehlstaub(sz, [(8 + rng.gauss(0, 4.2), 8 + rng.gauss(0, 2.8), rng.uniform(0.5, 2.2)) for _ in range(30)], 0.0)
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
