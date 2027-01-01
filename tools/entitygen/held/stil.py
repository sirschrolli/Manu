"""
Drei Fassungen der Spielerbewegungen zur Auswahl (31.12., nach dem Urteil „sehr klobig, 2/10“): dieselben Bewegungen – stehen, gehen, laufen, rennen, vier Hiebe
mit dem Schwert – in drei Stilen.

  a  wie Minecraft, nur flüssig: Arme, Beine und Leib bleiben gerade (aus Fassung b abgeleitet, :func:`gerade`)
  b  weiche Gelenke: natürliche Bewegungen, Arme und Beine biegen sich rund
  c  Actionspiel: weiter ausgeholt, tiefer, mit dem ganzen Körper; der Treffer federt

Jede Kurve läuft durch: Kein Körperteil bleibt an einer Haltung stehen, die Hüfte führt, Brust, Arm und Klinge folgen nacheinander.
"""
from __future__ import annotations

import math

import numpy as np

from .clips import DECKT, L, R, STEHT, arm, beine, plus, schleife, turn
from .moves import RATE, Clip, State, _spline, frame, matrix, qslerp, quat, rot
from ..stage import euler
from .rig import GROUND, HIP_Y, PIVOTS, SHOULDER, Rig

TAU = math.tau


# =============================================================================================
# Kurven
# =============================================================================================

def kreis(punkte):
    """Weiche geschlossene Kurve durch [(Anteil 0…1, Wert)] (periodisch, Tangenten nach den Nachbarn)."""
    p = sorted(punkte)
    t = np.array([q[0] for q in p], float)
    v = np.array([q[1] for q in p], float)
    t3 = np.concatenate([t - 1, t, t + 1])
    v3 = np.concatenate([v, v, v])
    n = len(t3)
    d = np.zeros(n)
    for i in range(1, n - 1):
        h0, h1 = t3[i] - t3[i - 1], t3[i + 1] - t3[i]
        d[i] = ((v3[i] - v3[i - 1]) / h0 * h1 + (v3[i + 1] - v3[i]) / h1 * h0) / (h0 + h1)

    def f(x):
        x %= 1.0
        i = int(np.searchsorted(t3, x, "right") - 1)
        h = t3[i + 1] - t3[i]
        u = (x - t3[i]) / h
        return float((1 + 2 * u) * (1 - u) ** 2 * v3[i] + u * (1 - u) ** 2 * h * d[i] + u * u * (3 - 2 * u) * v3[i + 1] + u * u * (u - 1) * h * d[i + 1])
    return f


def weich(u: float) -> float:
    """Von 0 nach 1, ohne Ruck an beiden Enden."""
    u = min(1.0, max(0.0, u))
    return u * u * u * (u * (u * 6 - 15) + 10)


def stoss(t: float, tau: float) -> float:
    """Ein Hieb: aus der Ruhe, am schnellsten bei 0,7·tau, ausschwingend."""
    return 0.0 if t <= 0 else 1.0 - math.exp(-(t / tau) ** 2)


def schulter(s: State, sx: int) -> np.ndarray:
    """Wo die Schulter ist (−1 rechts, 1 links, 0: die Mitte dazwischen), wenn Hüfte und Brust so stehen."""
    huefte = euler(*s["hipr"])
    brust = huefte @ euler(*s["belly"]) @ euler(*s["chest"])
    return np.array(PIVOTS["hips"][1]) + s["hip"] + huefte @ np.array(PIVOTS["chest"][1]) + brust @ (SHOULDER * np.array([sx, 1, 1]))


def frei(hand: np.ndarray, sch: np.ndarray, nah: float = 5.4) -> np.ndarray:
    """Die Faust kommt der Schulter nicht zu nahe: Überholt der Leib die Hand, geht sie vor ihm her, statt durch die Schulter hindurch."""
    v = hand - sch
    d = float(np.linalg.norm(v))
    if d >= nah + 2.0:
        return hand
    w = weich((nah + 2.0 - d) / (nah + 0.5))
    v = v + np.array([0.0, 0.45, -0.9]) * (w * nah)
    d = float(np.linalg.norm(v))
    return sch + v * (max(d, nah * w + d * (1 - w)) / max(d, 1e-6))


#: Die Schulter eines aufrechten Mannes
SCHULTER_R = np.array([-6.0, 2.0, 0.0])


# =============================================================================================
# Gang
# =============================================================================================

def gang(name: str, base: Rig, ticks: float, stride: float, plant: float, *, hub: float, ferse: float, neig: float, federn: float, tief: float, dreh: float, gegen: float,
         wiege: float = 0.5, kipp: float = 2.0, flug: float = 0.0, breit: float = 1.7, zeh: float = 38.0, arme=None, kopf: float = 0.4) -> Clip:
    """
    Ein Gang als Schleife. Der Fuß steht wirklich (``plant`` = Anteil am Boden) und geht ohne Knick in den Schwung über; ``hub`` so hoch vorn, ``ferse`` so hoch
    hinten; ``neig`` Grad nach vorn; ``federn`` auf und ab; ``tief`` in den Knien; ``dreh`` Hüfte, ``gegen`` Schultern; ``flug`` beide Füße in der Luft.
    """
    d = stride * plant
    v = d * (1 - plant) / plant                                                  # Tempo des stehenden Fußes, umgerechnet auf den Schwung
    kipper = kreis([(0.0, -14), (plant * 0.22, 0), (plant * 0.55, 3), (plant * 0.86, zeh * 0.72), (plant * 1.02, zeh * 1.05),
                    (plant + (1 - plant) * 0.26, zeh * 0.9 + ferse * 3.0), (plant + (1 - plant) * 0.55, 16), (plant + (1 - plant) * 0.82, -12)])

    def fuss(p, sx, yaw):
        p %= 1.0
        if p < plant:
            return sx * breit, -d / 2 + d * p / plant, yaw, kipper(p), 0.0
        u = (p - plant) / (1 - plant)
        z = (2 * u ** 3 - 3 * u * u + 1) * d / 2 + (u ** 3 - 2 * u * u + u) * v + (3 * u * u - 2 * u ** 3) * -d / 2 + (u ** 3 - u * u) * v
        h = ferse * 1.9 * math.sin(math.pi * min(1.0, u / 0.72)) ** 2 * (1 - 0.35 * u) + hub * math.sin(math.pi * u) ** 2 * u
        return sx * breit, z, yaw, kipper(p), h

    def fn(a):
        p = a / TAU
        s = State.of(base)
        fr, fl = fuss(p, R, base.fr[2] * 0.4), fuss(p + 0.5, L, base.fl[2] * 0.4)
        mitte = math.cos(2 * a - TAU * plant)                                    # 1: mitten im Stand, −1: im Flug
        hoch = flug * (0.5 - 0.5 * mitte)
        s["fr"], s["fl"] = np.array([*fr[:4], fr[4] + hoch * 0.7]), np.array([*fl[:4], fl[4] + hoch * 0.7])
        last = math.sin(a - math.pi * plant + math.pi / 2)                       # + : das Gewicht auf dem rechten Bein
        plus(s, hip=(-wiege * last, tief + federn * 0.5 * mitte - hoch, 0), hipr=(neig, math.cos(a) * dreh, last * kipp),
             chest=(mitte * 1.2, -math.cos(a - 0.35) * (dreh + gegen), -last * kipp * 1.6), look=(mitte * kopf, 0, 0))
        arme(s, a, mitte, last)
        return s
    c = schleife(name, ticks, fn)
    c.stride = stride / 16.0
    return c


def pendel(hinten: float, vorn: float, eh: float, ev: float, ab: float, spaet: float = 0.42, zieh: float = 1.0):
    """
    Freie Arme: Der Oberarm pendelt von ``hinten`` nach ``vorn`` (Grad), der Unterarm folgt etwas später (``eh``/``ev``: Beugung hinten und vorn), ``ab``: Grad vom Leib
    weg. ``zieh``: vorn zieht die Hand so weit zur Mitte.
    """
    def hand(sx, a, nur=1.0):
        u = 0.5 - 0.5 * math.cos(a - spaet)
        w = 0.5 - 0.5 * math.cos(a - spaet - 0.45)
        x, y, z = arm(sx, (-hinten + (hinten + vorn) * u) * nur, eh + (ev - eh) * w, ab * (1 - 0.45 * u))
        return np.array([x - sx * zieh * w, y, z])

    def fn(s, a, mitte, last):
        wipp = 0.32 * math.cos(2 * a - 1.1)                                     # die Hände federn einen Hauch später als der Leib
        for sx, key, w in ((R, "rh", a), (L, "lh", a + math.pi)):
            # die Hand hängt an der Schulter und neigt sich zur Hälfte mit dem Leib
            v = rot((1, 0, 0), float(s["hipr"][0] + s["chest"][0]) * 0.5) @ (hand(sx, w) - np.array([sx * 6.0, 2.0, 0.0]))
            s[key] = schulter(s, sx) + v + [0, wipp, 0]
    fn.hand = hand
    return fn


def mit_schwert(links, ort, rup, redge, schwing: float, wippt: float, spaet: float = 0.5):
    """Rechts das Schwert: Die Hand bleibt um ``ort``, geht aber mit; links pendelt frei."""
    def fn(s, a, mitte, last):
        links(s, a, mitte, last)
        k = -math.cos(a - spaet)
        s["rh"] = schulter(s, R) - SCHULTER_R + np.array(ort) + np.array([0.25 * k, 0.45 * math.cos(2 * a - 1.0) - 0.25 * k, -schwing * k])
        s["rq"] = quat(rot((1, 0, 0), wippt * -k) @ rot((0, 0, 1), 0.35 * wippt * math.sin(a - spaet)) @ frame(rup, redge))
    return fn


# =============================================================================================
# Hiebe
# =============================================================================================

#: Werte des Gangs mit einer Waffe: (Ticks, Schrittlänge, Anteil am Boden) und der Rest
GANG = {
    "b": (((13.3, 46, 0.36), dict(hub=2.2, ferse=2.9, neig=6.5, federn=1.5, tief=0.7, dreh=8, gegen=6, wiege=0.55, kipp=2.4, flug=0.9, zeh=40)),
          ((12.5, 56, 0.29), dict(hub=3.4, ferse=4.1, neig=14, federn=1.9, tief=0.9, dreh=11, gegen=8, wiege=0.4, kipp=2.6, flug=1.7, zeh=48))),
    "c": (((13.3, 46, 0.34), dict(hub=3.0, ferse=3.1, neig=11, federn=2.1, tief=1.0, dreh=12, gegen=9, wiege=0.6, kipp=3.4, flug=1.3, zeh=46)),
          ((13.4, 60, 0.26), dict(hub=4.4, ferse=3.1, neig=24, federn=2.4, tief=1.6, dreh=15, gegen=11, wiege=0.4, kipp=3.6, flug=2.4, zeh=56)))}


def waehle(stil: str) -> None:
    """Stellt den Stil für alles Folgende ein: „b“ weiche Gelenke, „c“ Actionspiel (für „a“ wird „b“ gerade gemacht)."""
    from . import waffen
    Kette.kraft, Kette.federn, Kette.saetze = (1.35, 0.7, 1.0) if stil == "c" else (1.0, 0.0, 0.0)
    (waffen.LAUF, waffen.LAUF_KW), (waffen.RENN, waffen.RENN_KW) = GANG["c" if stil == "c" else "b"]


#: So schnell sind Hüfte, Brust, Arm, Klinge (Ticks): nacheinander, jede zieht die nächste mit
FOLGE = {"hip": 2.05, "hipr": 2.05, "belly": 2.2, "chest": 2.3, "look": 2.0, "rh": 2.6, "lh": 2.9, "relb": 2.6, "lelb": 2.6, "jaw": 2.4}


def kraeftig(r: Rig, k: float) -> Rig:
    """Dieselbe Haltung mit mehr Einsatz: tiefer, weiter vor, stärker gedreht (Fassung c). ``k`` = 1: unverändert."""
    m = k - 1.0
    if m <= 0 or r.free > 0.5:
        return r

    def f(v, *w):
        return tuple(a * (1 + m * b) for a, b in zip(v, w))
    hip = f(r.hip, 1.0, 1.1, 1.5)
    fuss = {n: (v[0] * (1 + 0.35 * m), v[1] * (1 + 1.15 * m), v[2], v[3] * (1 + 0.9 * m), v[4]) for n, v in (("fr", r.fr), ("fl", r.fl))}
    return r.but(hip=(hip[0], hip[1] + 2.2 * m, hip[2]), hipr=f(r.hipr, 1.0, 0.8, 1.0), chest=f(r.chest, 0.9, 0.7, 1.2), **fuss)


class Kette:
    """Eine Folge von Hieben: Wo einer endet, beginnt der nächste."""

    #: der Stil aller Ketten (siehe :func:`waehle`): Einsatz des Leibs, Nachfedern beim Treffer, Sprung in den Hieb (Modelleinheiten je ``satz`` eines Hiebs)
    kraft, federn, saetze = 1.0, 0.0, 0.0

    def __init__(self, art: str, wacht: Rig, takt: float = 12.5, lang: float = 12.0, feder: float = 0.0, tempo: float = 1.0, einseitig: bool = False):
        """``takt``: so viele Ticks liegen zwischen zwei Hieben, für die sie gezeichnet ist; ``lang``: von der Faust bis zur Spitze."""
        wacht = kraeftig(wacht, 1 + (self.kraft - 1) * 0.7)
        self.art, self.wacht, self.takt, self.lang, self.feder, self.tempo = art, wacht, takt, lang, feder or self.federn, tempo
        self.einseitig = einseitig
        self.halten, self.dauer = takt * 0.92, takt * 1.28 + 6.0
        self.tau = 3.1 * (takt / 12.5) ** 0.55
        self.wo = State.of(wacht)
        self.clips: list[Clip] = []

    def zeit(self, t: float) -> float:
        """Der Treffer federt: Kurz nach dem Aufprall geht es für einen Augenblick langsamer."""
        if self.feder <= 0:
            return t
        t0, t1 = 2.2, 2.2 + 1.3
        k = self.feder
        if t < t0:
            return t
        if t < t1:
            u = (t - t0) / (t1 - t0)
            return t0 + (t1 - t0) * (u * (1 - k) + k * u ** 3 * 0.35)
        rest = (t1 - t0) * k * 0.65
        return t - rest * math.exp(-(t - t1) / 2.2)

    def hieb(self, name: str, koerper: Rig, bahn: list, *, tau: float | None = None, zurueck: list | None = None, luft: float = 0.0, schritt=(0.0, 0.62), ueber: float = 0.05,
             treffer: float | None = None, wirbel: float = 0.0, ab: Rig | None = None, weiter: bool = True, doppelt: float = 0.0,
             links: list | None = None, satz: float = 0.0, ein: float = 0.0) -> "Kette":
        """
        ``bahn`` = [(Faust, wohin die Klinge zeigt), …]: Faust und Klinge laufen weich durch diese Lagen (der erste Ort ist, wo er gerade steht), die Klinge einen
        Hauch später als die Faust, die Schneide voran. Der Körper geht derweil zu ``koerper``. ``zurueck``: dieselbe Art Liste für den Weg in die Deckung.
        ``ein`` (0…1): So weit zieht er den Arm nach einem Stoß gleich wieder ein. ``satz``: so hoch springt er dabei in Fassung c. ``doppelt``: gleichmäßig in so vielen Ticks durch mehrere Stöße; ``links``: Weg der linken Faust. ``ab``: beginnt aus dieser Haltung statt am Ende des letzten; ``weiter=False``: Der nächste beginnt trotzdem dort, wo der letzte endete.
        """
        koerper = kraeftig(koerper, self.kraft)
        luft = luft or satz * self.saetze
        a, b, w = (State.of(ab) if ab is not None else self.wo.copy()), State.of(koerper), State.of(self.wacht)
        tau = tau if tau is not None else self.tau
        mitte = 0 if self.wacht.lhold > 0.5 or koerper.lhold > 0.5 else R
        ruhe_r, ruhe_l = schulter(w, mitte), schulter(w, L)

        def strecke(anfang, orte, q0, q1=None):
            """Weicher Weg für Faust und Klinge; gibt (Faust(k), Lage(k)) zurück, gleichmäßig nach dem Weg der Spitze."""
            m0 = matrix(q0)
            hs = np.array([anfang] + [np.asarray(o[0], float) for o in orte])
            us = np.array([-m0[:, 1]] + [np.asarray(o[1], float) / np.linalg.norm(o[1]) for o in orte])
            spitze = hs + us * self.lang
            d = np.concatenate([[0.0], np.cumsum(np.maximum(0.4, np.linalg.norm(np.diff(spitze, axis=0), axis=1)))])
            t = d / d[-1]
            fh, fu = _spline(t, hs), _spline(t, us)

            def auf(k):
                v = fu(k)
                return v / np.linalg.norm(v)
            # die Schneide voran: Sie dreht sich im Griff nur so schnell, wie ein Handgelenk es kann, und beim geraden Stoß gar nicht. Wer nur eine Schneide hat
            # (Axt, Hammer, Hellebarde), wendet die Waffe beim Ausholen; ein Schwert trifft mit der, die gerade vorn ist
            proben, kante, dreh = [], -m0[:, 2], 0.0
            for i in range(65):
                k = i / 64
                u = auf(k)
                v = auf(min(1.0, k + 0.02)) - auf(max(0.0, k - 0.02))
                v = v - u * float(v @ u)
                alt = kante - u * float(kante @ u)
                alt = alt / max(1e-6, np.linalg.norm(alt))
                n = float(np.linalg.norm(v))
                soll = 0.0
                if n > 1e-4 and q1 is None:                                       # (auf dem Rückweg bleibt sie, wie sie ist)
                    v = v / n
                    if not self.einseitig and float(v @ alt) < 0:
                        v = -v
                    w = math.degrees(math.atan2(float(u @ np.cross(alt, v)), float(alt @ v)))
                    soll = max(-11.0, min(11.0, w * 0.35)) * min(1.0, n / 0.045) * min(1.0, 0.25 + k * 5.0)
                dreh += (soll - dreh) * 0.45
                kante = rot(u, dreh) @ alt
                proben.append(quat(frame(u, kante)))
            proben = np.array(proben)
            for i in range(1, 65):
                if proben[i] @ proben[i - 1] < 0:
                    proben[i] = -proben[i]

            def lage(k):
                x = min(1.0, max(0.0, k)) * 64
                i = min(63, int(x))
                q = qslerp(proben[i], proben[i + 1], x - i)
                if q1 is not None:
                    q = qslerp(q, q1, weich((k - 0.55) / 0.45))
                return q
            return fh, lage
        faust, klinge = strecke(a["rh"], bahn, a["rq"])
        endh, endq = faust(1.0), klinge(1.0)
        f2, k2 = strecke(endh, (zurueck or []) + [(self.wacht.rh, self.wacht.rup)], endq, w["rq"])
        zug = tau / 2.6
        linke = None
        if links:
            ls = np.array([a["lh"]] + [np.asarray(o, float) for o in links])
            ld = np.concatenate([[0.0], np.cumsum(np.maximum(0.3, np.linalg.norm(np.diff(ls, axis=0), axis=1)))])
            linke = _spline(ld / ld[-1], ls)
        letzte = np.asarray(bahn[-1][0], float) - np.asarray(bahn[-2][0] if len(bahn) > 1 else a["rh"], float)

        def zustand(t):
            t = self.zeit(t * self.tempo)
            s = State()
            for kanal in a:
                if kanal in ("rq", "lq", "rh", "fr", "fl", "adv", "spin", "air"):
                    continue
                s[kanal] = a[kanal] + (b[kanal] - a[kanal]) * stoss(t, FOLGE.get(kanal, 2.5) * zug)
            # ein wenig darüber hinaus und zurück
            welle = ueber * math.exp(-((t - 5.4 * zug) / 1.9) ** 2)
            u1, u2 = (stoss(t, tau), stoss(t, tau * 1.09)) if not doppelt else (weich(t / doppelt), weich(t / doppelt))
            s["rh"] = faust(u1) + letzte * welle * 2.0
            s["rq"] = klinge(u2)
            if linke is not None:
                s["lh"] = linke(u1)
            if welle > 1e-3:
                vor = matrix(klinge(0.96)).T
                nach_ = matrix(endq) @ vor
                s["rq"] = qslerp(s["rq"], quat(nach_ @ matrix(s["rq"])), min(1.0, welle * 12))
            s["lq"] = qslerp(a["lq"], b["lq"], stoss(t, 2.9 * zug))
            f = min(1.0, max(0.0, (t / (5.5 * zug) - schritt[0]) / (schritt[1] - schritt[0])))
            for fuss in ("fr", "fl"):
                e = weich(f)
                x = a[fuss] + (b[fuss] - a[fuss]) * e
                weit = math.hypot(b[fuss][0] - a[fuss][0], b[fuss][1] - a[fuss][1])
                if weit > 0.6:
                    x[4] += math.sin(math.pi * f) ** 2 * min(2.4, 0.7 + weit * 0.2)
                    x[3] += math.sin(math.pi * min(1.0, f * 1.4)) * 14
                s[fuss] = x
            sprung = luft * max(0.0, math.sin(math.pi * min(1.0, max(0.0, (t + 0.6) / (3.8 * zug))))) if luft else 0.0
            s["adv"], s["spin"], s["air"] = np.zeros(1), np.array([wirbel * stoss(t, tau * 0.96)]), np.array([sprung])
            # ausklingen: Er sinkt noch ein wenig nach und atmet, die Schultern federn zurück; dann geht er in die Deckung
            von = 1.48 * tau
            nach = weich((t - von) / max(3.5, self.halten + 0.6 - von))
            atem = nach * math.sin((t - von) * 0.5)
            s["hip"] = s["hip"] * (1 - 0.12 * nach) + np.array([0, 0.45 * nach + 0.12 * atem, 0])
            s["hipr"] = s["hipr"] * (1 - 0.18 * nach)
            s["chest"] = s["chest"] * (1 - 0.24 * nach) + np.array([-1.6 * atem, 0, 0])
            if ein:
                e = weich((t - 1.35 * tau) / (0.30 * self.takt + 1.2))
                s["hip"] = s["hip"] + (w["hip"] - s["hip"]) * 0.45 * ein * e
                s["hipr"] = s["hipr"] + (w["hipr"] - s["hipr"]) * 0.35 * ein * e
                s["chest"] = s["chest"] + (w["chest"] - s["chest"]) * 0.45 * ein * e
            s["lh"] = s["lh"] + (w["lh"] - s["lh"]) * 0.22 * nach
            zur = weich((t - 1.35 * tau) / (0.30 * self.takt + 1.2)) if ein else nach
            fh, fq = max(0.13, ein), max(0.10, ein)
            s["rh"] = s["rh"] + (f2(fh * zur if ein else fh) - endh) * (1.0 if ein else nach) + np.array([0, 0.25 * atem, 0])
            s["rq"] = quat(rot((1, 0, 0), 2.5 * atem) @ matrix(qslerp(s["rq"], k2(fq * zur if ein else fq), 1.0 if ein and zur > 0 else nach)))
            u = (t - self.halten) / (self.dauer - self.halten)
            if u > 0:
                for kanal in list(s):
                    if kanal in ("adv", "spin", "air", "rq", "lq", "rh"):
                        continue
                    # die Hüfte geht voran, die Schultern folgen
                    e = weich(u * 1.18) if kanal in ("hip", "hipr", "fr", "fl") else weich(u * 1.06)
                    s[kanal] = s[kanal] + (w[kanal] - s[kanal]) * e
                e = weich(u)
                for fuss in ("fr", "fl"):
                    weit = math.hypot(b[fuss][0] - w[fuss][0], b[fuss][1] - w[fuss][1])
                    if weit > 0.6:
                        s[fuss][4] += math.sin(math.pi * weich(u * 1.18)) ** 2 * min(1.8, 0.6 + weit * 0.18)
                s["rh"], s["rq"] = f2(fh + (1 - fh) * e), k2(fq + (1 - fq) * e)
                s["lq"] = qslerp(s["lq"], w["lq"], e)
            # die Hände gehen mit den Schultern: ganz, wenn die Klinge nach vorn zeigt (der Arm streckt sich in den Hieb), sonst halb
            vor = max(0.0, float(matrix(s["rq"])[2, 1]))
            s["rh"] = s["rh"] + (schulter(s, mitte) - ruhe_r) * (0.45 + 0.50 * weich(vor * 1.15))
            s["lh"] = s["lh"] + (schulter(s, L) - ruhe_l) * 0.45
            s["rh"], s["lh"] = frei(s["rh"], schulter(s, R)), frei(s["lh"], schulter(s, L))
            return s
        c = Clip(f"{self.art}_{name}", self.wacht)
        dauer = self.dauer / self.tempo
        zahl = int(round(dauer * RATE * 4))
        c.frames = [(dauer * i / zahl, zustand(dauer * i / zahl)) for i in range(zahl + 1)]
        c.t, c.lead, c.smooth = float(dauer), 0.0, 0.25
        c.cur = c.frames[-1][1].copy()
        c.mark("hit", (treffer if treffer is not None else 0.84 * tau) / self.tempo)
        self.clips.append(c)
        c.takt = self.takt
        if not weiter:
            return self
        # hier geht es weiter
        ende = State.of(koerper)
        ende["rh"], ende["rq"] = f2(max(0.13, ein)), k2(max(0.10, ein))
        ende["chest"], ende["hipr"] = ende["chest"] * 0.76, ende["hipr"] * 0.82
        ende["hip"] = ende["hip"] * 0.88 + np.array([0, 0.45, 0])
        for kanal, m in (("hip", 0.45), ("hipr", 0.35), ("chest", 0.45)):
            ende[kanal] = ende[kanal] + (w[kanal] - ende[kanal]) * m * ein
        self.wo = ende
        return self


# =============================================================================================
# Fassung b: weiche Gelenke
# =============================================================================================

def ruhig(name: str, base: Rig, ticks: float = 80, atem: float = 1.0, last: float = 1.0, waffe: float = 1.0) -> Clip:
    """Stehen: Er atmet, verlagert sein Gewicht, schaut ein wenig umher; Arme und Waffe folgen einen Hauch später."""
    # wer einfach dasteht, hat die Beine gestreckt: Schon ein Siebtel Pixel tiefer knickten die Knie um fast zwanzig Grad ein, und mit Rüstung sah er von der Seite krumm aus (bis Vorschau 22)
    ruht = name.endswith("steht")
    if ruht:
        base = base.but(hip=(base.hip[0], 0.01, base.hip[2]))

    def fn(a):
        s = State.of(base)
        br, spaet = math.sin(2 * a), math.sin(2 * a - 0.8)
        w = math.sin(a + 0.6) * last
        plus(s, hip=(w * 0.55, 0.0 if ruht else 0.14 * abs(w) + 0.06 * br, 0), hipr=(0, w * 1.6, -w * 1.5), chest=(-1.5 * br * atem, -w * 2.6 + 0.8 * math.sin(a * 1 - 0.4), w * 2.0),
             look=(0.9 * br, w * 3.0, 0), rh=(w * 0.32, -0.22 * spaet * atem, 0.35 * math.sin(a - 0.5)), lh=(w * 0.32, -0.22 * spaet * atem, -0.35 * math.sin(a - 0.5)))
        turn(s, "rq", (1, 0, 0.3), math.sin(2 * a - 1.2) * 2.2 * waffe)
        return s
    return schleife(name, ticks, fn)


STAND = Rig(rh=arm(R, 2, 13, 5), lh=arm(L, 2, 13, 5), fr=(-2.2, 0.6, 9, 0, 0), fl=(2.2, -0.6, 7, 0, 0), hip=(0, 0.15, 0))
RUHE_SCHWERT = STAND.but(rh=arm(R, 4, 18, 7), rup=(-0.12, 0.50, -0.86), redge=(0, 0.86, 0.50), hipr=(0, 4, 0), fr=(-2.4, 1.3, 15, 0, 0), fl=(2.2, -0.9, 5, 0, 0))


def fassung_b(steif: bool = False) -> list[Clip]:
    """``steif``: für gerade Beine – sie können die Ferse nicht anziehen, der Fuß bleibt flacher und schwingt nicht so weit nach hinten."""
    f = 0.12 if steif else 1.0
    out = [ruhig("steht", STAND)]
    out.append(gang("schlendert", STAND, 20, 28, 0.56, hub=1.2, ferse=1.4 * f, neig=2.0, federn=0.8, tief=0.45, dreh=6, gegen=5, wiege=0.7, kipp=2.2, zeh=32,
                    arme=pendel(22, 18, 10, 24, 5)))
    out.append(gang("laeuft", STAND, 13.3, 46, 0.42 if steif else 0.36, hub=2.2 * f, ferse=2.9 * f, neig=6.5, federn=1.5, tief=0.7, dreh=8, gegen=8, wiege=0.55, kipp=2.4, flug=0.9, zeh=40,
                    arme=pendel(38, 34, 8, 12, 7) if steif else pendel(38, 24, 26, 50, 8)))
    out.append(gang("rennt", STAND, 12.5, 56, 0.40 if steif else 0.29, hub=3.4 * f, ferse=4.1 * f, neig=13, federn=1.9, tief=0.9, dreh=11, gegen=11, wiege=0.4, kipp=2.6, flug=1.7, zeh=48,
                    arme=pendel(56, 48, 8, 14, 10) if steif else pendel(58, 30, 46, 72, 10)))
    out.append(ruhig("schwert_steht", RUHE_SCHWERT))
    W = Rig(hip=(0, 1.0, 0.2), hipr=(4, 14, 0), chest=(2, 14, 0), look=(0, 0, 0), rh=(-7.6, 4.4, -4.2), rup=(-0.16, -0.90, 0.40), redge=(0, -0.40, -0.92), lh=(5.8, 8.2, -5.6),
            fr=(-2.8, 3.0, 26, 8, 0), fl=(2.5, -3.0, 6, 0, 0))
    out.append(ruhig("schwert_wacht", W, 56, atem=1.1, last=0.7))
    out.append(gang("schwert_laeuft", STAND, 13.3, 46, 0.42 if steif else 0.36, hub=2.2 * f, ferse=2.9 * f, neig=6.5, federn=1.5, tief=0.7, dreh=8, gegen=6, wiege=0.55, kipp=2.4, flug=0.9, zeh=40,
                    arme=mit_schwert(pendel(38, 34, 8, 12, 7) if steif else pendel(38, 24, 26, 50, 8), (-7.8, 9.4, -1.2), (-0.22, 0.34, -0.91), (0, 0.93, 0.35), 1.7, 5.0)))
    out.append(gang("schwert_rennt", STAND, 12.5, 56, 0.40 if steif else 0.29, hub=3.4 * f, ferse=4.1 * f, neig=14, federn=1.9, tief=0.9, dreh=11, gegen=8, wiege=0.4, kipp=2.6, flug=1.7, zeh=48,
                    arme=mit_schwert(pendel(56, 48, 8, 14, 10) if steif else pendel(58, 30, 46, 72, 10), (-9.0, 8.6, 2.6), (-0.34, 0.26, 0.90), (0, 0.96, -0.28), 1.5, 6.0)))
    k = Kette("schwert", W)
    # 1: schräg von rechts oben nach links unten
    k.hieb("1", Rig(hip=(0.5, 1.9, -1.6), hipr=(10, -14, 0), chest=(9, -30, 2), lh=(8.2, 8.2, 2.6), fr=(-2.9, 3.6, 30, 26, 0), fl=(2.7, -4.6, 2, 0, 0)),
           [((-6.4, 2.6, -7.4), (-0.46, -0.78, -0.42)), ((-1.8, 5.0, -9.8), (-0.14, -0.22, -0.97)), ((2.6, 7.4, -7.8), (0.66, 0.28, -0.70)), ((5.4, 9.2, -3.8), (0.86, 0.34, 0.38))],
           zurueck=[((1.6, 7.8, -6.8), (0.62, -0.30, -0.72)), ((-4.6, 5.8, -7.0), (-0.04, -0.88, -0.48))])
    # 2: zurück, von links unten nach rechts oben
    k.hieb("2", Rig(hip=(-0.5, 1.3, -1.8), hipr=(3, 22, 0), chest=(-4, 34, -3), lh=(6.4, 7.6, -5.4), fr=(-2.7, -4.4, 4, 0, 0), fl=(2.8, 3.4, 28, 22, 0)),
           [((2.6, 8.0, -7.8), (0.66, 0.34, -0.66)), ((-2.8, 6.0, -9.8), (0.02, -0.08, -1.0)), ((-7.8, 4.0, -6.4), (-0.74, -0.36, -0.56)), ((-10.0, 3.0, -1.6), (-0.78, -0.50, 0.38))],
           zurueck=[((-9.0, 3.8, -3.2), (-0.52, -0.80, 0.30))])
    # 3: waagrecht von rechts nach links, der ganze Leib geht mit
    k.hieb("3", Rig(hip=(0.6, 2.2, -2.2), hipr=(7, -24, 0), chest=(4, -36, 3), lh=(8.4, 8.4, 2.2), fr=(-3.0, 3.8, 34, 30, 0), fl=(2.9, -5.0, 0, 0, 0)),
           [((-8.2, 4.2, -6.4), (-0.82, -0.12, -0.56)), ((-2.2, 5.2, -10.0), (-0.10, 0.02, -1.0)), ((3.4, 5.8, -8.0), (0.80, 0.04, -0.60)), ((6.6, 6.2, -3.2), (0.88, -0.04, 0.46))],
           zurueck=[((2.4, 5.8, -7.0), (0.60, -0.52, -0.62)), ((-4.4, 4.8, -7.2), (-0.04, -0.90, -0.42))])
    # 4: über den Kopf, gerade herunter
    k.hieb("4", Rig(hip=(0.0, 3.0, -2.6), hipr=(20, -6, 0), chest=(16, -10, 0), lh=(8.2, 9.0, 2.4), fr=(-2.9, 3.9, 22, 34, 0), fl=(2.8, -5.2, 2, 0, 0)),
           [((2.8, 0.6, -4.6), (0.52, -0.60, 0.60)), ((-3.6, -3.4, -1.6), (-0.06, -0.62, 0.78)), ((-4.6, -1.0, -7.2), (-0.04, -0.94, -0.34)), ((-3.2, 4.6, -10.6), (-0.02, -0.12, -0.99)),
            ((-2.4, 10.2, -7.6), (0.02, 0.60, -0.80))], tau=3.7, treffer=3.6, zurueck=[((-4.4, 8.0, -7.6), (0.0, -0.20, -0.98)), ((-6.2, 5.6, -6.2), (-0.10, -0.86, -0.42))])
    # 5: einmal um sich selbst, von links nach rechts
    k.hieb("5", Rig(hip=(-0.6, 2.2, -2.0), hipr=(6, 20, 0), chest=(0, 30, -2), lh=(6.8, 7.4, -4.6), **dict(fr=(-2.8, -4.2, 4, 0, 0), fl=(2.9, 3.4, 30, 22, 0))),
           [((2.8, 8.4, -6.8), (0.72, 0.24, -0.65)), ((-2.6, 5.8, -9.8), (0.0, 0.0, -1)), ((-7.8, 4.6, -6.6), (-0.80, -0.10, -0.59)), ((-9.8, 4.0, -2.0), (-0.82, -0.26, 0.50))], tau=3.9, wirbel=-360.0, treffer=3.4,
           zurueck=[((-9.0, 4.0, -3.4), (-0.50, -0.78, 0.38))])
    out += k.clips
    return out


# =============================================================================================
# Fassung c: Actionspiel
# =============================================================================================

def fassung_c() -> list[Clip]:
    out = [ruhig("steht", STAND.but(hip=(0, 0.5, 0), fr=(-2.6, 1.4, 16, 0, 0), fl=(2.5, -1.4, 8, 0, 0), rh=arm(R, 2, 24, 9), lh=arm(L, 6, 28, 9)), atem=1.4)]
    out.append(gang("schlendert", STAND, 20, 28, 0.56, hub=1.4, ferse=1.8, neig=3.0, federn=1.1, tief=0.6, dreh=9, gegen=9, wiege=0.9, kipp=3.2, zeh=36,
                    arme=pendel(30, 24, 16, 32, 8)))
    out.append(gang("laeuft", STAND, 13.3, 46, 0.34, hub=3.0, ferse=3.1, neig=11, federn=2.1, tief=1.0, dreh=12, gegen=13, wiege=0.6, kipp=3.4, flug=1.3, zeh=46,
                    arme=pendel(52, 30, 36, 62, 12)))
    out.append(gang("rennt", STAND, 13.4, 60, 0.26, hub=4.4, ferse=4.1, neig=23, federn=2.4, tief=1.7, dreh=15, gegen=17, wiege=0.4, kipp=3.6, flug=2.4, zeh=56,
                    arme=pendel(58, 32, 48, 74, 13)))
    out.append(ruhig("schwert_steht", RUHE_SCHWERT.but(hip=(0, 0.5, 0), fr=(-2.7, 1.9, 20, 0, 0), fl=(2.5, -1.6, 6, 0, 0)), atem=1.4))
    W = Rig(hip=(0, 2.3, 0.5), hipr=(9, 22, 0), chest=(7, 24, 0), rh=(-8.6, 3.0, -2.2), rup=(-0.34, -0.74, 0.58), redge=(-0.3, -0.5, -0.8), lh=(4.6, 7.0, -7.6),
            fr=(-3.4, 4.2, 34, 14, 0), fl=(3.0, -4.2, 6, 0, 0))
    out.append(ruhig("schwert_wacht", W, 50, atem=1.6, last=0.9))
    out.append(gang("schwert_laeuft", STAND, 13.3, 46, 0.34, hub=3.0, ferse=3.1, neig=11, federn=2.1, tief=1.0, dreh=12, gegen=10, wiege=0.6, kipp=3.4, flug=1.3, zeh=46,
                    arme=mit_schwert(pendel(52, 30, 36, 62, 12), (-8.6, 9.0, 0.6), (-0.40, 0.30, -0.86), (0, 0.94, 0.33), 2.2, 7.0)))
    out.append(gang("schwert_rennt", STAND, 13.4, 60, 0.26, hub=4.4, ferse=4.1, neig=24, federn=2.4, tief=1.7, dreh=15, gegen=12, wiege=0.4, kipp=3.6, flug=2.4, zeh=56,
                    arme=mit_schwert(pendel(58, 32, 48, 74, 13), (-10.0, 7.6, 3.4), (-0.46, 0.16, 0.87), (0, 0.98, -0.18), 1.8, 7.0)))
    k = Kette("schwert", W, feder=0.8)
    k.hieb("1", Rig(hip=(0.8, 3.4, -3.6), hipr=(17, -24, 0), chest=(14, -40, 5), lh=(9.0, 7.2, 3.6), fr=(-3.6, 5.8, 36, 44, 0), fl=(3.0, -7.0, 0, 0, 0)),
           [((-7.6, 0.4, -6.6), (-0.66, -0.74, -0.10)), ((-2.0, 4.8, -10.6), (-0.16, -0.22, -0.96)), ((3.4, 8.2, -8.0), (0.70, 0.34, -0.62)), ((6.4, 9.6, -2.6), (0.76, 0.30, 0.58))],
           zurueck=[((1.6, 7.8, -6.8), (0.62, -0.30, -0.72)), ((-5.4, 4.8, -6.6), (-0.10, -0.88, -0.46))], schritt=(0.0, 0.5))
    k.hieb("2", Rig(hip=(-0.8, 2.2, -3.4), hipr=(2, 34, 0), chest=(-10, 46, -6), lh=(6.8, 8.6, -4.0), fr=(-3.0, -6.6, 2, 0, 0), fl=(3.2, 5.2, 34, 38, 0)),
           [((3.4, 8.8, -7.8), (0.66, 0.42, -0.62)), ((-2.8, 5.8, -10.6), (0.0, -0.12, -0.99)), ((-8.6, 2.0, -6.0), (-0.72, -0.56, -0.40)), ((-10.4, -0.4, 0.6), (-0.60, -0.62, 0.50))],
           zurueck=[((-9.6, 2.0, -1.4), (-0.46, -0.80, 0.38))], schritt=(0.0, 0.5))
    k.hieb("3", Rig(hip=(0.8, 3.6, -3.6), hipr=(12, -28, 0), chest=(8, -40, 5), lh=(9.4, 7.0, 2.6), fr=(-3.8, 5.6, 38, 44, 0), fl=(3.2, -6.8, 0, 0, 0)),
           [((-9.2, 3.8, -5.6), (-0.86, -0.10, -0.50)), ((-2.6, 5.4, -10.8), (-0.12, 0.04, -0.99)), ((3.6, 6.4, -8.4), (0.80, 0.08, -0.60)), ((7.2, 6.8, -2.6), (0.84, 0.02, 0.54))], tau=3.7, wirbel=360.0, luft=2.6,
           treffer=2.0, zurueck=[((2.4, 5.8, -7.0), (0.60, -0.52, -0.62)), ((-5.4, 4.2, -6.8), (-0.10, -0.90, -0.42))])
    k.hieb("4", Rig(hip=(0.0, 5.0, -4.0), hipr=(32, -8, 0), chest=(22, -12, 0), lh=(9.0, 7.6, 3.4), fr=(-3.4, 5.2, 24, 52, 0), fl=(3.2, -6.6, 4, 0, 0)),
           [((3.0, -0.6, -4.0), (0.50, -0.56, 0.66)), ((-3.8, -5.6, 0.4), (-0.06, -0.30, 0.95)), ((-5.0, -2.8, -6.6), (-0.04, -0.98, -0.18)), ((-3.4, 4.6, -11.0), (-0.02, -0.10, -0.99)),
            ((-2.4, 12.0, -8.6), (0.02, 0.50, -0.86))], tau=4.1, treffer=4.1, luft=9.0, zurueck=[((-4.4, 8.0, -7.6), (0.0, -0.20, -0.98)), ((-7.2, 4.6, -5.4), (-0.16, -0.88, -0.36))])
    out += k.clips
    return out


# =============================================================================================
# Fassung a: gerade Glieder
# =============================================================================================

def gerade(pose: dict, hebung: float | None = None) -> dict:
    """Dieselbe Haltung mit geraden Armen, Beinen und geradem Leib: Jedes Glied zeigt dorthin, wo Hand und Fuß wären; die Waffe behält ihre Lage im Raum."""
    w = pose["_world"]
    neu = dict(pose)
    ich = np.eye(3)
    brust = w["chest"][0]
    # der Leib als Ganzes: halb Hüfte, halb Brust
    leib = matrix(qslerp(np.asarray(quat(w["hips"][0])), np.asarray(quat(brust)), 0.62))
    off = np.zeros(3) if pose["hips"][1] is None else np.asarray(pose["hips"][1], float)
    lage = {}

    def richte(von, nach, haupt):
        """Die Drehung, die ``haupt`` so wenig wie möglich ändert und nach unten (y) von ``von`` nach ``nach`` zeigt."""
        y = nach - von
        y = y / np.linalg.norm(y)
        z = haupt[:, 2] - y * float(haupt[:, 2] @ y)
        if np.linalg.norm(z) < 1e-3:
            z = haupt[:, 0] - y * float(haupt[:, 0] @ y)
        z = z / np.linalg.norm(z)
        return np.stack([np.cross(y, z), y, z], axis=1)
    hp = np.array([0.0, HIP_Y, 0.0]) + off
    fuesse, tiefst = {}, []
    for s in "rl":
        sx = -1 if s == "r" else 1
        huefte = hp + leib @ np.array([PIVOTS[f"thigh_{s}"][1][0], 0, 0])
        r, p = w[f"foot_{s}"]
        ziel = p + r @ np.array([0, 1.2, -0.4])                                  # die Sohle
        t = richte(huefte, ziel, w[f"thigh_{s}"][0])
        fuesse[s] = t
        tiefst.append(huefte[1] + (t @ np.array([0, 12.0, 0]))[1])
        del sx
    runter = max(tiefst) - GROUND                                                 # so weit steckte der tiefere Fuß im Boden
    neu["_runter"] = runter
    h = runter if hebung is None else hebung
    off = off - np.array([0, h, 0])
    neu["hips"] = (leib, off)
    neu["chest"] = (ich, None)
    for s in "rl":
        neu[f"thigh_{s}"] = (leib.T @ fuesse[s], None)
        neu[f"shin_{s}"] = neu[f"foot_{s}"] = (ich, None)
        sx = -1 if s == "r" else 1
        schulter_alt = w["chest"][1] + brust @ (np.array(PIVOTS[f"arm_{s}"][1]))
        hand = w[f"weapon_{s}"][1]
        a = richte(schulter_alt, hand, w[f"arm_{s}"][0])
        neu[f"arm_{s}"] = (leib.T @ a, None)
        neu[f"forearm_{s}"] = (ich, None)
        neu[f"weapon_{s}"] = (a.T @ w[f"weapon_{s}"][0], None)
    for k in ("head", "jaw"):
        pass
    neu["head"] = (leib.T @ w["head"][0], None)
    neu["robe"] = (pose["robe"][0], pose["robe"][1])
    return neu


class Gerade:
    """Eine Bewegung der Fassung b, gerade gemacht (``poses()`` wie bei :class:`Clip`)."""

    def __init__(self, c: Clip):
        self.name, self.t, self.loop, self.marks = c.name, c.t, c.loop, c.marks
        if hasattr(c, "stride"):
            self.stride = c.stride
        roh = c.poses()
        erst = [gerade(p) for p in roh]
        r = np.array([p["_runter"] for p in erst])
        # der Leib hebt sich weich mit dem stehenden Bein, halb so stark, wie es ein steifes Bein verlangte
        n = len(r)
        ker = np.exp(-0.5 * (np.arange(-6, 7) / 1.6) ** 2)
        ker /= ker.sum()
        pad = np.concatenate([r[-6:], r, r[:6]]) if c.loop else np.concatenate([np.repeat(r[:1], 6), r, np.repeat(r[-1:], 6)])
        weich_ = np.convolve(pad, ker, "valid")[:n]
        h = weich_ * 0.75 + float(np.max(weich_)) * 0.25 if c.loop else weich_
        self._poses = [gerade(p, float(v)) for p, v in zip(roh, h)]

    def poses(self):
        out = []
        for p in self._poses:
            p = {k: v for k, v in p.items() if not k.startswith("_")}
            out.append(p)
        return out


def fassung_a() -> list:
    return [Gerade(c) for c in fassung_b(steif=True)]


FASSUNGEN = {"a": fassung_a, "b": fassung_b, "c": fassung_c}
