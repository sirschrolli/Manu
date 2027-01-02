"""
Bewegungen der Herrscher (seit 2.0): eine kleine Sprache, in der man sie beschreibt, und die Rechnung, die daraus für jedes Bild die
Lage aller Knochen macht.

Eine Bewegung (:class:`Clip`) ist eine Folge von Abschnitten: hingehen zu einer Haltung (``to``), dort kurz verharren (``hold``), die
Waffe in einem Bogen schwingen (``swing``: Waffe und Hände drehen sich um eine Achse, wie es ein Körper tut) oder um sich selbst
wirbeln (``spin``). Dabei führt die Hüfte, der Rumpf folgt, die Waffe kommt zuletzt – wie bei einem echten Hieb. Füße, die ihren Platz
wechseln, machen einen Schritt; alle anderen bleiben stehen, wo sie sind, auch wenn der Kämpfer vorwärts drängt (``go``).

Zeiten in Ticks (20 je Sekunde), gerechnet wird mit zwei Bildern je Tick.
"""
from __future__ import annotations

import math
from dataclasses import fields

import numpy as np

from ..stage import euler
from .rig import CHANNELS, DRIVEN, MOVED, Rig, frame, matrix, quat, solve

RATE = 2                                     # Bilder je Tick


# =============================================================================================
# Verläufe
# =============================================================================================

def _strike(u: float) -> float:
    """Ein Hieb: aus der Ruhe explosiv, am schnellsten kurz nach der Hälfte, mit Schwung auslaufend."""
    a, b = u ** 1.9, (1 - u) ** 1.55
    return a / (a + b * 0.8) if u < 1 else 1.0


EASE = {
    "lin": lambda u: u,
    "io": lambda u: u * u * (3 - 2 * u),
    "io2": lambda u: u * u * u * (u * (u * 6 - 15) + 10),
    "in": lambda u: u ** 2.2,
    "out": lambda u: 1 - (1 - u) ** 2.2,
    "snap": lambda u: 1 - (1 - u) ** 3.4,
    "strike": _strike,
    "back": lambda u: 1 + 2.0 * (u - 1) ** 3 + 1.0 * (u - 1) ** 2,
}


def rot(axis, deg: float) -> np.ndarray:
    """Drehung um eine Achse (rechtshändig, Grad)."""
    x, y, z = np.asarray(axis, dtype=float) / np.linalg.norm(axis)
    a = math.radians(deg)
    c, s, k = math.cos(a), math.sin(a), 1 - math.cos(a)
    return np.array([[c + x * x * k, x * y * k - z * s, x * z * k + y * s],
                     [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
                     [z * x * k - y * s, z * y * k + x * s, c + z * z * k]])


def qslerp(a, b, t):
    if a @ b < 0:
        b = -b
    c = min(1.0, float(a @ b))
    if c > 0.9995:
        q = a + (b - a) * t
    else:
        th = math.acos(c)
        q = (a * math.sin((1 - t) * th) + b * math.sin(t * th)) / math.sin(th)
    return q / np.linalg.norm(q)


def _spline(t: np.ndarray, v: np.ndarray):
    """Weiche Kurve durch die Punkte v zu den Zeiten t (Hermite, Tangenten nach den Nachbarn)."""
    n = len(t)
    d = np.zeros_like(v)
    for i in range(n):
        if 0 < i < n - 1:
            h0, h1 = t[i] - t[i - 1], t[i + 1] - t[i]
            d[i] = ((v[i] - v[i - 1]) / h0 * h1 + (v[i + 1] - v[i]) / h1 * h0) / (h0 + h1)
    if n > 2:
        d[0] = 1.5 * (v[1] - v[0]) / (t[1] - t[0]) - 0.5 * d[1]
        d[-1] = 1.5 * (v[-1] - v[-2]) / (t[-1] - t[-2]) - 0.5 * d[-2]
    else:
        d[0] = d[1] = (v[1] - v[0]) / (t[1] - t[0])

    def at(x: float) -> np.ndarray:
        i = int(min(n - 2, max(0, np.searchsorted(t, x, "right") - 1)))
        h = t[i + 1] - t[i]
        u = min(1.0, max(0.0, (x - t[i]) / h))
        return ((1 + 2 * u) * (1 - u) ** 2 * v[i] + u * (1 - u) ** 2 * h * d[i] + u * u * (3 - 2 * u) * v[i + 1] + u * u * (u - 1) * h * d[i + 1])
    return at


#: Körper führt, Waffe folgt (Ticks Vorsprung vor der Waffe)
LEAD = {"hip": 0.9, "hipr": 1.1, "belly": 0.8, "chest": 0.6, "look": 0.4}
PLAIN = tuple(CHANNELS)


class State(dict):
    """Eine Haltung als Zahlen: alle Kanäle, dazu die Lage der Waffen als Quaternion, der Weg (adv) und die Drehung (spin)."""

    @staticmethod
    def of(r: Rig, adv: float = 0.0, spin: float = 0.0) -> "State":
        s = State()
        for k in PLAIN:
            s[k] = np.atleast_1d(np.asarray(getattr(r, k), dtype=float)).copy()
        s["rq"], s["lq"] = quat(frame(r.rup, r.redge)), quat(frame(r.lup, r.ledge))
        s["adv"], s["spin"], s["air"] = np.array([adv]), np.array([spin]), np.array([0.0])
        return s

    def copy(self):
        s = State()
        for k, v in self.items():
            s[k] = v.copy()
        return s

    def rig(self) -> Rig:
        kw = {}
        for f in fields(Rig):
            if f.name in CHANNELS:
                v = self[f.name]
                kw[f.name] = float(v[0]) if CHANNELS[f.name] == 1 else tuple(v)
        r, l = matrix(self["rq"]), matrix(self["lq"])
        kw["rup"], kw["redge"] = tuple(-r[:, 1]), tuple(-r[:, 2])
        kw["lup"], kw["ledge"] = tuple(-l[:, 1]), tuple(-l[:, 2])
        return Rig(**kw)


def mixed(a: State, b: State, e: float, feet: float, lift: float) -> State:
    out = State()
    for k in a:
        if k in ("rq", "lq"):
            out[k] = qslerp(a[k], b[k], e)
        elif k in ("fr", "fl"):
            v = a[k] + (b[k] - a[k]) * feet
            d = math.hypot(b[k][0] - a[k][0], b[k][1] - a[k][1])
            if d > 0.4:                                                          # ein Schritt: der Fuß hebt sich
                v[4] += math.sin(math.pi * feet) * min(lift, 0.8 + d * 0.22)
                v[3] += math.sin(math.pi * min(1.0, feet * 1.5)) * 18 * (1 if b[k][1] < a[k][1] else -0.4)
            out[k] = v
        else:
            out[k] = a[k] + (b[k] - a[k]) * e
    return out


class Clip:
    def __init__(self, name: str, start: Rig, bar: bool = False, loop: bool = False, lift: float = 2.4):
        self.name, self.bar, self.loop, self.lift = name, bar, loop, lift
        self.t = 0.0
        self.marks: dict[str, list[float]] = {}
        self.cur = State.of(start)
        self.frames: list[tuple[float, State]] = [(0.0, self.cur.copy())]
        self.hide: list[tuple[float, float, str]] = []
        self.smooth = 0.9
        self.lead = 1.0

    # ------------------------------------------------------------------ Bausteine
    def _add(self, ticks: float, fn):
        n = max(1, int(round(ticks * RATE * 4)))                                  # fein vorrechnen, später abtasten
        for i in range(1, n + 1):
            u = i / n
            self.frames.append((self.t + ticks * u, fn(u)))
        self.t += ticks
        self.cur = self.frames[-1][1].copy()
        return self

    def to(self, ticks: float, r: Rig, ease: str = "io", go: float = 0.0, step: tuple = (0.0, 1.0), air: float = 0.0):
        """Zur Haltung ``r``. ``go``: so viele Einheiten geht der ganze Kämpfer dabei vorwärts (Füße bleiben, wo sie stehen,
        außer ``r`` setzt sie neu – dann bezogen auf seine neue Mitte). ``step``: in welchem Teil der Zeit der Fuß geht."""
        a = self.cur
        b = State.of(r)
        b["adv"], b["spin"] = a["adv"] + go, a["spin"].copy()
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]                                                # Bühne: vorn ist −z
        e = EASE[ease]

        def fn(u):
            f = min(1.0, max(0.0, (u - step[0]) / max(1e-6, step[1] - step[0])))
            s = mixed(a, b, e(u), EASE["io"](f), self.lift)
            s["air"] = a["air"] * (1 - u) + 4 * air * u * (1 - u)
            return s
        return self._add(ticks, fn)

    def hold(self, ticks: float, r: Rig | None = None):
        """Verharren (mit ``r`` ganz langsam weiter dorthin)."""
        return self.to(ticks, r if r is not None else self._here(), "lin")

    def _here(self) -> Rig:
        r = self.cur.rig()
        adv = self.cur["adv"][0]
        fr, fl = list(r.fr), list(r.fl)
        fr[1] += adv
        fl[1] += adv
        return r.but(fr=tuple(fr), fl=tuple(fl))

    def swing(self, ticks: float, deg: float, axis=(0, 1, 0), body: Rig | None = None, center=(0.0, 0.0, 0.0), ease: str = "strike",
              go: float = 0.0, reach: float = 0.0, both: bool = False, shift=(0, 0, 0), roll: float = 0.0, step=(0.0, 0.8), air: float = 0.0):
        """Die rechte Waffe (``both``: auch die linke) dreht sich um ``axis`` durch ``center`` (Einheiten im Raum des Kämpfers).
        ``body``: Zielhaltung für alles außer den Waffen; ``reach``: der Griff geht in der Mitte des Bogens so weit nach außen;
        ``shift``: der ganze Bogen wandert; ``roll``: die Waffe dreht sich dabei zusätzlich um ihren Schaft."""
        a = self.cur
        b = State.of(body if body is not None else self._here())
        b["adv"], b["spin"] = a["adv"] + go, a["spin"].copy()
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]
        e, c = EASE[ease], np.asarray(center, dtype=float)
        ra, la = matrix(a["rq"]), matrix(a["lq"])
        sh = np.asarray(shift, dtype=float)

        def fn(u):
            k = e(u)
            f = min(1.0, max(0.0, (u - step[0]) / max(1e-6, step[1] - step[0])))
            s = mixed(a, b, k, EASE["io"](f), self.lift)
            m = rot(axis, deg * k)
            out = 1.0 + reach * math.sin(math.pi * k)
            s["rh"] = c + m @ (a["rh"] - c) * out + sh * k
            s["rq"] = quat(m @ ra @ rot((0, 1, 0), roll * k))
            if both:
                s["lh"] = c + m @ (a["lh"] - c) * out + sh * k
                s["lq"] = quat(m @ la)
            s["air"] = np.array([4 * air * u * (1 - u)])
            return s
        return self._add(ticks, fn)

    def through(self, ticks: float, keys: list, body: Rig | None = None, ease: str = "strike", go: float = 0.0, step=(0.0, 0.8), air: float = 0.0):
        """Ein Hieb, dessen Weg man vorgibt: ``keys`` = [(Anteil des Wegs, dict(rh, rup, redge, lgrip, lh, lup, ledge …)), …], der letzte bei 1.
        Die Waffen laufen in einem weichen Bogen durch diese Lagen; der Körper geht derweil zu ``body``."""
        a = self.cur
        b = State.of(body if body is not None else self._here())
        b["adv"], b["spin"] = a["adv"] + go, a["spin"].copy()
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]
        e = EASE[ease]
        tracks: dict[str, list] = {}

        def put(channel, at, value):
            tracks.setdefault(channel, [(0.0, a[channel].copy())]).append((at, np.atleast_1d(np.asarray(value, dtype=float))))
        for at, d in keys:
            for k in ("rh", "lh", "lgrip", "lhold", "relb", "lelb"):
                if k in d:
                    put(k, at, d[k])
            if "rup" in d:
                put("rq", at, quat(frame(d["rup"], d["redge"])))
            if "lup" in d:
                put("lq", at, quat(frame(d["lup"], d["ledge"])))
        curves = {}
        for channel, pts in tracks.items():
            t = np.array([p[0] for p in pts])
            v = np.array([p[1] for p in pts])
            if channel in ("rq", "lq"):
                for i in range(1, len(v)):
                    if v[i] @ v[i - 1] < 0:
                        v[i] = -v[i]
            curves[channel] = _spline(t, v)

        def fn(u):
            k = e(u)
            f = min(1.0, max(0.0, (u - step[0]) / max(1e-6, step[1] - step[0])))
            s = mixed(a, b, k, EASE["io"](f), self.lift)
            for channel, curve in curves.items():
                v = curve(k)
                s[channel] = v / np.linalg.norm(v) if channel in ("rq", "lq") else v
            s["air"] = np.array([4 * air * u * (1 - u)])
            return s
        return self._add(ticks, fn)

    def arcs(self, ticks: float, body: Rig, r: dict | None = None, l: dict | None = None, ease: str = "strike", go: float = 0.0, step=(0.0, 0.8),
             air: float = 0.0):
        """Zwei Waffen, jede auf ihrem eigenen Bogen. ``r``/``l``: dict(deg, axis, center, reach, shift, roll, delay) – ``delay`` (0…1):
        sie beginnt später; ohne Angabe geht die Waffe einfach dorthin, wo ``body`` sie hat."""
        a = self.cur
        b = State.of(body)
        b["adv"], b["spin"] = a["adv"] + go, a["spin"].copy()
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]
        e = EASE[ease]
        start = {"r": matrix(a["rq"]), "l": matrix(a["lq"])}

        def fn(u):
            f = min(1.0, max(0.0, (u - step[0]) / max(1e-6, step[1] - step[0])))
            s = mixed(a, b, e(u), EASE["io"](f), self.lift)
            for side, d in (("r", r), ("l", l)):
                if d is None:
                    continue
                w = d.get("delay", 0.0)
                k = e(min(1.0, max(0.0, (u - w) / (1 - w)))) if w else e(u)
                c = np.asarray(d.get("center", (0, 0, 0)), dtype=float)
                m = rot(d.get("axis", (0, 1, 0)), d["deg"] * k)
                out = 1.0 + d.get("reach", 0.0) * math.sin(math.pi * k)
                s[side + "h"] = c + m @ (a[side + "h"] - c) * out + np.asarray(d.get("shift", (0, 0, 0)), dtype=float) * k
                s[side + "q"] = quat(m @ start[side] @ rot((0, 1, 0), d.get("roll", 0.0) * k))
            s["air"] = np.array([4 * air * u * (1 - u)])
            return s
        return self._add(ticks, fn)

    def spin(self, ticks: float, turns: float, r: Rig | None = None, ease: str = "io", go: float = 0.0, dance: float = 1.2, air: float = 0.0):
        """Der ganze Kämpfer dreht sich ``turns``-mal (+ = nach seiner Linken); die Füße trippeln mit."""
        a = self.cur
        b = State.of(r if r is not None else self._here())
        b["adv"], b["spin"] = a["adv"] + go, a["spin"] + turns * 360.0
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]
        e = EASE[ease]

        def fn(u):
            k = e(u)
            s = mixed(a, b, EASE["io"](min(1.0, u * 2.2)), u, 0.0)
            s["adv"], s["spin"] = a["adv"] + go * k, a["spin"] + turns * 360.0 * k
            # die Füße gehen mit dem Körper (nicht am Boden festgehalten) und trippeln
            for i, key in enumerate(("fr", "fl")):
                base = a[key] + (b[key] - a[key]) * EASE["io"](min(1.0, u * 2.2))
                base[1] = (a[key][1] + a["adv"][0]) + ((b[key][1] + b["adv"][0]) - (a[key][1] + a["adv"][0])) * EASE["io"](min(1.0, u * 2.2)) - s["adv"][0]
                ph = abs(turns) * k * 2 + i * 0.5
                base[4] = max(0.0, math.sin(ph * math.tau)) * dance * min(1.0, 6 * u, 6 * (1 - u))
                s[key] = base
            s["air"] = np.array([4 * air * u * (1 - u)])
            return s
        return self._add(ticks, fn)

    def custom(self, ticks: float, fn):
        """``fn(u, Haltung am Anfang)`` → State."""
        a = self.cur.copy()
        return self._add(ticks, lambda u: fn(u, a))

    def shake(self, ticks: float, amp: float = 0.8, r: Rig | None = None):
        """Der Aufprall zittert durch Waffe und Körper."""
        a = self.cur
        b = State.of(r if r is not None else self._here())
        b["adv"], b["spin"] = a["adv"].copy(), a["spin"].copy()
        for k in ("fr", "fl"):
            b[k][1] -= b["adv"][0]

        def fn(u):
            s = mixed(a, b, EASE["io"](u), EASE["io"](u), self.lift)
            w = math.sin(u * ticks * 2.6) * amp * (1 - u) ** 2
            s["hip"] = s["hip"] + np.array([0, w * 0.5, 0])
            s["rh"] = s["rh"] + np.array([0, w * 0.5, 0])
            s["chest"] = s["chest"] + np.array([w * 2.2, 0, 0])
            s["look"] = s["look"] + np.array([w * 2.0, 0, 0])
            return s
        return self._add(ticks, fn)

    def mark(self, kind: str = "hit", at: float | None = None):
        self.marks.setdefault(kind, []).append(self.t if at is None else at)
        return self

    def hidden(self, bone: str, t0: float, t1: float):
        self.hide.append((t0, t1, bone))
        return self

    def shown(self, bone: str, t0: float, t1: float):
        """Das Gegenteil: Dieser Knochen ist sonst nie zu sehen, nur von t0 bis t1 (ein gespannter Bogen, ein Horn an den Lippen)."""
        self.hide.append((t0, t1, "+" + bone))
        return self

    # ------------------------------------------------------------------ Ausrechnen
    def states(self) -> list[State]:
        """Die Haltungen im Takt der Bilder: geglättet, der Körper führt."""
        ts = np.array([f[0] for f in self.frames])
        n = int(round(self.t * RATE)) + (0 if self.loop else 1)
        out = [State() for _ in range(n)]
        times = np.arange(n) / RATE
        for k in self.frames[0][1]:
            v = np.array([f[1][k] for f in self.frames])
            if k in ("rq", "lq"):
                for i in range(1, len(v)):
                    if v[i] @ v[i - 1] < 0:
                        v[i] = -v[i]
            fine = np.arange(0, self.t + 1e-6, 0.125)
            lead = LEAD.get(k, 0.0) * self.lead
            src = fine + lead
            src = np.mod(src, self.t) if self.loop else np.minimum(src, self.t)
            w = np.stack([np.interp(src, ts, v[:, j]) for j in range(v.shape[1])], axis=1)
            if k in ("rq", "lq"):
                for i in range(1, len(w)):
                    if w[i] @ w[i - 1] < 0:
                        w[i] = -w[i]
            if self.smooth > 0 and k not in ("adv", "spin"):
                r = 12
                ker = np.exp(-0.5 * (np.arange(-r, r + 1) * 0.125 / (self.smooth * 0.5)) ** 2)
                ker /= ker.sum()
                # (nach einer ganzen Umdrehung steht dieselbe Lage mit umgekehrtem Vorzeichen da)
                um = -1.0 if k in ("rq", "lq") and w[-1] @ w[0] < 0 else 1.0
                pad = np.concatenate([w[-r - 1:-1] * um, w, w[1:r + 1] * um]) if self.loop else np.concatenate([np.repeat(w[:1], r, 0), w, np.repeat(w[-1:], r, 0)])
                w = np.stack([np.convolve(pad[:, j], ker, "valid") for j in range(w.shape[1])], axis=1)
            idx = np.clip(np.round(times / 0.125).astype(int), 0, len(fine) - 1)
            for i in range(n):
                q = w[idx[i]]
                out[i][k] = q / np.linalg.norm(q) if k in ("rq", "lq") else q
        return out

    #: gesetzt von export.clips: räumt die Waffen aus dem Körper (siehe durchdringung.py)
    cleared: list | None = None

    def poses(self) -> list[dict]:
        """Je Bild: Knochen → (Drehung im Elternknochen, Versatz)."""
        return [self.pose(s) for s in (self.cleared if self.cleared is not None else self.states())]

    def pose(self, s: State, turned: bool = True) -> dict:
        """Die Haltung zu einem Zustand (``turned=False``: ohne die Drehung des ganzen Kämpfers)."""
        out = []
        if True:
            adv, spin = float(s["adv"][0]), float(s["spin"][0]) if turned else 0.0
            r = s.rig()
            fr, fl = list(r.fr), list(r.fl)
            fr[1] += adv
            fl[1] += adv
            low = min(0.0, float(s["fr"][4]), float(s["fl"][4])) if min(s["fr"][4], s["fl"][4]) < -0.8 else 0.0
            fr[4], fl[4] = max(low, fr[4]) + s["air"][0], max(low, fl[4]) + s["air"][0]
            hip = np.array(r.hip) - np.array([0, s["air"][0], 0])
            r = r.but(fr=tuple(fr), fl=tuple(fl), hip=tuple(hip), rh=tuple(np.array(r.rh) - [0, s["air"][0], 0]),
                      lh=tuple(np.array(r.lh) - [0, s["air"][0], 0]))
            p = solve(r, self.bar)
            w = p.pop("_world")
            if spin:
                m = euler(0, -spin, 0)
                h, off = p["hips"]
                p["hips"] = (m @ h, m @ np.asarray(off, dtype=float))
                w = {b: (m @ q, m @ pos) for b, (q, pos) in w.items()}
            p["_world"] = w
            out.append(p)
        return out[0]

    @property
    def advance(self) -> list[float]:
        """Weg nach vorn (Blöcke) am Ende jedes Ticks."""
        s = self.states()
        return [float(s[min(i * RATE, len(s) - 1)]["adv"][0]) / 16.0 for i in range(int(self.t) + 1)]


# =============================================================================================
# Gehen
# =============================================================================================

def gait(name: str, base: Rig, ticks: float, stride: float, bar: bool = False, side: float = 0.0, back: bool = False, width: float | None = None,
         lift: float = 2.4, bob: float = 0.7, sway: float = 0.6, roll: float = 2.5, twist: float = 6.0, lean: float = 3.0, plant: float = 0.62,
         carry: float = 0.5, stomp: float = 0.0, sink: float = 0.6, float_: float = 0.0) -> Clip:
    """Ein Gang als Schleife. ``stride``: Einheiten je Doppelschritt; ``side``: seitwärts (±1) statt vorwärts; ``width``: Abstand der Füße
    von der Mitte; ``carry``: wie stark die Hände mitgehen; ``stomp``: harter Auftritt; ``float_``: Schwebephase (Rennen)."""
    c = Clip(name, base, bar, loop=True)
    c.frames = []
    w = width if width is not None else 2.4
    n = int(ticks * RATE * 4)
    dirn = -1.0 if back else 1.0

    def foot(p: float, sx: int, yaw0: float):
        p = p % 1.0
        d = stride * plant
        if p < plant:                                                             # steht: wandert unter ihm nach hinten
            u = p / plant
            z = -d / 2 + d * u
            h = 0.0
            pitch = 0.0 if u < 0.62 else (u - 0.62) / 0.38 * 30
            if u < 0.12:
                pitch = -14 * (1 - u / 0.12)
        else:
            u = (p - plant) / (1 - plant)
            e = u * u * (3 - 2 * u)
            z = d / 2 - d * e
            h = math.sin(math.pi * u) * lift
            pitch = 30 * (1 - u) ** 1.5 - 14 * u ** 3
        z *= dirn
        if back:
            pitch *= -0.5
        if side:
            return (sx * w + (-z) * side * 0.8, base_f[1] * 0.4, yaw0, pitch * 0.25, h)
        return (sx * w, z + base_f[1] * 0.0, yaw0, pitch, h)

    for i in range(n + 1):
        p = i / n
        a = p * math.tau
        s = State.of(base)
        base_f = base.fr
        s["fr"] = np.array(foot(p, -1, base.fr[2] * 0.6), dtype=float)
        base_f = base.fl
        s["fl"] = np.array(foot(p + 0.5, 1, base.fl[2] * 0.6), dtype=float)
        dip = math.cos(2 * a + 0.5)
        imp = max(0.0, math.cos(2 * a - 0.35)) ** 6 * stomp
        s["hip"] = s["hip"] + np.array([math.sin(a - 0.6) * -sway * (0 if side else 1), sink + dip * bob * 0.5 + imp - max(0.0, -dip) * float_, 0.0])
        s["hipr"] = s["hipr"] + np.array([lean * (1 if not back else -0.6) * (0 if side else 1), math.cos(a) * twist * (0.4 if side else 1) * dirn, math.sin(a - 0.6) * roll + side * -lean])
        s["chest"] = s["chest"] + np.array([imp * 2.0, -math.cos(a - 0.35) * twist * 1.5 * (0.3 if side else 1) * dirn, -math.sin(a - 0.6) * roll * 0.9])
        s["rh"] = s["rh"] + np.array([math.sin(a - 0.5) * 0.3 * carry, sink * 0.6 + dip * bob * 0.45 + imp * 0.8, math.cos(a + 0.2) * 1.6 * carry])
        s["lh"] = s["lh"] + np.array([math.sin(a - 0.5) * 0.3 * carry, sink * 0.6 + dip * bob * 0.45 + imp * 0.8, -math.cos(a + 0.2) * 1.6 * carry])
        s["look"] = s["look"] + np.array([dip * 0.6, 0, 0])
        c.frames.append((ticks * p, s))
    c.t = float(ticks)
    c.cur = c.frames[-1][1].copy()
    c.lead = 0.0
    c.stride = stride / 16.0
    return c


def breathe(name: str, base: Rig, ticks: float = 60, bar: bool = False, amp: float = 1.0, weapon: float = 0.5, weight: float = 0.5) -> Clip:
    """Stehen und atmen: der Brustkorb hebt sich, das Gewicht wandert, die Waffe wippt nach."""
    c = Clip(name, base, bar, loop=True)
    c.frames = []
    n = int(ticks * RATE * 4)
    for i in range(n + 1):
        a = i / n * math.tau
        s = State.of(base)
        br = math.sin(a) * amp
        w = math.sin(a * 1 + 0.9) * weight
        s["hip"] = s["hip"] + np.array([w * 0.35, 0.18 * br + 0.1 * abs(w), 0])
        s["belly"] = s["belly"] + np.array([-0.8 * br, 0, 0])
        s["chest"] = s["chest"] + np.array([-1.6 * br, w * 1.4, -w * 0.8])
        s["look"] = s["look"] + np.array([0.6 * br, w * 1.2, 0])
        s["rh"] = s["rh"] + np.array([0.15 * w, (0.35 * br - 0.2 * math.sin(a - 0.8)) * -weapon * 1.6, 0.25 * w])
        s["lh"] = s["lh"] + np.array([0.15 * w, (0.35 * br - 0.2 * math.sin(a - 0.8)) * -weapon * 1.6, -0.2 * w])
        m = rot((1, 0, 0.3), math.sin(a - 0.7) * 1.8 * weapon)
        s["rq"] = quat(m @ matrix(s["rq"]))
        s["lq"] = quat(rot((1, 0, -0.3), math.sin(a - 0.9) * 1.4 * weapon) @ matrix(s["lq"]))
        c.frames.append((ticks * i / n, s))
    c.t = float(ticks)
    c.cur = c.frames[-1][1].copy()
    c.lead = 0.0
    return c
