#!/usr/bin/env python3
"""
Das Filmorchester (seit 1.0 Beta 17): spielt die Partituren der Mod mit echten Orchester-Aufnahmen statt mit dem Soundfont und legt
darunter, was Filmmusik groß macht – tiefe Schläge, dunkles Blech, anschwellende Becken, eine Reihe großer Trommeln.

Die Aufnahmen: „VSCO 2 Community Edition“ und „Versilian Community Sample Library“ von Versilian Studios (Sam Gossner u. a.), beide CC0
(gemeinfrei). Sie liegen nicht im Projekt (430 MB); ``orchester_packen.py`` macht aus den beiden Sammlungen kleine FLAC-Dateien mit einem
Verzeichnis. Der Ordner steht in der Umgebungsvariable KAW_ORCHESTER.

Was es dort nicht gibt – Chor, Celesta, Spieluhr, Orgel, Flächen, Klavier –, kommt weiter aus dem Soundfont FluidR3_GM.
"""
from __future__ import annotations

import json
import math
import os
import re
import sys
from collections import OrderedDict, defaultdict
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402
import music  # noqa: E402
import raumklang  # noqa: E402
from raumklang import Platz  # noqa: E402

SR = 44100
ORDNER = Path(os.environ.get("KAW_ORCHESTER", "/home/claude/werk/orchester/pack"))
DYNAMIK = {"pppp": 1, "ppp": 2, "pp": 3, "p": 4, "mp": 5, "mf": 6, "f": 7, "ff": 8, "fff": 9}


# =====================================================================================
# Die Bibliothek
# =====================================================================================

class Bibliothek:
    def __init__(self, ordner: Path = ORDNER):
        self.ordner = ordner
        self.gruppen: dict[tuple[str, str], list[dict]] = defaultdict(list)
        self._geladen: OrderedDict[str, np.ndarray] = OrderedDict()
        self._groesse = 0
        for name in ("vsco", "vcsl"):
            for e in json.loads((ordner / f"verzeichnis_{name}.json").read_text()):
                self.gruppen[(e["instr"], e["art"])].append(e)
        for (instr, _), liste in self.gruppen.items():
            if "midi" in liste[0] and instr != "timpani":
                # Name und Messung: Die Oktave gilt, die die meisten Messungen sagen; einzelne Ausreißer irren sich
                versatz = [round(e["midi"] - e["nominal"]) for e in liste]
                mehrheit = max(set(versatz), key=versatz.count)
                for e in liste:
                    fein = e["midi"] - round(e["midi"])
                    e["ton"] = e["nominal"] + mehrheit + (fein if abs(fein) < 0.45 else 0.0)
            for e in liste:
                e["n_rms"] = e["rms"] - e["spitze"]
                w = re.findall(r"(?<![a-z])(pppp|ppp|pp|p|mp|mf|f|ff|fff)(?=\d|_|$|-)", e["name"])
                if w and not e["v"]:
                    e["v"] = DYNAMIK[w[0]]
        self._pauken()

    def _pauken(self) -> None:
        """Die Tonhöhe der Pauken steht in keinem Namen: Der stärkste tiefe Ton im Ausklang sagt sie."""
        cache = self.ordner / "pauken.json"
        werte = json.loads(cache.read_text()) if cache.exists() else {}
        for e in self.gruppen[("timpani", "hit")]:
            if e["datei"] not in werte:
                x = self.laden(e["datei"]).astype(np.float32).mean(axis=1)
                y = x[int(0.12 * SR):int(1.6 * SR)]
                if len(y) < 8000:
                    y = x
                n = 1 << 18
                s = np.abs(np.fft.rfft(y * np.hanning(len(y)), n))
                f = np.fft.rfftfreq(n, 1 / SR)
                fenster = (f > 62) & (f < 250)
                werte[e["datei"]] = float(69 + 12 * np.log2(f[fenster][np.argmax(s[fenster])] / 440.0))
            e["ton"] = werte[e["datei"]]
        # je Pauke der Median ihrer Schläge
        je = defaultdict(list)
        for e in self.gruppen[("timpani", "hit")]:
            je[e["name"][:8]].append(e)
        for liste in je.values():
            mitte = float(np.median([e["ton"] for e in liste if e["v"] >= 3] or [e["ton"] for e in liste]))
            for e in liste:
                e["ton"] = mitte
                e["wirbel"] = "Roll" in e["name"]
        cache.write_text(json.dumps(werte))

    def laden(self, datei: str) -> np.ndarray:
        x = self._geladen.get(datei)
        if x is None:
            x, _ = sf.read(self.ordner / datei, dtype="int16", always_2d=True)
            if x.shape[1] == 1:
                x = np.repeat(x, 2, axis=1)
            self._geladen[datei] = x
            self._groesse += x.nbytes
            while self._groesse > 220_000_000:
                _, alt = self._geladen.popitem(last=False)
                self._groesse -= alt.nbytes
        else:
            self._geladen.move_to_end(datei)
        return x

    def finden(self, muster: str, *gruppen: tuple[str, str]) -> list[dict]:
        return [e for g in gruppen for e in self.gruppen[g] if re.search(muster, e["name"])]


_bib: Bibliothek | None = None


def bibliothek() -> Bibliothek:
    global _bib
    if _bib is None:
        _bib = Bibliothek()
    return _bib


def _abspielen(x: np.ndarray, schritt: float, n: int, start: float = 0.0) -> np.ndarray:
    """Liest eine Aufnahme mit anderer Geschwindigkeit (kubisch, ohne Zischen)."""
    n = min(n, int((len(x) - 3 - start) / schritt))
    if n <= 0:
        return np.zeros((0, 2), np.float32)
    p = start + np.arange(n) * schritt
    i = p.astype(np.int64)
    t = (p - i).astype(np.float32)[:, None]
    i = np.maximum(i, 1)
    a, b, c, d = (x[i - 1].astype(np.float32), x[i].astype(np.float32), x[i + 1].astype(np.float32), x[i + 2].astype(np.float32))
    y = b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))
    return y / 32768.0


# =====================================================================================
# Töne
# =====================================================================================

SPIELER = {"horn": 4, "trumpet": 3, "trombone": 3, "tuba": 2, "bass": 4, "violins": 2, "violas": 2, "celli": 2}
AUSKLANG = {"sus": 0.28, "trem": 0.22, "spic": 0.35, "stac": 0.3, "pizz": 1.2, "hit": 4.0, "pluck": 2.5}


class Spieler:
    def __init__(self, seed: int = 3):
        self.bib = bibliothek()
        self.rng = np.random.default_rng(seed)

    def ton(self, instr: str, art: str, hoehe: float, staerke: int, dauer: float) -> np.ndarray:
        """Ein Ton einer ganzen Gruppe: Ein einzeln aufgenommenes Horn wird zu vieren, leicht versetzt und verstimmt."""
        zahl = SPIELER.get(instr, 1) if art in ("sus", "stac", "spic") else 1
        teile = []
        for k in range(zahl):
            y = self._einer(instr, art, hoehe + (0.0 if zahl == 1 else float(self.rng.normal(0, 0.045))), staerke, dauer, k)
            v = int(abs(self.rng.normal(0, 0.009 if art == "sus" else 0.004)) * SR) if zahl > 1 else 0
            teile.append((v, y))
        n = max(v + len(y) for v, y in teile)
        aus = np.zeros((n, 2), np.float32)
        for v, y in teile:
            aus[v:v + len(y)] += y
        return aus / math.sqrt(zahl)

    def _einer(self, instr: str, art: str, hoehe: float, staerke: int, dauer: float, nummer: int) -> np.ndarray:
        liste = [e for e in self.bib.gruppen[(instr, art)] if not e.get("wirbel")]
        # die nächstgelegene Aufnahme; weitere Spieler nehmen die übernächste, damit sie nicht gleich klingen
        abstand = sorted({round(abs(e["ton"] - hoehe), 2) for e in liste})
        nah = abstand[min(nummer % 2, len(abstand) - 1)] if len(abstand) > 1 and abstand[min(1, len(abstand) - 1)] < 5 else abstand[0]
        kandidaten = [e for e in liste if round(abs(e["ton"] - hoehe), 2) == nah]
        stufen = sorted({e["v"] for e in kandidaten})
        stufe = stufen[min(len(stufen) - 1, int((max(1, staerke) / 128.0) ** 1.2 * len(stufen) + 0.35))]
        kandidaten = [e for e in kandidaten if e["v"] == stufe]
        e = kandidaten[int(self.rng.integers(len(kandidaten)))]
        x = self.bib.laden(e["datei"])
        schritt = 2.0 ** ((hoehe - e["ton"]) / 12.0)
        nach = AUSKLANG.get(art, 0.3)
        n = int((dauer + nach) * SR)
        y = _abspielen(x, schritt, n)
        if art in ("sus", "trem") and len(y) < n:
            # länger als die Aufnahme: neu angestrichen und weich überblendet
            y = self._verlaengern(x, schritt, y, n)
        halt = int(dauer * SR)
        if len(y) > halt:
            f = np.linspace(0, 1, len(y) - halt)
            y[halt:] *= (np.cos(f * np.pi / 2) ** 2 if art in ("sus", "trem") else (1 - f) ** 1.5)[:, None].astype(np.float32)
        # alle Aufnahmen gleich laut, dann nach der Anschlagstärke
        ziel = -21.0 - e["n_rms"] if art in ("sus", "trem") else -4.0
        return y * dsp.undb(min(ziel, 24.0)) * (max(1, staerke) / 127.0) ** (1.25 if art in ("sus", "trem") else 1.6)

    @staticmethod
    def _verlaengern(x: np.ndarray, schritt: float, y: np.ndarray, n: int) -> np.ndarray:
        blende = int(0.7 * SR)
        nutzbar = max(blende * 2, len(y) - int(0.3 * SR))
        y = y[:nutzbar]
        while len(y) < n:
            z = _abspielen(x, schritt, n, start=0.9 * SR * schritt)[:nutzbar]
            if len(z) < blende * 2:
                break
            t = np.linspace(0, np.pi / 2, blende)[:, None].astype(np.float32)
            y = np.concatenate([y[:-blende], y[-blende:] * np.cos(t) + z[:blende] * np.sin(t), z[blende:]])
        return y[:n]

    # ------------------------------------------------------------------ Schlagwerk
    def schlag(self, muster: str, gruppen: list[tuple[str, str]], staerke: float, schritt: float = 1.0, dauer: float = 6.0,
               abklang: float | None = None) -> np.ndarray:
        liste = self.bib.finden(muster, *gruppen)
        e = liste[int(self.rng.integers(len(liste)))]
        y = _abspielen(self.bib.laden(e["datei"]), schritt * 2 ** (self.rng.normal(0, 0.25) / 12), int(dauer * SR))
        if abklang:
            y = y * np.exp(-np.arange(len(y)) / SR / abklang)[:, None].astype(np.float32)
        return y * float(staerke)

    def grosse_trommeln(self, staerke: int, hoch: bool = False) -> np.ndarray:
        """Ein Schlag einer ganzen Reihe großer Trommeln (wie ein Taiko-Ensemble): fünf Trommler, jeder ein wenig anders."""
        s = (staerke / 127.0) ** 1.5
        aus = np.zeros((int(3.2 * SR), 2), np.float32)
        teile = [(r"^bdrum_fff|^bdrum_ff|^bdrum3_fff", [("bassdrum3", "hit")], 1.0 if not hoch else 1.45, 0.85, 1.0),
                 (r"^bassdrum_hit_ff?$|^bassdrum_hit_f$", [("bassdrum2", "hit")], 1.18 if not hoch else 1.6, 0.6, 0.9),
                 (r"^tenor_fff|^tenor_ff", [("tenordrum", "hit")], 0.72 if not hoch else 0.95, 0.9, 0.7),
                 (r"^TomL_HitM_v4|^TomL_HitS_v4", [("tom2", "hit")], 0.78 if not hoch else 1.05, 0.7, 0.6),
                 (r"^EthnicLargeMallet_hit_ff|^HDrumL_Hit_v3", [("drums", "hit"), ("framedrum", "hit")], 0.8 if not hoch else 1.1, 0.8, 0.5)]
        for muster, gruppen, schritt, pegel, abklang in teile:
            y = self.schlag(muster, gruppen, pegel, schritt, 3.0, abklang)
            v = int(abs(self.rng.normal(0, 0.007)) * SR)
            lr = float(self.rng.uniform(-0.6, 0.6))
            y = y * np.array([1 + min(0, -lr), 1 + min(0, lr)], np.float32)
            m = min(len(y), len(aus) - v)
            aus[v:v + m] += y[:m]
        aus = np.tanh(aus * 1.6) / 1.25
        return aus * s


# =====================================================================================
# Was Filme groß macht
# =====================================================================================

def _legen(aus: np.ndarray, y: np.ndarray, sekunde: float) -> None:
    a = int(sekunde * SR)
    if a < 0:
        y = y[-a:]
        a = 0
    m = min(len(y), len(aus) - a)
    if m > 0:
        aus[a:a + m] += y[:m]


def tiefschlag(staerke: float = 1.0, von: float = 62.0, bis: float = 31.0, dauer: float = 2.6) -> np.ndarray:
    """Der Schlag, den man im Bauch spürt: ein tiefer Ton, der absinkt und lange ausschwingt."""
    t = np.arange(int(dauer * SR)) / SR
    f = bis + (von - bis) * np.exp(-t * 7.0)
    y = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 1.5)
    y = np.tanh(y * 2.2) * 0.75 + 0.25 * np.sin(4 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 4.0)
    y[:60] *= np.linspace(0, 1, 60)
    klick = np.random.default_rng(4).standard_normal(2200) * np.exp(-np.arange(2200) / 260.0) * 0.12
    y[:2200] += signal.sosfilt(signal.butter(2, 1800, "low", fs=SR, output="sos"), klick)
    return np.repeat((y * staerke)[:, None], 2, axis=1).astype(np.float32)


def braam(sp: Spieler, hoehe: int, dauer: float = 3.2, staerke: float = 1.0) -> np.ndarray:
    """Der dunkle Ruf der Kinotrailer: Posaunen, Tuba und Hörner im Fortissimo über einem verzerrten tiefen Ton, der sich öffnet."""
    n = int((dauer + 1.6) * SR)
    aus = np.zeros((n, 2), np.float32)
    for instr, lage, pegel in (("trombone", 0, 1.0), ("trombone", 7, 0.7), ("tuba", -12, 0.9), ("horn", 12, 0.6), ("bass", -12, 0.7)):
        y = sp.ton(instr, "sus", hoehe + lage, 127, dauer)
        aus[:min(n, len(y))] += y[:n] * pegel
    t = np.arange(n) / SR
    grund = 440.0 * 2 ** ((hoehe - 12 - 69) / 12)
    saege = sum(signal.sawtooth(2 * np.pi * grund * k * d * t + p) for k, d, p in
                ((1, 1.0, 0), (1, 1.006, 1), (1, 0.994, 2), (2, 1.003, 0.5), (0.5, 1.0, 0.2))) / 5.0
    offen = 120 + 1500 * np.exp(-((t - 0.35) / (0.55 * dauer)) ** 2)
    y = np.zeros(n)
    zi = np.zeros(2)
    block = 1024
    for s in range(0, n, block):
        b, a = signal.butter(2, min(0.95, offen[s] / (SR / 2)), "low")
        if s == 0:
            zi = signal.lfilter_zi(b, a) * saege[0]
        y[s:s + block], zi = signal.lfilter(b, a, saege[s:s + block], zi=zi)
    huelle = np.minimum(1.0, t / 0.05) * np.where(t < dauer, 1.0, np.exp(-(t - dauer) * 3.0))
    y = np.tanh(y * 3.0) * huelle * 0.32
    aus += np.repeat(y[:, None], 2, axis=1).astype(np.float32)
    return np.tanh(aus * 1.5) * 0.8 * staerke


def anschwellen(sp: Spieler, dauer: float, staerke: float = 1.0) -> np.ndarray:
    """Spannung vor dem Schlag: Becken schwellen an, ein Rauschen steigt, ein Gong liegt darunter. Endet genau am Schluss."""
    n = int(dauer * SR)
    t = np.linspace(0, 1, n)
    rausch = np.random.default_rng(9).standard_normal((n, 2))
    y = np.zeros((n, 2))
    zi = [None, None]
    for s in range(0, n, 2048):
        f = 250 * (14.0 ** t[s])
        sos = signal.butter(2, [f * 0.7, min(f * 1.5, 16000)], "band", fs=SR, output="sos")
        for k in range(2):
            z = zi[k] if zi[k] is not None else np.zeros((sos.shape[0], 2))
            y[s:s + 2048, k], zi[k] = signal.sosfilt(sos, rausch[s:s + 2048, k], zi=z)
    y *= (t ** 2.6)[:, None] * 0.5
    b = bibliothek()
    wahl = min(((1.5, "1.5s"), (2.0, "2s"), (4.0, "4s"), (7.5, "7.5s")), key=lambda p: abs(p[0] - dauer))
    becken = b.finden(rf"^susCymb1_cresc_{re.escape(wahl[1])}", ("suscymbal", "hit"))
    if becken:
        x = _abspielen(b.laden(becken[0]["datei"]), 1.0, 10 * SR)
        gipfel = int(np.argmax(signal.convolve(np.abs(x).max(axis=1), np.ones(2000) / 2000, "same")))
        a = max(0, gipfel - n)
        teil = x[a:gipfel]
        y[n - len(teil):] += teil * 0.8
    y[-400:] *= np.linspace(1, 0, 400)[:, None]
    return (y * staerke).astype(np.float32)


def puls(dauer: float, bpm: float, toene: list[tuple[float, float, int]], staerke: float = 1.0) -> np.ndarray:
    """Ein tiefer Puls in Achteln, der treibt: (von, bis, Ton) je Akkord, in Sekunden."""
    n = int(dauer * SR)
    aus = np.zeros(n, np.float32)
    schritt = 30.0 / bpm
    for von, bis, ton in toene:
        k = 0
        while von + k * schritt < bis - 0.01:
            t = np.arange(int(0.34 * SR)) / SR
            f = 440.0 * 2 ** ((ton - 69) / 12)
            y = signal.sawtooth(2 * np.pi * f * t) + 0.6 * signal.sawtooth(2 * np.pi * f * 1.004 * t + 1)
            sos = signal.butter(2, 420 if k % 2 == 0 else 260, "low", fs=SR, output="sos")
            y = np.tanh(signal.sosfilt(sos, y) * 1.4) * np.exp(-t * (8 if k % 2 == 0 else 11)) * np.minimum(1, t / 0.004)
            a = int((von + k * schritt) * SR)
            m = min(len(y), n - a)
            aus[a:a + m] += (y[:m] * (1.0 if k % 4 == 0 else 0.7)).astype(np.float32)
            k += 1
    return np.repeat(aus[:, None], 2, axis=1) * staerke * 0.5


# =====================================================================================
# Eine Partitur spielen
# =====================================================================================

# aus dem Soundfont bleiben: Klavier, Celesta, Spieluhr, Vibraphon, Chor, Flächen, gestrichenes Glas
SOUNDFONT = {0, 8, 10, 11, 52, 53, 54, 88, 89, 90, 91, 92, 94}

STREICHER = {"violins": Platz(abstand=5.5, ring=[(26, 2), (48, 5), (74, 8)]), "violas": Platz(abstand=5.5, ring=[(-14, 2), (-40, 5)]),
             "celli": Platz(abstand=5.5, ring=[(-42, 0), (-66, 3)]), "bass": Platz(az=-86, el=-4, abstand=6.5, breite=26)}
PLATZ = {
    **STREICHER, "violin": Platz(az=30, el=3, abstand=3.8), "horn": Platz(abstand=8.0, ring=[(-70, 8), (-96, 10), (-122, 12)], hall=1.3),
    "trumpet": Platz(abstand=7.5, ring=[(38, 8), (58, 9)], hall=1.15), "trombone": Platz(abstand=7.5, ring=[(76, 5), (98, 6)], hall=1.1),
    "tuba": Platz(az=108, el=0, abstand=7.0, breite=14), "flute": Platz(az=-18, el=5, abstand=4.4, hall=1.1), "oboe": Platz(az=14, el=3, abstand=4.4),
    "timpani": Platz(az=-10, el=-6, abstand=8.0, breite=40, hall=1.2), "harp": Platz(az=66, el=2, abstand=4.2, breite=34),
    "tubular": Platz(az=-150, el=52, abstand=10.0, breite=12, hall=1.4), "glock": Platz(az=-60, el=50, abstand=5.5, breite=16, kreis=-31.0, hall=1.2),
    "taiko": Platz(az=0, el=-8, abstand=6.5, breite=110, hall=1.25), "kit": Platz(az=0, el=-2, abstand=6.5, breite=84, hall=1.15),
    "becken": Platz(az=0, el=30, abstand=7.0, breite=150, hall=1.2), "tief": Platz(az=0, el=-20, abstand=4.0),
    # die Orgel steht wie in einer Kathedrale hinten auf der Empore
    "organ": Platz(abstand=11.0, ring=[(150, 28), (-150, 28), (180, 40)], hall=1.5),
    "braam": Platz(abstand=6.5, ring=[(60, 2), (-60, 2), (140, 8), (-140, 8)], hall=1.2), "puls": Platz(abstand=5.0, ring=[(35, -5), (-35, -5), (120, 0), (-120, 0)], hall=0.6),
    "anschwellen": Platz(abstand=6.0, ring=[(50, 20), (-50, 20), (130, 30), (-130, 30)], hall=1.1),
}


def noten(sc: music.Score, spur: music.Track) -> list[tuple[float, float, int, int]]:
    """(Beginn, Dauer, Ton, Stärke) in Sekunden aus den Ereignissen einer Spur."""
    offen: dict[int, list[tuple[float, int]]] = defaultdict(list)
    aus = []
    for beat, art, a, b in sorted(spur.events, key=lambda e: (e[0], e[1])):
        s = sc.seconds(beat)
        if art == 1:
            offen[a].append((s, b))
        elif art == 0 and offen[a]:
            von, v = offen[a].pop(0)
            aus.append((von, max(0.05, s - von), a, v))
    for ton, rest in offen.items():
        aus += [(von, 0.5, ton, v) for von, v in rest]
    return sorted(aus)


def lautstaerke(sc: music.Score, spur: music.Track, n: int) -> np.ndarray | None:
    """Was die Spur an Schwellen vorschreibt (CC 11), als Kurve."""
    punkte = [(sc.seconds(b), v) for b, art, c, v in sorted(spur.events, key=lambda e: e[0]) if art == 2 and c == 11]
    if not punkte:
        return None
    t = np.arange(0, n, 256) / SR
    x = [p[0] for p in punkte]
    y = [(p[1] / 100.0) ** 1.6 for p in punkte]
    k = np.interp(t, x, y)
    return np.repeat(k, 256)[:n].astype(np.float32)


def besetzung(programm: int, ton: int, dauer: float) -> list[tuple[str, str, float]]:
    """Wer spielt diesen Ton: [(Instrument, Spielart, Anteil)]."""
    kurz = dauer < 0.42
    if programm in (48, 49, 50, 51, 44, 45):
        art = "trem" if programm == 44 else "pizz" if programm == 45 else "spic" if kurz else "sus"
        if programm == 45:
            return [("violins" if ton >= 58 else "celli", "pizz", 1.0)]
        if ton >= 67:
            return [("violins", art, 1.0)]
        if ton >= 55:
            return [("violins", art, 0.7), ("violas", art, 0.75)]
        if ton >= 48:
            return [("violas", art, 0.7), ("celli", art, 0.8)]
        if ton >= 38:
            return [("celli", art, 1.0)]
        return [("celli", art, 0.7), ("bass", art, 0.8)]
    if programm == 40:
        return [("violin", "sus", 1.0)]
    if programm == 42:
        return [("celli", "spic" if kurz else "sus", 1.0)]
    if programm == 43:
        return [("bass", "spic" if kurz else "sus", 1.0)] + ([("celli", "spic" if kurz else "sus", 0.45)] if ton >= 36 else [])
    if programm == 60:
        return [("horn", "stac" if kurz else "sus", 1.0)]
    if programm in (56, 59):
        return [("trumpet", "stac" if kurz else "sus", 1.0)]
    if programm in (57, 61):
        return [("trombone", "stac" if kurz else "sus", 1.0)]
    if programm == 58:
        return [("tuba", "stac" if kurz else "sus", 1.0)]
    if programm in (73, 75, 72):
        return [("flute", "sus", 1.0)]
    if programm in (68, 69):
        return [("oboe", "sus", 1.0)]
    if programm == 46:
        return [("harp", "pluck", 1.0)]
    if programm == 47:
        return [("timpani", "hit", 1.0)]
    if programm == 14:
        return [("tubular", "hit", 1.0)]
    if programm == 9:
        return [("glock", "hit", 1.0)]
    if programm == 19:
        return [("organ", "sus", 1.0)]
    return []


def spielen(sc: music.Score, sf2: Path, n: int, seed: int = 3):
    """Spielt die Partitur Spur für Spur: liefert nacheinander (Name der Spur, [(Aufnahme, Platz), …])."""
    sp = Spieler(seed)
    for spur in sc.tracks.values():
        if not spur.events:
            continue
        if spur.drums or spur.program == 116:
            aus, becken = np.zeros((n, 2), np.float32), np.zeros((n, 2), np.float32)
            for von, dauer, ton, v in noten(sc, spur):
                if not spur.drums:
                    _legen(aus, sp.grosse_trommeln(v, hoch=ton >= 55), von)
                elif ton in (35, 36):
                    _legen(aus, sp.grosse_trommeln(min(127, v + 6)), von)
                elif ton in (38, 40):
                    s = (v / 127.0) ** 1.6
                    _legen(aus, sp.schlag(r"^snare1_fff|^snare1_ff_", [("snare", "hit")], 0.55 * s, 0.9, 1.0), von)
                    _legen(aus, sp.schlag(r"^tenorH_fff|^tenorH_ff_", [("tenordrum", "hit")], 0.5 * s, 0.9, 1.2, 0.35), von + 0.004)
                elif ton in (49, 57):
                    s = (v / 127.0) ** 1.4
                    _legen(becken, sp.schlag(r"^cymbal_crash1_ff", [("clash", "hit")], 0.62 * s, 1.0, 7.0), von)
                    _legen(becken, sp.schlag(r"^susCymb1_hit_f1|^susCymb1_hit_fff1", [("suscymbal", "hit")], 0.4 * s, 0.94, 8.0), von)
                elif ton == 55:
                    y = anschwellen(sp, max(1.0, dauer), 0.7 * v / 127.0)
                    _legen(becken, y, von + dauer - len(y) / SR)
                elif ton in (41, 43, 45, 47, 48, 50):
                    _legen(aus, sp.schlag(r"^TomL_HitM_v4" if ton < 47 else r"^TomH_HitM_v4", [("tom1", "hit"), ("tom2", "hit")], 0.75 * v / 127.0,
                                          2 ** ((ton - 45.5) / 22.0), 2.0), von)
                # Hi-Hats (42, 44, 46) spielt ein Orchester nicht: Die Bewegung kommt aus den Streichern und Trommeln
            huelle = lautstaerke(sc, spur, n)
            yield spur.name, [(teil if huelle is None else teil * huelle[:, None], PLATZ[ort])
                              for teil, ort in ((aus, "taiko" if not spur.drums else "kit"), (becken, "becken")) if np.abs(teil).max() > 1e-4]
            continue
        # (fehlt die echte Orgel in der Sammlung, spielt die aus dem Soundfont)
        if spur.program in SOUNDFONT or spur.program == 19 and not sp.bib.gruppen.get(("organ", "sus")):
            allein = music.Score(sc.bpm, 1)
            allein.length_beats = sc.length_beats
            allein.tracks[spur.name] = spur
            x = music.render_stems(allein, sf2, SR, tail_seconds=6.0)[spur.name]
            y = np.zeros((n, 2), np.float32)
            y[:min(n, len(x))] = x[:n]
            yield spur.name, [(y, raumklang.platz(spur.program, spur.bank))]
            continue
        gruppen: dict[str, np.ndarray] = {}
        for von, dauer, ton, v in noten(sc, spur):
            for instr, art, anteil in besetzung(spur.program, ton, dauer):
                y = sp.ton(instr, art, ton, v, dauer + (0.06 if art == "sus" else 0.0)) * anteil
                ziel = gruppen.setdefault(instr, np.zeros((n, 2), np.float32))
                _legen(ziel, y, max(0.0, von - (0.045 if art == "sus" else 0.0) + float(sp.rng.normal(0, 0.004))))
        huelle = lautstaerke(sc, spur, n)
        yield spur.name, [(x if huelle is None else x * huelle[:, None], PLATZ.get(instr, raumklang.VORN)) for instr, x in gruppen.items()]


def aufstellen(pult: raumklang.Mischpult, teile: list[tuple[np.ndarray, Platz]], pegel: float, hall: float) -> None:
    """Eine Spur (alle ihre Gruppen zusammen) auf ihren Pegel bringen und in den Saal stellen – ihr Verhältnis zueinander bleibt."""
    if not teile:
        return
    laut = dsp.lufs(sum(x for x, _ in teile), SR)
    if not math.isfinite(laut):
        return
    g = dsp.undb(pegel - 23.0 - laut)
    for x, ort in teile:
        pult.dazu(x * g, ort, hall)


# das gestrichene Glas des Soundfonts klirrt oben
REGLER = {"glass": [("lowpass", 7000, 0.707, 0)]}


def auffuehren(sc: music.Score, sf2: Path, pegel: dict[str, float], hall: dict[str, float], extras: list[tuple[str, np.ndarray, Platz]] = (),
               total: int | None = None, rt60: float = 2.4, saalhall: float = 1.05, seed: int = 3) -> np.ndarray:
    """Spielt und mischt die ganze Partitur; ``extras``: weitere Spuren (tiefe Schläge, Rufe …) mit Namen, Aufnahme und Platz."""
    total = total or int((sc.seconds(sc.length_beats) + 4.0) * SR)
    pult = raumklang.Mischpult(total, seed=seed)
    for name, teile in spielen(sc, sf2, total, seed):
        if name in REGLER:
            teile = [(dsp.eq(x, SR, REGLER[name]).astype(np.float32), ort) for x, ort in teile]
        aufstellen(pult, teile, pegel.get(name, -12.0), hall.get(name, 0.35))
        del teile
    for name, x, ort in extras:
        aufstellen(pult, [(x, ort)], pegel.get(name, -12.0), hall.get(name, 0.3))
    return pult.fertig(rt60, saalhall)


# =====================================================================================
# Filmmusik aus einer Partitur
# =====================================================================================

@dataclass
class Kino:
    """Was über die Partitur hinaus dazukommt (Zeiten in Schlägen, Pegel in dB wie bei den Spuren; None: ohne)."""
    schnitte: list[float] = field(default_factory=list)       # hier beginnt etwas Neues: tiefer Schlag, dunkler Ruf, davor schwillt es an
    dazwischen: list[float] = field(default_factory=list)     # kleine tiefe Schläge, die den Gang halten
    puls: tuple[float, float] | None = None                   # von, bis: ein tiefer Puls in Achteln treibt
    tief: float | None = None
    rufe: float | None = None
    schwellen: float | None = None
    pulspegel: float = -15.0


def _grundton(raster: list[tuple[float, float, str]], schlag: float) -> int:
    """Tonklasse des Basstons unter diesem Schlag."""
    name = next((g[2] for g in raster if g[0] <= schlag + 1e-6 < g[1]), raster[-1][2] if raster else "D")
    name = name.split("/")[-1]
    return music.NOTE[name[:2] if len(name) > 1 and name[1] in "#b" else name[0]]


def kino_spuren(sc: music.Score, kino: Kino, raster: list[tuple[float, float, str]], n: int, seed: int):
    """Die Zutaten des Kinos als weitere Spuren, eine nach der anderen."""
    sp = Spieler(seed + 100)
    sek = sc.seconds
    if kino.tief is not None and (kino.schnitte or kino.dazwischen):
        x = np.zeros((n, 2), np.float32)
        for b in kino.schnitte:
            _legen(x, tiefschlag(1.0), sek(b))
        for b in kino.dazwischen:
            _legen(x, tiefschlag(0.5, dauer=1.6), sek(b))
        yield "kino_tief", x, PLATZ["tief"]
    if kino.rufe is not None and kino.schnitte:
        x = np.zeros((n, 2), np.float32)
        for b in kino.schnitte:
            ton = 38 + (_grundton(raster, b) - 38) % 12
            _legen(x, braam(sp, ton if ton <= 45 else ton - 12, 2.6), sek(b))
        yield "kino_rufe", x, PLATZ["braam"]
    if kino.schwellen is not None and kino.schnitte:
        x = np.zeros((n, 2), np.float32)
        davor = 0.0
        for b in kino.schnitte:
            d = min(3.4, sek(b) - davor - 0.1)
            if d > 1.0:
                _legen(x, anschwellen(sp, d), sek(b) - d)
            davor = sek(b)
        yield "kino_schwellen", x, PLATZ["anschwellen"]
    if kino.puls is not None:
        toene = []
        for a, e, _ in raster:
            a, e = max(a, kino.puls[0]), min(e, kino.puls[1])
            if e > a:
                ton = 26 + (_grundton(raster, a) - 26) % 12
                toene.append((sek(a), sek(e), ton + 12 if ton < 29 else ton))
        yield "kino_puls", puls(n / SR, sc.bpm, toene), PLATZ["puls"]


KINO_HALL = {"kino_tief": 0.12, "kino_rufe": 0.35, "kino_schwellen": 0.4, "kino_puls": 0.12}


def filmmusik(sc: music.Score, sf2: Path, pegel: dict[str, float], hall: dict[str, float], kino: Kino, raster: list[tuple[float, float, str]],
              nachklang: float, rt60: float, saalhall: float, seed: int = 3) -> np.ndarray:
    """Eine Partitur mit dem Filmorchester spielen, mit den Zutaten des Kinos, im Saal rund um den Kopf gemischt."""
    n = int(sc.seconds(sc.length_beats) * SR) + int(nachklang * SR)
    alle = {**pegel, "kino_tief": kino.tief, "kino_rufe": kino.rufe, "kino_schwellen": kino.schwellen, "kino_puls": kino.pulspegel}
    return auffuehren(sc, sf2, alle, {**hall, **KINO_HALL}, kino_spuren(sc, kino, raster, n, seed), n, rt60, saalhall, seed)


# =====================================================================================
# Kino-Mischung
# =====================================================================================

def kino_master(mix: np.ndarray, lufs_ziel: float, fade_in: float, fade_out: float, tiefen: float = 1.5, hoehen: float = 0.5,
                druck: float = 0.55) -> np.ndarray:
    """Voll und kräftig: die leisen Stellen angehoben (parallele Verdichtung), die Spitzen weich gerundet, unten Fundament."""
    m = dsp.eq(mix, SR, [("highpass", 27, 0.707, 0), ("lowshelf", 95, 0.707, tiefen), ("peak", 320, 0.8, -1.5), ("highshelf", 5500, 0.707, hoehen),
                         ("lowpass", 17000, 0.707, 0)])
    m = dsp.normalize(m, SR, -20.0, ceiling_db=-1.0)
    dicht = dsp.compressor(m, SR, threshold_db=-32.0, ratio=4.0)
    m = m + druck * dicht
    m = dsp.fade(m, SR, fade_in=fade_in, fade_out=fade_out)
    m = m * dsp.undb(lufs_ziel + 1.0 - dsp.lufs(m, SR))
    # ein Anschwellen oder ein großer Schlag darf herausragen, aber nicht erschrecken
    m = dsp.pegelfahrt(m, SR, lufs_ziel + 5.0)
    grenze = 0.72
    ueber = np.abs(m) > grenze
    m[ueber] = np.sign(m[ueber]) * (grenze + (1 - grenze) * np.tanh((np.abs(m[ueber]) - grenze) / (1 - grenze)))
    m = dsp.normalize(m, SR, lufs_ziel, ceiling_db=-1.0)
    return dsp.limiter(m, SR, -1.0)
