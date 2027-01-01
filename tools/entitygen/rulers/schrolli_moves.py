"""
Bewegungen von Schrolli dem Schöpfer (Vorschau 29). Jede seiner Künste hat eine eigene, auf den Tick genau zur Wirkung passende Bewegung (Zeiten: SchrolliAttacks).

In der Luft hält er den Speer, am Boden die Klinge aus Licht (im Spiel ist „am Boden“ seine zweite Phase: steht2, geht2 …). Neben dem Leib hat jede Bewegung eine Spur für die sechs
Schwingen: Wohin ihre Wurzeln zeigen, wie weit sie gefaltet sind, wie stark sie schlagen; dazu, wie weit die Weltkugel zur Seite weicht.

    python3 -B -m tools.entitygen.rulers.schrolli_moves schau AUS.jpg NAME[,NAME…]
"""
from __future__ import annotations

import math

import numpy as np

from .moves import Clip, breathe, gait
from .rig import Rig as R

# =============================================================================================
# Schwingen: je Paar (Neigung, nach vorn (+) oder hinten (−), Hebung (− oben, + unten), gefaltet 0–1)
# =============================================================================================
OFFEN = {1: (4, -13, -66, 0.04), 2: (0, -24, -16, 0.06), 3: (-4, -26, 30, 0.16)}
RUHIG = {1: (6, -26, -60, 0.30), 2: (2, -32, -16, 0.34), 3: (-2, -32, 30, 0.42)}
WEIT = {1: (6, -4, -58, 0.0), 2: (0, -8, -14, 0.0), 3: (-6, -12, 24, 0.0)}
HOCH = {1: (10, 4, -98, 0.02), 2: (4, -4, -56, 0.02), 3: (-2, -8, -10, 0.04)}
TIEF = {1: (6, 10, 2, 0.02), 2: (4, 8, 26, 0.02), 3: (0, 6, 52, 0.05)}
HINTEN = {1: (-6, -50, -40, 0.22), 2: (-4, -54, -6, 0.24), 3: (-4, -50, 30, 0.30)}
ZU = {1: (14, -46, -52, 0.86), 2: (8, -52, -20, 0.90), 3: (0, -46, 24, 0.90)}
VORN = {1: (16, 66, -38, 0.30), 2: (8, 70, -6, 0.30), 3: (0, 62, 30, 0.34)}
STURZ = {1: (-10, -66, -30, 0.55), 2: (-6, -68, 0, 0.60), 3: (-4, -62, 30, 0.66)}
HAENGT = {1: (10, 20, 6, 0.55), 2: (6, 10, 28, 0.60), 3: (0, 0, 46, 0.66)}


class K(Clip):
    """Ein Clip mit Schwingen: ``f(zeit, lage, schlag)`` setzt Stützpunkte, ``kugel(zeit, 0–1)`` schiebt die Weltkugel beiseite (1: hinter der Schulter)."""

    def __init__(self, name: str, start: R, flug=OFFEN, schlag: float = 1.0, lift: float = 0.0, loop: bool = False):
        super().__init__(name, start, lift=lift, loop=loop)
        self.flug = [(0.0, self._voll(flug), schlag)]
        self.rund = [(0.0, 0.0)]

    @staticmethod
    def _voll(lage) -> dict:
        """Je Flügel (Paar, Seite) eine Lage; wer nur das Paar nennt, meint beide."""
        out = {}
        for k in (1, 2, 3):
            for s in "rl":
                out[k, s] = tuple(float(v) for v in lage.get((k, s), lage.get(k, OFFEN[k])))
        return out

    def f(self, t: float, lage, schlag: float | None = None) -> "K":
        self.flug.append((float(t), self._voll(lage), self.flug[-1][2] if schlag is None else schlag))
        return self

    def kugel(self, t: float, v: float) -> "K":
        self.rund.append((float(t), float(v)))
        return self

    @staticmethod
    def _lauf(punkte, t):
        for (t0, a), (t1, b) in zip(punkte, punkte[1:]):
            if t <= t1:
                u = 1.0 if t1 <= t0 else max(0.0, (t - t0) / (t1 - t0))
                return a + (b - a) * (u * u * (3 - 2 * u))
        return punkte[-1][1]

    def bis(self, t: float, r: R, ease: str = "io", **mehr) -> "K":
        """Bis zum Tick ``t`` in die Haltung ``r``."""
        return self.to(t - self.t, r, ease, **mehr)

    def spuren(self) -> tuple[dict, np.ndarray, np.ndarray]:
        """Je Bild: {(Paar, Seite): [n, 4]}, Schlag [n], Kugel [n]."""
        n = int(round(self.t * 2)) + (0 if self.loop else 1)
        ts = np.arange(n) / 2.0
        flug = sorted(self.flug, key=lambda e: e[0])
        fl = {key: np.array([self._lauf([(t, np.array(l[key])) for t, l, _ in flug], t) for t in ts]) for key in flug[0][1]}
        schlag = np.array([self._lauf([(t, s) for t, _, s in flug], t) for t in ts])
        rund = np.array([self._lauf(sorted(self.rund), t) for t in ts])
        return fl, schlag, rund


# =============================================================================================
# In der Luft: der Speer rechts, die Weltkugel links
# =============================================================================================
L = R(hip=(0, -0.4, 0), hipr=(2, 6, 0), belly=(-2, 0, 0), chest=(-5, 3, 0), look=(3, 0, 0),
      rh=(-12.8, 1.0, -5.6), rup=(-0.06, -1.0, -0.05), redge=(0, 0, -1), relb=(-0.9, 0.5, 0.45),
      lh=(11.8, 1.8, -7.6), lup=(0, -1, 0), ledge=(0.3, 0, -1), lelb=(0.9, 0.7, 0.2),
      fr=(-2.7, 3.4, 8, 44, 3.6), fl=(2.6, 0.4, 6, 36, 2.2))
#: Speer zum Himmel
EMPOR = L.but(hip=(0, -1.0, 0), hipr=(-6, 12, 0), belly=(-7, 4, 0), chest=(-14, 10, 0), look=(-20, -4, 0), rh=(-9.6, -19.0, -3.4), rup=(-0.10, -0.99, -0.08), relb=(-0.9, -0.2, 0.3),
              lh=(13.4, 3.0, -2.6), lup=(0.3, -0.9, -0.2), fr=(-2.6, 5.4, 8, 56, 3.2), fl=(2.4, 1.6, 6, 50, 2.8))
#: Speer weist auf das Ziel
WEIST = L.but(hip=(0.3, 0.2, -2.4), hipr=(8, -14, 0), belly=(4, -6, 0), chest=(4, -18, 0), look=(4, 0, 0), rh=(-5.6, -5.4, -15.0), rup=(0.10, -0.06, -0.99), redge=(0, -1, 0), relb=(-0.8, 0.5, 0.2),
              lh=(12.4, -2.0, 4.0), lup=(0.5, -0.8, 0.3), lelb=(0.9, 0.3, 0.5), fr=(-2.6, 8.4, 10, 58, 3.6), fl=(2.6, -2.4, 4, 24, 2.6))
#: weit ausgeholt (Stoß)
HOLT = L.but(hip=(-0.6, 0.8, 2.4), hipr=(-4, 36, 0), belly=(-3, 12, 0), chest=(-6, 20, 0), look=(2, 2, 0), rh=(-10.8, -4.4, 6.4), rup=(0.16, 0.02, -0.99), redge=(0, 0.99, 0.05), relb=(-0.7, 0.1, 0.8),
             lh=(5.4, -4.6, -11.6), lup=(0.1, -0.5, -0.8), lelb=(0.9, 0.4, 0.2), fr=(-3.0, 7.0, 14, 50, 3.0), fl=(2.6, -2.8, 4, 24, 2.4))
#: beide Arme zum Himmel
BEIDE = L.but(hip=(0, -1.6, -0.2), hipr=(-8, 0, 0), belly=(-8, 0, 0), chest=(-18, 0, 0), look=(-24, 0, 0), rh=(-10.8, -18.6, -3.0), rup=(-0.30, -0.95, 0.02), relb=(-0.9, -0.2, 0.3),
              lh=(10.8, -18.4, -3.6), lup=(0.3, -0.95, 0), lelb=(0.9, -0.2, 0.3), fr=(-2.3, 4.2, 6, 60, 2.8), fl=(2.3, 3.0, 6, 58, 3.2))
#: alles an sich gezogen
ENG = L.but(hip=(0, 1.2, 0.6), hipr=(12, 0, 0), belly=(12, 0, 0), chest=(18, 0, 0), look=(24, 0, 0), rh=(-5.2, -2.6, -9.8), rup=(-0.25, -0.95, -0.15), relb=(-0.9, 0.6, 0.2), lh=(5.2, -0.6, -9.8), lup=(0, -1, 0),
            fr=(-2.2, 1.6, 6, 26, 7.0), fl=(2.2, 0.2, 6, 22, 7.8))
#: die Arme weit auf
AUF = L.but(hip=(0, -1.4, -0.6), hipr=(-6, 0, 0), belly=(-8, 0, 0), chest=(-16, 0, 0), look=(-12, 0, 0), rh=(-18.0, -7.4, -2.6), rup=(-0.30, -0.95, -0.06), relb=(-0.8, 0.5, 0.4),
            lh=(18.0, -7.2, -3.0), lup=(0.3, -0.95, 0), lelb=(0.8, 0.5, 0.4), fr=(-2.6, 4.6, 8, 58, 3.0), fl=(2.6, 3.4, 8, 58, 3.4))
#: beide Hände stoßen nach vorn
STOESST = L.but(hip=(0, 0.6, -3.0), hipr=(14, 0, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(4, 0, 0), rh=(-7.0, -5.6, -14.4), rup=(-0.25, -0.95, -0.2), relb=(-0.9, 0.5, 0.2),
                lh=(7.0, -5.8, -14.6), lup=(0.1, -0.5, -0.86), lelb=(0.9, 0.5, 0.2), fr=(-2.6, 7.6, 8, 60, 3.4), fl=(2.6, 5.4, 8, 54, 2.8))
#: Speer nach unten gestoßen
NIEDER = L.but(hip=(0, 2.0, -1.4), hipr=(14, -8, 0), belly=(10, -4, 0), chest=(20, -8, 0), look=(16, 0, 0), rh=(-5.4, 3.6, -11.0), rup=(0.06, 0.98, -0.18), redge=(0, 0, -1), relb=(-0.9, 0.1, 0.4),
               lh=(5.0, -3.0, -11.4), lup=(0, -0.6, -0.8), fr=(-2.8, 4.0, 10, 30, 5.2), fl=(2.8, 2.0, 8, 30, 5.6))
#: die Linke holt aus / wirft
LINKS_ZURUECK = L.but(hip=(0.4, 0.2, 2.0), hipr=(-4, -32, 0), belly=(-4, -10, 0), chest=(-10, -24, 0), look=(0, 2, 0), rh=(-9.0, -3.6, -11.0), rup=(-0.2, -0.95, -0.2), lh=(14.6, -11.0, 6.4), lup=(0.3, -0.9, 0.3),
                      lelb=(0.8, 0.0, 0.7), fr=(-2.6, 0.0, 6, 26, 2.6), fl=(3.0, 6.4, 12, 50, 3.2))
LINKS_VOR = L.but(hip=(-0.3, 0.8, -3.6), hipr=(14, 28, 0), belly=(6, 10, 0), chest=(12, 22, 0), look=(6, 0, 0), rh=(-13.4, -1.4, 4.4), rup=(-0.5, -0.8, 0.3), relb=(-0.8, 0.3, 0.6), lh=(3.0, -4.8, -15.4),
                  lup=(0, -0.3, -0.95), lelb=(0.9, 0.5, 0.2), fr=(-2.8, 9.0, 10, 58, 3.6), fl=(2.6, -3.6, 4, 18, 2.6))
#: er singt: die Hände halb gehoben, der Kopf geneigt
SINGT = L.but(hip=(0, -0.8, 0), hipr=(-2, 0, 0), belly=(-4, 0, 0), chest=(-12, 0, 0), look=(-14, 0, 0), rh=(-13.6, -6.0, -6.4), rup=(-0.12, -0.99, 0), lh=(13.2, -7.0, -7.0), lup=(0.2, -0.95, -0.1), lelb=(0.9, 0.7, 0.2))
#: am Ende: auf einem Knie, auf den Speer gestützt
KNIET = L.but(hip=(0, 9.2, 0.6), hipr=(18, 0, 0), belly=(14, 0, 0), chest=(22, 0, 0), look=(44, 0, 0), rh=(-7.6, 3.0, -9.6), rup=(0.02, -1.0, 0.03), relb=(-0.9, 0.4, 0.2), lh=(6.8, 12.6, -5.0), lup=(0, -0.6, -0.8),
              lelb=(0.9, 0.3, 0.4), fr=(-2.8, 9.0, 4, 60, 0.0), fl=(3.0, -3.4, 4, 0, 0.0))


def luft(name: str, dauer: float, schritte, flug=(), kugel=(), marken=(), start: R = L, flug0=OFFEN, ende: R = L) -> K:
    """Eine Kunst aus Stützpunkten: ``schritte`` = [(bis zu welchem Tick, Haltung, Art)], danach zurück ins Schweben (``ende``)."""
    c = K(name, start, flug0)
    for bis, haltung, art in schritte:
        d = bis - c.t
        if d > 0:
            c.to(d, haltung, art)
    if dauer > c.t and ende is not None:
        c.bis(dauer, ende, "io2")
    for e in flug:
        c.f(*e)
    for e in kugel:
        c.kugel(*e)
    for t in marken:
        c.mark("hit", t)
    return c


def zittert(r: R, k: float = 1.0) -> R:
    """Dieselbe Haltung, ein wenig weiter gespannt (für langes Halten)."""
    return r.but(chest=tuple(v + d * k for v, d in zip(r.chest, (-2.4, 1.2, 0))), rh=tuple(v + d * k for v, d in zip(r.rh, (-0.3, -0.7, 0.3))), lh=tuple(v + d * k for v, d in zip(r.lh, (0.3, -0.6, 0.3))),
                 hip=tuple(v + d * k for v, d in zip(r.hip, (0, -0.5, 0))))


def befehl(t: float, r_hoch: R, r_ab: R) -> list:
    """Ein Ruck mit dem gehobenen Speer, der zum Zeitpunkt ``t`` trifft."""
    return [(t - 5, zittert(r_hoch, 1.6), "io2"), (t, r_ab, "strike"), (t + 4, r_ab, "lin")]


def luftkuenste() -> list[K]:
    ab = EMPOR.but(rh=(-9.0, -10.6, -9.6), rup=(0.0, -0.86, -0.50), chest=(2, 0, 0), look=(2, 0, 0), hipr=(4, 4, 0))
    out = []
    a = out.append
    # Lichtspeere: Er reckt den Speer, sie sammeln sich über ihm, dann weist er auf sein Opfer
    a(luft("lances", 72, [(8, EMPOR, "io2"), (20, zittert(EMPOR), "lin"), (26, WEIST, "strike"), (46, zittert(WEIST), "lin")], [(8, HOCH, 0.7), (21, HOCH), (26, WEIT, 0.6), (50, WEIT), (72, OFFEN, 1.0)], [(8, 0.3), (24, 1), (52, 1), (70, 0)], [22]))
    # Strahlenkranz-Klinge: Er greift hinter sich und schleudert ihn
    a(luft("halo", 90, [(11, LINKS_ZURUECK, "io2"), (14, LINKS_ZURUECK, "lin"), (18, LINKS_VOR, "strike"), (28, LINKS_VOR, "lin"), (46, L, "io2"), (66, AUF, "io2"), (76, AUF, "lin")],
           [(11, HINTEN, 0.5), (18, TIEF), (28, WEIT, 0.8), (66, WEIT), (90, OFFEN, 1.0)], [(6, 1), (78, 1), (90, 0)], [16]))
    # Säulen des Lichts: zwei, drei Rucke mit dem Speer
    a(luft("pillars", 100, [(8, EMPOR, "io2"), *befehl(36, EMPOR, ab), (54, EMPOR, "io2"), *befehl(70, EMPOR, ab), (82, zittert(ab), "lin")], [(8, HOCH, 0.8), (31, HOCH), (37, TIEF), (54, HOCH), (65, HOCH), (71, TIEF), (100, OFFEN, 1.0)],
           [(10, 0.6), (84, 0.6), (98, 0)], [36, 70]))
    a(luft("starfall", 112, [(13, BEIDE, "io2"), (54, zittert(BEIDE), "lin"), (96, BEIDE, "lin")], [(13, HOCH, 0.6), (96, HOCH), (112, OFFEN, 1.0)], [(10, 1), (98, 1), (110, 0)], [20]))
    # Speerschlag: hoch hinauf, dann stößt er mit dem ganzen Leib hinab
    a(luft("smite", 64, [(9, EMPOR, "io2"), (29, zittert(EMPOR, 1.8), "lin"), (34, NIEDER, "strike"), (46, NIEDER, "lin")], [(9, HOCH, 0.5), (29, HOCH), (34, STURZ), (46, HINTEN, 0.3), (64, OFFEN, 1.0)], [(8, 1), (48, 1), (62, 0)], [34]))
    # Strahl der Schöpfung: Der Speer zielt, der Leib stemmt sich dagegen
    a(luft("sunbeam", 128, [(10, HOLT, "io2"), (24, HOLT, "lin"), (30, WEIST, "strike"), (70, zittert(WEIST), "lin"), (113, WEIST, "lin")], [(10, HINTEN, 0.5), (30, WEIT, 0.7), (112, WEIT), (128, OFFEN, 1.0)], [(8, 1), (114, 1), (126, 0)], [30]))
    a(luft("orb", 110, [(10, LINKS_ZURUECK, "io2"), (15, LINKS_ZURUECK, "lin"), (20, LINKS_VOR, "strike"), (32, LINKS_VOR, "lin"), (52, L, "io2")], [(10, HINTEN, 0.5), (20, TIEF), (32, WEIT, 0.8), (54, OFFEN, 1.0)], (), [18]))
    # Federsturm: drei Schläge aller Schwingen
    weit = AUF.but(chest=(-10, 0, 0), look=(-4, 0, 0))
    vor = L.but(hip=(0, 0.6, -2.2), hipr=(14, 0, 0), belly=(8, 0, 0), chest=(16, 0, 0), look=(4, 0, 0), rh=(-15.2, -1.6, -8.8), lh=(15.0, -1.8, -9.2), fr=(-2.6, 7.4, 8, 60, 3.4), fl=(2.6, 5.4, 8, 56, 2.8))
    a(luft("feathers", 80, [(13, weit, "io2"), (18, vor, "strike"), (27, weit, "io2"), (32, vor, "strike"), (41, weit, "io2"), (46, vor, "strike"), (55, weit, "io2"), (60, vor, "strike"), (66, vor, "lin")],
           [(13, HOCH, 0.0), (18, VORN), (27, HOCH), (32, VORN), (41, HOCH), (46, VORN), (55, HOCH), (60, VORN), (66, VORN), (80, OFFEN, 1.0)], [(6, 1), (68, 1), (78, 0)], [18, 32, 46, 60]))
    # Göttliches Urteil: Er zeichnet das Opfer, dann reißt er den Speer hoch und hinab
    a(luft("judgment", 100, [(8, WEIST, "io2"), (54, zittert(WEIST), "lin"), (64, EMPOR, "io2"), (70, NIEDER, "strike"), (82, NIEDER, "lin")], [(8, WEIT, 0.5), (54, WEIT), (64, HOCH), (70, STURZ), (82, HINTEN), (100, OFFEN, 1.0)], [(6, 1), (84, 1), (98, 0)], [70]))
    a(luft("seraphs", 64, [(12, ENG, "io2"), (24, ENG, "lin"), (30, AUF, "strike"), (48, AUF, "lin")], [(12, VORN, 0.3), (24, VORN), (30, WEIT, 0.9), (48, WEIT), (64, OFFEN, 1.0)], [(8, 1), (50, 1), (62, 0)], [30]))
    # Lichtsprung: Er zieht sich zusammen, ist fort – und kommt mit einem Schnitt zurück
    quer = L.but(hipr=(4, -30, 0), belly=(2, -10, 0), chest=(6, -22, 0), look=(4, 0, 0), rh=(8.6, -3.4, -11.6), rup=(0.94, -0.20, -0.28), redge=(0.3, 0.1, 0.94), relb=(-0.6, 0.6, 0.2), lh=(13.6, 0.0, 2.0), hip=(0, 0.6, -2.0))
    c = K("blink", L).to(4, ENG, "io2").hold(12)
    c.to(1, L.but(hipr=(-2, 34, 0), belly=(0, 12, 0), chest=(-6, 24, 0), rh=(-14.4, -6.0, 2.4), rup=(-0.80, -0.40, 0.44), redge=(-0.5, 0.0, -0.86), lh=(6.0, -3.0, -10.6)), "snap")
    c.through(6, [(0.5, dict(rh=(-3.0, -4.6, -14.6), rup=(0.10, -0.30, -0.95), redge=(0.99, 0.05, 0.08))), (1.0, dict(rh=quer.rh, rup=quer.rup, redge=quer.redge))], quer).mark("hit", 20).hold(6).bis(48, L, "io2")
    out.append(c.f(4, ZU, 0.0).f(16, ZU).f(19, WEIT).f(30, WEIT, 0.8).f(48, OFFEN, 1.0).kugel(3, 1).kugel(34, 1).kugel(46, 0))
    a(luft("gale", 66, [(24, weit, "io2"), (27, weit, "lin"), (31, vor, "strike"), (44, vor, "lin")], [(24, HOCH, 0.0), (27, HOCH), (31, VORN), (44, VORN), (66, OFFEN, 1.0)], [(8, 1), (48, 1), (64, 0)], [30]))
    # Sonnenrad: Er hält es zwischen den Händen und dreht sich mit ihm
    rad = AUF.but(chest=(-8, 0, 0), look=(2, 0, 0), rh=(-16.4, -4.4, -7.4), lh=(16.4, -4.2, -7.8))
    a(luft("sunwheel", 172, [(12, BEIDE, "io2"), (28, rad, "io2"), (60, rad.but(hipr=(-4, 14, 0), chest=(-8, 12, 0)), "io"), (92, rad.but(hipr=(-4, -14, 0), chest=(-8, -12, 0)), "io"), (124, rad.but(hipr=(-4, 12, 0), chest=(-8, 10, 0)), "io"), (152, AUF, "io")],
           [(12, HOCH, 0.5), (28, WEIT, 0.5), (152, WEIT), (172, OFFEN, 1.0)], [(8, 1), (154, 1), (170, 0)], [30]))
    a(luft("choir", 108, [(10, SINGT, "io2"), (36, zittert(SINGT, 1.6), "io"), (62, SINGT, "io"), (92, zittert(SINGT, 1.6), "io")], [(10, WEIT, 0.5), (92, WEIT), (108, OFFEN, 1.0)], [(8, 0.0), (106, 0)], [20]))
    a(luft("word", 86, [(26, BEIDE, "io2"), (52, zittert(BEIDE, 2.0), "lin"), (57, AUF, "strike"), (68, zittert(AUF), "lin")], [(26, HOCH, 0.3), (52, HOCH), (57, WEIT, 0.3), (68, WEIT), (86, OFFEN, 1.0)], [(12, 1), (70, 1), (84, 0)], [56]))
    a(luft("timestop", 132, [(12, EMPOR, "io2"), (20, zittert(EMPOR, 1.8), "strike"), (82, zittert(EMPOR), "lin"), (86, NIEDER.but(hip=(0, 0.4, -0.8)), "strike"), (98, NIEDER.but(hip=(0, 0.4, -0.8)), "lin")],
           [(12, HOCH, 0.4), (20, WEIT, 0.0), (82, WEIT, 0.0), (86, TIEF, 0.3), (132, OFFEN, 1.0)], [(8, 1), (100, 1), (130, 0)], [20, 84]))
    # ---- Wahre Gestalt
    a(luft("planets", 132, [(8, BEIDE, "io2"), (36, zittert(BEIDE), "lin"), (42, LINKS_ZURUECK, "io2"), (47, LINKS_VOR, "strike"), (54, LINKS_VOR, "lin"), (61, LINKS_ZURUECK, "io2"), (67, LINKS_VOR, "strike"), (74, LINKS_VOR, "lin"),
                            (81, LINKS_ZURUECK, "io2"), (87, LINKS_VOR, "strike"), (98, LINKS_VOR, "lin")],
           [(8, HOCH, 0.5), (36, HOCH), (47, TIEF), (61, HOCH), (67, TIEF), (81, HOCH), (87, TIEF), (100, WEIT, 0.8), (132, OFFEN, 1.0)], [(6, 1), (104, 1), (128, 0)], [46, 66, 86]))
    a(luft("supernova", 178, [(16, ENG, "io2"), (70, ENG.but(hip=(0, 0.6, 0.6), look=(20, 0, 0)), "lin"), (84, BEIDE, "io2"), (134, zittert(BEIDE, 2.4), "lin"), (141, AUF, "strike"), (158, zittert(AUF), "lin")],
           [(16, VORN, 0.2), (70, VORN), (84, HOCH, 0.3), (134, HOCH), (141, WEIT, 0.0), (158, WEIT, 0.6), (178, OFFEN, 1.0)], [(8, 1), (160, 1), (176, 0)], [140]))
    a(luft("genesis", 158, [(22, WEIST, "io2"), (60, zittert(WEIST), "lin"), (104, WEIST, "lin"), (112, AUF, "strike"), (134, zittert(AUF), "lin")], [(22, WEIT, 0.5), (100, HINTEN, 0.3), (112, WEIT, 0.0), (134, WEIT, 0.7), (158, OFFEN, 1.0)], [(10, 1), (136, 1), (156, 0)], [110]))
    a(luft("constellation", 128, [(9, WEIST.but(rh=(-3.0, -9.0, -14.0)), "io2"), (22, WEIST.but(rh=(-12.0, -8.0, -12.0), chest=(2, 4, 0)), "io"), (36, WEIST.but(rh=(1.0, -3.0, -14.4), chest=(4, -24, 0)), "io"), (50, WEIST, "io"), (106, zittert(WEIST), "lin"),
                                  (112, AUF, "strike"), (118, AUF, "lin")], [(9, WEIT, 0.7), (106, WEIT), (112, HOCH), (128, OFFEN, 1.0)], [(8, 1), (116, 1), (126, 0)], [56, 110]))
    a(luft("twin_halos", 124, [(11, ENG, "io2"), (14, ENG, "lin"), (19, AUF, "strike"), (40, zittert(AUF), "lin"), (60, L, "io2"), (96, AUF, "io2"), (106, AUF, "lin")], [(11, VORN, 0.3), (19, WEIT, 0.5), (106, WEIT), (124, OFFEN, 1.0)], [(8, 1), (108, 1), (122, 0)], [16]))
    a(luft("apocalypse", 212, [(14, BEIDE, "io2"), (60, zittert(BEIDE, 2.0), "io"), (106, BEIDE, "io"), (150, zittert(BEIDE, 2.0), "io"), (192, BEIDE, "io")], [(14, HOCH, 0.7), (192, HOCH), (212, OFFEN, 1.0)], [(10, 1), (194, 1), (210, 0)], [30]))
    # Augenstrahlen: Der Kopf führt, die Arme hängen offen
    schaut = L.but(hip=(0, -0.6, -1.2), hipr=(8, 0, 0), belly=(2, 0, 0), chest=(2, 0, 0), look=(2, 0, 0), rh=(-15.4, 1.0, 1.0), rup=(-0.4, -0.88, 0.2), lh=(15.2, 0.6, 1.0), lup=(0.4, -0.9, 0.1), lelb=(0.8, 0.5, 0.5))
    a(luft("eye_beams", 138, [(18, schaut.but(look=(-10, 0, 0), chest=(-8, 0, 0)), "io2"), (30, schaut, "strike"), (74, zittert(schaut), "lin"), (118, schaut, "lin")], [(18, HOCH, 0.4), (30, WEIT, 0.5), (118, WEIT), (138, OFFEN, 1.0)], [(8, 1), (120, 1), (136, 0)], [30]))
    # Kometensturz: hinauf, Speer voran hinab, Einschlag
    sturz = L.but(hip=(0, -1.0, -1.0), hipr=(70, 0, 0), belly=(6, 0, 0), chest=(4, 0, 0), look=(62, 0, 0), rh=(-4.0, 6.0, -15.0), rup=(0.05, 0.80, -0.60), redge=(0, 0.6, 0.8), relb=(-0.9, 0.2, 0.2), lh=(4.0, 2.0, -12.0), lup=(0, 0.8, -0.6),
                  fr=(-2.0, 13.0, 4, 70, 15.0), fl=(2.0, 12.0, 4, 70, 16.0))
    a(luft("comet", 118, [(10, ENG, "io2"), (30, EMPOR, "io2"), (36, EMPOR, "lin"), (44, sturz, "io2"), (69, sturz, "lin"), (72, KNIET, "strike"), (98, KNIET, "lin")], [(10, ZU, 0.2), (30, HOCH, 1.3), (40, STURZ, 0.0), (69, STURZ), (74, TIEF, 0.0), (98, HAENGT), (118, OFFEN, 1.0)],
           [(6, 1), (100, 1), (116, 0)], [70]))
    a(luft("world_split", 100, [(17, EMPOR, "io2"), (24, NIEDER, "strike"), (34, NIEDER, "lin"), (52, EMPOR, "io2"), (58, NIEDER, "strike"), (72, NIEDER, "lin")], [(17, HOCH, 0.6), (24, STURZ), (34, HINTEN), (52, HOCH), (58, STURZ), (72, HINTEN), (100, OFFEN, 1.0)],
           [(8, 1), (74, 1), (98, 0)], [24, 58]))
    a(luft("recreation", 172, [(18, ENG, "io2"), (60, ENG.but(hip=(0, -0.6, 0)), "lin"), (100, SINGT, "io"), (146, zittert(SINGT, 2.0), "io"), (154, AUF, "strike"), (162, AUF, "lin")], [(18, VORN, 0.1), (60, VORN), (100, WEIT, 0.4), (146, HOCH), (154, WEIT, 0.6), (172, OFFEN, 1.0)],
           [(10, 0.5), (160, 0.5), (170, 0)], [152]))
    a(luft("light_cage", 100, [(9, EMPOR, "io2"), (42, zittert(EMPOR, 1.6), "lin"), (48, L.but(rh=(-5.0, -7.0, -12.6), rup=(0.1, -0.9, -0.4), lh=(5.0, -7.0, -12.8), lup=(0, -0.9, -0.3), chest=(8, 0, 0), look=(4, 0, 0)), "strike"),
                               (62, ENG, "lin")], [(9, HOCH, 0.5), (42, HOCH), (48, VORN, 0.3), (62, VORN), (100, OFFEN, 1.0)], [(6, 1), (66, 1), (98, 0)], [48]))
    zieht = LINKS_VOR.but(lh=(4.6, -6.0, -14.6), lup=(0, -0.95, -0.2), rh=(-14.6, -2.0, 3.0))
    a(luft("black_hole", 150, [(12, zieht, "io2"), (60, zittert(zieht, 1.6), "lin"), (100, zieht.but(hip=(-0.3, 0.8, -1.0), lh=(5.0, -5.0, -12.0)), "lin"), (118, zittert(zieht, 2.0), "io2"), (125, AUF, "strike"), (136, AUF, "lin")],
           [(12, HINTEN, 0.3), (118, VORN, 0.1), (125, WEIT, 0.2), (136, WEIT), (150, OFFEN, 1.0)], [(8, 1), (138, 1), (149, 0)], [124]))
    # ---- der Allmächtige
    a(luft("sunfall", 132, [(12, BEIDE, "io2"), (30, zittert(BEIDE, 1.8), "io"), (50, BEIDE, "io"), (70, zittert(BEIDE, 1.8), "io"), (90, BEIDE, "io"), (108, zittert(BEIDE, 1.8), "io")], [(12, HOCH, 0.8), (108, HOCH), (132, OFFEN, 1.0)], [(10, 1), (110, 1), (130, 0)], [16]))
    a(luft("prism", 176, [(10, ENG, "io2"), (32, AUF, "io2"), (70, rad.but(hipr=(-4, 12, 0)), "io"), (110, rad.but(hipr=(-4, -12, 0)), "io"), (150, AUF, "io"), (162, AUF, "lin")], [(10, VORN, 0.2), (32, WEIT, 0.4), (160, WEIT), (176, OFFEN, 1.0)], [(8, 1), (162, 1), (174, 0)], [32]))
    a(luft("blades", 112, [(4, EMPOR, "io2"), *befehl(9, EMPOR, ab), (22, EMPOR, "io2"), (36, zittert(EMPOR), "lin"), *befehl(45, EMPOR, ab), (58, EMPOR, "io2"), (70, zittert(EMPOR), "lin"), *befehl(79, EMPOR, ab), (96, zittert(ab), "lin")],
           [(4, HOCH, 0.6), (9, TIEF), (22, HOCH), (40, HOCH), (45, TIEF), (58, HOCH), (74, HOCH), (79, TIEF), (112, OFFEN, 1.0)], [(4, 1), (98, 1), (110, 0)], [36, 68, 98]))
    a(luft("flare", 124, [(9, LINKS_ZURUECK, "io2"), (14, LINKS_VOR, "strike"), (36, zittert(LINKS_VOR), "lin"), (43, HOLT, "io2"), (48, WEIST, "strike"), (100, zittert(WEIST), "lin")], [(9, HOCH, 0.5), (14, TIEF), (36, HOCH), (48, TIEF), (100, WEIT, 0.5), (124, OFFEN, 1.0)],
           [(4, 1), (104, 1), (122, 0)], [12, 46]))
    a(luft("solar_judgment", 236, [(14, BEIDE, "io2"), (58, zittert(BEIDE, 1.6), "lin"), (64, AUF, "strike"), (76, BEIDE, "io2"), (95, zittert(BEIDE), "lin"), (100, AUF, "strike"), (112, BEIDE, "io2"), (127, zittert(BEIDE), "lin"), (132, AUF, "strike"),
                                   (150, ENG, "io2"), (206, zittert(BEIDE, 2.6), "io2"), (214, NIEDER, "strike"), (224, AUF, "strike")],
           [(14, HOCH, 0.4), (58, HOCH), (64, WEIT), (76, HOCH), (100, WEIT), (112, HOCH), (132, WEIT), (150, VORN, 0.1), (206, HOCH, 0.2), (214, STURZ), (224, WEIT), (236, OFFEN, 1.0)], [(10, 1), (226, 1), (235, 0)], [64, 100, 132, 214]))
    return out


# =============================================================================================
# Am Boden: die Klinge aus Licht
# =============================================================================================
B = R(hip=(0, 1.0, 0), hipr=(4, 16, 0), belly=(2, 2, 0), chest=(4, 8, 0), look=(2, 0, 0),
      rh=(-9.4, 0.6, -9.2), rup=(0.20, -0.80, -0.56), redge=(0.0, -0.57, 0.82), relb=(-0.9, 0.5, 0.3),
      lh=(9.0, -1.0, -8.6), lup=(0, -0.5, -0.86), ledge=(0, -0.86, 0.5), lelb=(0.9, 0.6, 0.2), fr=(-4.6, 4.2, 30, 0, 0), fl=(4.0, -3.8, 6, 0, 0))
#: hoch über der rechten Schulter / nach dem Schnitt links unten / links ausgeholt / nach dem Aufwärtsschnitt
RECHTS_HOCH = B.but(hip=(-0.6, 1.4, 1.6), hipr=(0, 36, 0), belly=(-2, 12, 0), chest=(-8, 22, 4), look=(2, 2, 0), rh=(-11.6, -14.6, 3.4), rup=(-0.40, -0.66, 0.63), redge=(-0.35, -0.5, -0.79), relb=(-0.9, -0.1, 0.5), lh=(5.4, -5.4, -11.6),
                    fr=(-4.8, 6.4, 30, 0, 0), fl=(3.8, -4.2, 4, 0, 0))
LINKS_TIEF = B.but(hip=(0.6, 2.2, -2.6), hipr=(10, -32, 0), belly=(6, -12, 0), chest=(12, -24, -4), look=(4, 0, 0), rh=(8.0, 5.0, -10.4), rup=(0.86, 0.34, -0.38), redge=(0.36, 0.12, 0.92), relb=(-0.6, 0.6, 0.2), lh=(12.0, -2.0, 4.0), lup=(0.5, -0.5, 0.7),
                   fr=(-4.6, 6.6, 26, 16, 0), fl=(4.0, -7.4, 2, 0, 0))
RECHTS_AUS = B.but(hip=(-0.2, 1.4, -2.0), hipr=(2, 28, 0), belly=(-2, 10, 0), chest=(-6, 20, 0), look=(2, 0, 0), rh=(-14.6, -10.6, -3.4), rup=(-0.74, -0.62, 0.24), redge=(-0.3, 0.0, -0.95), relb=(-0.8, 0.2, 0.5), lh=(7.0, -1.6, -10.0),
                   fr=(-4.4, -3.4, 10, 0, 0), fl=(4.4, 5.4, 26, 10, 0))
BEIDE_HOCH = B.but(hip=(0, 0.6, 1.2), hipr=(-6, 8, 0), belly=(-6, 2, 0), chest=(-16, 4, 0), look=(-8, 0, 0), rh=(-3.6, -19.4, 1.6), rup=(0.02, -0.55, 0.83), redge=(0, -0.83, -0.55), relb=(-0.9, -0.1, 0.1), lh=(4.0, -17.6, 2.0), lup=(0, -0.5, 0.8),
                   lelb=(0.9, -0.1, 0.1), lhold=1.0, lgrip=-4.6)
SPALT = B.but(hip=(0, 4.6, -3.4), hipr=(20, 0, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(-2, 0, 0), rh=(-1.6, 7.0, -12.6), rup=(0.0, 0.50, -0.87), redge=(0, 0.87, 0.5), relb=(-0.9, 0.4, 0.1), lh=(2.0, 5.0, -9.0), lhold=1.0, lgrip=-4.6, lelb=(0.9, 0.5, 0.1),
              fr=(-4.6, 8.0, 20, 26, 0), fl=(4.0, -7.6, 2, 0, 0))


def schnitt_ab(c: K, ticks: float) -> K:
    """Von rechts oben nach links unten."""
    return c.through(ticks, [(0.45, dict(rh=(-4.0, -6.0, -14.6), rup=(-0.10, -0.36, -0.93), redge=(0.80, 0.50, -0.30))), (1.0, dict(rh=LINKS_TIEF.rh, rup=LINKS_TIEF.rup, redge=LINKS_TIEF.redge))], LINKS_TIEF)


def schnitt_auf(c: K, ticks: float) -> K:
    """Von links unten nach rechts oben."""
    return c.through(ticks, [(0.5, dict(rh=(-2.4, -3.2, -15.2), rup=(0.12, -0.18, -0.97), redge=(-0.92, -0.34, -0.18))), (1.0, dict(rh=RECHTS_AUS.rh, rup=RECHTS_AUS.rup, redge=RECHTS_AUS.redge))], RECHTS_AUS)


def strike(name: str, hits) -> K:
    c = K(name, B, RUHIG, 0.3, lift=2.0)
    c.f(0, RUHIG, 0.3)
    for i, h in enumerate(hits[:-1]):
        if i % 2 == 0:
            c.bis(h - 4, RECHTS_HOCH, "io2")
            schnitt_ab(c, 7).mark("hit", h)
        else:
            c.bis(h - 4, LINKS_TIEF.but(hipr=(8, -38, 0), chest=(10, -30, -4), rh=(9.4, 3.6, -7.4)), "io2")
            schnitt_auf(c, 7).mark("hit", h)
        c.f(h - 5, HINTEN).f(h + 1, WEIT).f(h + 6, RUHIG)
    last = hits[-1]
    c.bis(last - 4, BEIDE_HOCH, "io2")
    c.through(5, [(0.5, dict(rh=(-2.4, -9.0, -14.6), rup=(0.0, -0.50, -0.87), redge=(0, 0.87, -0.5), lgrip=-4.6)), (1.0, dict(rh=SPALT.rh, rup=SPALT.rup, redge=SPALT.redge, lgrip=-4.6))], SPALT).mark("hit", last)
    c.shake(5, 1.0).hold(4).bis(80, B, "io2")
    return c.f(last - 5, HOCH).f(last + 1, TIEF).f(last + 9, TIEF).f(80, RUHIG).kugel(6, 1).kugel(70, 1).kugel(80, 0)


def slashes(name: str, times) -> K:
    """Lichtsicheln: weite, flache Bögen dicht über dem Boden."""
    re = B.but(hip=(-0.6, 3.2, 0.6), hipr=(6, 40, 0), belly=(4, 14, 0), chest=(8, 26, 0), look=(2, 0, 0), rh=(-15.0, 2.0, 2.4), rup=(-0.94, 0.06, 0.34), redge=(-0.34, 0, -0.94), relb=(-0.8, 0.3, 0.6), lh=(6.0, -2.0, -11.0), fr=(-5.6, 5.0, 30, 0, 0), fl=(4.8, -4.4, 6, 0, 0))
    li = re.but(hipr=(6, -38, 0), belly=(4, -14, 0), chest=(8, -28, 0), rh=(11.6, 2.4, -6.8), rup=(0.96, 0.08, 0.26), redge=(0.27, 0, 0.96), relb=(-0.5, 0.6, 0.2), lh=(13.0, -1.0, 3.0), lup=(0.5, -0.5, 0.7))
    c = K(name, B, RUHIG, 0.3, lift=1.6)
    for i, h in enumerate(times):
        a, b = (re, li) if i % 2 == 0 else (li, re)
        c.bis(h - 3, a, "io2")
        c.through(6, [(0.5, dict(rh=(-2.4, 1.0, -15.4), rup=(0.0, 0.06, -1.0), redge=(1.0 if i % 2 == 0 else -1.0, 0, 0.02))), (1.0, dict(rh=b.rh, rup=b.rup, redge=b.redge))], b).mark("hit", h)
        c.f(h - 4, HINTEN).f(h + 1, WEIT).f(h + 5, RUHIG)
    c.hold(3).bis(74, B, "io2")
    return c.f(74, RUHIG).kugel(6, 1).kugel(64, 1).kugel(74, 0)


def bodenkuenste() -> list[K]:
    out = []
    # Landung: kopfüber hinab, dann tief in die Knie, die Faust am Boden
    faust = B.but(hip=(0, 8.4, 0), hipr=(28, 0, 0), belly=(14, 0, 0), chest=(14, 0, 0), look=(6, 0, 0), rh=(-13.4, 3.0, 3.0), rup=(-0.70, -0.30, 0.64), redge=(-0.5, 0.5, -0.5), relb=(-0.8, 0.2, 0.6), lh=(3.4, 21.0, -9.4), lup=(0, 0.3, -0.95), lelb=(0.9, 0.2, 0.2),
                  fr=(-4.6, 8.6, 20, 52, 0), fl=(4.6, -3.0, 10, 0, 0))
    faellt = L.but(hip=(0, -1.0, 0), hipr=(30, 0, 0), chest=(6, 0, 0), look=(20, 0, 0), rh=(-15.0, -6.0, 4.0), rup=(-0.6, -0.5, 0.6), lh=(13.0, -4.0, -6.0), fr=(-3.0, 8.0, 6, 60, 8.0), fl=(3.0, 2.0, 6, 50, 9.0))
    c = K("descend", L, lift=0.0).to(8, EMPOR, "io2").to(13, faellt, "io2").to(3, faust, "strike").mark("hit", 24).shake(6, 1.4).hold(4).to(46 - 34, B, "io2")
    out.append(c.f(8, HOCH, 0.4).f(21, STURZ, 0.0).f(25, WEIT).f(34, WEIT, 0.3).f(46, RUHIG, 0.3).kugel(6, 1).kugel(36, 1).kugel(46, 0))
    duckt = B.but(hip=(0, 6.0, 0), hipr=(26, 0, 0), chest=(16, 0, 0), look=(-10, 0, 0), rh=(-12.0, 4.0, 3.0), rup=(-0.5, -0.4, 0.75), lh=(11.0, 3.0, 2.0))
    c = K("rise", B, RUHIG, 0.3).to(9, duckt, "io2").to(5, EMPOR.but(rh=(-12.0, -14.0, -2.0)), "strike").mark("hit", 12).to(34 - 14, L, "io2")
    out.append(c.f(9, HOCH, 0.0).f(13, TIEF).f(22, HOCH, 1.4).f(34, OFFEN, 1.0))
    out += [strike("strike", (18, 36, 60)), strike("strike2", (16, 30, 44, 62)), slashes("slashes", (18, 34, 50)), slashes("slashes2", (16, 30, 44, 58))]
    # Sturmlauf: geduckt, die Linke weist, dann ein Stoß über den halben Hof
    zielt = B.but(hip=(-0.4, 4.2, 2.8), hipr=(14, 38, 0), belly=(6, 12, 0), chest=(12, 22, 0), look=(4, 0, 0), rh=(-12.0, 1.0, 7.4), rup=(0.20, 0.04, -0.98), redge=(0, 1, 0), relb=(-0.7, 0.1, 0.8), lh=(5.0, -5.0, -13.6), lup=(0, -0.3, -0.95), fr=(-5.0, 9.0, 36, 0, 0), fl=(4.2, -4.4, 4, 0, 0))
    sticht = B.but(hip=(0.4, 3.6, -5.6), hipr=(24, -24, 0), belly=(10, -8, 0), chest=(14, -18, 0), look=(4, 0, 0), rh=(-2.6, -2.6, -16.0), rup=(0.06, 0.02, -1.0), redge=(0, 1, 0), relb=(-0.8, 0.4, 0.2), lh=(13.4, -1.0, 6.0), lup=(0.5, -0.5, 0.7),
                   fr=(-3.6, 12.4, 14, 50, 0), fl=(3.6, -8.4, 2, 0, 0))
    for name, zweimal in (("dash", False), ("dash2", True)):
        c = K(name, B, RUHIG, 0.3, lift=1.6).to(13, zielt, "io2").hold(5).to(4, sticht, "strike").mark("hit", 20).hold(10)
        c.f(13, HINTEN, 0.0).f(18, HINTEN).f(22, STURZ).f(32, STURZ)
        if zweimal:
            c.to(6, zielt, "io2").hold(2).to(4, sticht, "strike").mark("hit", 42).hold(9)
            c.f(38, HINTEN).f(44, STURZ).f(53, STURZ)
        c.bis(66, B, "io2")
        out.append(c.f(66, RUHIG, 0.3).kugel(6, 1).kugel(56, 1).kugel(66, 0))
    # Klingenwirbel: drei volle Drehungen
    dreht = B.but(hip=(0, 3.0, 0), hipr=(6, 0, 0), chest=(6, 0, 0), rh=(-16.0, 0.6, -3.4), rup=(-0.98, -0.02, -0.18), redge=(-0.18, 0, 0.98), relb=(-0.8, 0.4, 0.4), lh=(14.0, -1.0, 1.0), lup=(0.7, -0.5, 0.4), fr=(-4.0, 2.0, 14, 0, 0), fl=(4.0, -2.0, 14, 0, 0))
    c = K("whirl", B, RUHIG, 0.3).to(13, RECHTS_HOCH.but(hipr=(4, 54, 0), chest=(0, 30, 0), rh=(-15.0, -2.0, 5.0), rup=(-0.8, -0.1, 0.6)), "io2")
    c.spin(33, 3.0, dreht, "io", dance=1.4).mark("hit", 16).spin(6, 0.25, dreht.but(hip=(0, 4.0, 0)), "out").bis(64, B, "io2")
    c.cur["spin"] = np.array([0.0])
    for t, s in c.frames:                                                                           # (die letzte Vierteldrehung nimmt er wieder zurück)
        if t > 52:
            u = min(1.0, (t - 52) / 10.0)
            s["spin"] = np.array([1080.0 + 90.0 * (1 - u * u * (3 - 2 * u))])
    out.append(c.f(13, HINTEN, 0.0).f(18, WEIT).f(46, WEIT).f(64, RUHIG, 0.3).kugel(6, 1).kugel(54, 1).kugel(64, 0))
    # Himmelssturz: ab 46 steckt die Klinge im Boden, bis 74
    oben = L.but(hip=(0, -1.0, 0), hipr=(-10, 0, 0), chest=(-18, 0, 0), look=(-4, 0, 0), rh=(-3.4, -19.0, -1.0), rup=(0.0, 0.94, -0.34), redge=(0, 0.34, 0.94), relb=(-0.9, -0.1, 0.2), lh=(3.6, -18.4, -0.6), lhold=1.0, lgrip=4.0, lelb=(0.9, -0.1, 0.2),
                 fr=(-3.0, 7.0, 6, 60, 7.0), fl=(3.0, 3.0, 6, 56, 8.0))
    steckt = B.but(hip=(0, 8.0, -0.6), hipr=(26, 0, 0), belly=(12, 0, 0), chest=(20, 0, 0), look=(4, 0, 0), rh=(-1.6, 6.4, -11.4), rup=(0.0, 0.99, -0.12), redge=(0, 0.12, 0.99), relb=(-0.9, 0.2, 0.2), lhold=1.0, lgrip=3.6, lelb=(0.9, 0.2, 0.2), fr=(-4.8, 7.6, 16, 46, 0), fl=(4.6, -4.0, 8, 0, 0))
    c = K("plunge", B, RUHIG, 0.3).to(9, duckt, "io2").to(8, oben, "strike").hold(22, zittert(oben)).to(7, steckt, "strike").mark("hit", 46).shake(6, 1.6).hold(22).to(86 - 74, B, "io2")
    out.append(c.f(9, HOCH, 0.0).f(14, TIEF).f(28, HOCH, 1.2).f(40, HOCH, 0.0).f(46, STURZ).f(50, WEIT).f(74, HAENGT).f(86, RUHIG, 0.3).kugel(6, 1).kugel(78, 1).kugel(86, 0))
    # Schwingenwehr: Alle sechs Schwingen schließen sich vor ihm
    deckt = B.but(hip=(0, 2.6, 1.2), hipr=(8, 10, 0), chest=(14, 4, 0), look=(4, 0, 0), rh=(-8.0, -2.0, -8.4), rup=(0.55, -0.82, -0.10), redge=(-0.8, -0.5, 0.1), lh=(7.0, -3.6, -9.6))
    c = K("guard", B, RUHIG, 0.3).to(9, deckt, "io2").hold(56, zittert(deckt, 0.6)).bis(76, B, "io2")
    out.append(c.f(9, VORN, 0.1).f(64, VORN).f(76, RUHIG, 0.3).kugel(6, 1).kugel(66, 1).kugel(76, 0))
    c = K("counter", deckt, VORN, 0.1, lift=1.6).to(4, RECHTS_HOCH, "io2")
    schnitt_ab(c, 6).mark("hit", 8).hold(5).bis(30, B, "io2")
    out.append(c.f(4, HOCH).f(9, WEIT).f(16, WEIT).f(30, RUHIG, 0.3).kugel(0, 1).kugel(20, 1).kugel(30, 0))
    # Weltenklinge: Sie wächst, fegt über den ganzen Hof (44–62) und stürzt dann herab (86)
    traegt = B.but(hip=(0, 1.0, 1.0), hipr=(-4, 20, 0), chest=(-12, 10, 0), look=(-10, 0, 0), rh=(-8.0, -17.0, -2.0), rup=(-0.10, -0.99, 0.06), redge=(0, -0.06, -1), relb=(-0.9, -0.1, 0.3), lhold=1.0, lgrip=-4.6, lelb=(0.9, 0.0, 0.2), fr=(-5.6, 5.0, 30, 0, 0), fl=(5.2, -4.6, 6, 0, 0))
    # (beim Rundschlag dreht er sich einmal ganz um sich, nach rechts, 20 Grad je Tick: Genau so rechnet der Server, wen die Klinge trifft)
    aus = B.but(hip=(0.8, 3.0, 0.6), hipr=(4, -34, 0), belly=(4, -12, 0), chest=(4, -22, 0), look=(2, 0, 0), rh=(9.0, -0.4, -10.6), rup=(0.62, -0.06, -0.78), redge=(-0.78, 0, -0.62), relb=(-0.5, 0.6, 0.2), lhold=1.0, lgrip=-4.6, lelb=(0.9, 0.4, 0.2),
                fr=(-5.6, 5.0, 26, 0, 0), fl=(5.2, -5.0, 4, 0, 0))
    fegt = aus.but(hip=(0, 3.4, -1.4), hipr=(8, -4, 0), belly=(4, -2, 0), chest=(8, -6, 0), rh=(0.6, -0.8, -15.4), rup=(0.10, 0.01, -0.99), redge=(-0.99, 0, -0.10), fr=(-5.0, 3.0, 20, 0, 0), fl=(5.0, -3.0, 10, 0, 0))
    c = K("world_blade", B, RUHIG, 0.3, lift=1.8).to(12, traegt, "io2").hold(18, zittert(traegt, 1.6)).to(13, aus, "io2")
    c.spin(19, -1.0, fegt, "lin", dance=1.6).mark("hit", 44)
    c.bis(70, traegt, "io2").to(12, BEIDE_HOCH, "io2").through(5, [(0.5, dict(rh=(-2.4, -9.0, -14.6), rup=(0.0, -0.50, -0.87), redge=(0, 0.87, -0.5), lgrip=-4.6)), (1.0, dict(rh=SPALT.rh, rup=SPALT.rup, redge=SPALT.redge, lgrip=-4.6))], SPALT).mark("hit", 86)
    c.shake(8, 1.8).hold(14).bis(134, B, "io2")
    out.append(c.f(12, HOCH, 0.2).f(40, HINTEN).f(46, WEIT).f(62, WEIT).f(74, HOCH).f(82, HOCH).f(88, TIEF).f(110, TIEF).f(134, RUHIG, 0.3).kugel(6, 1).kugel(122, 1).kugel(134, 0))
    # Sonnenspalter
    c = K("sun_cleave", B, RUHIG, 0.3, lift=2.0).to(14, BEIDE_HOCH, "io2").hold(15, zittert(BEIDE_HOCH, 1.8))
    c.through(5, [(0.5, dict(rh=(-2.4, -9.0, -14.6), rup=(0.0, -0.50, -0.87), redge=(0, 0.87, -0.5), lgrip=-4.6)), (1.0, dict(rh=SPALT.rh, rup=SPALT.rup, redge=SPALT.redge, lgrip=-4.6))], SPALT).mark("hit", 34)
    c.shake(8, 1.8).hold(16).bis(84, B, "io2")
    out.append(c.f(14, HOCH, 0.2).f(29, HOCH).f(35, TIEF).f(58, TIEF).f(84, RUHIG, 0.3).kugel(6, 1).kugel(72, 1).kugel(84, 0))
    # Betäubt: Er sinkt auf ein Knie, die Schwingen hängen
    knie = B.but(hip=(0, 8.8, 0.6), hipr=(16, 0, 0), belly=(14, 0, 0), chest=(24, 0, 0), look=(46, 0, 0), rh=(-7.4, 6.4, -8.8), rup=(0.02, 0.99, -0.05), redge=(0, 0.05, 0.99), relb=(-0.9, 0.3, 0.2), lh=(6.6, 13.0, -5.0), fr=(-3.2, 9.2, 4, 60, 0), fl=(3.4, -3.6, 4, 0, 0))
    c = K("stunned", B, RUHIG, 0.3).to(8, knie, "io2").hold(28, knie.but(chest=(28, 0, 0), look=(52, 0, 0))).hold(28, knie).bis(80, B, "io2")
    out.append(c.f(8, HAENGT, 0.0).f(62, HAENGT).f(80, RUHIG, 0.3).kugel(4, 1).kugel(70, 1).kugel(80, 0))
    return out


# =============================================================================================
# Die großen Augenblicke
# =============================================================================================

def auftritte() -> list[K]:
    out = []
    schlaf = ENG.but(hip=(0, 0, 0), rh=(-5.6, -3.4, -9.4), lh=(5.6, -3.0, -9.4), look=(30, 0, 0))
    # Erwachen: als Kugel aus Schwingen, sie öffnen sich (bis 80), er landet im Licht (92) und hebt den Speer
    c = K("awaken", schlaf, VORN, 0.1).hold(30).to(30, schlaf.but(hip=(0, -1.0, 0), look=(10, 0, 0)), "io").to(20, AUF, "io2").hold(10, zittert(AUF)).to(6, EMPOR, "strike").mark("hit", 92).hold(36, zittert(EMPOR, 1.6)).bis(150, L, "io2")
    out.append(c.f(30, VORN).f(60, VORN).f(80, WEIT, 0.5).f(96, HOCH, 0.4).f(132, HOCH).f(150, OFFEN, 1.0).kugel(90, 1).kugel(134, 1).kugel(148, 0))
    # Aufstieg: Er bäumt sich auf, zerbricht (70), erscheint neu (110), breitet sich aus, die Welle (190)
    bricht = BEIDE.but(chest=(-26, 0, 0), look=(-34, 0, 0), rh=(-14.0, -14.0, 1.0), lh=(14.0, -14.0, 1.0))
    c = K("ascend", L).to(14, ENG, "io2").to(10, bricht, "strike").hold(46, zittert(bricht, 2.0)).to(34, schlaf, "io2").hold(8).to(22, AUF, "io2").hold(48, zittert(AUF, 2.0)).to(6, BEIDE, "io2").to(6, STOESST, "strike").mark("hit", 190).hold(10).bis(230, L, "io2")
    out.append(c.f(14, VORN, 0.2).f(24, HOCH, 0.0).f(70, HOCH).f(104, VORN, 0.0).f(112, VORN).f(134, WEIT, 0.4).f(184, HOCH).f(191, TIEF).f(230, OFFEN, 1.0).kugel(10, 1).kugel(206, 1).kugel(226, 0))
    c = K("transcend", L).to(16, ENG, "io2").to(12, bricht, "strike").hold(54, zittert(bricht, 2.6)).to(30, schlaf, "io2").hold(38).to(20, BEIDE, "io2").hold(62, zittert(BEIDE, 2.4)).to(8, STOESST, "strike").mark("hit", 240).hold(16).bis(290, L, "io2")
    out.append(c.f(16, VORN, 0.1).f(28, HOCH, 0.0).f(82, HINTEN).f(112, VORN, 0.0).f(150, VORN).f(170, WEIT, 0.5).f(230, HOCH).f(241, WEIT, 0.3).f(290, OFFEN, 1.0).kugel(10, 1).kugel(262, 1).kugel(286, 0))
    c = K("exit", L).to(14, ENG, "io2").to(10, EMPOR, "strike").hold(40, zittert(EMPOR, 3.0))
    out.append(c.f(14, ZU, 0.1).f(22, TIEF).f(34, HOCH, 1.5).f(64, TIEF))
    # Sein Ende: getroffen, er schwebt auf, die Hand greift ins Leere, dann sinkt er auf die Knie und löst sich in Licht auf
    wankt = L.but(hip=(0, 0.6, 2.0), hipr=(-14, 10, 4), chest=(-20, 8, 6), look=(-16, 6, 0), rh=(-14.6, 2.0, 2.0), lh=(13.6, -4.0, 1.0), rup=(-0.5, -0.8, 0.3))
    greift = L.but(hip=(0, 0.0, 0), hipr=(4, 10, 0), chest=(-4, 14, 0), look=(-26, 0, 0), rh=(-12.0, 5.6, -2.0), lh=(6.0, -17.0, -9.0), lup=(0, -0.95, -0.3))
    c = K("faellt", L).to(5, wankt, "strike").to(25, greift, "io2").hold(40, zittert(greift, 2.0)).to(26, KNIET, "io2").hold(40, KNIET.but(look=(52, 0, 0), chest=(28, 0, 0))).to(30, AUF.but(look=(-34, 0, 0), chest=(-22, 0, 0), hip=(0, -1.0, 0)), "io").hold(94, zittert(AUF.but(look=(-40, 0, 0), chest=(-26, 0, 0)), 3.0))
    out.append(c.f(5, TIEF, 0.0).f(30, OFFEN, 0.3).f(70, HAENGT, 0.0).f(136, HAENGT).f(166, WEIT, 0.2).f(260, HOCH).kugel(10, 1).kugel(260, 1))
    return out


# =============================================================================================
# Neue Künste (seine Auswahl vom 1.1.2027)
# =============================================================================================

def neue() -> list[K]:
    out = []
    # Speerwirbel mit Ansturm: Der Speer kreist in beiden Händen um ihn, dann stürmt er mit ihm quer über den Hof
    halt = B.but(hip=(0, 1.6, 0), hipr=(2, 30, 0), chest=(-2, 18, 0), rh=(-7.0, -3.0, -10.4), rup=(-0.50, -0.70, 0.50), redge=(0, -0.5, -0.8), lhold=1.0, lgrip=-7.0, lelb=(0.9, 0.5, 0.2))
    c = K("spear_whirl", B, RUHIG, 0.3, lift=1.6).to(9, halt, "io2")
    for i in range(4):                                                                              # eine liegende Acht: rechts herum, links herum
        sx = -1 if i % 2 == 0 else 1
        koerper = halt.but(hipr=(4, 22 * -sx, 0), belly=(2, 6 * -sx, 0), chest=(4, 16 * -sx, 0), fr=(-4.6, 4.2 - 2.4 * i % 3, 26, 0, 0), fl=(4.2, -3.8, 8, 0, 0))
        c.swing(8, 360 * sx, (0.35 * sx, 0.12, 1.0), koerper, (0.0, -3.0, -10.6), ease="lin", shift=(5.0 * sx if i else -2.0, 0, 0)).mark("hit", c.t - 2)
    zielt = B.but(hip=(-0.4, 4.4, 2.8), hipr=(14, 38, 0), belly=(6, 12, 0), chest=(12, 20, 0), look=(4, 0, 0), rh=(-10.6, -1.0, 5.4), rup=(0.16, 0.02, -0.99), redge=(0, 1, 0), relb=(-0.7, 0.1, 0.8), lhold=1.0, lgrip=12.0, lelb=(0.9, 0.3, 0.2), fr=(-5.0, 9.0, 36, 0, 0), fl=(4.2, -4.4, 4, 0, 0))
    rennt = B.but(hip=(0.2, 3.2, -4.6), hipr=(26, 8, 0), belly=(8, 4, 0), chest=(10, 6, 0), look=(-2, 0, 0), rh=(-7.0, 0.4, -4.4), rup=(0.10, 0.03, -0.99), redge=(0, 1, 0), lhold=1.0, lgrip=9.0, lelb=(0.9, 0.3, 0.2), fr=(-3.4, 10.0, 8, 50, 0), fl=(3.4, -7.0, 2, 0, 0))
    c.bis(52, zielt, "io2").hold(6).to(3, rennt, "strike").mark("hit", 58)
    for i in range(3):                                                                              # er rennt
        a, b = ((-3.4, -7.0, 2, 0, 0), (3.4, 10.0, 8, 50, 3.0)) if i % 2 == 0 else ((-3.4, 10.0, 8, 50, 3.0), (3.4, -7.0, 2, 0, 0))
        c.to(5, rennt.but(fr=a, fl=b), "io")
    sticht = rennt.but(hip=(0.2, 3.6, -6.4), rh=(-3.6, -2.6, -15.4), lgrip=-9.0, hipr=(24, -22, 0), chest=(14, -16, 0), fr=(-3.6, 12.4, 14, 50, 0), fl=(3.6, -8.4, 2, 0, 0))
    c.to(4, sticht, "strike").mark("hit", 78).hold(6).bis(100, B, "io2")
    out.append(c.f(9, WEIT, 0.1).f(41, WEIT).f(52, HINTEN, 0.0).f(60, STURZ).f(78, STURZ).f(88, WEIT).f(100, RUHIG, 0.3).kugel(6, 1).kugel(90, 1).kugel(100, 0))

    # Flügelklingen: Jede der sechs Schwingen schlägt einzeln zu, zuletzt alle zugleich
    offen = B.but(hip=(0, 2.0, 0), hipr=(4, 0, 0), chest=(-4, 0, 0), look=(2, 0, 0), rh=(-14.6, 2.0, 1.0), rup=(-0.6, -0.6, 0.5), lh=(14.4, 1.0, 1.0), lup=(0.5, -0.6, 0.5), fr=(-5.0, 3.0, 24, 0, 0), fl=(5.0, -2.0, 24, 0, 0))
    c = K("wing_blades", B, RUHIG, 0.2, lift=1.4).to(12, offen, "io2")
    c.f(12, HOCH, 0.0)
    lage = {(k, s): HOCH[k] for k in (1, 2, 3) for s in "rl"}
    schlag = {1: (30, 74, -14, 0.0), 2: (16, 84, 8, 0.0), 3: (6, 80, 30, 0.0)}
    zeiten = (18, 26, 34, 42, 50, 58)
    for i, t in enumerate(zeiten):
        key = ((1, "l"), (1, "r"), (2, "l"), (2, "r"), (3, "l"), (3, "r"))[i]
        sx = 1 if key[1] == "l" else -1
        c.bis(t - 2, offen.but(hipr=(4, -20 * sx, 0), chest=(-4, -18 * sx, 0)), "io2").to(4, offen.but(hipr=(8, 24 * sx, 0), chest=(8, 22 * sx, 0), hip=(0, 2.6, -1.4)), "strike").mark("hit", t)
        c.f(t - 3, lage)
        c.f(t + 1, {**lage, key: schlag[key[0]]})
        c.f(t + 6, lage)
    c.bis(74, offen.but(chest=(-16, 0, 0), look=(-6, 0, 0), hip=(0, 1.4, 1.4)), "io2").to(4, offen.but(chest=(18, 0, 0), hipr=(14, 0, 0), hip=(0, 3.4, -2.4)), "strike").mark("hit", 76).hold(8).bis(104, B, "io2")
    out.append(c.f(72, HOCH).f(77, schlag).f(86, VORN).f(104, RUHIG, 0.3).kugel(6, 1).kugel(92, 1).kugel(104, 0))

    # Trugbilder: Er zieht sich zusammen und reißt sich in drei auseinander
    c = K("mirages", L).to(14, ENG, "io2").hold(8).to(5, AUF, "strike").mark("hit", 24).hold(12, zittert(AUF)).bis(52, L, "io2")
    out.append(c.f(14, ZU, 0.1).f(22, ZU).f(27, WEIT).f(40, WEIT, 0.6).f(52, OFFEN, 1.0).kugel(8, 1).kugel(40, 1).kugel(51, 0))

    # Griff und Sturz: Die Linke schnellt vor, packt, reißt das Opfer hoch – und er schmettert es hinab
    lauert = B.but(hip=(0.4, 2.8, 2.0), hipr=(8, -30, 0), chest=(6, -22, 0), look=(4, 0, 0), rh=(-10.0, 2.0, -6.0), lh=(13.4, -4.0, 6.0), lup=(0, -0.4, -0.9), lelb=(0.8, 0.1, 0.7), fr=(-4.4, -2.0, 10, 0, 0), fl=(4.8, 7.0, 30, 0, 0))
    packt = B.but(hip=(-0.3, 2.6, -4.6), hipr=(16, 26, 0), belly=(6, 8, 0), chest=(12, 22, 0), look=(2, 0, 0), rh=(-13.6, 1.0, 5.0), rup=(-0.5, -0.4, 0.75), lh=(3.0, -5.6, -16.6), lup=(0, -0.2, -0.98), lelb=(0.9, 0.5, 0.2), fr=(-4.2, 9.0, 16, 30, 0), fl=(4.0, -6.0, 4, 0, 0))
    haelt = L.but(hip=(0, -1.0, 0), hipr=(-6, 12, 0), chest=(-14, 14, 0), look=(-24, 8, 0), rh=(-15.0, 0.0, 3.0), rup=(-0.6, -0.6, 0.5), lh=(4.6, -20.6, -8.0), lup=(0, -0.95, -0.3), lelb=(0.9, 0.1, 0.2), fr=(-2.8, 7.0, 8, 60, 3.6), fl=(2.6, 3.0, 6, 50, 3.0))
    wirft = L.but(hip=(0, 1.0, -3.0), hipr=(30, 30, 0), belly=(10, 8, 0), chest=(20, 20, 0), look=(30, 0, 0), rh=(-14.0, -4.0, 5.0), rup=(-0.6, -0.5, 0.6), lh=(1.0, 6.0, -15.0), lup=(0, 0.6, -0.8), fr=(-2.8, 10.0, 8, 64, 5.0), fl=(2.8, 6.0, 6, 60, 5.6))
    c = K("grab", B, RUHIG, 0.3, lift=1.6).to(14, lauert, "io2").hold(4).to(4, packt, "strike").mark("hit", 21).hold(5).to(13, haelt, "io2").hold(28, zittert(haelt, 2.0)).to(6, wirft, "strike").mark("hit", 72).hold(8).bis(110, L, "io2")
    out.append(c.f(14, HINTEN, 0.0).f(22, WEIT).f(30, HOCH, 1.6).f(66, HOCH, 1.2).f(73, TIEF, 0.2).f(84, WEIT, 0.8).f(110, OFFEN, 1.0).kugel(4, 1).kugel(96, 1).kugel(109, 0))

    # Hände aus Licht: Was seine Hände tun, tun über dem Hof zwei gewaltige (greifen 30–44, klatschen 74, Faust 112)
    greift_l = L.but(hipr=(4, 16, 0), chest=(0, 14, 0), lh=(6.0, -9.0, -14.0), lup=(0, 0.2, -0.98), rh=(-13.0, -4.0, -4.0), look=(6, 0, 0))
    ballt = greift_l.but(lh=(5.0, -3.4, -12.0), lup=(0, -0.9, -0.4), chest=(8, 10, 0))
    weit_ = AUF.but(chest=(-12, 0, 0), look=(4, 0, 0), rh=(-18.4, -6.0, -4.0), lh=(18.4, -6.0, -4.0))
    klatscht = L.but(hip=(0, 0.4, -2.0), hipr=(10, 0, 0), chest=(12, 0, 0), look=(6, 0, 0), rh=(-2.0, -4.0, -14.8), rup=(-0.1, -0.99, 0), lh=(2.2, -4.0, -14.8), lup=(0, -0.99, 0))
    faust_h = EMPOR.but(rh=(-9.0, -18.6, -1.0), lh=(8.6, -18.6, -1.0), lup=(0, -0.99, 0), chest=(-20, 0, 0), look=(-10, 0, 0))
    faust_t = NIEDER.but(rh=(-5.0, 2.6, -12.0), lh=(5.0, 2.6, -12.0), lup=(0, 0.6, -0.8), chest=(26, 0, 0))
    c = luft("light_hands", 140, [(12, greift_l.but(lh=(9.0, -14.0, -9.0)), "io2"), (26, greift_l, "io2"), (34, ballt, "strike"), (46, ballt, "lin"), (62, weit_, "io2"), (68, zittert(weit_), "lin"), (74, klatscht, "strike"), (82, klatscht, "lin"), (98, faust_h, "io2"),
                                  (106, zittert(faust_h, 1.6), "lin"), (112, faust_t, "strike"), (122, faust_t, "lin")],
             [(12, WEIT, 0.5), (62, WEIT), (74, VORN), (82, VORN), (98, HOCH), (106, HOCH), (112, TIEF), (140, OFFEN, 1.0)], [(6, 1), (124, 1), (138, 0)], [34, 74, 112])
    out.append(c)

    # Weltenwurf: Die Weltkugel wächst über beiden Händen, dann schleudert er sie
    stemmt = BEIDE.but(hip=(0, 1.2, 0), rh=(-11.6, -17.0, -4.0), lh=(11.6, -17.0, -4.0), chest=(-10, 0, 0), look=(-30, 0, 0), fr=(-3.6, 4.0, 10, 30, 4.4), fl=(3.6, 2.0, 10, 28, 4.8))
    holt_ = stemmt.but(hip=(0, 0.4, 3.0), hipr=(-16, 0, 0), chest=(-28, 0, 0), rh=(-10.6, -17.6, 4.0), lh=(10.6, -17.6, 4.0))
    wirft_ = STOESST.but(hip=(0, 1.6, -4.6), hipr=(24, 0, 0), chest=(24, 0, 0), look=(8, 0, 0), rh=(-7.4, -2.6, -14.6), lh=(7.4, -2.6, -14.6))
    out.append(luft("world_throw", 150, [(14, ENG, "io2"), (36, stemmt, "io2"), (70, zittert(stemmt, 2.0), "lin"), (80, holt_, "io2"), (86, wirft_, "strike"), (100, zittert(wirft_), "lin")],
                    [(14, VORN, 0.2), (36, WEIT, 0.7), (70, WEIT), (80, HINTEN, 0.3), (86, TIEF), (100, WEIT, 0.8), (150, OFFEN, 1.0)], (), [84]))

    # Sturm der Elemente: vier Gesten, Flut (20), Feuer (64), Eis (108), Blitz (152)
    hebt = L.but(hip=(0, 1.0, 0), chest=(10, 0, 0), look=(8, 0, 0), rh=(-12.0, 5.0, -9.0), lh=(12.0, 5.0, -9.4), lup=(0, 0.2, -0.95))
    out.append(luft("elements", 200, [(12, hebt, "io2"), (20, BEIDE, "strike"), (38, zittert(BEIDE), "lin"), (54, ENG, "io2"), (64, AUF, "strike"), (82, zittert(AUF), "lin"), (98, LINKS_ZURUECK, "io2"), (108, STOESST, "strike"), (126, zittert(STOESST), "lin"),
                                      (144, EMPOR, "io2"), (152, NIEDER, "strike"), (168, zittert(EMPOR, 1.4), "io2"), (180, EMPOR, "lin")],
                    [(12, TIEF, 0.5), (20, HOCH), (54, VORN, 0.2), (64, WEIT, 0.5), (98, HINTEN), (108, VORN), (126, VORN), (144, HOCH, 0.6), (152, STURZ), (168, HOCH), (200, OFFEN, 1.0)], [(8, 1), (182, 1), (198, 0)], [20, 64, 108, 152]))

    # Zeitumkehr: Er dreht mit der Linken ein unsichtbares Rad zurück, dann reißt er die Hand zu sich
    def rad_(w):
        return L.but(hipr=(2, 8, 0), chest=(-4, 10, 0), look=(4, 0, 0), lh=(4.6 + math.cos(w) * 5.6, -6.6 + math.sin(w) * 5.6, -13.4), lup=(0, -0.4, -0.9), rh=(-13.6, 0.0, -2.0))
    c = K("rewind", L).to(10, rad_(0.0), "io2")
    for i in range(1, 9):
        c.to(4.5, rad_(-i * math.pi / 4), "lin")
    c.to(5, L.but(hipr=(-4, -20, 0), chest=(-12, -16, 0), lh=(9.4, -8.0, -3.0), lup=(0, -0.95, 0.2), look=(2, 0, 0)), "strike").mark("hit", 50).hold(8).bis(80, L, "io2")
    out.append(c.f(10, WEIT, 0.3).f(46, HOCH, 0.0).f(52, VORN).f(62, WEIT, 0.6).f(80, OFFEN, 1.0).kugel(6, 1).kugel(66, 1).kugel(79, 0))

    # Alte Bosse rufen: Er schreibt mit dem Speer in die Luft und stößt ihn nieder
    schreibt = [WEIST.but(rh=(x, y, -14.0), rup=(0.0, -0.4, -0.9), chest=(2, -x * 1.2, 0)) for x, y in ((-10.0, -10.0), (2.0, -13.0), (-9.0, -4.0), (3.0, -2.0))]
    out.append(luft("echoes", 96, [(8, schreibt[0], "io2"), (15, schreibt[1], "io"), (22, schreibt[2], "io"), (29, schreibt[3], "io"), (40, EMPOR, "io2"), (46, NIEDER, "strike"), (60, NIEDER, "lin"), (74, AUF, "io2")],
                    [(8, WEIT, 0.5), (40, HOCH), (46, TIEF), (74, WEIT), (96, OFFEN, 1.0)], [(6, 1), (80, 1), (95, 0)], [46]))

    # Deine Waffe kopieren: Er greift nach deiner Waffe, zieht ihr Abbild an sich – dann ficht er mit ihr
    zu_dir = LINKS_VOR.but(lh=(3.6, -6.4, -16.0))
    c = K("copy_weapon", B, RUHIG, 0.3, lift=1.6).to(12, zu_dir.but(fr=(-4.6, 6.0, 20, 0, 0), fl=(4.0, -6.0, 4, 0, 0), hip=(0, 2.0, -2.0)), "io2").hold(8).to(6, B.but(lh=(-4.0, -1.0, -12.0), rh=(-7.0, 0.0, -11.0), look=(18, 0, 0), chest=(12, 0, 0)), "strike").mark("hit", 24).hold(6)
    for h, ab_ in ((44, True), (58, False), (72, True), (86, False)):
        if ab_:
            c.bis(h - 4, RECHTS_HOCH, "io2")
            schnitt_ab(c, 7).mark("hit", h)
        else:
            c.bis(h - 4, LINKS_TIEF.but(hipr=(8, -38, 0), chest=(10, -30, -4), rh=(9.4, 3.6, -7.4)), "io2")
            schnitt_auf(c, 7).mark("hit", h)
        c.f(h - 5, HINTEN).f(h + 1, WEIT).f(h + 5, RUHIG)
    c.bis(106, BEIDE_HOCH, "io2").through(5, [(0.5, dict(rh=(-2.4, -9.0, -14.6), rup=(0.0, -0.50, -0.87), redge=(0, 0.87, -0.5), lgrip=-4.6)), (1.0, dict(rh=SPALT.rh, rup=SPALT.rup, redge=SPALT.redge, lgrip=-4.6))], SPALT).mark("hit", 110)
    c.shake(6, 1.4).hold(6).bis(140, B, "io2")
    out.append(c.f(105, HOCH).f(111, TIEF).f(122, TIEF).f(140, RUHIG, 0.3).kugel(4, 1).kugel(130, 1).kugel(140, 0))

    # Die Sonne verschlingen: Er greift hinauf, zieht sie herab, verschlingt sie – dunkel (40) bis er die Arme aufreißt (150)
    greift_sonne = BEIDE.but(rh=(-6.0, -20.0, -4.0), lh=(6.0, -20.0, -4.0))
    schluckt = ENG.but(hip=(0, 0.4, 0), look=(-30, 0, 0), chest=(-10, 0, 0), rh=(-3.6, -11.0, -8.6), lh=(3.6, -11.0, -8.6))
    jagt = L.but(hip=(0, 1.0, -1.0), hipr=(14, 0, 0), chest=(8, 0, 0), look=(2, 0, 0), rh=(-14.0, 2.0, 1.0), rup=(-0.3, -0.5, -0.8), lh=(13.4, 0.0, -2.0))
    out.append(luft("sun_eater", 170, [(14, greift_sonne, "io2"), (26, zittert(greift_sonne, 2.0), "lin"), (38, schluckt, "io2"), (46, ENG, "io2"), (60, jagt, "io2"), (100, zittert(jagt), "io"), (140, ENG, "io2"), (150, AUF, "strike"), (158, AUF, "lin")],
                    [(14, HOCH, 0.3), (38, VORN, 0.1), (46, VORN), (60, HINTEN, 0.6), (136, HINTEN), (142, VORN), (150, WEIT, 0.3), (170, OFFEN, 1.0)], [(6, 1), (160, 1), (169, 0)], [40, 150]))
    return out


def sterne() -> list[K]:
    """Das Sternenwesen (seine vierte Gestalt): die Entfesselung und seine vier eigenen Künste."""
    out = []
    schlaf = ENG.but(hip=(0, 0, 0), rh=(-5.6, -3.4, -9.4), lh=(5.6, -3.0, -9.4), look=(30, 0, 0))
    bricht = BEIDE.but(chest=(-30, 0, 0), look=(-38, 0, 0), rh=(-16.0, -12.0, 2.0), lh=(16.0, -12.0, 2.0))
    waechst = AUF.but(chest=(-24, 0, 0), look=(-26, 0, 0), rh=(-17.0, -11.0, -1.0), lh=(17.0, -11.0, -1.4))
    c = K("unbind", L).to(14, ENG, "io2").to(10, bricht, "strike").hold(58, zittert(bricht, 3.0)).to(28, schlaf, "io2").hold(60).to(34, waechst, "io2").hold(46, zittert(waechst, 2.4)).to(4, BEIDE, "io2")
    c = c.to(8, STOESST, "strike").mark("hit", 262).hold(16).bis(300, L, "io2")
    out.append(c.f(14, VORN, 0.1).f(26, HOCH, 0.0).f(82, HOCH).f(110, VORN, 0.0).f(170, VORN).f(206, WEIT, 0.5).f(252, HOCH).f(263, TIEF, 0.3).f(300, OFFEN, 1.0).kugel(10, 1).kugel(276, 1).kugel(296, 0))
    # Die Schlange stößt zu: Er ruft sie mit erhobenem Speer, weist die Bahn, und wenn sie hereinbricht, reißt er die Arme auf
    ruft = EMPOR.but(lh=(14.0, -13.0, -3.0), lup=(0.2, -0.95, 0), look=(-30, 8, 0), chest=(-20, 8, 0))
    weist_ab = WEIST.but(rh=(-6.6, -1.0, -14.0), rup=(0.08, 0.42, -0.90), look=(12, 0, 0))
    fern = L.but(hip=(0, -0.6, 1.2), hipr=(-4, 20, 0), chest=(-10, 14, 0), look=(4, -12, 0), rh=(-14.0, -5.0, 3.0), rup=(-0.5, -0.85, 0.2), lh=(8.0, -7.0, -12.0), lup=(0, -0.8, -0.6))
    out.append(luft("serpent", 210, [(10, ruft, "io2"), (18, zittert(ruft, 2.0), "lin"), (26, weist_ab, "strike"), (48, zittert(weist_ab), "lin"), (64, ENG, "io2"), (72, AUF, "strike"), (96, zittert(AUF, 2.0), "lin"), (100, AUF, "io"), (108, weist_ab, "strike"),
                                     (118, fern, "io2"), (124, AUF, "io2"), (132, weist_ab, "strike"), (142, fern, "io2"), (148, AUF, "io2"), (156, weist_ab, "strike"), (168, fern, "io2"), (190, zittert(fern), "lin")],
                    [(10, HOCH, 0.2), (26, WEIT, 0.5), (64, VORN, 0.1), (74, HOCH, 0.5), (100, WEIT, 0.8), (124, HOCH), (132, WEIT), (148, HOCH), (156, WEIT), (190, OFFEN, 1.0)], [(6, 1), (196, 1), (208, 0)], [72, 108, 132, 156]))
    # Der Blick: Er hebt das Antlitz zu den Augen am Himmel, dann senkt er es, und mit ihm senken sich ihre Strahlen
    hinauf = AUF.but(look=(-44, 0, 0), chest=(-26, 0, 0), rh=(-15.0, -4.0, -6.0), lh=(15.0, -4.0, -6.0), rup=(-0.25, -0.96, 0), lup=(0.25, -0.96, 0))
    herab = AUF.but(look=(16, 0, 0), chest=(2, 0, 0), hipr=(6, 0, 0), rh=(-16.0, 1.0, -8.0), lh=(16.0, 1.0, -8.0))
    out.append(luft("stare", 152, [(16, hinauf, "io2"), (28, zittert(hinauf, 1.6), "lin"), (34, herab, "strike"), (134, zittert(herab, 2.0), "lin"), (140, ENG, "io2")],
                    [(16, HOCH, 0.1), (28, HOCH), (36, WEIT, 0.2), (134, WEIT), (152, OFFEN, 1.0)], [(8, 1), (138, 1), (150, 0)], [34]))
    # Schwerelos: Langsam hebt er beide Arme, und alles steigt; bei jeder Glut stößt er hinab; zuletzt reißt er die Schwere zurück
    tief = L.but(hip=(0, 1.0, 0), chest=(14, 0, 0), look=(20, 0, 0), rh=(-11.0, 8.0, -7.0), rup=(-0.2, -0.95, -0.2), lh=(11.0, 8.4, -7.0), lup=(0, 0.6, -0.8))
    schwebt = BEIDE.but(hip=(0, -2.6, 0), rh=(-15.0, -13.6, -3.0), lh=(15.0, -13.6, -3.4))
    schritte = [(8, tief, "io2"), (26, schwebt, "io2")]
    for t in (66, 108, 150):
        schritte += [(t - 10, zittert(schwebt, 1.6), "lin"), (t - 3, BEIDE, "io2"), (t, NIEDER, "strike"), (t + 6, NIEDER, "lin"), (t + 16, schwebt, "io2")]
    schritte += [(168 - 0.5, BEIDE, "io2"), (172, tief, "strike"), (182, tief.but(chest=(20, 0, 0)), "lin")]
    out.append(luft("weightless", 196, schritte, [(8, TIEF, 0.1), (26, HOCH, 0.1), (56, HOCH), (66, TIEF), (82, HOCH), (98, HOCH), (108, TIEF), (124, HOCH), (140, HOCH), (150, TIEF), (164, HOCH, 0.0), (172, TIEF, 0.3), (196, OFFEN, 1.0)], [(6, 1), (184, 1), (195, 0)], [66, 108, 150, 172]))
    # Umlaufbahn: Er zieht weite Kreise mit beiden Armen, die Welten folgen ihnen; am Ende schlägt er die Hände zusammen
    links = AUF.but(hipr=(-2, 30, 0), chest=(-8, 24, 0), rh=(-12.0, -2.0, 7.0), rup=(-0.3, -0.95, 0.1), lh=(6.0, -9.0, -14.0), lup=(0, -0.8, -0.6), look=(2, -14, 0))
    rechts = AUF.but(hipr=(-2, -30, 0), chest=(-8, -24, 0), rh=(-5.0, -9.0, -14.0), rup=(-0.2, -0.97, -0.15), lh=(14.0, -2.0, 6.0), lup=(0.4, -0.8, 0.4), look=(2, 14, 0))
    schritte = [(14, ENG, "io2"), (26, AUF, "strike")]
    for i in range(6):
        schritte.append((48 + i * 20, links if i % 2 == 0 else rechts, "io"))
    schritte += [(172, BEIDE, "io2"), (184, zittert(BEIDE, 2.0), "lin"), (188, ENG, "strike"), (194, AUF, "strike")]
    out.append(luft("orbit", 206, schritte, [(14, VORN, 0.1), (28, WEIT, 0.5), (150, WEIT), (172, HOCH, 0.2), (188, VORN), (194, WEIT, 0.3), (206, OFFEN, 1.0)], [(8, 1), (196, 1), (205, 0)], [26, 188]))
    return out


def alltag() -> list[Clip]:
    """Schweben und Stehen, am Boden gehen, weichen, zur Seite, rennen."""
    steht = breathe("steht", L, 70, amp=1.1, weapon=0.6, weight=0.7)
    steht2 = breathe("steht2", B, 56, amp=1.2, weapon=0.7, weight=0.7)
    geht = B.but(hip=(0, 0.2, 0), hipr=(4, 4, 0), chest=(0, 2, 0), rh=(-12.4, 3.2, -3.4), rup=(-0.20, -0.30, -0.93), redge=(0, -0.95, 0.3), lh=(11.4, 4.2, -2.4), lup=(0, -0.3, -0.95))
    g2 = gait("geht2", geht, 26, 40.0, width=2.9, lift=3.0, bob=0.9, sway=0.8, twist=7.0, lean=3.0, stomp=0.7)
    w2 = gait("weicht2", B.but(hipr=(0, 10, 0)), 24, 30.0, width=3.2, back=True, lift=2.2)
    l2 = gait("links2", B, 24, 26.0, width=3.8, side=1.0, lift=2.2)
    r2 = gait("rechts2", B, 24, 26.0, width=3.8, side=-1.0, lift=2.2)
    rennt = B.but(hip=(0, 1.2, -1.0), hipr=(18, 0, 0), chest=(6, 0, 0), look=(-2, 0, 0), rh=(-12.6, 2.0, 1.4), rup=(-0.40, -0.10, 0.90), redge=(0, -1, 0), lh=(10.6, 1.0, -5.0))
    n2 = gait("rennt2", rennt, 15, 66.0, width=2.6, lift=4.6, bob=1.4, twist=12.0, lean=8.0, plant=0.44, carry=1.4, float_=1.2)
    # (in der Luft geht er nicht: Die Gangarten der ersten Phase sind das Schweben)
    still = []
    for n in ("geht", "weicht", "links", "rechts"):
        c = breathe(n, L, 70, amp=1.1, weapon=0.6, weight=0.7)
        c.stride = 4.0
        still.append(c)
    return [steht, *still, steht2, g2, w2, l2, r2, n2]


def clips() -> list[Clip]:
    return [*alltag(), *luftkuenste(), *bodenkuenste(), *auftritte(), *neue(), *sterne()]


def am_boden(c: Clip) -> bool:
    """Steht er dabei auf den Beinen (zweite Phase, die Klinge in der Hand)?"""
    return c.name in BODEN or c.name.endswith("2")


def spuren(c: Clip) -> tuple[dict, np.ndarray, np.ndarray]:
    """Schwingen, Schlag und Kugel auch für die gewöhnlichen Clips. Am Boden schwebt die Weltkugel immer hinter seiner Schulter."""
    boden = am_boden(c)
    if isinstance(c, K):
        flug, schlag, kugel = c.spuren()
        if boden:
            u = np.linspace(0, 1, len(kugel))
            kugel = np.maximum(kugel, u > 0.5) if c.name == "descend" else np.maximum(kugel, u < 0.5) if c.name in ("rise", "grab") else np.ones(len(kugel))
        return flug, schlag, kugel
    n = len(c.states())
    lage = HINTEN if c.name == "rennt2" else RUHIG if boden else OFFEN
    return {(k, s): np.tile(np.array(lage[k], float), (n, 1)) for k in (1, 2, 3) for s in "rl"}, np.full(n, 0.3 if boden else 1.0), np.full(n, 1.0 if boden else 0.0)


def schau(aus: str, namen) -> None:
    import sys
    from pathlib import Path
    from PIL import Image, ImageDraw
    from .. import stage as st
    from . import rig, schrolli as S
    from .schrolli_export import TEX, VERBORGEN, lage
    eigen = Path("/tmp/vs/schrolli/render.c")
    if eigen.exists():
        st._SRC = eigen
    m = S.build()
    m.pack()
    m.resolve_coplanar()
    mesh = st.Mesh(m)
    tex, glow = (Image.open(TEX / f"schrolli_1{a}.png").convert("RGBA") for a in ("", "_glow"))
    with S.figure():
        alle = {c.name: c for c in clips()}
        reihen = []
        for n in namen or list(alle):
            c = alle[n]
            poses = c.poses()
            fl, schlag, rund = spuren(c)
            zeiten = sorted({round(x * 2) for t in c.marks.get("hit", []) for x in (t - 8, t, t + 4)} | {round(c.t * 2 * u) for u in (0.0, 0.2, 0.5, 0.85)})
            zeiten = [z for z in zeiten if 0 <= z < len(poses)][:10]
            reihe = []
            for z in zeiten:
                p = lage(m, poses[z], {k: v[z] for k, v in fl.items()}, schlag[z], rund[z], z / 40.0)
                boden = am_boden(c)
                b = st.Stage(300, 300, ss=1, sky=((40, 52, 92), (150, 150, 176)))
                b.camera(yaw=32, pitch=8, dist=8.6, target=(0, -1.0, 0))
                weg = VERBORGEN["boden" if boden and n != "spear_whirl" else "luft"]
                pts, _, _, _ = st.Stage.place(mesh, p, hidden=weg)
                b.floor(14.0, pts)
                b.draw(mesh, tex, glow, pose=p, hidden=weg)
                im = b.image().convert("RGB")
                ImageDraw.Draw(im).text((5, 4), f"{n if z == zeiten[0] else ''} {z / 2:g}", fill=(255, 240, 200))
                reihe.append(im)
            reihen.append(reihe)
    w = max(len(r) for r in reihen)
    bild = Image.new("RGB", (w * 300, len(reihen) * 300), (20, 22, 30))
    for y, r in enumerate(reihen):
        for x, im in enumerate(r):
            bild.paste(im, (x * 300, y * 300))
    bild.save(aus, quality=82)
    print(aus, bild.size)


#: Künste, in denen er auf den Beinen steht und die Klinge führt
BODEN = ("descend", "rise", "strike", "slashes", "dash", "whirl", "plunge", "guard", "counter", "world_blade", "sun_cleave", "stunned", "spear_whirl", "wing_blades", "grab", "copy_weapon")


if __name__ == "__main__":
    import sys
    schau(sys.argv[2], [n for n in (sys.argv[3].split(",") if len(sys.argv) > 3 else []) if n])
