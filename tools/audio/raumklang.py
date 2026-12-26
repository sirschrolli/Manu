#!/usr/bin/env python3
"""
Raumklang (seit 1.0 Beta 17): mischt die Musik der Mod so, dass sie einen umgibt – ähnlich wie Dolby Atmos über Kopfhörer.

Bis dahin lagen die Instrumente nur links und rechts. Jetzt steht jedes an seinem Platz in einem Saal: die Streicher im Halbkreis,
Hörner und Posaunen an den Seiten, der Chor hinten und oben auf der Empore, Glocken und Celesta über dem Kopf, die Trommeln vorn.
Berechnet wird, was an den beiden Ohren ankommt:

* der direkte Schall aus der Richtung des Instruments, gefiltert wie an einem echten Kopf (Aufnahmen am Kunstkopf KEMAR, Bill Gardner
  und Keith Martin, MIT Media Lab 1994, frei nutzbar mit Nennung – ``raum/kemar.npz``),
* die ersten Echos von Wänden, Boden und Decke (Spiegelquellen), jedes aus seiner eigenen Richtung,
* der Nachhall des Saals, der von allen Seiten kommt.

Damit es auch über Lautsprecher gut klingt, ist die Klangfarbe des Kunstkopfs herausgerechnet (im Mittel über alle Richtungen klingt
nichts dumpfer oder heller), und die Bässe bleiben in der Mitte. Das Ergebnis ist eine gewöhnliche Stereo-Datei.
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass, field
from functools import lru_cache
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402

SR = 44100
KEMAR = Path(__file__).resolve().parent / "raum" / "kemar.npz"
TEILUNG = 150.0          # darunter hört man keine Richtung: der Bass bleibt in der Mitte
SCHALL = 343.0


# =====================================================================================
# Die Ohren
# =====================================================================================

def _minimalphasig(betrag: np.ndarray, laenge: int) -> np.ndarray:
    """Ein kurzes Filter mit diesem Betragsgang (rfft-Raster), ohne Vorlauf."""
    voll = np.concatenate([betrag, betrag[-2:0:-1]])
    ceps = np.fft.ifft(np.log(np.maximum(voll, 1e-6))).real
    n = len(ceps)
    fenster = np.zeros(n)
    fenster[0] = 1.0
    fenster[1:n // 2] = 2.0
    fenster[n // 2] = 1.0
    h = np.fft.ifft(np.exp(np.fft.fft(ceps * fenster))).real[:laenge]
    h[-laenge // 4:] *= np.cos(np.linspace(0, np.pi / 2, len(h[-laenge // 4:]))) ** 2
    return h


@dataclass
class Ohren:
    vec: np.ndarray            # (N, 3): x vorn, y links, z oben
    ir: np.ndarray             # (N, Länge, 2): links, rechts
    vorlauf: int               # so viele Abtastwerte liegt der Einsatz der mittleren Richtung hinten


@lru_cache(maxsize=1)
def ohren() -> Ohren:
    d = np.load(KEMAR)
    az, el = np.radians(d["az"].astype(float)), np.radians(d["el"].astype(float))
    ir = d["ir"].astype(np.float64)
    vec = np.stack([np.cos(el) * np.cos(az), np.cos(el) * np.sin(az), np.sin(el)], axis=1)
    # mittlerer Klang über alle Richtungen (jede zählt mit der Fläche, für die sie steht)
    ringe = {round(float(e), 1): int(np.sum(np.isclose(d["el"], e))) for e in np.unique(d["el"])}
    gewicht = np.array([max(math.cos(math.radians(float(e))), 0.05) / ringe[round(float(e), 1)] for e in d["el"]])
    gewicht /= gewicht.sum()
    n = 1024
    f = np.fft.rfftfreq(n, 1.0 / SR)
    leistung = np.einsum("i,ifk->f", gewicht, np.abs(np.fft.rfft(ir, n, axis=1)) ** 2) / 2.0
    betrag = np.sqrt(leistung)
    glatt = np.array([np.mean(betrag[(f >= g / 2 ** (1 / 6)) & (f <= g * 2 ** (1 / 6))]) if g > 0 else betrag[1] for g in f])
    bezug = np.exp(np.mean(np.log(glatt[(f > 300) & (f < 6000)])))
    ziel = np.clip(bezug / glatt, 10 ** (-10 / 20), 10 ** (9 / 20))
    ziel[f > 15000] = ziel[np.searchsorted(f, 15000)]
    gleich = _minimalphasig(ziel, 256)
    neu = np.stack([signal.fftconvolve(ir[:, :, k], gleich[None, :], axes=1) for k in range(2)], axis=2)[:, :384]
    neu /= bezug
    # Kein Ohr ist wie das andere: Die tiefen Kerben, die gerade dieses Kunstohr in die Höhen schneidet, werden gemildert (geglättet und
    # auf 80 % zurückgenommen). Die Laufzeit zwischen den Ohren bleibt genau, die Richtung hört man weiter, die Klangfarbe leidet weniger.
    m = 2048
    fm = np.fft.rfftfreq(m, 1.0 / SR)
    betraege = np.abs(np.fft.rfft(neu, m, axis=1))                       # (N, f, 2)
    summe = np.concatenate([np.zeros((len(neu), 1, 2)), np.cumsum(betraege ** 2, axis=1)], axis=1)
    lo = np.clip(np.searchsorted(fm, fm / 2 ** (1 / 10)), 0, len(fm) - 1)
    hi = np.clip(np.searchsorted(fm, fm * 2 ** (1 / 10), side="right"), lo + 1, len(fm))
    weich = np.sqrt((summe[:, hi] - summe[:, lo]) / (hi - lo)[None, :, None]) + 1e-5
    anteil = np.interp(fm, [0, 2000, 5000, 22050], [1.0, 1.0, 0.8, 0.8])[None, :, None]
    weich = np.exp(np.log(weich) * anteil)
    einsatz = np.argmax(np.abs(neu) > 0.18 * np.abs(neu).max(axis=1, keepdims=True), axis=1)     # (N, 2)
    fertig = np.zeros((len(neu), 320, 2))
    for k in range(2):
        voll = np.concatenate([weich[:, :, k], weich[:, -2:0:-1, k]], axis=1)
        ceps = np.fft.ifft(np.log(voll), axis=1).real
        fenster = np.zeros(m)
        fenster[0], fenster[1:m // 2], fenster[m // 2] = 1.0, 2.0, 1.0
        h = np.fft.ifft(np.exp(np.fft.fft(ceps * fenster, axis=1)), axis=1).real[:, :256]
        h[:, -64:] *= np.cos(np.linspace(0, np.pi / 2, 64))[None, :] ** 2
        for i in range(len(neu)):
            e = max(0, int(einsatz[i, k]) - 8)
            fertig[i, e:e + 256, k] = h[i][:320 - e]
    vorn = int(np.argmax(vec[:, 0]))
    return Ohren(vec, fertig.astype(np.float32), int(np.argmax(np.abs(fertig[vorn, :, 0]))))


def richtung(az: float, el: float) -> np.ndarray:
    a, e = math.radians(az), math.radians(max(-40.0, min(90.0, el)))
    return np.array([math.cos(e) * math.cos(a), math.cos(e) * math.sin(a), math.sin(e)])


def ohr_filter(v: np.ndarray) -> np.ndarray:
    o = ohren()
    return o.ir[int(np.argmax(o.vec @ (v / np.linalg.norm(v))))]


# =====================================================================================
# Der Saal
# =====================================================================================

@dataclass
class Saal:
    """Ein großer Saal (Meter); man sitzt etwas vor der Mitte. ``dicht``: wie viel die Wände zurückwerfen."""
    breite: float = 24.0
    laenge: float = 34.0
    hoehe: float = 13.0
    vorn: float = 19.0         # Abstand zur Wand vor einem
    ohr: float = 1.6
    dicht: float = 0.72

    def echos(self, az: float, el: float, abstand: float, ordnung: int = 2) -> np.ndarray:
        """Direkter Schall und erste Echos einer Quelle, wie sie an den Ohren ankommen."""
        o = ohren()
        q = richtung(az, el) * abstand
        # die Quelle bleibt im Saal
        q = np.array([np.clip(q[0], -(self.laenge - self.vorn) + 0.5, self.vorn - 0.5), np.clip(q[1], -self.breite / 2 + 0.5, self.breite / 2 - 0.5),
                      np.clip(q[2], -self.ohr + 0.2, self.hoehe - self.ohr - 0.5)])
        d0 = float(np.linalg.norm(q))
        waende = [(-(self.laenge - self.vorn), self.vorn), (-self.breite / 2, self.breite / 2), (-self.ohr, self.hoehe - self.ohr)]
        laenge = int(0.095 * SR) + o.ir.shape[1]
        aus = np.zeros((laenge, 2))
        for i in range(-ordnung, ordnung + 1):
            for j in range(-ordnung, ordnung + 1):
                for k in range(-ordnung, ordnung + 1):
                    n = abs(i) + abs(j) + abs(k)
                    if n > ordnung:
                        continue
                    p = np.array([self._spiegel(q[a], m, *waende[a]) for a, m in enumerate((i, j, k))])
                    d = float(np.linalg.norm(p))
                    zeit = int(round((d - d0) / SCHALL * SR))
                    if zeit + o.ir.shape[1] >= laenge or zeit < 0:
                        continue
                    h = ohr_filter(p) * (d0 / d) * self.dicht ** n
                    if n > 0:
                        # jede Wand schluckt Höhen
                        c = math.exp(-2 * math.pi * 6500.0 / SR) ** (1.0 / max(1, 3 - n))
                        h = signal.lfilter([1 - c], [1, -c], h, axis=0)
                    aus[zeit:zeit + h.shape[0]] += h
        return aus.astype(np.float32)

    @staticmethod
    def _spiegel(x: float, m: int, unten: float, oben: float) -> float:
        for _ in range(abs(m)):
            x = 2 * (oben if m > 0 else unten) - x
            m = -m
        return x


def nachhall(rt60: float, seed: int = 5, wege: int = 4, daempfung: float = 4200.0) -> list[np.ndarray]:
    """Der Nachhall für vier Himmelsrichtungen (vorn links, vorn rechts, hinten links, hinten rechts): Rauschen, das aus vielen
    Richtungen zugleich verklingt – tiefe Töne länger, hohe kürzer."""
    rng = np.random.default_rng(seed)
    n = int(SR * min(5.5, rt60 * 1.15))
    t = np.arange(n) / SR
    baender = [(None, 250, 1.12), (250, 1400, 1.0), (1400, daempfung, 0.78), (daempfung, None, 0.42)]
    ergebnis = []
    for weg in range(wege):
        mitte = [38, -38, 142, -142][weg % 4]
        aus = np.zeros((n + ohren().ir.shape[1] - 1, 2))
        for k in range(9):
            az = mitte + rng.uniform(-62, 62)
            el = rng.uniform(-10, 70)
            rausch = rng.standard_normal(n)
            stimme = np.zeros(n)
            for unten, oben, faktor in baender:
                if unten is None:
                    sos = signal.butter(2, oben, "low", fs=SR, output="sos")
                elif oben is None:
                    sos = signal.butter(2, unten, "high", fs=SR, output="sos")
                else:
                    sos = signal.butter(2, [unten, oben], "band", fs=SR, output="sos")
                stimme += signal.sosfilt(sos, rausch) * 10 ** (-3 * t / (rt60 * faktor))
            h = ohr_filter(richtung(az, el))
            for ohr in range(2):
                aus[:, ohr] += signal.fftconvolve(stimme, h[:, ohr])
        # er schwillt an, während die ersten Echos verklingen
        an = np.clip((np.arange(len(aus)) / SR - 0.018) / 0.055, 0, 1) ** 1.5
        aus *= an[:, None]
        aus /= math.sqrt(float(np.mean(np.sum(aus ** 2, axis=0)))) + 1e-12
        ergebnis.append(aus.astype(np.float32))
    return ergebnis


# =====================================================================================
# Die Plätze der Instrumente
# =====================================================================================

@dataclass
class Platz:
    """Wo eine Stimme steht. az: 0 vorn, + links, ±180 hinten; el: + oben; ``ring``: mehrere Spieler an verschiedenen Plätzen;
    ``kreis``: Sekunden für eine Runde um den Kopf (0: steht still)."""
    az: float = 0.0
    el: float = 0.0
    abstand: float = 5.0
    breite: float = 0.0
    ring: list[tuple[float, float]] = field(default_factory=list)
    kreis: float = 0.0
    hall: float = 1.0


STREICHER = Platz(abstand=6.0, ring=[(28, 3), (-28, 3), (58, 6), (-58, 6), (92, 10), (-92, 10)])
FLAECHE = Platz(abstand=7.0, ring=[(45, 18), (-45, 18), (110, 25), (-110, 25), (155, 32), (-155, 32)], hall=1.2)
CHOR = Platz(abstand=8.5, ring=[(118, 32), (-118, 32), (150, 40), (-150, 40), (78, 28), (-78, 28)], hall=1.25)

# nach dem Instrument (General MIDI); was fehlt, steht vorn in der Mitte
PLAETZE: dict[int, Platz] = {
    0: Platz(az=0, el=-4, abstand=3.6, breite=56),                               # Klavier: man sitzt davor
    8: Platz(az=40, el=48, abstand=5.0, breite=20, kreis=26.0, hall=1.2),         # Celesta: zieht über dem Kopf dahin
    9: Platz(az=-60, el=52, abstand=5.5, breite=16, kreis=-31.0, hall=1.2),       # Glockenspiel: ebenso, andersherum
    10: Platz(az=-112, el=14, abstand=4.0, breite=14, hall=1.1),                  # Spieluhr: hinten rechts im Dunkeln
    11: Platz(az=30, el=22, abstand=5.0, breite=60),                              # Vibraphon
    14: Platz(az=-150, el=55, abstand=11.0, breite=10, hall=1.4),                 # Glocken: hoch im Turm hinter einem
    19: Platz(abstand=11.0, ring=[(165, 35), (-165, 35), (140, 50), (-140, 50)], hall=1.4),   # Orgel: auf der Empore
    40: Platz(az=34, el=4, abstand=4.2, hall=1.0),                                # Solovioline
    42: Platz(az=-36, el=-4, abstand=4.0),                                        # Cello
    43: Platz(az=-62, el=-6, abstand=6.0, breite=30),                             # Kontrabass
    44: Platz(abstand=6.5, ring=[(70, 8), (-70, 8), (125, 14), (-125, 14)]),       # Tremolo: zittert ringsum
    45: Platz(abstand=5.0, ring=[(50, 4), (-50, 4), (100, 8), (-100, 8)]),         # Pizzicato: hüpft um einen herum
    46: Platz(az=68, el=2, abstand=4.4, breite=36),                               # Harfe: links
    47: Platz(az=-18, el=-8, abstand=9.0, breite=26, hall=1.2),                   # Pauken
    48: STREICHER, 49: STREICHER, 50: FLAECHE, 51: FLAECHE,
    52: CHOR, 53: CHOR, 54: CHOR,
    56: Platz(az=44, el=6, abstand=8.0, breite=24, hall=1.15),                    # Trompeten
    57: Platz(az=78, el=4, abstand=8.0, breite=26, hall=1.1),                     # Posaunen
    58: Platz(az=96, el=0, abstand=7.0, breite=12),                               # Tuba
    60: Platz(az=-82, el=8, abstand=9.0, breite=34, hall=1.3),                    # Hörner: rechts, wie aus der Ferne
    61: Platz(az=78, el=4, abstand=8.0, breite=26, hall=1.1),
    68: Platz(az=16, el=2, abstand=4.6), 69: Platz(az=16, el=2, abstand=4.6),     # Oboe, Englischhorn
    73: Platz(az=-20, el=6, abstand=4.4, hall=1.1), 75: Platz(az=-20, el=6, abstand=4.4, hall=1.1),
    88: FLAECHE, 89: FLAECHE, 90: FLAECHE, 91: FLAECHE, 94: FLAECHE,
    92: Platz(az=0, el=42, abstand=6.0, breite=80, kreis=44.0, hall=1.3),         # gestrichenes Glas: kreist langsam oben
    116: Platz(az=14, el=-10, abstand=7.5, breite=44, hall=1.3),                  # Taiko
}
SCHLAGZEUG = Platz(az=0, el=-2, abstand=7.0, breite=96, hall=1.15)
VORN = Platz(az=0, el=0, abstand=4.5, breite=30)


def platz(program: int, bank: int = 0, drums: bool = False) -> Platz:
    return SCHLAGZEUG if drums else PLAETZE.get(program, VORN)


# =====================================================================================
# Mischen
# =====================================================================================

def _ensemble(x: np.ndarray, nummer: int, rng: np.random.Generator) -> np.ndarray:
    """Aus einer Aufnahme ein weiterer Spieler: ein paar Millisekunden versetzt und ganz leicht schwankend gestimmt."""
    n = len(x)
    t = np.arange(n) / SR
    tiefe = 0.0009 * rng.uniform(0.6, 1.2)
    versatz = 0.004 + 0.0035 * nummer + tiefe * np.sin(2 * np.pi * rng.uniform(0.13, 0.42) * t + rng.uniform(0, 6.28))
    stelle = np.arange(n) - versatz * SR
    return np.interp(stelle, np.arange(n), x, left=0.0, right=0.0).astype(np.float32)


def _falten(x: np.ndarray, h: np.ndarray, n: int) -> np.ndarray:
    aus = np.zeros((n, 2), np.float32)
    for ohr in range(2):
        y = signal.oaconvolve(x, h[:, ohr])[:n]
        aus[:len(y), ohr] = y
    return aus


def _kreisend(x: np.ndarray, p: Platz, saal: Saal, n: int, versatz: float) -> np.ndarray:
    """Eine Stimme, die um den Kopf zieht: Stück für Stück aus der jeweiligen Richtung gefiltert und weich überblendet."""
    block = 4096
    hop = block // 2
    fenster = np.hanning(block + 1)[:block].astype(np.float32)
    aus = np.zeros((n + block + 512, 2), np.float32)
    for start in range(0, n, hop):
        stueck = x[start:start + block]
        if len(stueck) < 32 or float(np.max(np.abs(stueck))) < 1e-6:
            continue
        winkel = p.az + versatz + 360.0 * (start / SR) / p.kreis
        h = ohr_filter(richtung(winkel, p.el + 8.0 * math.sin(2 * math.pi * start / SR / 17.0)))
        y = signal.fftconvolve((stueck * fenster[:len(stueck)])[:, None], h, axes=0)
        aus[start:start + len(y)] += y
    # die Echos des Saals kommen von dort, wo sie im Mittel steht
    echo = saal.echos(p.az + versatz, p.el, p.abstand)
    echo[:ohren().ir.shape[1]] = 0.0
    return aus[:n] + _falten(x, echo, n)


def mischen(stems: dict[str, np.ndarray], spuren: dict[str, tuple[int, int, bool]], pegel: dict[str, float], hallanteil: dict[str, float],
            total: int, rt60: float, regler: dict[str, list[tuple]] | None = None, hall: float = 0.8, saal: Saal | None = None,
            plaetze: dict[str, Platz] | None = None, seed: int = 5) -> np.ndarray:
    """stems: Spur -> Stereo-Aufnahme; spuren: Spur -> (Programm, Bank, Schlagzeug?); pegel: Spur -> dB; hallanteil: Spur -> 0…1."""
    m = Mischpult(total, saal, seed)
    for name, x in stems.items():
        x = np.asarray(x[:total], np.float32)
        if regler and name in regler:
            x = dsp.eq(x, SR, regler[name]).astype(np.float32)
        laut = dsp.lufs(x, SR)
        if math.isfinite(laut):
            m.dazu(x * dsp.undb(pegel.get(name, -12.0) - 23.0 - laut), (plaetze or {}).get(name) or platz(*spuren.get(name, (-1, 0, False))),
                   hallanteil.get(name, 0.35))
    return m.fertig(rt60, hall)


class Mischpult:
    """Stellt eine Spur nach der anderen in den Saal; so muss nie das ganze Orchester auf einmal im Speicher liegen."""

    def __init__(self, total: int, saal: Saal | None = None, seed: int = 5):
        self.total, self.saal, self.seed = total, saal or Saal(), seed
        self.rng = np.random.default_rng(seed)
        self.mix = np.zeros((total, 2), np.float32)
        self.bass = np.zeros(total, np.float32)
        self.zum_hall = np.zeros((4, total), np.float32)
        self.tief = signal.butter(4, TEILUNG, "low", fs=SR, output="sos")
        self.hoch = signal.butter(4, TEILUNG, "high", fs=SR, output="sos")

    def dazu(self, x: np.ndarray, p: Platz, hallanteil: float) -> None:
        x = np.asarray(x[:self.total], np.float32)
        n = len(x)
        self.bass[:n] += signal.sosfilt(self.tief, x.mean(axis=1)).astype(np.float32)
        x = signal.sosfilt(self.hoch, x, axis=0).astype(np.float32)
        nah = max(0.55, min(1.0, 4.5 / p.abstand)) ** 0.5
        if p.ring:
            orte = [(az, el, i) for i, (az, el) in enumerate(p.ring)]
        elif p.breite > 0:
            orte = [(p.az + p.breite / 2, p.el, 0), (p.az - p.breite / 2, p.el, 1)]
        else:
            orte = [(p.az, p.el, -1)]
        for az, el, i in orte:
            if p.ring:
                y = _ensemble(x.mean(axis=1), i, self.rng) * (1.18 / math.sqrt(len(p.ring)))
            elif i >= 0:
                y = x[:, i] * 0.72
            else:
                y = x.mean(axis=1)
            if p.kreis:
                self.mix += _kreisend(y, p, self.saal, self.total, az - p.az) * nah
            else:
                self.mix += _falten(y, self.saal.echos(az, el, p.abstand), self.total) * nah
            # in den Nachhall geht jede Quelle vor allem auf ihrer Seite
            v = richtung(az, 0)
            for weg, mitte_az in enumerate((38, -38, 142, -142)):
                teil = max(0.0, float(v @ richtung(mitte_az, 0))) + 0.18
                self.zum_hall[weg, :n] += y * (teil * hallanteil * p.hall * 0.75)

    def fertig(self, rt60: float, hall: float) -> np.ndarray:
        for weg, h in enumerate(nachhall(rt60, seed=self.seed * 7 + 1)):
            self.mix += _falten(self.zum_hall[weg], h, self.total) * hall
        v = ohren().vorlauf
        self.mix[v:] += self.bass[:self.total - v, None] * 0.95
        return self.mix


def master(mix: np.ndarray, lufs_ziel: float, hoehen: float, tiefen: float, fade_in: float, fade_out: float, oben: float = 16000.0) -> np.ndarray:
    m = dsp.eq(mix, SR, [("highpass", 34, 0.707, 0), ("lowshelf", 150, 0.707, tiefen), ("highshelf", 6000, 0.707, hoehen),
                         ("lowpass", oben, 0.707, 0)])
    m = dsp.fade(m, SR, fade_in=fade_in, fade_out=fade_out)
    m = dsp.normalize(m, SR, lufs_ziel, ceiling_db=-1.5)
    return dsp.limiter(m, SR, -1.0)


def raummass(x: np.ndarray) -> dict:
    """Wie räumlich klingt es (Ähnlichkeit der Ohren über 500 Hz: 1 = mitten im Kopf, 0 = ringsum) und was bleibt über einen Lautsprecher?"""
    y = signal.sosfilt(signal.butter(4, 500, "high", fs=SR, output="sos"), x, axis=0)
    block = SR // 10
    werte = []
    for i in range(0, len(y) - block, block):
        a, b = y[i:i + block, 0], y[i:i + block, 1]
        e = math.sqrt(float(np.sum(a * a) * np.sum(b * b)))
        if e > 1e-4:
            k = signal.correlate(a, b, "full", method="fft")[block - 45:block + 44]
            werte.append(float(np.max(np.abs(k))) / e)
    mono = x.mean(axis=1)
    return {"ohraehnlichkeit": round(float(np.median(werte)), 2) if werte else None,
            "mono_verlust_db": round(float(10 * np.log10(np.mean(x ** 2) / (np.mean(mono ** 2) + 1e-12))), 2)}


def vorbereiten(roh: Path) -> None:
    """Einmalig: aus den entpackten Aufnahmen (tools/kemar_lesen.py) die kleine Datei raum/kemar.npz machen."""
    d = np.load(roh)
    ir = d["ir"].astype(np.float32)[:, :384]
    KEMAR.parent.mkdir(parents=True, exist_ok=True)
    np.savez_compressed(KEMAR, az=d["src"][:, 0].astype(np.float32), el=d["src"][:, 1].astype(np.float32), ir=ir.astype(np.float16))


if __name__ == "__main__":
    vorbereiten(Path(sys.argv[1]))
    o = ohren()
    print("Richtungen:", len(o.vec), "Filter:", o.ir.shape, "Vorlauf:", o.vorlauf)
