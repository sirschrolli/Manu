"""
Fließende Bewegungen (seit 31.12., 18 Uhr): die Rechnung hinter allen Gängen und Hieben des Spielers.

Ein Hieb ist eine Kette von Stationen, durch die Hände, Klinge und Leib **ohne Halt** laufen: weiche Kurven, gleichmäßig nach dem Weg der Waffenspitze. Hüfte, Brust,
Arm und Klinge haben jede ihr eigenes Tempo (:data:`FOLGE`), so zieht eins das nächste mit. Wo ein Hieb endet, beginnt der nächste; dazwischen klingt die Bewegung aus
und geht erst dann in die Deckung zurück. Die Stationen kommen aus den alten Beschreibungen (clips.py, mehr.py, neu.py) – dort steht, was ein Hieb tut, hier, wie er fließt.
"""
from __future__ import annotations

import math

import numpy as np

from .moves import RATE, Clip, State, _spline, frame, matrix, qslerp, quat, rot
from .rig import Rig
from .stil import FOLGE, stoss, weich

#: Kanäle, die nicht über Kurven laufen
SONDER = ("fr", "fl", "adv", "spin", "air", "free")


def spitze(s: State, lang: float = 13.0) -> np.ndarray:
    """Wo die Spitze der rechten Waffe ist."""
    return s["rh"] - matrix(s["rq"])[:, 1] * lang


def mische(a: State, b: State, k: float) -> State:
    out = State()
    for c in a:
        out[c] = qslerp(a[c], b[c], k) if c in ("rq", "lq") else a[c] + (b[c] - a[c]) * k
    return out


class Fluss:
    """Eine Folge von Hieben mit einer Waffe. ``takt``: so viele Ticks liegen zwischen zwei Hieben, für die sie gezeichnet ist."""

    def __init__(self, art: str, wacht: State, takt: float = 12.5, tau: float | None = None, lang: float = 13.0, zweischneidig: bool = True, feder: float = 0.0):
        self.art, self.wacht, self.takt, self.lang, self.zwei, self.feder = art, wacht, takt, lang, zweischneidig, feder
        self.tau = tau if tau is not None else 3.1 * (takt / 12.5) ** 0.55
        self.wo = wacht.copy()
        self.clips: list[Clip] = []

    def zeit(self, t: float, treffer: float) -> float:
        """Der Treffer federt: Kurz nach dem Aufprall geht es für einen Augenblick langsamer."""
        k, t0, lang = self.feder, treffer, 1.3
        if k <= 0 or t < t0:
            return t
        if t < t0 + lang:
            u = (t - t0) / lang
            return t0 + lang * (u * (1 - k) + k * u ** 3 * 0.35)
        return t - lang * k * 0.65 * math.exp(-(t - t0 - lang) / 2.2)

    def hieb(self, name: str, stationen: list, *, tau: float | None = None, luft: float = 0.0, wirbel: float = 0.0, ueber: float = 0.05, zurueck: list | None = None,
             start: State | None = None, halten: float | None = None, dauer: float | None = None, schritt: float = 0.62, treffer: float | None = None) -> "Fluss":
        """``stationen``: Haltungen (State), durch die er läuft; die letzte ist das Ende. ``zurueck``: Stationen auf dem Weg in die Deckung."""
        a = (start if start is not None else self.wo).copy()
        w, tau = self.wacht, tau or self.tau
        zug = tau / 2.6
        halten = halten if halten is not None else self.takt * 0.92
        dauer = dauer if dauer is not None else halten + 6.0 + self.takt * 0.36
        b = stationen[-1]

        def strecke(orte: list, ziel=None):
            """Weiche Kurven durch diese Haltungen: Kanal → Funktion von 0…1 (gleichmäßig nach dem Weg der Spitze und der Faust)."""
            sp = np.array([spitze(s, self.lang) for s in orte])
            hd = np.array([s["rh"] for s in orte])
            lk = np.array([s["lh"] for s in orte])
            d = np.maximum(0.35, np.linalg.norm(np.diff(sp, axis=0), axis=1) + 0.6 * np.linalg.norm(np.diff(hd, axis=0), axis=1) + 0.25 * np.linalg.norm(np.diff(lk, axis=0), axis=1))
            t = np.concatenate([[0.0], np.cumsum(d)]) / d.sum()
            kurven = {}
            for c in orte[0]:
                if c in SONDER or c in ("rq", "lq"):
                    continue
                kurven[c] = _spline(t, np.array([s[c] for s in orte]))
            for c in ("rq", "lq"):
                kurven[c] = _klinge(t, [s[c] for s in orte], ziel[c] if ziel is not None else None, self.zwei and c == "rq")
            return kurven, t
        hin, wege = strecke([a, *stationen])
        ende = State()
        for c in a:
            ende[c] = (hin[c](1.0) if c in hin else b[c]).copy()
        her, _ = strecke([ende, *(zurueck or []), w], w)
        # wann die Spitze am weitesten vorn ist
        vorn = min(range(5, 96), key=lambda i: float((hin["rh"](i / 100) - matrix(hin["rq"](i / 100))[:, 1] * self.lang)[2])) / 100
        t_hit = treffer if treffer is not None else tau * math.sqrt(-math.log(max(1e-3, 1 - vorn)))
        NACH = 0.12

        def zustand(t0):
            t = self.zeit(t0, t_hit)
            s = State()
            for c in a:
                if c in SONDER:
                    continue
                k = stoss(t, FOLGE.get(c, 2.6) * zug) if c not in ("rh", "rq", "lgrip", "lhold") else stoss(t, tau if c != "rq" else tau * 1.07)
                s[c] = hin[c](k)
            welle = ueber * math.exp(-((t - 5.4 * zug) / 1.9) ** 2)
            if welle > 1e-3:
                s["rh"] = s["rh"] + (hin["rh"](1.0) - hin["rh"](0.93)) * welle * 14 * 0.6
                s["rq"] = quat(matrix(hin["rq"](1.0)) @ matrix(hin["rq"](1.0 - welle)).T @ matrix(s["rq"]))
            f = min(1.0, max(0.0, t / (5.5 * zug) / schritt))
            fuesse(s, a, b, f, weich(f), 0.7, 2.4)
            s["free"] = a["free"] + (b["free"] - a["free"]) * weich(f)
            sprung = luft * max(0.0, math.sin(math.pi * min(1.0, max(0.0, (t + 0.6) / (3.8 * zug))))) if luft else 0.0
            s["adv"], s["spin"], s["air"] = np.zeros(1), np.array([wirbel * stoss(t, tau * 0.96)]), np.array([sprung])
            # ausklingen: Er sinkt nach und atmet, die Schultern federn zurück; dann geht er in die Deckung
            von = 1.75 * tau
            nach = weich((t - von) / max(3.0, halten - von))
            u = weich((t - halten) / (dauer - halten))
            e = NACH * nach + (1 - NACH) * u
            if e > 0:
                for c in a:
                    if c in SONDER:
                        continue
                    if c in ("rq", "lq"):
                        s[c] = qslerp(s[c], her[c](e), min(1.0, nach * 1.0))
                    elif c in ("rh", "lh", "lgrip", "lhold"):
                        s[c] = s[c] + (her[c](e) - s[c]) * min(1.0, nach)
                    else:
                        s[c] = s[c] + (w[c] - s[c]) * (0.20 * nach + 0.80 * u)
                atem = nach * (1 - u) * math.sin((t - von) * 0.5)
                s["hip"] = s["hip"] + np.array([0, 0.40 * nach * (1 - u) + 0.12 * atem, 0])
                s["chest"] = s["chest"] + np.array([-1.6 * atem, 0, 0])
                s["rh"] = s["rh"] + np.array([0, 0.22 * atem, 0])
                s["rq"] = quat(rot((1, 0, 0), 2.2 * atem) @ matrix(s["rq"]))
            v = min(1.0, max(0.0, (t - halten) / (dauer - halten) * 1.18))
            if v > 0:
                fuesse(s, b, w, v, weich(v), 0.6, 1.8)
                s["free"] = b["free"] + (w["free"] - b["free"]) * weich(v)
            return s

        def fuesse(s, x, y, f, e, hub, most):
            for fuss in ("fr", "fl"):
                v = x[fuss] + (y[fuss] - x[fuss]) * e
                weit = math.hypot(y[fuss][0] - x[fuss][0], y[fuss][1] - x[fuss][1])
                if weit > 0.6:
                    v[4] += math.sin(math.pi * f) ** 2 * min(most, hub + weit * 0.2)
                    v[3] += math.sin(math.pi * min(1.0, f * 1.4)) * 14 * min(1.0, weit / 3)
                s[fuss] = v
        c = Clip(f"{self.art}_{name}", self.wacht.rig())
        zahl = int(round(dauer * RATE * 4))
        c.frames = [(dauer * i / zahl, zustand(dauer * i / zahl)) for i in range(zahl + 1)]
        c.t, c.lead, c.smooth = float(dauer), 0.0, 0.25
        c.cur = c.frames[-1][1].copy()
        c.takt = self.takt
        c.mark("hit", t_hit)
        self.clips.append(c)
        # hier geht es weiter
        self.wo = zustand(halten)
        for k in ("adv", "spin", "air"):
            self.wo[k] = np.zeros(1)
        return self


def _klinge(t: np.ndarray, q: list, ziel, zweischneidig: bool):
    """Lage einer Waffe auf dem Weg durch diese Lagen: wohin sie zeigt als weiche Kurve, die Schneide voran (ohne dass sie sich im Griff umdreht)."""
    m = [matrix(x) for x in q]
    fu = _spline(t, np.array([-x[:, 1] for x in m]))

    def auf(k):
        v = fu(k)
        n = np.linalg.norm(v)
        return v / n if n > 1e-3 else -m[-1][:, 1]
    proben, kante = [], -m[0][:, 2]
    n = 72
    for i in range(n + 1):
        k = i / n
        u = auf(k)
        # die Kanten der Stationen, dazwischen gemischt
        j = int(min(len(t) - 2, max(0, np.searchsorted(t, k, "right") - 1)))
        f = weich((k - t[j]) / max(1e-6, t[j + 1] - t[j]))
        ka, kb = -m[j][:, 2], -m[j + 1][:, 2]
        if zweischneidig:                                                          # beide Schneiden gelten: die nähere
            ka = ka if ka @ kante >= 0 else -ka
            kb = kb if kb @ ka >= 0 else -kb
        w = ka * (1 - f) + kb * f
        w = w - u * float(w @ u)
        if np.linalg.norm(w) < 0.15:
            w = kante - u * float(kante @ u)
        kante = w / max(1e-6, np.linalg.norm(w))
        proben.append(np.asarray(quat(frame(u, kante))))
    p = np.array(proben)
    for i in range(1, n + 1):
        if p[i] @ p[i - 1] < 0:
            p[i] = -p[i]
    # glätten: keine Ecke, auch nicht in der Drehung um den eigenen Schaft
    ker = np.array([1, 4, 7, 4, 1], float)
    ker /= ker.sum()
    for _ in range(2):
        pad = np.concatenate([np.repeat(p[:1], 2, 0), p, np.repeat(p[-1:], 2, 0)])
        g = np.stack([np.convolve(pad[:, j], ker, "valid") for j in range(4)], axis=1)
        g[0], g[-1] = p[0], p[-1]
        p = g / np.linalg.norm(g, axis=1, keepdims=True)
    q0, q1 = np.asarray(q[0]), np.asarray(q[-1] if ziel is None else ziel)

    def lage(k):
        x = min(1.0, max(0.0, k)) * n
        i = min(n - 1, int(x))
        out = qslerp(p[i], p[i + 1], x - i)
        if k < 0.12:
            out = qslerp(q0, out, weich(k / 0.12))
        if ziel is not None:
            out = qslerp(out, q1, weich((k - 0.6) / 0.4))
        return out
    return lage


# =============================================================================================
# Aus den alten Beschreibungen
# =============================================================================================

class Alt:
    """Eine alte Bewegung mit ihren Abschnitten: ausholen, schlagen, ausklingen, zurück."""

    def __init__(self, c: Clip):
        self.c, self.t = c, np.array([f[0] for f in c.frames])

    def bei(self, t: float) -> State:
        """Die Haltung zur Zeit ``t``, die Füße bezogen auf ihn selbst."""
        i = int(min(len(self.t) - 1, max(0, np.searchsorted(self.t, t - 1e-6))))
        s = self.c.frames[i][1].copy()
        for f in ("fr", "fl"):
            s[f][1] += s["adv"][0]
            s[f][4] = max(0.0, s[f][4]) if self.c.t - t < 0.1 or True else s[f][4]
        s["adv"], s["spin"], s["air"] = np.zeros(1), np.zeros(1), np.zeros(1)
        return s

    @property
    def teile(self):
        return self.c.teile

    def ausgeholt(self) -> float:
        return self.teile[0][1]

    def ende(self) -> float:
        return self.teile[-1][0]

    def stationen(self, zahl: int = 5, mit_ausholen: bool = True, von: float | None = None, bis: float | None = None, lang: float = 13.0) -> list[State]:
        """``zahl`` Haltungen auf dem Weg vom Ausholen bis zum Ende, gleichmäßig nach dem Weg der Spitze."""
        t0, t1 = self.ausgeholt() if von is None else von, self.ende() if bis is None else bis
        fein = np.linspace(t0, t1, 60)
        s = [self.bei(t) for t in fein]
        p = np.array([spitze(x, lang) for x in s])
        h = np.array([x["rh"] for x in s])
        d = np.concatenate([[0.0], np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1) + 0.6 * np.linalg.norm(np.diff(h, axis=0), axis=1) + 1e-4)])
        d /= d[-1]
        out = []
        for i in range(zahl):
            k = i / (zahl - 1)
            out.append(s[int(np.argmin(np.abs(d - k)))])
        return out if mit_ausholen else out[1:]


def merke_abschnitte() -> None:
    """Jede Bewegung merkt sich, wann ihre Abschnitte beginnen und enden."""
    if getattr(Clip, "_merkt", False):
        return
    alt = Clip._add

    def _add(self, ticks, fn):
        t0 = self.t
        out = alt(self, ticks, fn)
        self.__dict__.setdefault("teile", []).append((t0, self.t))
        return out
    Clip._add, Clip._merkt = _add, True
