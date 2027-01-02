"""
Bewegungen der Drachen (2.0, Teil 8). Alle Arten und Altersstufen teilen sich einen Satz: Die Datei drache_bewegung.beast hat dieselben Knochen wie jeder Drache, aber
keine Flächen. Die Beine stehen darin als Ziele ihrer Füße (Knochen z_vl, z_vr, z_hl, z_hr); im Spiel rechnet client/beast/dragon/DragonPoser für jeden Drachen aus, wie
sich seine eigenen Beine dafür beugen (hier: {@link loese}) – so steht auch der kleinste fest auf dem Boden.

Winkel in Grad: x > 0 nickt nach vorn, y > 0 dreht zur linken Seite, z > 0 kippt zur rechten Seite. Flügel in den Maßen des linken: x verwindet, y > 0 schwenkt nach hinten,
z > 0 hebt. Zeiten in Ticks. Wege in Bildpunkten eines ausgewachsenen Drachen.

    python3 drache_clips.py bogen AUS.jpg CLIP [ART] [-alter N]      zwölf Bilder einer Bewegung
    python3 drache_clips.py film AUS.mp4 CLIP[,CLIP…] [ART] [-alter N]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ansehen import drehung  # noqa: E402
from bewegung import kf, sanft  # noqa: E402
import drache  # noqa: E402
from drache import DROH, FALT, SPREIZ, bein2, mische  # noqa: E402

TAU = 2 * math.pi
FUSS = ("vl", "vr", "hl", "hr")
CLIPS: dict[str, "Clip"] = {}
sin = lambda t, ph=0.0: math.sin(TAU * (t + ph))  # noqa: E731


class Pose:
    """Eine Haltung, noch ohne die Maße eines bestimmten Drachen."""

    def __init__(self):
        self.ort = np.zeros(3)                                                     # Versatz des Leibs
        self.leib, self.brust, self.becken = np.zeros(3), np.zeros(3), np.zeros(3)  # Drehungen
        self.hals, self.kopf, self.schwanz = np.zeros((5, 3)), np.zeros(3), np.zeros((8, 3))
        self.kiefer, self.zunge, self.lid, self.atem = 0.0, 0.0, 1.0, 1.0
        self.fluegel = {"l": dict(FALT), "r": dict(FALT)}
        self.fuss = {k: np.zeros(3) for k in FUSS}                                  # Versatz des Fußes von seinem Platz
        self.nick = {k: 0.0 for k in FUSS}                                          # Fuß aufgesetzt (0) oder auf den Zehen (> 0)
        self.lehn = {k: 24.0 for k in FUSS}                                         # hinten: wie schräg der Mittelfuß steht
        self.fest = {k: 1.0 for k in FUSS}                                          # 1: steht auf seinem Ziel, 0: folgt den Winkeln in {@code bein}
        self.bein = {"vl": (38, -92, 60), "vr": (38, -92, 60), "hl": (14, 62, -44, 52), "hr": (14, 62, -44, 52)}
        self.glut, self.wind = 1.0, 0.0

    def seiten(self, f):
        """Beide Flügel gleich."""
        self.fluegel = {"l": f, "r": f}
        return self


class Clip:
    def __init__(self, name, dauer, schleife, f, schritt=0.0, **marken):
        self.name, self.dauer, self.schleife, self.f, self.schritt, self.marken = name, dauer, schleife, f, schritt, marken


def clip(name, dauer, schleife=False, schritt=0.0, **marken):
    def g(f):
        CLIPS[name] = Clip(name, dauer, schleife, f, schritt, **marken)
        return f
    return g


# ------------------------------------------------------------------ Bausteine

HALS = np.array([-38, -20, 2, 16, 16], float)
SCHWANZ = np.array([-22, -12, 2, 8, 10, 8, 4, 3], float)


def stehend() -> Pose:
    p = Pose()
    p.hals[:, 0], p.kopf[0], p.schwanz[:, 0] = HALS, 28, SCHWANZ
    p.fuss = {"vl": np.array([0, 0, 1.5]), "vr": np.array([0, 0, -2.0]), "hl": np.array([0, 0, -3.0]), "hr": np.array([0, 0, 3.0])}
    return p


def welle_schwanz(p: Pose, t: float, weit: float, lauf: float = 0.12, hoch: float = 0.0, ph: float = 0.0) -> None:
    """Eine Welle läuft den Schwanz entlang, zur Spitze hin weiter."""
    for i in range(8):
        g = 0.45 + 0.11 * i
        p.schwanz[i, 1] += weit * g * sin(t, ph - lauf * i)
        p.schwanz[i, 0] += hoch * g * sin(t, ph + 0.25 - lauf * i)


def welle_hals(p: Pose, t: float, gier: float = 0.0, nick: float = 0.0, ph: float = 0.0) -> None:
    """Der Hals schwingt, der Kopf gleicht es aus und bleibt ruhig."""
    for i in range(5):
        p.hals[i, 1] += gier * sin(t, ph - 0.06 * i)
        p.hals[i, 0] += nick * sin(t, ph + 0.1 - 0.06 * i)
    p.kopf[1] -= gier * 3.6 * sin(t, ph - 0.1)
    p.kopf[0] -= nick * 3.6 * sin(t, ph)


def zucken(t: float, t0: float, stark: float, hz: float = 4.5, weg: float = 0.14) -> float:
    s = t - t0
    return 0.0 if s <= 0 else stark * math.sin(TAU * hz * s / 20) * math.exp(-weg * s)


# ------------------------------------------------------------------ Stehen

@clip("ruhe", 120, True)
def ruhe(t: float) -> Pose:
    p, u = stehend(), t / 120
    atem = 0.5 - 0.5 * math.cos(TAU * u * 2)
    p.atem = 1.0 + 0.030 * atem
    p.ort += (0.9 * sin(u), 0.5 * atem - 0.3, 0.4 * sin(u, 0.2))
    p.leib += (-0.8 * atem, 0, 0.7 * sin(u))
    p.brust += (-0.7 * atem, 0.8 * sin(u, 0.1), 0)
    welle_hals(p, u, 1.6, 0.8)
    p.hals[:2, 0] -= 1.1 * atem
    p.kopf += (1.4 * sin(u * 2, 0.15), 2.6 * sin(u, 0.35), 1.4 * sin(u, 0.6))
    welle_schwanz(p, u, 4.6, 0.10, 0.9)
    p.schwanz[7, 1] += 9 * sin(u * 2, 0.3)
    f = dict(FALT)
    f["fo"] = (FALT["fo"][0], FALT["fo"][1] - 1.4 * atem, FALT["fo"][2] + 2.2 * atem)
    f["finger"] = tuple(x - (0.8 + 0.5 * i) * atem for i, x in enumerate(FALT["finger"]))
    p.kiefer = 1.2 * atem
    return p.seiten(f)


def schritt(p: Pose, ph: float, weit: float, hoch: float, boden: float, folge, nick=(26, 34), breit=0.0) -> None:
    """Setzt alle vier Füße für einen Augenblick im Schritt; der Leib zieht über die stehenden hinweg."""
    for k in FUSS:
        u = (ph + folge[k]) % 1.0
        if u < boden:                                                              # steht: wandert unter dem Leib nach hinten
            s = u / boden
            z, y = weit * (0.5 - s) * boden, 0.0
            n = nick[0] * max(0.0, (s - 0.72) / 0.28) ** 1.5
        else:
            s = (u - boden) / (1 - boden)
            e = sanft(s) * 0.75 + s * 0.25
            z = weit * boden * (e - 0.5)
            y = hoch * math.sin(math.pi * s ** 0.85)
            n = kf(s, (0, nick[0]), (0.30, nick[1]), (0.72, -10), (1, 0))
        p.fuss[k] = np.array([(breit if k[1] == "l" else -breit), y, z])
        p.nick[k] = n
        if k[0] == "h":
            p.lehn[k] = 24 + n * 0.9 - (8 * math.sin(math.pi * u / boden) if u < boden else 0)


@clip("gang", 28, True, schritt=50.0)
def gang(t: float) -> Pose:
    p, u = stehend(), t / 28
    schritt(p, u, 50.0, 6.5, 0.64, {"hl": 0.0, "vl": 0.75, "hr": 0.5, "vr": 0.25})
    p.ort += (1.4 * sin(u, 0.05), 0.9 * math.cos(TAU * (2 * u - 0.10)) - 0.9, 0)
    p.leib += (0.9 * sin(2 * u, 0.1), 0, 2.4 * sin(u, 0.05))
    p.brust += (0.8 * sin(2 * u, 0.3), 4.2 * sin(u, 0.30), 1.8 * sin(u, 0.30))
    p.becken += (0, -4.6 * sin(u, 0.05), -2.0 * sin(u, 0.05))
    p.hals[:, 0] += (7, 5, 0, -5, -5)
    welle_hals(p, u, -1.2, 0.0, 0.30)
    for i in range(5):
        p.hals[i, 0] += 1.5 * sin(2 * u, 0.05 - 0.05 * i)
    p.kopf[0] -= 5.0 * sin(2 * u, -0.05) + 2
    welle_schwanz(p, u, 6.0, 0.11, 0.0, 0.55)
    for i in range(8):
        p.schwanz[i, 0] += 1.1 * sin(2 * u, -0.1 - 0.08 * i)
    f = dict(FALT)
    w = sin(2 * u, 0.15)
    f["fo"] = (FALT["fo"][0], FALT["fo"][1], FALT["fo"][2] + 1.8 * w)
    # (die Finger federn mit jedem Tritt)
    f["finger"] = tuple(x + (1.0 + 0.4 * i) * sin(2 * u, 0.05) for i, x in enumerate(FALT["finger"]))
    return p.seiten(f)


@clip("lauf", 16, True, schritt=112.0)
def lauf(t: float) -> Pose:
    """Galopp: Die Hinterbeine werfen ihn vor, die Vorderbeine fangen ihn auf, dazwischen fliegt er."""
    p, u = stehend(), t / 16
    schritt(p, u, 112.0, 13.0, 0.40, {"hl": 0.0, "hr": 0.90, "vl": 0.52, "vr": 0.42}, nick=(34, 46))
    p.ort += (0, 3.2 * math.cos(TAU * (2 * u - 0.78)) - 2.6, 0)
    p.leib += (-5.8 * sin(u, 0.02), 0, 1.4 * sin(u))
    p.brust += (6.0 * sin(u, 0.55), 0, 0)
    p.becken += (-7.0 * sin(u, 0.50), 0, 0)
    p.hals[:, 0] = np.array([-20, -10, 2, 7, 7]) + 3.4 * np.array([sin(u, 0.05 - 0.05 * i) for i in range(5)])
    p.kopf[0] = 13 - 9 * sin(u, 0.0)
    p.schwanz[:, 0] = np.array([-8, -4, 2, 4, 4, 3, 2, 1]) + 5.0 * np.array([sin(u, -0.05 - 0.09 * i) for i in range(8)])
    p.kiefer = 5 + 3 * sin(u)
    f = mische(FALT, DROH, 0.16 + 0.05 * sin(u, 0.6))
    return p.seiten(f)


# ------------------------------------------------------------------ Sitzen und schlafen

def sitzend() -> Pose:
    p = stehend()
    p.ort += (0, -5.0, -3.0)
    p.leib[0] = -21
    p.becken[0] = -9
    p.brust[0] = -2
    p.fuss["vl"], p.fuss["vr"] = np.array([0.8, 0, -3.0]), np.array([-0.8, 0, -5.0])
    p.fuss["hl"], p.fuss["hr"] = np.array([2.6, 0, 9.5]), np.array([-2.6, 0, 8.0])
    p.lehn["hl"] = p.lehn["hr"] = 62
    p.hals[:, 0] = (-22, -16, 6, 20, 20)
    p.kopf[0] = 24
    p.schwanz[:, 0] = (4, 14, 10, 2, 0, 0, -2, -3)
    p.schwanz[:, 1] = (10, 18, 24, 26, 26, 24, 22, 20)
    return p


@clip("sitzen", 120, True)
def sitzen(t: float) -> Pose:
    p, u = sitzend(), t / 120
    atem = 0.5 - 0.5 * math.cos(TAU * u * 2)
    p.atem = 1.0 + 0.030 * atem
    p.brust[0] -= 0.8 * atem
    welle_hals(p, u, 1.8, 0.7)
    p.kopf += (1.2 * sin(2 * u, 0.2), 3.2 * sin(u, 0.4), 2.0 * sin(u, 0.7))
    p.schwanz[6, 1] += 5 * sin(u * 2, 0.2)
    p.schwanz[7, 1] += 13 * sin(u * 2, 0.08)
    f = dict(FALT)
    f["fo"] = (FALT["fo"][0], FALT["fo"][1], FALT["fo"][2] - 3 + 2.0 * atem)
    return p.seiten(f)


@clip("schulter", 160, True)
def schulter(t: float) -> Pose:
    """Der Zwergdrache auf der Schulter: Pfoten eng beieinander, der Schwanz hängt über den Rücken seines Herrn hinab und pendelt."""
    p, u = stehend(), t / 160
    atem = 0.5 - 0.5 * math.cos(TAU * u * 3)
    p.atem = 1.0 + 0.03 * atem
    p.ort += (0, -9.0 + 0.3 * atem, 0)
    p.leib[0] = -17
    p.brust[0] = -5
    p.fuss["vl"], p.fuss["vr"] = np.array([-1.5, 0, -11.0]), np.array([1.5, 0, -13.0])
    p.fuss["hl"], p.fuss["hr"] = np.array([-0.5, 0, 9.0]), np.array([0.5, 0, 7.5])
    p.lehn["hl"] = p.lehn["hr"] = 40
    p.hals[:, 0] = (-34, -20, 10, 26, 24)
    welle_hals(p, u, 2.0, 1.0)
    p.kopf += (12 + 1.5 * sin(2 * u, 0.2), 5.0 * sin(u, 0.4), 5.0 * sin(u, 0.7))
    p.schwanz[:, 0] = (-30, -26, -14, -4, 4, 10, 16, 22)
    p.schwanz[:, 1] = [2.0 * i * sin(u * 2, 0.08 * i) for i in range(8)]
    f = dict(FALT)
    f["fo"] = (FALT["fo"][0], FALT["fo"][1], FALT["fo"][2] + 2.0 * atem)
    return p.seiten(f)


@clip("schlafen", 140, True)
def schlafen(t: float) -> Pose:
    """Zusammengerollt: der Leib liegt auf, der Hals legt sich an die Seite, der Schwanz kommt ihm entgegen."""
    p, u = stehend(), t / 140
    atem = 0.5 - 0.5 * math.cos(TAU * u * 2)
    p.atem = 1.0 + 0.045 * atem
    p.ort += (0, -20.5 + 0.5 * atem, 0)
    p.leib += (0, 0, 2)
    p.fuss["vl"], p.fuss["vr"] = np.array([4.0, 0, 13.0]), np.array([-4.0, 0, 11.0])
    p.fuss["hl"], p.fuss["hr"] = np.array([6.5, 0, 9.0]), np.array([-6.5, 0, 9.0])
    p.lehn["hl"] = p.lehn["hr"] = 74
    p.hals[:, 0] = (14, 12, 2, -4, -6)
    p.hals[:, 1] = (30, 34, 34, 32, 28)
    p.hals[0, 0] += 1.0 * atem
    p.kopf = np.array([-6.0, 14.0, 8.0])
    p.schwanz[:, 0] = (-13, 2, 6, 4, 0, 0, 0, 0)
    p.schwanz[:, 1] = (-16, -26, -30, -30, -28, -26, -24, -20)
    p.schwanz[7, 1] += 3 * sin(u, 0.2)
    p.lid = 0.06
    f = dict(FALT)
    f["fo"] = (FALT["fo"][0] + 4, FALT["fo"][1] + 4, FALT["fo"][2] - 22 + 2.4 * atem)
    f["fu"] = (0, -132, 0)
    f["finger"] = (166, 172, 178, 184)
    return p.seiten(f)


@clip("benommen", 100, True)
def benommen(t: float) -> Pose:
    """Nach einem Sturz: platt auf dem Bauch, alle viere, Hals und Flügel von sich gestreckt; der Kopf hebt sich ein wenig, pendelt und sinkt wieder hin."""
    p, u = stehend(), t / 100
    atem = 0.5 - 0.5 * math.cos(TAU * u * 3)
    muh = max(0.0, math.sin(TAU * u - 0.6)) ** 1.5                                       # (einmal je Runde versucht er aufzusehen)
    p.atem = 1.0 + 0.06 * atem
    p.ort += (0, -20.5 + 0.6 * atem, 0)
    p.leib += (0, 0, 4)
    p.fuss["vl"], p.fuss["vr"] = np.array([10.0, 0, 15.0]), np.array([-8.0, 0, 19.0])
    p.fuss["hl"], p.fuss["hr"] = np.array([10.0, 0, 4.0]), np.array([-9.0, 0, 11.0])
    p.lehn["hl"] = p.lehn["hr"] = 74
    p.hals[:, 0] = np.array([13, 12, 3, -4, -9]) + np.array([-6, -5, -1, 4, 5]) * muh
    p.hals[:, 1] = np.array([5, 5, 4, 2, 0]) + 5.0 * sin(u, 0.1)
    p.kopf = np.array([-7.0 + 5.0 * muh, 12.0 * sin(u * 2, 0.1) * (0.4 + muh), 14.0 * sin(u, 0.35)])
    p.schwanz[:, 0] = (-13, 2, 6, 4, 0, 0, 0, 0)
    p.schwanz[:, 1] = (6, 10, 12, 10, 8, 4, 0, -4)
    p.schwanz[7, 1] += 6 * sin(u * 2, 0.2)
    p.lid = 0.30 + 0.30 * muh
    p.kiefer = 9 + 5 * atem
    p.zunge = 5
    p.fluegel = {"l": flugel(-20, 26, 4, 0.34, biegung=-7, zu=0.10), "r": flugel(-24, 34, 4, 0.46, biegung=-7, zu=0.16)}
    return p


# ------------------------------------------------------------------ Fliegen

def fliegend() -> Pose:
    p = Pose()
    p.hals[:, 0] = (-13, -7, 1, 6, 8)
    p.kopf[0] = 7
    p.schwanz[:, 0] = (-4, -3, 0, 2, 3, 2, 2, 1)
    for k in FUSS:
        p.fest[k] = 0.0
    return p


def flugel(e, sweep, dreh, u, biegung=0.0, elle=0.0, zu=0.0) -> dict:
    """Ein Flügel im Flug: gehoben um {@code e}, geschwenkt, verwunden; {@code u}: wie weit er eingeknickt ist, {@code biegung}: wie der Wind die Finger biegt."""
    f = SPREIZ
    return dict(fo=(dreh, f["fo"][1] + sweep + 14 * u, e), fu=(0, f["fu"][1] - 46 * u - 40 * zu, elle), fh=(dreh * 0.35, 0, biegung * 0.35),
                finger=tuple((0, x + g * u + h * zu, biegung * m) for x, g, h, m in zip(f["finger"], (44, 38, 28, 16), (52, 46, 36, 24), (0.45, 0.55, 0.7, 0.85))),
                krumm=tuple((0, x + 6 * u, biegung * m) for x, m in zip(f["krumm"], (1.0, 1.05, 1.1, 1.15))))


def schlag(ph: float, kraft: float = 1.0, mitte: float = 8.0, weit: float = 40.0) -> tuple[dict, float]:
    """Ein Flügelschlag: 0 bis 0.44 kräftig hinab, dann angewinkelt wieder hinauf. Gibt den Flügel und den Wind unter der Haut zurück."""
    ph %= 1.0
    ab = 0.44
    hoehe = lambda q: math.cos(math.pi * sanft((q % 1.0) / ab) ** 0.94) if (q % 1.0) < ab else -math.cos(math.pi * sanft(((q % 1.0) - ab) / (1 - ab)))  # noqa: E731
    e = mitte + weit * kraft * hoehe(ph)
    v = (hoehe(ph + 0.03) - hoehe(ph - 0.03)) / 0.06 / 7.0                              # Tempo: < 0 hinab
    spaet = (hoehe(ph - 0.05) - hoehe(ph - 0.11)) / 0.06 / 7.0                          # die Finger hinken nach
    u = max(0.0, math.sin(math.pi * min(1.0, max(0.0, (ph - ab + 0.02) / 0.50)))) ** 1.2 * 0.72 * kraft
    sweep = kf(ph, (0, 6), (ab * 0.5, -10), (ab, -4), (0.72, 12), (1, 6))
    dreh = -11 * max(0, -v) * kraft + 20 * max(0, v) * kraft
    f = flugel(e, sweep, dreh, u, biegung=-17 * spaet * kraft, elle=-9 * spaet * kraft - 5 * u)
    return f, -spaet * 1.3 * kraft


@clip("flug", 22, True)
def flug(t: float) -> Pose:
    """Kräftiger Reiseflug: Jeder Schlag hebt den Leib, Hals und Schwanz schwingen nach."""
    p, u = fliegend(), t / 22
    f, p.wind = schlag(u)
    hub = math.sin(TAU * (u - 0.10))                                                 # steigt im Abschlag
    p.ort[1] += 3.4 * hub
    p.leib[0] += -3.0 * sin(u, 0.10)
    p.brust[0] += -3.4 * sin(u, 0.05)
    p.becken[0] += 3.0 * sin(u, -0.02)
    for i in range(5):
        p.hals[i, 0] += 2.6 * sin(u, 0.16 - 0.06 * i)
    p.kopf[0] -= 8.0 * sin(u, 0.0)
    for i in range(8):
        p.schwanz[i, 0] += (1.6 + 0.55 * i) * sin(u, -0.10 - 0.09 * i)
    p.bein = {"vl": (56 + 3 * sin(u), -120, 116 + 6 * sin(u, -0.2)), "vr": (56 + 3 * sin(u, 0.04), -120, 116 + 6 * sin(u, -0.16)),
              "hl": (52 + 4 * sin(u, -0.2), 40, -8, 66 + 6 * sin(u, -0.4)), "hr": (52 + 4 * sin(u, -0.24), 40, -8, 66 + 6 * sin(u, -0.44))}
    return p.seiten(f)


@clip("gleiten", 90, True)
def gleiten(t: float) -> Pose:
    p, u = fliegend(), t / 90
    z = 0.5 * sin(u * 9) + 0.5 * sin(u * 14, 0.3)
    f = flugel(9 + 2.0 * sin(u * 2), 2 + 1.0 * sin(u * 3), 2 * sin(u * 2, 0.2), 0.04, biegung=9 + 1.8 * z)
    p.wind = 1.1 + 0.35 * z
    p.ort[1] += 1.2 * sin(u * 2, 0.1)
    p.leib += (1.2 * sin(u * 2), 0, 1.6 * sin(u))
    welle_hals(p, u, 1.2, 0.9)
    welle_schwanz(p, u * 2, 3.0, 0.11, 1.8)
    p.bein = {"vl": (58, -124, 120), "vr": (58, -124, 120), "hl": (56 + sin(u * 2), 36, -6, 68), "hr": (56 + sin(u * 2, 0.1), 36, -6, 68)}
    return p.seiten(f)


@clip("schweben", 20, True)
def schweben(t: float) -> Pose:
    """Auf der Stelle: der Leib steht schräg, die Flügel schaufeln weit nach vorn, Beine und Schwanz hängen."""
    p, u = fliegend(), t / 20
    f, w = schlag(u, 1.05, mitte=6, weit=46)
    f = {**f, "fo": (f["fo"][0] - 14, f["fo"][1] - 6 + 16 * sin(u, 0.28), f["fo"][2])}
    p.wind = w * 1.15
    p.ort[1] += 5.2 * math.sin(TAU * (u - 0.10))
    p.leib[0] = -40 - 4.0 * sin(u, 0.10)
    p.brust[0] = -5 - 3.4 * sin(u, 0.05)
    p.becken[0] = 6 + 3.0 * sin(u, -0.02)
    p.hals[:, 0] = np.array([4, 8, 10, 10, 8]) + 2.4 * np.array([sin(u, 0.16 - 0.06 * i) for i in range(5)])
    p.kopf[0] = 6 - 6.0 * sin(u, 0.0)
    p.schwanz[:, 0] = np.array([-14, -10, -2, 6, 10, 12, 10, 8]) + np.array([(1.8 + 0.6 * i) * sin(u, -0.10 - 0.09 * i) for i in range(8)])
    p.bein = {"vl": (34 + 5 * sin(u, -0.1), -74, 48), "vr": (30 + 5 * sin(u, -0.16), -70, 46), "hl": (6 + 4 * sin(u, -0.2), 44, -30, 44), "hr": (2 + 4 * sin(u, -0.26), 48, -32, 44)}
    return p.seiten(f)


@clip("sturz", 24, True)
def sturz(t: float) -> Pose:
    """Im Sturzflug: die Flügel halb angelegt, alles liegt im Wind."""
    p, u = fliegend(), t / 24
    z = 0.6 * sin(u * 3) + 0.4 * sin(u * 5, 0.2)
    f = flugel(12 + 1.2 * z, 30, 4, 0.55, biegung=3 + 2.5 * z, zu=0.55)
    p.wind = 0.5 + 0.5 * z
    p.hals[:, 0] = np.array([-4, -3, 0, 2, 2]) + 0.6 * z
    p.kopf[0] = 3 + 0.8 * z
    p.schwanz[:, 0] = np.array([-1, -1, 0, 0, 1, 1, 0, 0]) + 0.5 * z
    welle_schwanz(p, u * 2, 1.8, 0.14)
    p.bein = {"vl": (64, -134, 128), "vr": (64, -134, 128), "hl": (62, 34, -4, 74), "hr": (62, 34, -4, 74)}
    return p.seiten(f)


# ------------------------------------------------------------------ Angriffe und Laute

def _biss(tief: float):
    def f(t: float) -> Pose:
        p = stehend()
        aus = kf(t, (0, 0), (3, 1), (5, 0, "a"))                                     # zurücknehmen
        vor = kf(t, (0, 0), (3, 0), (5.2, 1, "a"), (7.5, 0.92), (14, 0))              # vorstoßen
        ziel = {-1: ((40, 24, 4, -8, -10), -2), 0: ((14, 12, 2, -2, -4), -2), 1: ((-22, -10, 2, 4, 6), -14)}[tief]
        p.hals[:, 0] += np.array([-10, -8, 4, 10, 8]) * aus + np.array(ziel[0]) * vor
        p.kopf[0] += -14 * aus + (ziel[1] - 14) * vor
        p.kopf[2] += zucken(t, 5.4, 9.0, 5.0)
        p.kiefer = kf(t, (0, 0), (3, 26), (4.6, 34), (5.8, 0, "e"), (14, 0))
        p.ort += (0, -2.4 * vor * (1 if tief <= 0 else -0.5), -3.0 * aus + 6.5 * vor)
        p.leib[0] += -3 * aus + (7 if tief < 0 else 2 if tief == 0 else -7) * vor
        p.schwanz[:, 0] += 3.5 * aus - 3.0 * vor
        f_ = mische(FALT, DROH, 0.10 * aus + 0.20 * vor)
        return p.seiten(f_)
    return f


for _n, _t in (("biss_tief", -1), ("biss", 0), ("biss_hoch", 1)):
    CLIPS[_n] = Clip(_n, 14, False, _biss(_t), treffer=5.2)


@clip("bruellen", 50, False, laut=11.0)
def bruellen(t: float) -> Pose:
    """Holt Luft, reißt den Kopf hoch, die Flügel auf und brüllt, dass alles an ihm bebt."""
    p = stehend()
    k = kf(t, (0, 0), (9, 1), (13, 0, "a"))
    r = kf(t, (0, 0), (9, 0), (13, 1, "r"), (38, 1), (50, 0))
    beb = r * (0.6 * math.sin(t * 2.9) + 0.4 * math.sin(t * 4.7 + 1)) * kf(t, (0, 0), (13, 1), (34, 0.7), (42, 0))
    p.atem = 1 + 0.05 * k - 0.01 * r
    p.ort += (0, -2.5 * k + 3.0 * r, -4 * k + 2 * r)
    p.leib[0] += 4 * k - 9 * r + 0.4 * beb
    p.brust[0] += 3 * k - 5 * r
    p.hals[:, 0] += np.array([12, 10, 4, 0, 4]) * k + np.array([-12, -4, 8, 6, 0]) * r + 0.7 * beb
    p.kopf[0] += 10 * k - 26 * r + 1.6 * beb
    p.kopf[2] += 2.2 * beb
    p.kopf[1] += 14 * r * math.sin((t - 13) / 25 * math.pi) if t > 13 else 0
    p.kiefer = kf(t, (0, 0), (9, 6), (13, 38, "a"), (36, 34), (44, 0)) + 1.6 * beb
    p.zunge = 6 * r + 2 * beb
    welle_schwanz(p, t / 50, 9 * r, 0.10, 2)
    f = mische(FALT, DROH, max(0.0, r) * 1.0 + 0.05 * beb)
    f["fo"] = (f["fo"][0], f["fo"][1], f["fo"][2] + 1.5 * beb)
    p.wind = 1.0 * r
    p.glut = 1 + 0.8 * r
    return p.seiten(f)


@clip("odem", 52, False, feuer=8.0, aus=44.0)
def odem(t: float) -> Pose:
    """Der Hals nimmt Schwung, die Kehle glüht auf, dann stößt der Kopf vor und speit."""
    p = stehend()
    k = kf(t, (0, 0), (6, 1), (9, 0, "a"))
    r = kf(t, (0, 0), (6, 0), (9.5, 1, "a"), (43, 1), (52, 0))
    beb = r * (0.6 * math.sin(t * 3.3) + 0.4 * math.sin(t * 5.1 + 2))
    p.atem = 1 + 0.06 * k
    p.ort += (0, 1.2 * k - 1.6 * r, -4 * k + 3.5 * r)
    p.leib[0] += -4 * k + 3 * r
    p.hals[:, 0] += np.array([-10, -12, -2, 12, 14]) * k + np.array([16, 12, 0, -8, -8]) * r + 0.5 * beb
    p.kopf[0] += 8 * k - 12 * r + 0.9 * beb
    p.kopf[2] += 1.6 * beb
    p.kiefer = kf(t, (0, 0), (5, 4), (8.5, 32, "a"), (42, 30), (49, 0)) + 1.2 * beb
    welle_schwanz(p, t / 52, 5 * r, 0.10, 1)
    p.glut = kf(t, (0, 1), (6, 3.2), (43, 2.6), (52, 1))
    return p.seiten(mische(FALT, DROH, 0.14 * k + 0.26 * r))


def _pranke(v: int):
    def f(t: float) -> Pose:
        p = stehend()
        hol = kf(t, (0, 0), (6, 1), (9, 0, "a"))
        hau = kf(t, (0, 0), (6, 0), (9.5, 1, "a"), (12, 0.95), (20, 0))
        k = "vl" if v > 0 else "vr"
        p.fuss[k] = np.array([v * (9 * hol - 15 * hau), 24 * hol + 9 * hau * (1 - hau) * 4, 4 * hol + 27 * hau])
        p.nick[k] = 38 * hol - 6 * hau
        p.ort += (-v * 3.4 * (hol + hau) * 0.8, 1.0 * hol - 1.6 * hau, -2 * hol + 5 * hau)
        p.leib += (-6 * hol + 4 * hau, v * (6 * hol - 13 * hau), v * (5 * hol - 4 * hau))
        p.brust[1] += v * (5 * hol - 9 * hau)
        p.hals[:, 1] += v * (-3 * hol + 4 * hau)
        p.hals[:, 0] += -3 * hol + 5 * hau
        p.kiefer = 18 * hau + 8 * hol
        p.schwanz[:, 1] += v * (4 * hol - 6 * hau)
        return p.seiten(mische(FALT, DROH, 0.22 * hol + 0.30 * hau))
    return f


CLIPS["pranke_l"] = Clip("pranke_l", 20, False, _pranke(1), treffer=9.0)
CLIPS["pranke_r"] = Clip("pranke_r", 20, False, _pranke(-1), treffer=9.0)


def _schwanzhieb(v: int):
    def f(t: float) -> Pose:
        """Dreht sich aus der Hüfte und lässt den Schwanz peitschen."""
        p = stehend()
        hol = kf(t, (0, 0), (8, 1), (13, 0, "a"))
        hau = kf(t, (0, 0), (8, 0), (13, 1, "a"), (18, 0.6), (28, 0))
        p.leib[1] += v * (-14 * hol + 30 * hau)
        p.becken[1] += v * (-10 * hol + 16 * hau)
        p.leib[2] += v * (3 * hol - 5 * hau)
        for i in range(8):
            h = kf(t - i * 0.55, (0, 0), (8, 1), (13, 0, "a"))
            s = kf(t - i * 0.55, (0, 0), (8, 0), (13, 1, "a"), (18, 0.4), (27, 0))
            p.schwanz[i, 1] += v * (-13 * h + 17 * s)
            p.schwanz[i, 0] += 5 * h + (6 if i < 2 else 1) * s
        p.hals[:, 1] += v * (6 * hol + 9 * hau)
        p.kopf[1] += v * (4 * hol + 8 * hau)
        p.ort[1] -= 2.2 * (hol + hau)
        return p.seiten(mische(FALT, DROH, 0.12 * hol + 0.25 * hau))
    return f


CLIPS["schwanz_l"] = Clip("schwanz_l", 28, False, _schwanzhieb(1), treffer=13.0)
CLIPS["schwanz_r"] = Clip("schwanz_r", 28, False, _schwanzhieb(-1), treffer=13.0)


@clip("fluegelschlag", 26, False, treffer=12.0)
def fluegelschlag(t: float) -> Pose:
    """Bäumt sich auf und schlägt mit beiden Flügeln nach vorn: Ein Windstoß wirft alles zurück."""
    p = stehend()
    hoch = kf(t, (0, 0), (8, 1), (18, 1), (26, 0))
    hol = kf(t, (0, 0), (9, 1), (13, 0, "a"))
    hau = kf(t, (0, 0), (9, 0), (13, 1, "a"), (18, 0.7), (26, 0))
    p.leib[0] += -16 * hoch
    p.ort += (0, 2.0 * hoch, -3 * hoch)
    for k, v in (("vl", 1), ("vr", -1)):
        p.fuss[k] = np.array([0, 17 * hoch, 8 * hoch])
        p.nick[k] = 40 * hoch
    p.hals[:, 0] += np.array([6, 6, 4, 4, 2]) * hoch
    p.kiefer = 20 * hau
    f = mische(FALT, DROH, max(hol, hau))
    f["fo"] = (f["fo"][0] - 18 * hau, f["fo"][1] + 16 * hol - 46 * hau, f["fo"][2] + 14 * hol - 26 * hau)
    p.wind = 2.2 * hau - 0.6 * hol
    return p.seiten(f)


# ------------------------------------------------------------------ Abheben, Landen, Treffer, Tod

@clip("abheben", 18, False)
def abheben(t: float) -> Pose:
    """Duckt sich, reißt die Flügel hoch und stößt sich ab; danach übernimmt der Flug."""
    p = stehend()
    duck = kf(t, (0, 0), (5, 1), (9, 0, "a"))
    ab = kf(t, (0, 0), (5, 0), (10, 1, "a"), (18, 1))
    p.ort += (0, -9 * duck + 6 * ab, 2 * ab)
    p.leib[0] += 5 * duck - 24 * ab
    p.hals[:, 0] += np.array([10, 8, 4, 0, 0]) * duck + np.array([14, 10, 2, -6, -6]) * ab
    f = mische(FALT, DROH, kf(t, (0, 0), (6, 1), (18, 1)))
    f = mische(f, flugel(kf(t, (0, 40), (6, 58), (12, -34, "a"), (18, 10)), 4, 0, 0.0, biegung=kf(t, (0, 0), (6, 0), (10, 16), (18, 0))), kf(t, (0, 0), (5, 0.4), (8, 1), (18, 1)))
    p.wind = kf(t, (0, 0), (6, 0), (10, 2.2), (18, 0.3))
    for k in ("hl", "hr"):
        p.nick[k] = 30 * ab
        p.lehn[k] = 24 + 16 * duck - 10 * ab
    for k in ("vl", "vr"):
        p.fuss[k] = p.fuss[k] + np.array([0, 16 * ab, -4 * ab])
        p.nick[k] = 46 * ab
    return p.seiten(f)


@clip("aufsetzen", 16, False)
def aufsetzen(t: float) -> Pose:
    """Kommt auf: federt tief ein, die Flügel bremsen und legen sich an."""
    p = stehend()
    tief = kf(t, (0, 0.2), (4, 1, "a"), (16, 0))
    p.ort[1] -= 8.0 * tief
    p.leib[0] += -7 * kf(t, (0, 1), (5, 0), (16, 0)) + 4 * tief
    p.hals[:, 0] += np.array([12, 8, 2, -4, -6]) * tief
    p.kopf[0] -= 8 * tief
    p.schwanz[:, 0] += np.array([8, 5, 1, -2, -3, -3, -2, -1]) * tief
    f = mische(DROH, FALT, kf(t, (0, 0), (4, 0.25), (16, 1)))
    p.wind = 1.4 * kf(t, (0, 1), (6, 0))
    return p.seiten(f)


@clip("treffer", 10, False)
def treffer(t: float) -> Pose:
    p = stehend()
    r = kf(t, (0, 0), (2, 1, "a"), (10, 0))
    p.ort += (0, -2.4 * r, -4.0 * r)
    p.leib += (-3.5 * r, 0, 3.5 * r)
    p.hals[:, 0] += np.array([-8, -6, 4, 10, 8]) * r
    p.hals[:, 1] += 4 * r
    p.kopf += (6 * r, -8 * r, 8 * r)
    p.kiefer = 16 * r
    p.lid = 1 - 0.9 * r
    p.schwanz[:, 1] -= 5 * r
    return p.seiten(mische(FALT, DROH, 0.18 * r))


@clip("tod", 64, False)
def tod(t: float) -> Pose:
    """Bäumt sich ein letztes Mal auf, knickt ein, fällt auf die Seite; Hals und Flügel sinken hin."""
    p = stehend()
    auf = kf(t, (0, 0), (9, 1), (18, 0))
    fall = kf(t, (0, 0), (10, 0), (26, 1, "e"), (64, 1))
    roll = kf(t, (0, 0), (18, 0), (32, 1, "e"), (64, 1))
    hin = kf(t, (0, 0), (20, 0), (38, 1, "e"), (64, 1))
    prall = zucken(t, 32, 1.0, 3.0, 0.16)
    p.ort += (6 * roll, 2 * auf - 20.0 * fall + 1.2 * prall, -2 * auf)
    p.leib += (-13 * auf + 3 * fall, 0, -44 * roll)
    p.hals[:, 0] += np.array([-10, -8, 0, 4, 6]) * auf + np.array([44, 22, -4, -16, -16]) * hin
    p.hals[:, 1] += np.array([-2, 0, 4, 6, 6]) * hin
    p.kopf += np.array([-20, 0, 0]) * auf + np.array([-34, 6, 30]) * hin
    p.kiefer = kf(t, (0, 0), (9, 32), (24, 12), (38, 20), (64, 16))
    p.zunge = 10 * hin
    p.schwanz[:, 0] += np.array([12, 9, 0, -6, -8, -6, -3, -2]) * fall
    p.schwanz[:, 1] += np.array([4, 5, 6, 6, 5, 4, 3, 2]) * hin
    for k, v in (("vl", 1), ("vr", -1), ("hl", 1), ("hr", -1)):
        p.fest[k] = 1.0 - roll
    p.bein = {"vl": (-30, -40, 34), "vr": (-4, -60, 44), "hl": (-34, 60, -40, 30), "hr": (-10, 70, -46, 36)}
    g = mische(FALT, DROH, 0.7 * auf * (1 - fall))
    offen = flugel(-34, 40, 0, 0.30, biegung=-10, zu=0.30)
    p.fluegel = {"l": g, "r": mische(g, offen, hin)}
    p.lid = kf(t, (0, 1), (30, 1), (46, 0.06), (64, 0.06))
    p.glut = kf(t, (0, 1), (9, 2.0), (30, 0.8), (60, 0.0))
    return p


# ------------------------------------------------------------------ Launen

@clip("schnauben", 34, False, laut=8.0)
def schnauben(t: float) -> Pose:
    p = ruhe(t)
    k = kf(t, (0, 0), (7, 1), (9, 0, "a"), (34, 0))
    r = kf(t, (0, 0), (7, 0), (9.5, 1, "a"), (16, 0.6), (30, 0))
    p.atem += 0.04 * k
    p.hals[:, 0] += np.array([-4, -4, 0, 4, 6]) * k + np.array([5, 5, 2, 2, 4]) * r
    p.kopf[0] += -12 * k + 14 * r + zucken(t, 9, 3.0, 6)
    p.kiefer += 7 * r
    return p


@clip("schuetteln", 40, False)
def schuetteln(t: float) -> Pose:
    """Schüttelt sich vom Kopf bis zur Schwanzspitze."""
    p = ruhe(t)
    for i in range(5):
        a = kf(t - (4 - i) * 0.8, (0, 0), (6, 1), (20, 1), (28, 0))
        p.hals[i, 2] += 6 * a * math.sin((t - (4 - i) * 0.8) * 1.45)
        p.hals[i, 0] += 3 * a
    a = kf(t, (0, 0), (5, 1), (18, 1), (25, 0))
    p.kopf[2] += 26 * a * math.sin(t * 1.45)
    p.kopf[1] += 8 * a * math.sin(t * 1.45 + 0.8)
    b = kf(t, (0, 0), (10, 0), (15, 1), (24, 1), (34, 0))
    p.leib[2] += 3.2 * b * math.sin((t - 4) * 1.45)
    for i in range(8):
        c = kf(t - i * 0.8, (0, 0), (12, 0), (17, 1), (25, 1), (33, 0))
        p.schwanz[i, 1] += 7 * c * math.sin((t - 6 - i * 0.8) * 1.45)
    f = mische(FALT, DROH, 0.18 * b)
    f["fo"] = (f["fo"][0], f["fo"][1], f["fo"][2] + 4 * b * math.sin((t - 4) * 1.45))
    p.lid = 1 - 0.8 * a
    return p.seiten(f)


@clip("gaehnen", 56, False, laut=14.0)
def gaehnen(t: float) -> Pose:
    p = ruhe(t)
    a = kf(t, (0, 0), (16, 1), (34, 1), (50, 0))
    p.hals[:, 0] += np.array([-8, -4, 6, 10, 6]) * a
    p.kopf[0] += -34 * a + 2.0 * a * math.sin(t * 1.1)
    p.kopf[2] += 7 * a
    p.kiefer = kf(t, (0, 0), (18, 40), (32, 42), (42, 0, "e"), (56, 0))
    p.zunge = -14 * a
    p.lid = 1 - 0.9 * a
    p.atem += 0.05 * a
    return p


@clip("strecken", 70, False)
def strecken(t: float) -> Pose:
    """Streckt sich wie eine Katze und breitet beide Flügel weit aus."""
    p = ruhe(t)
    a = kf(t, (0, 0), (18, 1), (44, 1), (64, 0))
    p.ort += (0, -4 * a, -6 * a)
    p.leib[0] += 13 * a
    p.brust[0] += 5 * a
    p.fuss["vl"] = p.fuss["vl"] + np.array([1, 0, 9]) * a
    p.fuss["vr"] = p.fuss["vr"] + np.array([-1, 0, 9]) * a
    p.hals[:, 0] += np.array([-10, -6, 2, 6, 6]) * a
    p.kopf[0] -= 16 * a
    p.schwanz[:, 0] += np.array([12, 8, 6, 4, 2, 0, 0, 0]) * a
    b = kf(t, (0, 0), (16, 0), (30, 1), (46, 1), (62, 0))
    f = mische(FALT, DROH, b)
    f["fo"] = (f["fo"][0], f["fo"][1], f["fo"][2] - 8 * b + 1.6 * b * math.sin(t * 1.9))
    p.wind = 0.5 * b
    p.kiefer = 8 * a
    p.lid = 1 - 0.6 * a
    return p.seiten(f)


@clip("schwanzzucken", 30, False)
def schwanzzucken(t: float) -> Pose:
    """Der Schwanz schlägt einmal nach links und rechts, wie bei einer unruhigen Katze."""
    p = ruhe(t)
    for i in range(8):
        s = t - i * 0.9
        p.schwanz[i, 1] += (7 + 1.2 * i) * (kf(s, (0, 0), (5, 1), (11, -1), (16, 0.5), (22, 0)))
        p.schwanz[i, 0] += (6 if i in (0, 1) else 0) * kf(t, (0, 0), (6, 1), (18, 1), (28, 0))
    p.kopf[1] += 6 * kf(t, (0, 0), (8, 1), (20, 1), (30, 0))
    return p


@clip("umsehen", 80, False)
def umsehen(t: float) -> Pose:
    p = ruhe(t)
    a = kf(t, (0, 0), (12, 1), (30, 1), (46, -0.9), (64, -0.9), (80, 0))
    p.hals[:, 1] += np.array([5, 7, 8, 8, 7]) * a
    p.kopf += (-4 * abs(a), 16 * a, 6 * a)
    p.hals[:, 0] += np.array([-5, -3, 2, 3, 3]) * abs(a)
    p.schwanz[:, 1] += np.array([1, 2, 3, 3, 3, 3, 3, 3]) * a
    return p


# ------------------------------------------------------------------ Von der Haltung zu den Knochen (im Spiel: DragonPoser)

def _um_x(m) -> float:
    """Wie weit eine Drehung um die Querachse nickt (Grad)."""
    return math.degrees(math.atan2(m[2, 1], m[1, 1]))


class Spur:
    """Eine Bewegung, wie sie in die Datei kommt (für ausgeben.py): Beine als Winkel und dazu die Ziele der Füße."""
    SCHNELL = ("biss", "biss_tief", "biss_hoch", "pranke_l", "pranke_r", "schwanz_l", "schwanz_r", "fluegelschlag", "treffer", "abheben", "odem", "lauf")

    def __init__(self, c: Clip):
        self.c, self.name, self.dauer, self.schleife, self.schritt, self.marken = c, c.name, c.dauer, c.schleife, c.schritt, c.marken
        self.rate = 2.0 if c.name in self.SCHNELL else 1.0

    def haltung(self, w, t: float):
        from types import SimpleNamespace
        p = self.c.f(t)
        r, o, s = {}, {}, {}
        for k, (dr_, of, gr) in grund(p).items():
            if dr_ is not None:
                r[k] = dr_
            if of is not None:
                o[k] = np.asarray(of, float)
            if gr is not None:
                s[k] = np.asarray(gr, float)
        for k in FUSS:
            for nm, x in zip(("vo_", "vu_", "vh_") if k[0] == "v" else ("ho_", "hu_", "hm_", "hz_"), p.bein[k]):
                r[nm + k[1]] = drehung(x, 0, 0)
            o["z_" + k], r["z_" + k], s["z_" + k] = p.fuss[k], drehung(p.nick[k], 0, 0), np.array([max(0.0, p.fest[k]), p.lehn[k] / 45.0, 1.0])
        return SimpleNamespace(r=r, o=o, s=s, glut=p.glut, straff=1.0 + p.wind / 8.0)


def grund(p: Pose) -> dict:
    """Alles außer den Beinen: Knochen -> (Drehung, Versatz, Größe)."""
    aus = {}
    r = lambda w: drehung(*w)  # noqa: E731
    aus["wurzel"] = (r(p.leib), p.ort, None)
    aus["brust"], aus["becken"] = (r(p.brust), None, (p.atem, p.atem, 1.0)), (r(p.becken), None, None)
    for i in range(5):
        aus[f"hals{i + 1}"] = (r(p.hals[i]), None, None)
    aus["kopf"] = (r(p.kopf), None, None)
    aus["kiefer"] = (drehung(max(0.0, p.kiefer), 0, 0), None, None)
    aus["zunge"] = (drehung(-p.zunge * 0.6, 0, 0), None, None)
    aus["augen"] = (None, None, (1, max(0.05, p.lid), 1))
    for i in range(8):
        aus[f"schwanz{i + 1}"] = (r(p.schwanz[i]), None, None)
    for v, s in ((1, "l"), (-1, "r")):
        f = p.fluegel[s]
        drache.fluegel_pose(aus, v, s, f["fo"], f["fu"], f["finger"], f["krumm"], f.get("fh", (0, 0, 0)))
    return aus


def loese(d: "drache.Drache", p: Pose) -> dict:
    """Rechnet aus einer Haltung die Lage aller Knochen dieses Drachen aus."""
    aus, bf = grund(p), d.bf
    aus["wurzel"] = (aus["wurzel"][0], p.ort * bf, None)
    lg = drache.lage_(d.w, {k: aus[k] for k in ("wurzel", "brust", "becken")})
    for v, s in ((1, "l"), (-1, "r")):
        for wo, m in (("v", d.vorn), ("h", d.hint)):
            k, eltern = wo + s, "brust" if wo == "v" else "becken"
            namen = ("vo_", "vu_", "vh_") if wo == "v" else ("ho_", "hu_", "hm_", "hz_")
            frei = [drehung(w, 0, 0) for w in p.bein[k]]
            fest = p.fest[k]
            if fest > 0.001:
                M, T = lg[eltern]
                huefte = M @ np.array([v * m["x"], m["y"], m["z"]]) + T
                ziel = np.array([v * m["x"], 0, m["z"] + (0.5 if wo == "v" else 3.0 * bf)]) + p.fuss[k] * bf
                nick = p.nick[k]
                if wo == "v":                                                      # der Fuß rollt über die Zehen ab
                    ball = np.array([0, 0, 4.0])
                    knoechel = ziel + ball + drehung(nick, 0, 0) @ (np.array([0, m["hoch"], 0]) - ball)
                else:
                    lehn = math.radians(p.lehn[k])
                    ball = np.array([0, 0, 3.0])
                    zeh = ziel + ball + drehung(nick * 0.55, 0, 0) @ (np.array([0, m["hoch"], 0]) - ball)
                    knoechel = zeh + m["l3"] * np.array([0, math.cos(lehn), -math.sin(lehn)])
                weg = knoechel - huefte
                seit = math.degrees(math.atan2(weg[0], -weg[1]))                    # das Bein steht schräg nach außen
                h_ = drehung(0, 0, -seit) @ weg
                o, u = bein2(0, 0, h_[1], h_[2], m["l1"], m["l2"], -1 if wo == "v" else 1)
                S = drehung(0, 0, seit)
                Mi = M / np.linalg.norm(M, axis=0)
                oben = Mi.T @ S @ drehung(o, 0, 0)
                glieder = [oben, drehung(u - o, 0, 0)]
                unten = S @ drehung(u, 0, 0)
                if wo == "v":
                    glieder.append(unten.T @ drehung(nick, 0, 0))
                else:
                    mf = drehung(-math.degrees(lehn), 0, 0)
                    glieder += [unten.T @ mf, mf.T @ drehung(nick * 0.55, 0, 0)]
                from bewegung import misch
                frei = [g if fest > 0.999 else misch(a, g, fest) for a, g in zip(frei, glieder)]
            for nm, g in zip(namen, frei):
                aus[nm + s] = (g, None, None)
    return aus


# ------------------------------------------------------------------ Ansehen

def bogen_(aus: str, name: str, art: str = "feuer", alter: int = 3, n: int = 12, yaw=78.0, pitch=6.0, dist=None) -> None:
    from ansehen import bogen
    d, nz, hs = drache.baue(art, alter)
    c = CLIPS[name]
    luft = name in ("flug", "gleiten", "schweben", "sturz")
    bl, na = [], []
    for i in range(n):
        t = c.dauer * i / (n if c.schleife else n - 1)
        p = c.f(t)
        bl.append(drache.bild(d, nz, hs, loese(d, p), groesse=(560, 420), yaw=yaw, pitch=-6 if luft else pitch, dist=(24 if luft else 17) if dist is None else dist,
                              ziel=(0, 88 if luft else 38, 0), hoch=60 if luft else 0, boden=not luft, wind=p.wind * 5, ss=1, glut=p.glut))
        na.append(f"{name} {t:.0f}")
    bogen(bl, 4, aus, na)


def main() -> None:
    was, aus, name, *rest = sys.argv[1:]
    alter = 3
    if "-alter" in rest:
        i = rest.index("-alter")
        alter = int(rest[i + 1])
        del rest[i:i + 2]
    art = rest[0] if rest else "feuer"
    if was == "bogen":
        bogen_(aus, name, art, alter, yaw=float(rest[1]) if len(rest) > 1 else 78.0)


if __name__ == "__main__":
    main()
