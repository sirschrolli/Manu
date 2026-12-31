"""
Bewegungen der Wesen: eine Haltung (je Knochen Drehung, Versatz, Größe), Beine, die von selbst auf ihren Füßen stehen, und Bewegungen (Clips), die für jeden Tick
eine Haltung ausrechnen. Das Spiel spielt sie nur noch ab und mischt sie (client/beast/BeastShape).

Winkel in Grad: x > 0 nickt nach vorn, y > 0 dreht zu seiner linken Seite, z > 0 kippt zu seiner rechten Seite (oben nach rechts). Zeiten in Ticks (20 je Sekunde).
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field

import numpy as np

from ansehen import drehung, lagen

TAKT = 20.0


# ------------------------------------------------------------------ Verläufe

def sanft(x: float) -> float:
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


def kf(t: float, *punkte):
    """Wert zum Zeitpunkt t zwischen Stützpunkten (Zeit, Wert[, Art]). Art des Weges HIN zum Punkt: s sanft (Vorgabe), l gerade, a schnell los und auslaufen, e langsam los und
    hart ankommen, r darüber hinaus und zurück."""
    if t <= punkte[0][0]:
        return punkte[0][1]
    for i in range(1, len(punkte)):
        t1 = punkte[i][0]
        if t <= t1:
            t0, v0 = punkte[i - 1][0], punkte[i - 1][1]
            v1, art = punkte[i][1], (punkte[i][2] if len(punkte[i]) > 2 else "s")
            x = (t - t0) / max(1e-6, t1 - t0)
            if art == "s":
                x = sanft(x)
            elif art == "a":
                x = 1 - (1 - x) ** 2.4
            elif art == "e":
                x = x ** 2.4
            elif art == "r":
                c = 1.9
                x = 1 + (c + 1) * (x - 1) ** 3 + c * (x - 1) ** 2
            if isinstance(v0, tuple):
                return tuple(a + (b - a) * x for a, b in zip(v0, v1))
            return v0 + (v1 - v0) * x
    return punkte[-1][1]


def nach(t: float, t0: float, hz: float = 4.0, weg: float = 0.16) -> float:
    """Nachzittern ab t0: beginnt bei 0, schwingt aus (Höhe rund 1)."""
    if t <= t0:
        return 0.0
    s = t - t0
    return math.sin(2 * math.pi * hz * s / TAKT) * math.exp(-weg * s)


def bogen_(u: float) -> float:
    """0 → 1 → 0"""
    return math.sin(math.pi * min(1.0, max(0.0, u)))


# ------------------------------------------------------------------ Haltung

EINS = np.eye(3)


def _arc(a, b) -> np.ndarray:
    """Kürzeste Drehung von a nach b."""
    a, b = a / np.linalg.norm(a), b / np.linalg.norm(b)
    v, c = np.cross(a, b), float(a @ b)
    if c < -0.99999:
        h = np.array([1.0, 0, 0]) if abs(a[0]) < 0.9 else np.array([0, 1.0, 0])
        ax = np.cross(a, h)
        ax /= np.linalg.norm(ax)
        return 2 * np.outer(ax, ax) - EINS
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return EINS + k + k @ k / (1 + c)


class Haltung:
    def __init__(self, w, t: float = 0.0, dauer: float = 1.0, schleife: bool = True):
        self.w, self.t, self.dauer, self.schleife = w, t, dauer, schleife
        self.r, self.o, self.s = {}, {}, {}
        self.glut, self.straff = 1.0, 0.0           # wie hell das Leuchten ist; wie wenig die losen Teile schwingen dürfen
        self.fehlt = 0.0                            # so weit kam ein Fuß nicht an sein Ziel (Bildpunkte)
        for n in w.info.get("verborgen", ()):       # Teile, die man nur in der Tarnung (oder gerollt) sieht
            self.s[n] = np.full(3, 0.001)

    # --- Zeit
    def welle(self, hz: float, ph: float = 0.0) -> float:
        """Eine Sinuswelle mit ungefähr hz Schwingungen je Sekunde; in Schleifen geht sie immer auf."""
        n = max(1, round(hz * self.dauer / TAKT)) / self.dauer if self.schleife else hz / TAKT
        return math.sin(2 * math.pi * (n * self.t + ph))

    def zittern(self, hz: float = 9.0, saat: float = 0.0) -> float:
        """Unruhiges Beben, −1 bis 1."""
        return (self.welle(hz, saat) + 0.7 * self.welle(hz * 1.63, saat * 2.7 + 0.31) + 0.5 * self.welle(hz * 2.31, saat * 4.1 + 0.77)) / 2.2

    # --- Knochen
    def da(self, n: str) -> bool:
        return n in self.w.knochen

    def dreh(self, n: str, x=0.0, y=0.0, z=0.0) -> "Haltung":
        if self.da(n):
            self.r[n] = drehung(x, y, z) @ self.r.get(n, EINS)
        return self

    def schieb(self, n: str, x=0.0, y=0.0, z=0.0) -> "Haltung":
        if self.da(n):
            self.o[n] = self.o.get(n, np.zeros(3)) + np.array([x, y, z], float)
        return self

    def gross(self, n: str, x=1.0, y=None, z=None) -> "Haltung":
        if self.da(n):
            self.s[n] = self.s.get(n, np.ones(3)) * np.array([x, x if y is None else y, x if z is None else z], float)
        return self

    def zeig(self, n: str, k: float) -> "Haltung":
        """Einen verborgenen Teil zeigen (0 fort, 1 ganz da)."""
        if self.da(n):
            self.s[n] = np.full(3, max(0.001, k))
        return self

    def lage(self, n: str) -> tuple[np.ndarray, np.ndarray]:
        """Matrix und Verschiebung des Knochens im Wesen."""
        kette = []
        k = n
        while k is not None:
            kette.append(k)
            k = self.w.knochen[k].eltern
        m, t = EINS, np.zeros(3)
        for k in reversed(kette):
            um = self.w.knochen[k].um.astype(float)
            mk = self.r.get(k, EINS) @ np.diag(self.s.get(k, np.ones(3)))
            tk = um + self.o.get(k, 0) - mk @ um
            m, t = m @ mk, m @ tk + t
        return m, t

    def fuss(self, k: str, ziel, gewicht: float = 1.0) -> None:
        """Stellt das Bein k so, dass sein Fuß am Ort {@code ziel} steht (in den Maßen des Wesens). Erst den Leib stellen, dann die Füße."""
        if self.w.info.get("stummel"):
            self._stummel(k, ziel, gewicht)
            return
        hu, kn, fu = (np.array(p, float) for p in self.w.info["beine"][k])
        eltern = self.w.knochen["ober_" + k].eltern
        m, t = self.lage(eltern)
        z = np.linalg.inv(m) @ (np.array(ziel, float) - t)
        a, b = np.linalg.norm(kn - hu), np.linalg.norm(fu - kn)
        d = z - hu
        l = float(np.linalg.norm(d))
        lg = min(max(l, abs(a - b) + 0.05), (a + b) * 0.9995)
        self.fehlt = max(self.fehlt, abs(l - lg))
        d = d / max(l, 1e-6)
        # die Knieseite: wohin das Knie in Ruhe zeigt, mit dem Bein mitgedreht
        d0 = (fu - hu) / np.linalg.norm(fu - hu)
        q = kn - hu
        q = q - d0 * (q @ d0)
        if np.linalg.norm(q) < 0.25:
            q = np.array([hu[0] * 0.6, 0.0, 1.0 if fu[2] >= 0 else -1.0])
            q = q - d0 * (q @ d0)
        q = _arc(d0, d) @ q
        q = q - d * (q @ d)
        q /= np.linalg.norm(q)
        x = (a * a - b * b + lg * lg) / (2 * lg)
        y = math.sqrt(max(0.0, a * a - x * x))
        knie = hu + d * x + q * y
        fuss_ = hu + d * lg
        ro = _arc(kn - hu, knie - hu)
        ru = ro.T @ _arc(ro @ (fu - kn), fuss_ - knie) @ ro
        if gewicht < 1.0:
            ro, ru = misch(self.r.get("ober_" + k, EINS), ro, gewicht), misch(self.r.get("unter_" + k, EINS), ru, gewicht)
        self.r["ober_" + k], self.r["unter_" + k] = ro, ru

    def _stummel(self, k: str, ziel, gewicht: float) -> None:
        """
        Kurze, dicke Beine (Creeper): Sie bleiben gerade und stauchen sich ein wenig; erst wenn das nicht reicht, knickt das Knie nach vorn ein. So stehen sie da, wie man sie kennt.
        """
        hu, kn, fu = (np.array(p, float) for p in self.w.info["beine"][k])
        m, t = self.lage(self.w.knochen["ober_" + k].eltern)
        d = np.linalg.inv(m) @ (np.array(ziel, float) - t) - hu
        l = float(np.linalg.norm(d))
        a, b = float(hu[1] - kn[1]), float(kn[1] - fu[1])
        s = min(max(l / (a + b), 0.80), 1.10)
        self.fehlt = max(self.fehlt, l - 1.10 * (a + b))
        beuge = 0.0
        if l < s * (a + b) - 1e-6:
            lo, hi = 0.0, math.pi * 0.96
            for _ in range(24):                                                     # wie weit muss das Knie einknicken, damit der Fuß dort ankommt?
                beuge = (lo + hi) / 2
                lang = math.hypot(s * (a + b * math.cos(beuge)), b * math.sin(beuge))
                lo, hi = (beuge, hi) if lang > l else (lo, beuge)
        v = np.array([0.0, -s * (a + b * math.cos(beuge)), -b * math.sin(beuge)])
        ro = _arc(v, d if l > 1e-3 else np.array([0, -1.0, 0]))
        ru = drehung(math.degrees(beuge), 0, 0)
        if gewicht < 1.0:
            ro, ru = misch(self.r.get("ober_" + k, EINS), ro, gewicht), misch(self.r.get("unter_" + k, EINS), ru, gewicht)
            s = 1 + (s - 1) * gewicht
        self.r["ober_" + k], self.r["unter_" + k] = ro, ru
        self.s["ober_" + k] = np.array([1.0, s, 1.0])

    def fuesse(self, orte: dict | None = None) -> None:
        """Alle Füße auf ihre Plätze ({@code orte}: Bein -> Versatz)."""
        for k, (_, _, fu) in self.w.info.get("beine", {}).items():
            o = (orte or {}).get(k, (0, 0, 0))
            self.fuss(k, (fu[0] + o[0], fu[1] + o[1], fu[2] + o[2]))

    def pose(self) -> dict:
        return {n: (self.r.get(n), self.o.get(n), self.s.get(n)) for n in self.w.knochen if n in self.r or n in self.o or n in self.s}


def quat(m) -> np.ndarray:
    """Drehmatrix -> (x, y, z, w)"""
    t = np.trace(m)
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = [(m[2, 1] - m[1, 2]) / s, (m[0, 2] - m[2, 0]) / s, (m[1, 0] - m[0, 1]) / s, 0.25 * s]
    else:
        i = int(np.argmax(np.diag(m)))
        j, k = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(max(1e-12, 1.0 + m[i, i] - m[j, j] - m[k, k])) * 2
        q = [0.0, 0.0, 0.0, 0.0]
        q[i], q[j], q[k], q[3] = 0.25 * s, (m[j, i] + m[i, j]) / s, (m[k, i] + m[i, k]) / s, (m[k, j] - m[j, k]) / s
    q = np.array(q)
    return q / np.linalg.norm(q)


def matrix(q) -> np.ndarray:
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def misch(a, b, k: float) -> np.ndarray:
    p, q = quat(a), quat(b)
    if p @ q < 0:
        q = -q
    r = p * (1 - k) + q * k
    return matrix(r / np.linalg.norm(r))


def mischen(p: dict, q: dict, k: float) -> dict:
    """Zwei Haltungen (Ergebnisse von {@link Haltung#pose}) gemischt – so wie es das Spiel tut."""
    aus = {}
    for n in set(p) | set(q):
        a, b = p.get(n, (None, None, None)), q.get(n, (None, None, None))
        r = misch(EINS if a[0] is None else a[0], EINS if b[0] is None else b[0], k)
        o = (np.zeros(3) if a[1] is None else a[1]) * (1 - k) + (np.zeros(3) if b[1] is None else b[1]) * k
        s = (np.ones(3) if a[2] is None else a[2]) * (1 - k) + (np.ones(3) if b[2] is None else b[2]) * k
        aus[n] = (r, o, s)
    return aus


# ------------------------------------------------------------------ Bewegungen

@dataclass
class Clip:
    name: str
    dauer: float
    schleife: bool
    fn: object                                      # fn(Haltung) stellt die Haltung zum Zeitpunkt h.t
    schritt: float = 0.0                            # so weit (Bildpunkte) kommt das Wesen in einer Runde (Gangarten)
    marken: dict = field(default_factory=dict)      # Name -> Tick (wann der Schlag trifft …)

    def haltung(self, w, t: float) -> Haltung:
        if self.schleife:
            t = t % self.dauer
        h = Haltung(w, min(t, self.dauer), self.dauer, self.schleife)
        self.fn(h)
        return h


SCHRITTFOLGE = {"schritt": {"vl": 0.0, "hr": 0.25, "vr": 0.5, "hl": 0.75}, "trab": {"vl": 0.0, "hr": 0.04, "vr": 0.5, "hl": 0.54}, "pass": {"vl": 0.0, "hl": 0.08, "vr": 0.5, "hr": 0.58},
                "galopp": {"vl": 0.0, "vr": 0.10, "hl": 0.48, "hr": 0.58}, "sprung": {"vl": 0.0, "vr": 0.0, "hl": 0.10, "hr": 0.10}}


def treten(h: Haltung, ph: float, weit: float, hoch: float, boden: float, folge="schritt", breit=1.0, richtung=0.0, dreh=0.0, versatz=(0.0, 0.0, 0.0), aus=()) -> float:
    """Ein Schrittbild: {@code ph} 0–1, {@code weit}: Schrittlänge, {@code hoch}: wie hoch der Fuß geht, {@code boden}: welchen Teil der Runde er am Boden ist, {@code dreh}: so weit
    ist der Leib gegen die Laufrichtung gedreht (Krabben), {@code richtung}: Laufrichtung. Zurück: Weg je Runde in Bildpunkten."""
    fol = SCHRITTFOLGE[folge] if isinstance(folge, str) else folge
    rd = drehung(0, dreh, 0)
    v = drehung(0, richtung, 0) @ np.array([0, 0, 1.0])
    for k, (_, _, fu) in h.w.info["beine"].items():
        if k in aus:
            continue
        p = (ph + fol[k]) % 1.0
        if p < boden:
            s, y = 0.5 - p / boden, 0.0
        else:
            u = (p - boden) / (1 - boden)
            s = -0.5 + (1 - math.cos(math.pi * u)) * 0.5 + math.sin(2 * math.pi * u) * -0.06
            y = math.sin(math.pi * u ** 0.85) * hoch
        ort = rd @ np.array([fu[0] * breit, fu[1], fu[2] * breit])
        h.fuss(k, ort + v * s * weit + np.array([versatz[0], y + versatz[1], versatz[2]]))
    return weit / boden


# ------------------------------------------------------------------ lose Teile (Bart, Ranken, Schwanz)

class Federn:
    """Lose Knochen schwingen nach – dieselbe Rechnung wie im Spiel (client/beast/BeastSprings)."""

    def __init__(self, w):
        self.w, self.ist, self.v = w, {}, {}
        self.spitze = {}
        for n, b in w.knochen.items():
            if b.schwingt is None:
                continue
            kinder = [c.um for c in w.knochen.values() if c.eltern == n]
            if kinder:
                self.spitze[n] = kinder[0].astype(float) - b.um
            else:
                r = _mitte(b)
                self.spitze[n] = r - b.um

    def schritt(self, h: Haltung, ort=np.zeros(3), dreh: float = 0.0) -> None:
        """Ein Tick; {@code ort}: wo das Wesen steht (Bildpunkte), {@code dreh}: wohin es schaut."""
        ry = drehung(0, dreh, 0)
        for n in self.w.reihe():
            if n not in self.spitze:
                continue
            steif, daempf, gew = self.w.knochen[n].schwingt
            um = self.w.knochen[n].um.astype(float)
            m, t = h.lage(n)
            fest = ry @ (m @ um + t) + ort
            ziel = ry @ (m @ (um + self.spitze[n]) + t) + ort
            lang = np.linalg.norm(ziel - fest)
            if n not in self.ist:
                self.ist[n], self.v[n] = ziel.copy(), np.zeros(3)
            v = self.v[n] * daempf + (ziel - self.ist[n]) * steif + np.array([0, -0.10 * gew, 0]) * 0.0
            neu = self.ist[n] + v
            d = neu - fest
            neu = fest + d / max(1e-6, np.linalg.norm(d)) * lang
            self.v[n] = neu - self.ist[n]
            self.ist[n] = neu
            if h.straff >= 1.0:
                continue
            # die Drehung, die den Knochen von seinem Ziel zu seiner Lage bringt, im Raum des Elternknochens
            eltern = self.w.knochen[n].eltern
            pm, _ = h.lage(eltern)
            pi = np.linalg.inv(ry @ pm)
            r = _arc(pi @ (ziel - fest), pi @ (neu - fest))
            h.r[n] = misch(EINS, r, 1.0 - h.straff) @ h.r.get(n, EINS)


def _mitte(b) -> np.ndarray:
    """Der Schwerpunkt eines Knochens (grob abgetastet)."""
    from gestalt import _kasten
    lo, hi = _kasten(b.szene, 60)
    ax = [np.arange(lo[i], hi[i] + 0.5, 1.0, dtype=np.float32) for i in range(3)]
    g = np.stack(np.meshgrid(*ax, indexing="ij"), -1).reshape(-1, 3)
    d = b.szene.abstand(g)
    return g[d < 0.4].mean(axis=0).astype(float) if (d < 0.4).any() else (lo + hi) / 2
