"""
Der Gang der Spinnen: Jeder Fuß steht auf einem Platz in der Welt und bleibt dort, bis er an der Reihe ist; dann hebt er sich und setzt sich vor dem Leib wieder auf – auf dem
Boden, an der Wand, an der Decke, um Ecken. Hier zum Ausprobieren, im Spiel dieselbe Rechnung (client/beast/SpiderGait).

    python3 gang.py film AUS.mp4 [ART] [WELT]        WELT: eben, stufen, wand, decke

Alles in Bildpunkten (16 = 1 Block) und Ticks (20 je Sekunde).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Haltung  # noqa: E402
from spinne import ARTEN, _n, stelle  # noqa: E402

#: zwei Vierergruppen im Wechsel, dazu eine kleine Welle von vorn nach hinten
GRUPPE = {"l1": 0.0, "r2": 0.0, "l3": 0.0, "r4": 0.0, "r1": 0.5, "l2": 0.5, "r3": 0.5, "l4": 0.5}


class Welt:
    """Eine kleine Welt aus Blöcken: {@code voll(x, y, z)} für Blockorte."""

    def __init__(self, voll):
        self.voll = voll

    def strahl(self, a, b):
        """Der erste Treffer zwischen a und b (Bildpunkte) oder None: (Ort, Normale)."""
        a, b = np.asarray(a, float) / 16, np.asarray(b, float) / 16
        d = b - a
        z = np.floor(a).astype(int)
        if self.voll(*z):
            return None
        schritt = np.sign(d).astype(int)
        t = [((z[i] + (schritt[i] > 0)) - a[i]) / d[i] if d[i] else math.inf for i in range(3)]
        dt = [abs(1 / d[i]) if d[i] else math.inf for i in range(3)]
        while True:
            i = int(np.argmin(t))
            if t[i] > 1.0:
                return None
            z[i] += schritt[i]
            if self.voll(*z):
                n = np.zeros(3)
                n[i] = -schritt[i]
                return (a + d * t[i]) * 16, n
            t[i] += dt[i]


class Gang:
    def __init__(self, w, welt: Welt, saat=0, runde=None, hub=None):
        self.w, self.welt = w, welt
        sp = w.info["spinne"]
        self.beine = [k for k in sp if k not in w.info.get("fuehler", ())]
        self.ruhe = {k: np.array(sp[k][2], float) for k in sp}
        reich = np.mean([sum(sp[k][1]) for k in self.beine])
        self.runde = runde or reich * 0.86                                          # so weit kommt sie in einer Runde aller acht Beine
        self.hub = hub or reich * 0.16
        self.ph = 0.0
        self.fuss, self.von, self.nach, self.u = {}, {}, {}, {}
        self.dauer = {}
        self.ort = self.basis = None
        self.still = 0

    def platz(self, p, b, hoehe):
        """Wohin sich ein Fuß setzt, der nach p soll: auf die nächste Fläche. {@code b}: Achsen (links, oben, vorn) als Spalten."""
        oben = b[:, 1]
        mitte = self.ort + oben * hoehe
        ziel = p + oben * 5.0
        t = self.welt.strahl(mitte, ziel)
        if t is not None:                                                           # eine Wand dazwischen: Der Fuß steht an ihr
            return t[0]
        t = self.welt.strahl(ziel, p - oben * 18.0)
        if t is not None:
            return t[0]
        t = self.welt.strahl(p - oben * 6.0, self.ort - oben * 6.0)                 # über die Kante hinaus: Er greift um sie herum
        if t is not None:
            return t[0]
        return p - oben * 2.0

    def tick(self, ort, basis):
        ort, basis = np.asarray(ort, float), np.asarray(basis, float)
        hoehe = float(self.w.knochen["leib"].um[1])
        if self.ort is None:
            self.ort, self.basis = ort, basis
            for k in self.ruhe:
                self.fuss[k] = self.platz(ort + basis @ self.ruhe[k], basis, hoehe)
                self.u[k] = -1.0
        v = ort - self.ort
        dreh = basis @ self.basis.T                                                 # die Drehung in diesem Tick
        w = math.acos(max(-1.0, min(1.0, (np.trace(dreh) - 1) / 2)))
        self.ort, self.basis = ort, basis
        weg = max(float(np.linalg.norm(v)), w * 15.0)
        alt, self.ph = self.ph, self.ph + weg / self.runde
        geht = weg > 0.15
        self.still = 0 if geht else self.still + 1
        steht = 0.58                                                                # so lange (Teil der Runde) trägt jedes Bein
        for k in self.beine:
            heim = ort + basis @ self.ruhe[k]
            if self.u[k] < 0:
                paar = int(k[1]) - 1
                p0, p1 = alt + GRUPPE[k] - 0.05 * paar, self.ph + GRUPPE[k] - 0.05 * paar
                hebt = geht and math.floor(p1 + 1 - steht) > math.floor(p0 + 1 - steht)
                fern = float(np.linalg.norm(self.fuss[k] - heim))
                andere = sum(1 for j in self.beine if self.u[j] >= 0 and GRUPPE[j] != GRUPPE[k])
                if not hebt and fern > self.runde * 0.52:
                    hebt = andere < 3                                               # zu weit zurückgeblieben
                if not hebt and self.still > 5 and fern > 2.6 and andere == 0 and (self.still + paar * 3) % 4 == 0:
                    hebt = True                                                     # im Stehen rücken die Füße auf ihre Plätze
                if hebt:
                    self.u[k], self.von[k] = 0.0, self.fuss[k].copy()
                    self.dauer[k] = min(5.0, max(1.6, (1 - steht) * self.runde / max(0.2, weg))) if geht else 4.5
            if self.u[k] >= 0:
                self.u[k] += 1.0 / self.dauer[k]
                rest = max(0.0, 1 - self.u[k]) * self.dauer[k]
                voraus = v * rest + (v / max(1e-6, float(np.linalg.norm(v))) * self.runde * steht * 0.5 if geht and np.linalg.norm(v) > 0.05 else 0)
                self.nach[k] = self.platz(heim + voraus, basis, hoehe)
                if self.u[k] >= 1.0:
                    self.fuss[k], self.u[k] = self.nach[k], -1.0
                else:
                    x = self.u[k]
                    e = x * x * (3 - 2 * x)
                    self.fuss[k] = self.von[k] + (self.nach[k] - self.von[k]) * e + basis[:, 1] * math.sin(math.pi * x) * self.hub
        return {k: p.copy() for k, p in self.fuss.items()}

    def lokal(self, fuesse, ort, basis):
        """Die Füße, vom Wesen aus gesehen."""
        return {k: basis.T @ (p - ort) for k, p in fuesse.items()}


def haltung(w, orte, t, geht=0.0) -> Haltung:
    """Leib (atmet, wippt, folgt den Füßen), Taster, Kiefer – und die Beine auf ihren Plätzen."""
    h = Haltung(w, t, 40, True)
    sp = w.info["spinne"]
    fu = [k for k in sp if k not in w.info.get("fuehler", ())]
    # der Leib legt sich in die Ebene seiner Füße
    a = np.array([[orte[k][0], 1.0, orte[k][2]] for k in fu])
    y = np.array([orte[k][1] for k in fu])
    kx, y0, kz = np.linalg.lstsq(a, y, rcond=None)[0]
    h.schieb("leib", 0, float(np.clip(y0 * 0.7, -6, 6)) + math.sin(t * 0.18) * 0.12, 0)
    h.dreh("leib", -math.degrees(math.atan(kz)) * 0.8, 0, math.degrees(math.atan(kx)) * 0.8)
    for s, n in ((1, "l"), (-1, "r")):
        h.dreh("taster_" + n, math.sin(t * 0.35 + s) * 5, math.sin(t * 0.21 + s * 2) * 3, 0)
        h.dreh("tasterspitze_" + n, math.sin(t * 0.4 + s * 1.7) * 7, 0, 0)
        h.dreh("klaue_" + n, math.sin(t * 0.12 + s) * 3, 0, 0)
    h.dreh("hinterleib", math.sin(t * 0.18 + 0.6) * 1.2 + math.sin(t * 0.9) * 1.6 * geht, math.sin(t * 0.45) * 2.4 * geht, 0)
    stelle(h, orte)
    return h


def bahn(welt: str, t: float):
    """Ort und Achsen zum Zeitpunkt t (Ticks)."""
    def lage(ort, oben, vorn):
        o, v = _n(np.array(oben, float)), np.array(vorn, float)
        v = _n(v - o * float(v @ o))
        return np.array(ort, float), np.stack([np.cross(o, v), o, v], axis=1)
    if welt in ("eben", "stufen"):
        v = 2.6
        z = -40 + v * t if t < 40 else -40 + v * 40 + (t - 40) * (0 if t < 60 else 0)
        y = 0.0
        if welt == "stufen":
            y = np.interp(z, [-16, -8, 0, 8, 16, 24, 80], [0, 0, 6, 9, 14, 16, 16])
        return lage((0, y, z), (0, 1, 0), (0, 0, 1))
    raise ValueError(welt)


def main() -> None:
    from ansehen import Buehne, film, wiese
    from gestalt import netz
    aus, wer, welt = sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else "wald", sys.argv[4] if len(sys.argv) > 4 else "eben"
    w = ARTEN[wer][0]()
    nz = netz(w, w.info["fein"] * 2)
    boden = {"eben": lambda x, y, z: y < 0, "stufen": lambda x, y, z: y < 0 or (z >= 0 and y < 1)}[welt]
    g = Gang(w, Welt(boden))
    wi = wiese()
    zustand = {"t": -1, "alt": None, "neu": None}

    def bild(i):
        t = i / 25 * 20
        n = math.floor(t)
        while zustand["t"] <= n:
            zustand["t"] += 1
            o, b = bahn(welt, zustand["t"])
            zustand["alt"], zustand["neu"] = zustand["neu"], g.tick(o, b)
        k = t - n
        fuesse = {f: zustand["alt"][f] * (1 - k) + zustand["neu"][f] * k for f in zustand["neu"]}
        o, b = bahn(welt, t)
        h = haltung(w, g.lokal(fuesse, o, b), t, 1.0 if t < 40 else 0.0)
        bu = Buehne(800, 450, ss=2, sky=((58, 62, 74), (112, 118, 130)))
        bu.camera(yaw=0, pitch=14, dist=5.4, target=(0.0, 18.0, 0.0))
        q, _, _ = bu.stellen(nz, h.pose(), at=(float(o[2]), 0.0), yaw=90, hoch=float(o[1]))
        bu.boden([q], tex=wi)
        if welt == "stufen":
            kasten_(bu, 0, 0, -40, 90, 16, 40, wi)
        bu.zeige(nz, h.pose(), at=(float(o[2]), 0.0), yaw=90, hoch=float(o[1]), glut=0.0)
        return bu.image()

    film(aus, bild, 85)


def kasten_(bu, x0, y0, z0, x1, y1, z1, tex) -> None:
    """Ein Block in der Vorschau (x nach rechts, y nach oben, z zum Betrachter)."""
    p = lambda x, y, z: (x, 24 - y, -z)  # noqa: E731
    seiten = [([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], 1.0), ([(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], 0.8),
              ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], 0.6)]
    n = tex.shape[0] / (14 * 16)
    for ecken_, hell in seiten:
        q = np.array([[p(*e) for e in ecken_]], float)
        uv = np.array([[(0, 0), (abs(x1 - x0) * n, 0), (abs(x1 - x0) * n, 60 * n), (0, 60 * n)]], float)
        bu._emit(q, uv, np.full((1, 3), hell), tex, None)


if __name__ == "__main__":
    main()
