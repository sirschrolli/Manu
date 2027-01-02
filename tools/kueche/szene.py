"""Stoffe und Szenen für die Küche: Woraus ein Teil besteht (Farbleiter, Glanz, Körnung, Muster) und wie eine Speise daraus zusammengesetzt wird."""
from __future__ import annotations

import sys
from dataclasses import dataclass, field, replace
from pathlib import Path
from typing import Callable, Sequence

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import item_style as st  # noqa: E402

from form import Sdf, V, _v, rauschen  # noqa: E402

STUFEN = 11
GRUND = 6          # die Stufe der Grundfarbe


@dataclass(frozen=True)
class Stoff:
    """Eine Farbleiter von ganz dunkel (Umriss) bis zum Glanzlicht und wie sich der Stoff im Licht verhält."""
    leiter: tuple
    glanz: float = 0.0                      # 0 matt bis 1 nass
    korn: float = 0.0                       # Unruhe in Stufen
    zelle: float = 1.0                      # Größe der Körner
    hell: float = 0.0                       # um so viele Stufen heller (oder dunkler)
    muster: Callable[[V, V], V] | None = None      # (Ort, Normale) -> Stufen
    flecken: tuple = ()                     # ((Maske(Ort, Normale) -> bool, Stoff), …)
    alpha: int = 255                        # Glas und Klares
    eigen: float = 0.0                      # leuchtet von selbst: so wenig Schatten nimmt es an (0 bis 1)
    schein: tuple = ()                      # leuchtet im Dunkeln in einer eigenen Farbe (R, G, B, Stärke 0 bis 1), nur für Wesen

    def mit(self, **k) -> "Stoff":
        return replace(self, **k)


def stoff(farbe: str, dunkel: float = 0.2, hell: float = 0.95, glanz: float = 0.0, korn: float = 0.0, zelle: float = 1.0, kuehl: float = 300.0, warm: float = 90.0,
          dreh_dunkel: float = 22.0, dreh_hell: float = 16.0, bunt_dunkel: float = 0.95, bunt_hell: float = 0.55, **k) -> Stoff:
    """Eine Leiter um die Grundfarbe: Schatten kühler, Lichter wärmer, wie auf den Bildern von Hand."""
    return Stoff(tuple(st.ramp(farbe, dark=dunkel, light=hell, base_level=GRUND, cool=kuehl, warm=warm, hue_dark=dreh_dunkel, hue_light=dreh_hell,
                               chroma_dark=bunt_dunkel, chroma_light=bunt_hell, levels=STUFEN)), glanz=glanz, korn=korn, zelle=zelle, **k)


@dataclass
class Teil:
    form: Sdf
    stoff: Stoff
    wichtig: float = 1.0                    # Kleines, das man im Bild sehen soll (Kräuter, Körner), setzt sich gegen Großes durch
    kontur: bool = True                     # bekommt im Bild eine dunkle Kante gegen das, was dahinter liegt
    geschirr: bool = False                  # bleibt stehen, wenn vom Gericht schon gegessen ist


@dataclass
class Szene:
    teile: list[Teil] = field(default_factory=list)
    gefaess: tuple[float, float, float] | None = None       # Mitte und Halbmesser der Flasche, des Krugs, des Säckchens

    def __call__(self, form: Sdf, stoff: Stoff, wichtig: float = 1.0, kontur: bool = True) -> "Szene":
        self.teile.append(Teil(form, stoff, wichtig, kontur))
        return self

    def plus(self, andere: "Szene") -> "Szene":
        self.teile += andere.teile
        return self

    def geschnitten(self, weg: Sdf, innen: "Stoff | None" = None) -> "Szene":
        """Schneidet {@code weg} aus dem Essen heraus (das Stück, das schon gegessen ist); das Geschirr bleibt. {@code innen}: so sieht das Fleisch an der Schnittfläche aus."""
        from form import ohne
        aus = []
        for t in self.teile:
            if t.geschirr:
                aus.append(t)
                continue
            s = t.stoff
            if innen is not None and s.glanz >= 0.6:
                s = s.mit(flecken=((lambda p, n: weg(p) < 0.4, innen),) + s.flecken)
            aus.append(replace(t, form=ohne(t.form, weg), stoff=s))
        return Szene(aus, self.gefaess)

    # -------------------------------------------------------------- auswerten
    def abstand(self, p: V) -> V:
        d = np.full(p.shape[:-1], 1e6, np.float32)
        for t in self.teile:
            d = np.minimum(d, t.form(p))
        return d

    def naechstes(self, p: V) -> tuple[V, V]:
        """Abstand und welches Teil dort am nächsten ist."""
        d = np.full(p.shape[:-1], 1e6, np.float32)
        w = np.zeros(p.shape[:-1], np.int32)
        for i, t in enumerate(self.teile):
            e = t.form(p)
            m = e < d
            d = np.where(m, e, d)
            w = np.where(m, i, w)
        return d, w

    def normale(self, p: V, eps: float = 0.06) -> V:
        n = np.zeros_like(p)
        for k in (_v((1, -1, -1)), _v((-1, -1, 1)), _v((-1, 1, -1)), _v((1, 1, 1))):
            n += k * self.abstand(p + k * eps)[..., None]
        return n / np.maximum(np.linalg.norm(n, axis=-1, keepdims=True), 1e-6)

    def verdeckt(self, p: V, n: V, weit: float = 2.2, schritte: int = 5) -> V:
        """Wie frei die Stelle liegt: 1 offen, 0 in einer Ritze."""
        occ, w = np.zeros(p.shape[:-1], np.float32), 1.0
        for i in range(1, schritte + 1):
            h = weit * i / schritte
            occ += np.maximum(h - self.abstand(p + n * h), 0.0) / h * w
            w *= 0.72
        return np.clip(1.0 - occ / 2.6, 0.0, 1.0)

    def schatten(self, p: V, licht: V, weit: float = 9.0) -> V:
        """Weicher Schatten: 1 im Licht."""
        s, t = np.ones(p.shape[:-1], np.float32), 0.25
        while t < weit:
            d = self.abstand(p + licht * t)
            s = np.minimum(s, np.clip(0.5 + d / (0.32 * t + 0.12), 0.0, 1.0))
            t += 0.45 + t * 0.12
        return s

    def stufen(self, teil: V, p: V, n: V) -> tuple[V, V, V]:
        """Je Punkt: welcher Stoff (Nummer in {@link #stoffe}), Versatz durch Muster und Körnung, Glanz."""
        wahl, um, gl = np.zeros(teil.shape, np.int32), np.zeros(teil.shape, np.float32), np.zeros(teil.shape, np.float32)
        for i, t in enumerate(self.teile):
            m = teil == i
            if not m.any():
                continue
            self._stoff(t.stoff, m, p, n, wahl, um, gl)
        return wahl, um, gl

    def _stoff(self, s: Stoff, m: V, p: V, n: V, wahl: V, um: V, gl: V) -> None:
        if s not in self._nummern:
            self._nummern[s] = len(self.stoffe)
            self.stoffe.append(s)
        q, k = p[m], n[m]
        wahl[m], gl[m] = self._nummern[s], s.glanz
        v = np.full(len(q), s.hell, np.float32)
        if s.korn:
            v += (rauschen(q, s.zelle, 7) - 0.5) * 2.0 * s.korn
        if s.muster:
            v += s.muster(q, k)
        um[m] = v
        for maske, anders in reversed(s.flecken):        # der erste Fleck in der Liste liegt obenauf
            f = np.zeros(m.shape, bool)
            f[m] = maske(q, k)
            if f.any():
                self._stoff(anders, f, p, n, wahl, um, gl)

    def __post_init__(self) -> None:
        self.stoffe: list[Stoff] = []
        self._nummern: dict = {}

    def raum(self, fein: float = 0.5) -> tuple[V, V]:
        """Der Kasten, in dem etwas ist (grob abgetastet)."""
        g = np.stack(np.meshgrid(np.arange(-12, 28.01, fein), np.arange(-2, 34.01, fein), np.arange(-12, 28.01, fein), indexing="ij"), axis=-1).astype(np.float32)
        drin = self.abstand(g.reshape(-1, 3)).reshape(g.shape[:-1]) < fein * 0.5
        idx = np.argwhere(drin)
        if not len(idx):
            return _v((8, 0, 8)), _v((8, 0, 8))
        lo, hi = idx.min(axis=0) * fein, idx.max(axis=0) * fein
        return lo + _v((-12, -2, -12)) - fein, hi + _v((-12, -2, -12)) + fein


def farben(stoffe: Sequence[Stoff]) -> V:
    """Alle Leitern als Feld [Stoff, Stufe, RGB]."""
    return np.array([[c[:3] for c in s.leiter] for s in stoffe], np.float32)
