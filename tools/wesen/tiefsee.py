"""
Die bösen Fische des tiefen Urmeers (sein Wunsch vom 1.1.2027: „bösartige Fische in einigen Biomen“, gewählt: ein riesiger Tiefseefisch, der aus dem Dunkeln schnappt, und ein
Fisch mit Stromschlägen, der kurz lähmt).

  schlinger   Tiefenschlinger: neun Blöcke lang, fast schwarz, ein Maul wie eine Falle, glasige Fangzähne, am Kinn ein Faden mit einem kleinen Licht. Erst im letzten Augenblick
              leuchten die Reihen an seinen Flanken auf.
  blitzaal    Blitzaal: vier Blöcke lang, schieferblau, ein gelber Blitz auf jeder Flanke, ein Flossensaum vom Nacken bis zur Spitze.

Kopf ist +z, oben ist +y.

    python3 tiefsee.py schau AUS.jpg [ART…]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import ei, flecken, kapsel, kugel, ohne, rauschen, schnitt, stoff, strang, vereint, weich, wo  # noqa: E402
from gestalt import Flosse, Wesen  # noqa: E402
from wal import geschoben_, rumpf  # noqa: E402

ARTEN: dict[str, tuple] = {}
SEITEN = ((1, "l"), (-1, "r"))


def art(name: str, titel: str):
    def f(g):
        ARTEN[name] = (g, titel)
        return g
    return f


# =============================================================================================
# Flossen aus Haut und Strahlen (dünne Blätter mit eigenem Bild, am Rand zerrissen)
# =============================================================================================

def faecher(na: int, nb: int, hoehe, strahlen: int, haut, strahl, saum=None, saat=1, risse=0.0, neigung=0.0, licht: float = 0.0):
    """Ein Flossenbild [a, b, RGBA]: ``a`` läuft an der Wurzel entlang, ``b`` hinaus. ``hoehe(u)`` 0…1 sagt, wie weit sie dort reicht; zwischen ``strahlen`` Strahlen spannt sich Haut,
    die am Rand einbuchtet; ``risse``: Löcher."""
    rng = np.random.default_rng(saat)
    b = np.zeros((na, nb, 4), np.uint8)
    h_, s_, r_ = (np.array(c, float) for c in (haut, strahl, saum or strahl))
    loch = rng.random((na // 2 + 2, nb // 2 + 2)).repeat(2, 0).repeat(2, 1)[:na, :nb]
    for i in range(na):
        for j in range(nb):
            v = (j + 0.5) / nb
            u = (i + 0.5) / na - neigung * v
            if not 0 <= u <= 1:
                continue
            k = u * strahlen
            d = abs(k - round(k)) / strahlen * na                                              # Abstand zum nächsten Strahl in Punkten
            tal = math.sin(math.pi * (k % 1.0)) * 0.16                                          # zwischen den Strahlen buchtet der Rand ein
            ende = max(0.0, hoehe(u)) - tal
            if v > ende + (0.16 if d < 0.6 else 0.0):
                continue
            if d < 0.6:
                c, a = s_ * (0.72 + 0.4 * v), 255
            else:
                if risse and loch[i, j] < risse * (0.3 + v) and v > 0.25:
                    continue
                c, a = h_ * (0.72 + 0.5 * v + 0.10 * (rng.random() - 0.5)), 236
                if v > ende - 1.6 / nb:
                    c = r_
            b[i, j] = (*np.clip(c, 0, 255), a)
    return b


def saumflosse(w: Wesen, knochen: str, bild, z0: float, y0: float, hoch: float, lang: float, oben=True, x=0.0):
    """Eine aufrechte Flosse längs des Leibs (in der y-z-Ebene); im Bild läuft ``a`` nach hinten."""
    na, nb = bild.shape[:2]
    # Flosse(knochen, achse 0, ebene x, a = y, b = z): das Bild braucht [y, z]
    f = lang / na
    b = bild.transpose(1, 0, 2)[:, ::-1]                                                       # [hinaus, entlang], entlang von hinten nach vorn
    if not oben:
        b = b[::-1]
    w.info.setdefault("flossen", []).append(Flosse(knochen, 0, x, y0 if oben else y0 - nb * f, z0 - lang, f, b, 1.0))


# =============================================================================================
# Ein Fisch aus Querschnitten, in beliebig viele Glieder zerlegt
# =============================================================================================

class Fisch:
    def __init__(self, name, lang, stellen, knicke, haut, rund=2.0, ueber=1.4, hinten_raum=4.0):
        """``knicke``: Anteile (0 hinten … 1 vorn), an denen er sich biegt, von vorn nach hinten. Das erste Glied heißt „leib“, dann „glied1“, „glied2“ …"""
        w = self.w = Wesen(name, art=name, verborgen=[], laengen=[lang], spinne={}, einzeln=[], hoch=0.0, fein=1.0, feiner={})
        z = self.z = lambda u: (u - 0.5) * lang  # noqa: E731
        s = [(z(u), y, rx, ho, ti) for u, y, rx, ho, ti in stellen]
        self.ganz = ganz = rumpf(s, z(0.0), z(1.0), rund)
        self.quer = ganz.quer
        self.lang, self.haut = lang, haut
        grenzen = [1.0, *knicke, 0.0]
        self.glieder = []
        bx, ho, ti = max(a[2] for a in s) + 5, max(a[3] for a in s) + 6, max(a[4] for a in s) + 6
        self.masse = (bx, ho, ti)
        for i in range(len(grenzen) - 1):
            vorn, hinten = grenzen[i], grenzen[i + 1]
            n = "leib" if i == 0 else f"glied{i}"
            mitte = 0.5 * (vorn + hinten) if i == 0 else vorn
            k = w.k(n, None if i == 0 else self.glieder[-1][0], (0, self.y(mitte), z(mitte)))
            a, b = z(hinten) - (ueber if hinten > 0 else 0), z(vorn) + (ueber if i else 0)
            self.glieder.append((n, k, a, b))
            k.raum_hinweis = ((-bx, -ti, a - 3), (bx, ho, b + 3))

    def y(self, u):
        return float(self.quer(np.array([self.z(u)]))[0, 0])

    def oben(self, u):
        return float(self.quer(np.array([self.z(u)]))[0] @ np.array([1, 0, 1, 0]))

    def unten(self, u):
        return float(self.quer(np.array([self.z(u)]))[0] @ np.array([1, 0, 0, -1]))

    def seite(self, u, y):
        """x der Haut an der Stelle ``u`` auf der Höhe ``y``."""
        q = self.quer(np.array([self.z(u)]))[0]
        k = (y - q[0]) / (q[2] if y > q[0] else q[3])
        return float(q[1] * math.sqrt(max(0.02, 1 - min(0.98, k * k))))

    def stueck(self, i, form=None):
        """Die Haut des Glieds ``i`` (``form`` statt des ganzen Leibs)."""
        n, k, a, b = self.glieder[i]
        f = form or self.ganz
        k(schnitt(f, lambda p: a - p[..., 2], lambda p: p[..., 2] - b), self.haut)
        return k

    def glied(self, u):
        """Zu welchem Glied die Stelle ``u`` gehört."""
        zz = self.z(u)
        for i, (n, k, a, b) in enumerate(self.glieder):
            if zz >= a + (1.4 if i < len(self.glieder) - 1 else -9):
                return i
        return len(self.glieder) - 1


# =============================================================================================
# Der Tiefenschlinger
# =============================================================================================

def zahnreihe(k, punkte, richtung, lang, r, wer, rng, krumm=0.25):
    """Glasige Fangzähne: gebogen, verschieden lang. ``richtung`` −1 nach unten, 1 nach oben."""
    for (x, y, z), l in zip(punkte, lang):
        v = 1 if x > 0 else -1
        m = (x - v * 0.15 * l * krumm, y + richtung * l * 0.55, z + 0.20 * l * krumm)
        e = (x - v * 0.45 * l * krumm + rng.uniform(-0.2, 0.2), y + richtung * l, z - 0.10 * l * krumm)
        k(vereint(kapsel((x, y - richtung * 0.8, z), m, r, r * 0.72), kapsel(m, e, r * 0.72, r * 0.16)), wer, wichtig=5)


def hauer(k, x, y, z, richtung, lang, r, wer, vor, rng):
    """Eine einzelne Nadel vorn an der Schnauze: erst nach vorn gebogen ({vor}), dann wieder zurück, spitz auslaufend."""
    schief = rng.uniform(-0.9, 0.9)
    m = (x + schief * 0.4, y + richtung * lang * 0.5, z + vor * lang * 0.16)
    e = (x + schief, y + richtung * lang, z + vor * lang * 0.06)
    k(vereint(kapsel((x, y - richtung * 0.8, z), m, r, r * 0.70), kapsel(m, e, r * 0.70, 0.12)), wer, wichtig=5)


@art("schlinger", "Tiefenschlinger")
def schlinger() -> Wesen:
    rng = random.Random(11)
    haut = stoff("#40375f", dunkel=0.05, hell=0.80, glanz=0.95, korn=0.5, zelle=1.5)            # (dunkel, aber nicht schwarz: im Restlicht der Tiefe muss man die Gestalt ahnen)
    bauch = stoff("#473d5e", dunkel=0.08, hell=0.8, glanz=0.5)
    narbe = stoff("#6d6284", dunkel=0.2, hell=0.9)
    schlund = stoff("#7c1f34", dunkel=0.10, hell=0.86, glanz=0.5)
    glas = stoff("#cfe9e2", dunkel=0.45, hell=1.0, glanz=0.8, eigen=0.10)
    licht = stoff("#59f0d8", dunkel=0.55, hell=1.0, eigen=1.0)
    licht2 = stoff("#9a7bff", dunkel=0.5, hell=1.0, eigen=1.0)
    lampe = stoff("#ffd98a", dunkel=0.6, hell=1.0, eigen=1.0)
    auge = stoff("#b9e88c", dunkel=0.6, hell=0.95, eigen=0.8)
    iris = stoff("#2f5a3a", dunkel=0.4, hell=0.9, eigen=0.35)
    L = 150.0
    hell = (lambda p, n: (p[..., 1] + (rauschen(p, 8.0, 5) - 0.5) * 5.0 < -6.5) & (n[..., 1] < 0.2), bauch)
    f = Fisch("schlinger", L,
              [(0.0, 1.6, 0.7, 0.9, 0.9), (0.08, 1.4, 1.1, 1.7, 1.5), (0.20, 1.0, 2.3, 3.6, 3.2), (0.36, 0.4, 4.8, 7.0, 6.4), (0.52, 0.0, 8.0, 10.6, 10.0), (0.66, 0.2, 11.2, 13.4, 13.0),
               (0.78, 0.8, 13.6, 14.4, 15.2), (0.88, 1.2, 14.0, 12.8, 15.6), (0.955, 1.2, 12.0, 9.2, 13.0), (0.99, 1.0, 8.4, 5.6, 8.6), (1.0, 0.9, 5.6, 3.6, 5.6)],
              (0.60, 0.45, 0.32, 0.20, 0.09), haut.mit(flecken=(flecken(9.0, 0.80, narbe, 7), hell)), rund=2.25)
    w, z = f.w, f.z
    bx, ho, ti = f.masse
    # ---- Kopf: Das Maul reicht bis hinter die Augen; oben bleibt der Schädel, unten hängt ein eigener Kiefer
    k0 = 0.735                                                                                  # das Kiefergelenk
    lippe = lambda p: -2.6 + 3.4 * np.clip((p[..., 2] - z(k0)) / (z(1.0) - z(k0)), 0, 1) ** 1.4  # noqa: E731
    maul = lambda p: np.maximum(p[..., 1] - lippe(p), z(k0) - p[..., 2])  # noqa: E731
    innen = lambda p: f.ganz(p * np.array([1.0, 1.0, 1.0])) + 1.7  # noqa: E731
    leib = f.stueck(0, lambda p: np.maximum(f.ganz(p), -maul(p)))
    gaumen = lambda p: np.maximum(np.maximum(innen(p), np.abs(p[..., 1] - lippe(p) - 0.7) - 0.9), z(k0) - 1.0 - p[..., 2])  # noqa: E731
    leib(gaumen, schlund, wichtig=1.4)
    leib(schnitt(ei((0, -4.0, z(k0) - 1.0), (9.0, 8.6, 5.0)), lambda p: p[..., 2] - z(k0) - 3.2), schlund.mit(hell=-0.5), wichtig=1.3)     # der dunkle Schlund
    for i in range(7):                                                                          # Lichtpunkte tief im Rachen: Sie sieht nur, wer schon im Maul ist
        a = i / 7 * 2 * math.pi
        leib(kugel((math.cos(a) * 5.2, -4.0 + math.sin(a) * 4.6, z(k0) + 2.2), 0.75), licht2, wichtig=5)
    for v, _ in SEITEN:                                                                         # Brauenwülste und trübe Augen
        x = f.seite(0.90, 6.4)
        leib(weich(1.2, kapsel((v * (x - 1.6), 8.6, z(0.845)), (v * (x - 2.4), 7.6, z(0.945)), 2.2, 1.5), ei((v * (x - 1.0), 8.2, z(0.89)), (2.4, 1.8, 4.2))), haut.mit(hell=-0.25), wichtig=1.2)
        # (die Augen sitzen weit vorn: auch wer genau vor dem Maul schwebt, sieht zwei trübe Lichter unter schweren Brauen; eine Pupille haben sie nicht, sie sind blind)
        xa = f.seite(0.938, 5.0)
        leib(ei((v * (xa - 0.7), 5.0, z(0.935)), (2.5, 2.6, 3.0)), haut.mit(hell=-0.8), wichtig=1.5)
        leib(ei((v * (xa + 0.10), 4.8, z(0.945)), (1.7, 1.55, 2.4)), iris, wichtig=5)
        leib(ei((v * (xa + 0.45), 4.55, z(0.945) + 0.7), (1.6, 0.95, 2.1)), auge, wichtig=7)
        leib(weich(0.8, kapsel((v * (xa + 0.7), 7.0, z(0.900)), (v * (xa - 2.6), 6.0, z(0.995)), 1.35, 1.1)), haut.mit(hell=-0.2), wichtig=1.6)
    for v, _ in SEITEN:                                                                         # Kiemen: drei schräge Schlitze
        for i in range(3):
            u = 0.675 - 0.020 * i
            pts = [(v * (f.seite(u, y) + 0.05), y, z(u) - 0.10 * abs(y + 1) * 1.2) for y in (-8.0, -3.0, 2.0, 6.0)]
            leib(strang(pts, 0.55, 0.4), haut.mit(hell=-0.9), wichtig=3)
    # der Unterkiefer: eine schwere Schaufel mit Unterbiss
    kf = w.k("kiefer", "leib", (0, -3.4, z(k0)))
    kf.raum_hinweis = ((-bx - 2, -ti - 10, z(k0) - 6), (bx + 2, 14, z(1.06) + 4))
    gross = lambda p: f.ganz(np.stack([p[..., 0] / 1.04, p[..., 1], z(k0) + (p[..., 2] - z(k0)) / 1.13], -1))  # noqa: E731
    unten = schnitt(gross, lambda p: p[..., 1] - lippe(p) + 0.5, lambda p: z(k0) - 2.2 - p[..., 2])
    hohl = lambda p: np.maximum(f.ganz(np.stack([p[..., 0] / 1.04, p[..., 1], z(k0) + (p[..., 2] - z(k0)) / 1.13], -1)) + 2.4, -(p[..., 1] + 11.5))  # noqa: E731
    boden = lambda p, n: (n[..., 1] > 0.3) & (gross(p) < -1.0)  # noqa: E731
    kf(ohne(unten, hohl), haut.mit(flecken=(wo(boden, schlund), wo(lambda p, n: (gross(p) < -1.3), schlund), *haut.flecken, hell)))
    kf(weich(1.5, kapsel((0, -9.6, z(0.80)), (0, -8.4, z(0.95)), 2.6, 1.7)), schlund.mit(hell=0.2), wichtig=1.2)                        # Zunge
    # Zähne: oben und unten, vorn die längsten
    def rand(u, innen_, hoehe):
        zz = z(u)
        q = f.quer(np.array([z(k0) + (zz - z(k0)) / hoehe]))[0]
        y = float(lippe(np.array([0.0, 0.0, zz])))
        kk = (y - q[0]) / (q[2] if y > q[0] else q[3])
        return q[1] * math.sqrt(max(0.05, 1 - min(0.95, kk * kk))) * innen_, y
    oben_, olang, unten_, ulang = [], [], [], []
    for v in (1, -1):
        for i, u in enumerate(np.linspace(0.790, 0.985, 7)):
            x, y = rand(u, 0.90, 1.0)
            oben_.append((v * x, y + 0.6, z(u)))
            olang.append((4.0, 6.0, 4.6, 8.4, 6.0, 10.4, 7.0)[i] * rng.uniform(0.92, 1.08))
        for i, u in enumerate(np.linspace(0.800, 1.030, 7)):
            x, y = rand(min(u, 1.02), 0.98, 1.13)
            unten_.append((v * (x + 0.5), y - 0.6, z(u)))
            ulang.append((4.4, 5.2, 8.6, 6.0, 10.2, 7.4, 12.6)[i] * rng.uniform(0.92, 1.08))
    zahnreihe(leib, oben_, -1, olang, 0.92, glas, rng)
    zahnreihe(kf, unten_, 1, ulang, 0.98, glas, rng)
    # … und quer über die Schnauze Nadeln, jede anders lang und schief (von vorn sähe man sonst nur ein schwarzes Loch)
    for x, l in ((-5.3, 6.4), (-2.5, 11.8), (1.4, 7.8), (4.6, 10.2)):
        zz = z(1.0) - 0.05 * x * x + 0.3
        hauer(leib, x, float(lippe(np.array([0.0, 0.0, zz]))) + 0.8, zz, -1, l, 0.74, glas, 0.6, rng)
    for x, l in ((-6.6, 10.4), (-3.9, 6.8), (-0.6, 12.6), (3.2, 7.6), (6.2, 11.4)):
        zz = z(k0) + (z(1.0) - z(k0)) * 1.13 - 0.05 * x * x - 0.2
        hauer(kf, x, float(lippe(np.array([0.0, 0.0, min(zz, z(1.0))]))) - 0.8, zz, 1, l, 0.78, glas, 1.0, rng)
    # die Lichter vorn: am Kinn links und rechts je drei, nach außen hin tiefer (eine durchgehende Reihe sähe aus wie ein Lächeln), über der Oberlippe drei
    for x in (-7.4, -5.2, -3.0, 3.0, 5.2, 7.4):
        zz = z(k0) + (z(1.0) - z(k0)) * 1.13 - 0.06 * x * x + 0.1
        kf(kugel((x, -3.6 - 0.095 * x * x, zz), 0.85), licht, wichtig=5)
    for x in (-3.6, 0.0, 3.6):
        leib(kugel((x, 3.4 - 0.05 * x * x, z(1.0) - 0.06 * x * x + 0.3), 0.8), licht2, wichtig=5)
    # der Köder: ein Faden am Kinn mit einem warmen Licht
    f1 = w.k("faden1", "kiefer", (0, -14.0, z(0.965)), schwingt=(3.0, 1.3, 0.35))
    f1.raum_hinweis = ((-4, -32, z(0.93)), (4, -10, z(1.06)))
    f1(strang([(0, -12.6, z(0.965)), (0, -18.0, z(0.985)), (0, -24.0, z(0.99))], 0.95, 0.70), haut.mit(hell=0.15))
    f2 = w.k("faden2", "faden1", (0, -24.0, z(0.99)), schwingt=(2.4, 1.1, 0.45))
    f2.raum_hinweis = ((-5, -46, z(0.94)), (5, -21, z(1.06)))
    f2(strang([(0, -23.4, z(0.99)), (0, -30.0, z(0.985)), (0, -35.6, z(0.99))], 0.72, 0.60), haut.mit(hell=0.15))
    f2(ei((0, -37.4, z(0.99)), (2.3, 2.9, 2.3)), lampe, wichtig=3)
    for a in range(5):
        t = a / 5 * 2 * math.pi
        f2(kapsel((math.cos(t) * 1.6, -36.0, z(0.99) + math.sin(t) * 1.6), (math.cos(t) * 3.2, -33.6 - (a % 2), z(0.99) + math.sin(t) * 3.2), 0.4, 0.2), lampe, wichtig=2)
    # ---- Leib
    for i in range(1, len(f.glieder)):
        f.stueck(i)
    # Leuchtpunkte: eine Reihe großer unten, eine feine an der Seitenlinie, dazu ein paar auf Wange und Kiefer
    for v, _ in SEITEN:
        for j, u in enumerate(np.linspace(0.07, 0.70, 21)):
            i = f.glied(u)
            k = f.glieder[i][1]
            q = f.quer(np.array([z(u)]))[0]
            y = q[0] - q[3] * 0.62
            r = 0.55 + 0.95 * min(1.0, u / 0.5)
            k(ei((v * f.seite(u, y), y, z(u)), (0.8, r, r)), licht, wichtig=4)
            if j % 2 == 0:
                y = q[0] + q[2] * 0.12
                k(kugel((v * f.seite(u, y), y, z(u) + 1.6), 0.5 + 0.35 * r), licht2, wichtig=4)
        for u, y in ((0.80, -1.0 + 2.0), (0.835, 2.2), (0.87, 2.9)):
            leib(kugel((v * f.seite(u, y), y, z(u)), 0.95), licht, wichtig=4)
        for u in np.linspace(0.79, 0.99, 6):
            x, _ = rand(u, 1.02, 1.13)
            kf(kugel((v * (f.seite(min(u, 0.95), -8.0) * 1.03), -8.0, z(u)), 0.85), licht, wichtig=4)
    # Flossen: ein zerrissener Kamm, ein langer Saum unten, Fächer an der Brust, eine lange Spitze am Schwanz
    hautfarbe, strahl, rand_ = (64, 54, 100), (148, 130, 192), (96, 214, 208)
    for i in range(1, 5):
        n, _, a, b = f.glieder[i]
        u1, u0 = b / L + 0.5 - 0.01, a / L + 0.5 + 0.01
        lang = (u1 - u0) * L
        hoch = (11.0, 10.0, 7.5, 5.0)[i - 1]
        nz = max(12, int(lang * 2))
        bild = faecher(nz, int(hoch * 2), lambda u, i=i: 0.92 - 0.10 * math.sin(u * 9 + i), max(3, int(lang / 3.4)), hautfarbe, strahl, rand_, saat=20 + i, risse=0.22, neigung=0.22)
        saumflosse(w, n, bild, z(u1), f.oben((u0 + u1) / 2) - 1.2, hoch, lang)
        bild = faecher(nz, max(6, int(hoch * 1.4)), lambda u, i=i: 0.9 - 0.12 * math.sin(u * 8 + i), max(3, int(lang / 3.6)), hautfarbe, strahl, rand_, saat=40 + i, risse=0.22, neigung=0.22)
        saumflosse(w, n, bild, z(u1), f.unten((u0 + u1) / 2) + 1.0, hoch * 0.7, lang, oben=False)
    for v, n in SEITEN:                                                                         # Brustflossen: große Fächer, flach ausgebreitet
        x0, y0, z0 = f.seite(0.63, -5.0) - 0.6, -5.0, z(0.63)
        kn = w.k(f"flosse_{n}", "leib", (v * x0, y0, z0))
        kn.raum_hinweis = ((v * x0 - 20, y0 - 5, z0 - 24), (v * x0 + 20, y0 + 5, z0 + 8))
        kn(kapsel((v * x0, y0, z0 - 4), (v * (x0 + 2.6), y0, z0 - 1), 1.5, 1.0), haut)
        b = faecher(40, 34, lambda u: 0.55 + 0.42 * math.sin(math.pi * min(1.0, u * 1.25 + 0.1)), 7, hautfarbe, strahl, rand_, saat=60, risse=0.20, neigung=-0.25)
        bild = b.transpose(1, 0, 2)                                                             # [x hinaus, z]
        if v < 0:
            bild = bild[::-1]
        w.info.setdefault("flossen", []).append(Flosse(f"flosse_{n}", 1, y0, v * x0 if v > 0 else -x0 - 17, z0 - 16, 0.5, bild[:, ::-1], 1.0))
    w.info["feiner"].update(faden1=2, faden2=2)
    sp = w.k("spitze", f.glieder[-1][0], (0, f.y(0.0), z(0.0)), schwingt=(2.6, 1.2, 0.0))
    sp.raum_hinweis = ((-4, -6, z(0.0) - 34), (4, 9, z(0.0) + 3))
    sp(strang([(0, 1.6, z(0.0) + 1.0), (0, 2.0, z(0.0) - 12), (0, 1.0, z(0.0) - 24)], 0.9, 0.4), haut)
    sp(ei((0, 1.0, z(0.0) - 26.5), (1.5, 1.7, 2.8)), licht2, wichtig=3)
    bild = faecher(44, 18, lambda u: 0.25 + 0.7 * math.sin(math.pi * min(1.0, u * 1.1)), 6, hautfarbe, strahl, rand_, saat=71, risse=0.14, neigung=0.25)
    saumflosse(w, "spitze", bild, z(0.0) + 1.0, 1.4, 9, 22)
    saumflosse(w, "spitze", bild, z(0.0) + 1.0, 1.8, 9, 22, oben=False)
    return w


# =============================================================================================
# Der Blitzaal
# =============================================================================================

@art("blitzaal", "Blitzaal")
def blitzaal() -> Wesen:
    haut = stoff("#36506a", dunkel=0.08, hell=0.9, glanz=0.9, korn=0.35, zelle=1.2)
    bauch = stoff("#d6d9c2", dunkel=0.4, hell=1.0, glanz=0.5)
    fleck = stoff("#22344a", dunkel=0.05, hell=0.8, glanz=0.7)
    strom = stoff("#ffe668", dunkel=0.62, hell=1.0, eigen=1.0)
    auge = stoff("#fff3a0", dunkel=0.5, hell=1.0, eigen=0.9)
    zahn_ = stoff("#f2efe0", dunkel=0.5, hell=1.0, glanz=0.4)
    mund = stoff("#a8505c", dunkel=0.2, hell=0.9, glanz=0.4)
    L = 68.0
    zz = lambda u: (u - 0.5) * L  # noqa: E731

    def blitz(p, n):
        """Der Blitz auf der Flanke: eine Zickzacklinie, vorn breit, hinten dünn."""
        u = p[..., 2] / L + 0.5
        k = (u * 15.0) % 1.0
        zack = (np.abs(k - 0.5) * 2.0 - 0.5) * 2.6
        return (np.abs(p[..., 1] - 0.35 - zack * np.clip(u * 1.6, 0.3, 1.0)) < 0.30 + 0.42 * np.clip(u, 0, 0.8)) & (np.abs(n[..., 0]) > 0.35) & (u < 0.86)

    f = Fisch("blitzaal", L,
              [(0.0, 0.2, 0.5, 0.8, 0.7), (0.10, 0.2, 1.0, 1.7, 1.5), (0.28, 0.1, 1.9, 2.8, 2.6), (0.50, 0.0, 2.7, 3.5, 3.3), (0.72, 0.0, 3.1, 3.6, 3.5), (0.84, 0.0, 3.2, 3.3, 3.3),
               (0.93, -0.1, 3.3, 2.5, 2.6), (0.98, -0.3, 2.7, 1.7, 1.9), (1.0, -0.4, 1.9, 1.1, 1.3)],
              (0.74, 0.62, 0.50, 0.38, 0.26, 0.14), haut.mit(flecken=(wo(blitz, strom), (lambda p, n: (p[..., 1] + (rauschen(p, 4.0, 3) - 0.5) * 1.6 < -1.5), bauch), flecken(3.4, 0.66, fleck, 9, lambda p, n: p[..., 1] > 0.2))),
              rund=2.1, ueber=1.0)
    w, z = f.w, f.z
    k0 = 0.875
    lippe = lambda p: -0.9 + 0.35 * np.clip((p[..., 2] - z(k0)) / (z(1.0) - z(k0)), 0, 1)  # noqa: E731
    leib = f.stueck(0, lambda p: np.maximum(f.ganz(p), -np.maximum(p[..., 1] - lippe(p), z(k0) - p[..., 2])))
    leib(lambda p: np.maximum(np.maximum(f.ganz(p) + 0.6, np.abs(p[..., 1] - lippe(p) - 0.3) - 0.45), z(k0) - p[..., 2]), mund, wichtig=1.3)
    kf = w.k("kiefer", "leib", (0, -1.1, z(k0)))
    kf.raum_hinweis = ((-6, -7, z(k0) - 3), (6, 3, z(1.0) + 4))
    innen = lambda p, n: (n[..., 1] > 0.5) & (f.ganz(p * np.array([1.12, 1.0, 1.0])) < -0.3)  # noqa: E731
    kf(schnitt(f.ganz, lambda p: p[..., 1] - lippe(p) + 0.25, lambda p: z(k0) - 0.8 - p[..., 2]), f.haut.mit(flecken=(wo(innen, mund), *f.haut.flecken)))
    for v, n in SEITEN:
        for i, u in enumerate(np.linspace(0.905, 0.985, 5)):
            x = f.seite(u, -0.9) * 0.84
            kf(kapsel((v * x, -1.0, z(u)), (v * x, 0.0 + 0.25 * (i % 2), z(u) + 0.2), 0.30, 0.12), zahn_, wichtig=4)
            leib(kapsel((v * x, -0.6, z(u) + 0.8), (v * x, -1.5 - 0.2 * (i % 2), z(u) + 0.7), 0.28, 0.12), zahn_, wichtig=4)
        x = f.seite(0.935, 1.1)
        leib(kugel((v * (x - 0.05), 1.15, z(0.938)), 0.62), auge, wichtig=5)
        leib(kugel((v * (x + 0.42), 1.15, z(0.941)), 0.28), stoff("#101018", dunkel=0.0, hell=0.4), wichtig=7)
        leib(ei((v * (x - 0.3), 1.75, z(0.93)), (0.8, 0.5, 1.7)), haut.mit(hell=-0.3), wichtig=1.3)
        # Barteln: zwei lange Fäden am Maul, die nachschwingen
        bt = w.k(f"bartel_{n}", "leib", (v * 2.1, -0.3, z(0.985)), schwingt=(2.6, 1.1, 0.25))
        bt.raum_hinweis = ((-10, -10, z(0.94)), (10, 4, z(1.0) + 8))
        bt(strang([(v * 1.9, -0.3, z(0.985)), (v * 4.0, -1.2, z(1.0) + 1.0), (v * 5.6, -3.4, z(1.0) + 0.2), (v * 6.2, -5.6, z(1.0) - 1.2)], 0.42, 0.18), haut.mit(hell=0.2))
        # kleine runde Brustflossen
        x0, z0 = f.seite(0.80, -1.0) - 0.3, z(0.80)
        kn = w.k(f"flosse_{n}", "leib", (v * x0, -1.0, z0))
        kn.raum_hinweis = ((v * x0 - 3, -4, z0 - 4), (v * x0 + 3, 2, z0 + 3))
        kn(ei((v * x0, -1.0, z0 - 0.4), (0.9, 0.6, 1.0)), haut)
        b = faecher(21, 20, lambda u: 0.5 + 0.46 * math.sin(math.pi * min(1.0, u * 1.2 + 0.1)), 5, (64, 92, 120), (150, 182, 204), (255, 236, 130), saat=3, neigung=-0.2)
        bild = b.transpose(1, 0, 2)
        w.info.setdefault("flossen", []).append(Flosse(f"flosse_{n}", 1, -1.0, v * x0 if v > 0 else -x0 - 20 * 0.33, z0 - 6.4, 0.33, (bild if v > 0 else bild[::-1])[:, ::-1], 1.0))
    for i in range(1, len(f.glieder)):
        f.stueck(i)
    # der Flossensaum: oben vom Nacken bis zur Spitze, unten vom Bauch an
    hf, sf, rf = (52, 78, 104), (128, 164, 190), (255, 232, 120)
    for i in range(0, len(f.glieder)):
        n, _, a, b = f.glieder[i]
        u1, u0 = min(0.84, b / L + 0.5 - (0.012 if i else 0)), max(0.0, a / L + 0.5 + 0.012)
        lang = (u1 - u0) * L
        hoch = 4 if i < 5 else 3
        bild = faecher(max(10, int(round(lang * 3))), hoch * 3, lambda u: 0.95, max(3, int(lang / 1.8)), hf, sf, rf, saat=80 + i, neigung=0.15)
        saumflosse(w, n, bild, z(u1), f.oben((u0 + u1) / 2) - 0.7, hoch, lang)
        if i >= 1:
            saumflosse(w, n, bild, z(u1), f.unten((u0 + u1) / 2) + 0.6, hoch, lang, oben=False)
    w.info["feiner"].update(bartel_l=2, bartel_r=2)
    last = f.glieder[-1][0]
    bild = faecher(21, 12, lambda u: 0.35 + 0.6 * math.sin(math.pi * min(1.0, 0.25 + u)), 4, hf, sf, rf, saat=91)
    saumflosse(w, last, bild, z(0.0) + 0.6, 0.4, 4, 7)
    saumflosse(w, last, bild, z(0.0) + 0.6, 0.2, 4, 7, oben=False)
    return w


def main() -> None:
    from ansehen import Buehne, bogen
    from gestalt import netz
    was, aus, *namen = sys.argv[1:]
    bilder, titel = [], []
    for n in namen or list(ARTEN):
        g, t = ARTEN[n]
        w = g()
        nz = netz(w, fein=1.0 if n == "schlinger" else 0.5)
        L = w.info["laengen"][0]
        from ansehen import drehung
        offen = {"kiefer": (drehung(46 if n == "schlinger" else 24), None, None)}
        for yaw, pitch, d, pose in ((90.0, 4.0, 1.0, None), (38.0, 10.0, 0.92, offen), (16.0, 4.0, 0.72, offen), (120.0, 18.0, 1.0, None)):
            b = Buehne(760, 460, sky=((16, 44, 72), (6, 14, 30)))
            b.camera(yaw=yaw, pitch=pitch, dist=L / 16 * 1.16 * d, target=(0, 24.0, 0 if d > 0.8 else -L * 0.24), fov=32)
            b.zeige(nz, pose, licht=1.2)
            bilder.append(b.image())
            titel.append(t)
        print(n, len(nz.flaechen), "Flächen", len(w.knochen), "Knochen")
    bogen(bilder, 2, aus, titel)


if __name__ == "__main__":
    main()
