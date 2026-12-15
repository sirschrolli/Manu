#!/usr/bin/env python3
"""
Eigene Stimmen der sechs Erzmagier (4.0.6). Bis 4.0.5 stöhnten die Erzmagier bei Treffern das „Uff“ des Spielers und sprachen
ihre Zauber mit der Stimme des Magiers der Illager (Vorbereiten, Beschwören, „Wololo“, Sterben). Jetzt hat jeder eine eigene
Stimme, gebaut mit natur.py (Stimmlippen, Vokaltrakt, Atem) – ohne Wörter, aber wie ein Mensch, der eine Beschwörung raunt:

- Ignatius (Feuer): ein kräftiger Bariton, etwas rau; dazu Glut.
- Fulgor (Blitz): heller und schneidend; dazu Funken.
- Gorvan (Erde): der tiefste, rau und schwer; dazu mahlender Kies.
- Isolde (Eis): klar und kühl; dazu knisterndes Eis.
- Sylvana (Natur): warm und weich, gehaucht; dazu raschelndes Laub.
- Marena (Wasser): dunkel und ruhig; dazu Blasen.

Je Magier: 4 Ruhe-Laute (eine geraunte Beschwörung, ein nachdenkliches „hm“, ein sammelnder Atemzug, geflüsterte Formeln),
3 Schmerz, 2 Tod, 3 Zauberrufe (ein kurzes, kraftvolles „ha!“, „hya!“, „ho-ha!“) und 2 Beschwörungen (ein Raunen, das steigt
und lauter wird und in einem langen Ruf endet – beim Erwachen, bei der großen Kunst und wenn sie etwas herbeirufen).

Aufruf (aus dem Projektordner):
    python3 tools/audio/mage_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/mage/<element>_<art><n>.ogg
    Einträge "entity.<element>_mage.<art>" in assets/kingdomsatwar/sounds.json
"""
from __future__ import annotations

import argparse
import json
import sys
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

from ambience_dsp import apply_room, fade_edges, filt, rng, room, trim_tail  # noqa: E402
from dragon_sounds import fit_lufs, zap  # noqa: E402
from dsp import write_ogg  # noqa: E402
from dungeon_voices import hiss, leer  # noqa: E402
from folk_voices import P, fluester_silbe, zischlaut  # noqa: E402
from monster_sounds import SR, bubbles, crackle, mix_at, norm  # noqa: E402
from wild_voices import eis, eis_bruch, laub  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/mage"


class M:
    """Ein Magier: Grundton (Hz), Größe des Vokaltrakts, Klangfarbe (Neigung), Rauheit, Hauch, Frau oder Mann, Zittern."""

    def __init__(self, f0: float, groesse: float, neigung: float, rau: float, hauch: float, frau: bool, jitter: float = 0.012):
        self.f0, self.groesse, self.neigung, self.rau, self.hauch = f0, groesse, neigung, rau, hauch
        self.frau, self.jitter = frau, jitter

    def p(self, hauch: float | None = None) -> P:
        return P(self.f0, self.groesse, self.neigung, rau=self.rau, hauch=self.hauch if hauch is None else hauch)


MAGIER = {
    "fire": M(112, 1.04, 0.42, 0.30, 0.25, False),              # Ignatius
    "lightning": M(128, 0.98, 0.38, 0.22, 0.22, False, 0.02),   # Fulgor
    "earth": M(95, 1.1, 0.46, 0.45, 0.3, False),                # Gorvan
    "ice": M(222, 0.86, 0.32, 0.05, 0.3, True),                 # Isolde
    "nature": M(212, 0.88, 0.34, 0.06, 0.38, True),             # Sylvana
    # (Runde 30: mit 192 Hz und großem Trakt hörte die Hörprobe Marena als Mann)
    "water": M(200, 0.86, 0.37, 0.08, 0.3, True),               # Marena
}


# ====================================================================================================== Bausteine

def silbe(m: M, d: float, seed: int, fa: float, fb: float, va: str, vb: str, nase: float = 0.0, hauch: float | None = None,
          rau: float | None = None, laut=None, knarren: float = 0.0, fmitte: float | None = None, vibrato: float = 0.0) -> np.ndarray:
    """Eine Silbe: Tonhöhe von fa·f0 (über fmitte·f0) nach fb·f0, Vokal va → vb (nase = 0,95: ein „m“)."""
    f0 = [(0, m.f0 * fa)] + ([(d * 0.3, m.f0 * fmitte)] if fmitte else []) + [(d, m.f0 * fb)]
    return natur.stimme(d, seed, f0=f0, vokale=[(0, va), (d, vb)], groesse=m.groesse, nase=nase,
                        hauch=m.hauch if hauch is None else hauch, rau=m.rau if rau is None else rau, jitter=m.jitter, shimmer=0.06,
                        neigung=m.neigung, knarren=knarren, vibrato=vibrato, vibrato_hz=5.5,
                        lautstaerke=laut or [(0, 0), (min(0.03, d * 0.2), 1), (d * 0.7, 0.8), (d, 0)], sr=SR)


def hauchlaut(m: M, seed: int, vokal: str = "a", d: float = 0.05) -> np.ndarray:
    """Ein „h“ vor dem Vokal: Atem durch den schon geformten Mund."""
    return natur.atem(d, seed, groesse=m.groesse, vokal=vokal, sr=SR)


def formel(m: M, d: float, seed: int, f_von: float, f_bis: float, laut_von: float, laut_bis: float, hauch: float | None = None,
           fluestern: float = 0.0) -> np.ndarray:
    """
    Eine geraunte Formel ohne Wörter: Silben mit wechselnden Vokalen, ab und zu ein „m“, „n“, „h“ oder „s“ davor, die Tonhöhe
    von f_von·f0 nach f_bis·f0, die Stärke von laut_von nach laut_bis; jede Silbe fällt am Ende ein wenig (wie beim Sprechen).
    """
    r = rng(seed)
    teile = []
    t = 0.0
    k = 0
    while t < d:
        x = min(1.0, t / max(d, 1e-6))
        f = f_von + (f_bis - f_von) * x
        a = laut_von + (laut_bis - laut_von) * x
        vor = r.random()
        if vor < 0.25:
            # ein weich einsetzendes „m“ (Runde 32: ein kurzes, hart einsetzendes „m“ hörte die Hörprobe bei Gorvan als Knall)
            teile += [a * 0.8 * silbe(m, 0.07, seed * 11 + k, f, f, "u", "u", nase=0.95, hauch=hauch,
                                      laut=[(0, 0), (0.03, 1), (0.06, 0.9), (0.07, 0.6)])]
        elif vor < 0.4:
            teile += [a * 0.35 * hauchlaut(m, seed * 13 + k, "a", 0.04)]
        elif vor < 0.5:
            teile += [a * 0.3 * zischlaut(seed * 17 + k, r.random() < 0.5)]
        sd = r.uniform(0.11, 0.2)
        va, vb = r.choice(["a", "o", "e", "i", "u", "ä", "ɔ"]), r.choice(["ə", "a", "e", "o"])
        # weich einsetzend (Runde 31: Gorvans tiefe Silben mit hartem Einsatz hörte die Hörprobe als Knall)
        s = silbe(m, sd, seed * 7 + k, f * r.uniform(1.0, 1.08), f * r.uniform(0.88, 0.96), va, vb, hauch=hauch,
                  laut=[(0, 0), (min(0.045, sd * 0.3), 1), (sd * 0.7, 0.8), (sd, 0)])
        if fluestern > 0:
            w = fluester_silbe(sd, seed * 19 + k, m.p(), va, vb)
            s = norm((1 - fluestern) * norm(s) + fluestern * w)
        teile += [a * s, r.uniform(0.03, 0.09)]
        t += sd + 0.08
        k += 1
    return natur.folge(teile, SR)


def textur(name: str, d: float, seed: int, staerke=None) -> np.ndarray:
    """Was das Element mitbringt: Glut, Funken, Kies, Eis, Laub, Wasser."""
    n = int(d * SR)
    env = natur.kurve(n, SR, staerke or [(0, 0), (d * 0.15, 1), (d * 0.75, 0.8), (d, 0)])
    r = rng(seed)
    if name == "fire":
        y = norm(crackle(d, seed, 60, lo=1500, hi=6500)[:n]) + 0.5 * hiss(d, seed + 1, 900, 4000, wellen=2)[:n]
    elif name == "lightning":
        y = norm(crackle(d, seed, 120, lo=2500, hi=9000)[:n])
        for k in range(int(r.integers(1, 4))):
            mix_at(y, zap(r.uniform(2500, 4000), r.uniform(600, 1200), r.uniform(0.05, 0.1), seed + 10 + k), r.uniform(0, d * 0.8),
                   r.uniform(0.3, 0.6))
    elif name == "earth":
        y = norm(crackle(d, seed, 220, lo=500, hi=3500)[:n])
    elif name == "ice":
        y = norm(eis(d, seed, 30)[:n]) + 0.4 * hiss(d, seed + 1, 3000, 9000, wellen=1)[:n]
    elif name == "nature":
        y = laub(d, seed, dichte=350)[:n]
    else:
        # Wasser rauscht und plätschert, dazu wenige Blasen (Runde 31: viele Blasen hörte die Hörprobe als Geräusch)
        z = filt(r.standard_normal(n), "band", [300, 3000], SR, 2)
        welle = 0.4 + 0.6 * natur.drift(n, SR, seed + 2, 1.0, 2.5).clip(0, 2) / 2
        y = norm(z * welle) + 0.35 * norm(bubbles(d, seed, 6, 200, 700, cycles=(4, 9))[:n])
    y = np.pad(y, (0, max(0, n - len(y))))[:n]
    return norm(y * env)


# (Runde 28: ein steigendes oder fallendes Rauschen als „Zauber“ unter der Stimme hörte die Hörprobe als schwappendes Wasser,
# Geräusch oder Explosion – die Magie tragen jetzt allein das Element und die Stimme)


# ====================================================================================================== Laute

def ruhe(name: str, seed: int) -> np.ndarray:
    """Vier Arten: eine geraunte Beschwörung, ein nachdenkliches „hm“, ein sammelnder Atemzug, geflüsterte Formeln."""
    m = MAGIER[name]
    r = rng(seed)
    art = seed % 4
    if art == 0:
        d = r.uniform(1.1, 1.5)
        v = formel(m, d, seed, 1.0, 0.92, 0.75, 0.6, hauch=max(0.5, m.hauch))
        y = leer(len(v) / SR + 0.5)
        mix_at(y, v, 0.0, 1.0)
        mix_at(y, textur(name, len(v) / SR, seed + 3), 0.0, 0.1)
        return y
    if art == 1:
        teile = [silbe(m, r.uniform(0.28, 0.36), seed, 1.0, 0.88, "u", "u", nase=0.95, hauch=0.2), r.uniform(0.15, 0.3),
                 0.55 * natur.atem(r.uniform(0.4, 0.55), seed + 1, groesse=m.groesse, vokal="ə", sr=SR)]
        y = natur.folge(teile + [0.3], SR)
        mix_at(y, textur(name, 0.8, seed + 3), 0.1, 0.12)
        return y
    if art == 2:
        # einatmen, dann ein langes, gehauchtes Ausatmen mit Stimme: er sammelt sich
        d = r.uniform(0.6, 0.8)
        teile = [0.5 * natur.atem(0.35, seed, ein=True, groesse=m.groesse, sr=SR), 0.05,
                 silbe(m, d, seed + 1, 1.02, 0.82, "a", "ə", hauch=0.75, laut=[(0, 0), (0.08, 1), (d * 0.5, 0.6), (d, 0)])]
        y = natur.folge(teile + [0.3], SR)
        mix_at(y, textur(name, len(y) / SR * 0.8, seed + 3), 0.2, 0.14)
        return y
    # geflüsterte Formeln (echtes Flüstern: nur Atem durch den Trakt)
    teile = []
    for k in range(int(r.integers(4, 7))):
        if r.random() < 0.4:
            teile += [0.4 * zischlaut(seed * 7 + k, r.random() < 0.55)]
        sd = r.uniform(0.1, 0.2)
        teile += [fluester_silbe(sd, seed * 5 + k, m.p(), r.choice(["a", "o", "e", "u", "i"]), r.choice(["ə", "a", "i"])),
                  r.uniform(0.03, 0.14)]
    y = natur.folge(teile + [0.3], SR)
    mix_at(y, textur(name, len(y) / SR * 0.8, seed + 3), 0.1, 0.12)
    return y


def schmerz(name: str, seed: int) -> np.ndarray:
    """Ein kurzer, gepresster Aufschrei: rasch hinauf, dann fallend; ein Funke des Elements stiebt."""
    m = MAGIER[name]
    r = rng(seed)
    d = r.uniform(0.2, 0.28)
    va, vb = [("a", "ə"), ("ä", "ə"), ("ʌ", "ə")][seed % 3]
    # (Runde 28: der tiefe Gorvan mit weitem Gleiten klang wie „Boing“, die Frauen rau wie eine Krähe)
    hoch, ende = (1.3, 1.0) if m.frau else ((1.5, 1.3) if m.f0 < 100 else (1.4, 1.0))
    v = natur.stimme(d, seed, f0=[(0, m.f0 * hoch), (d * 0.25, m.f0 * (hoch + 0.1 if m.f0 < 100 else hoch + 0.15)), (d, m.f0 * ende)],
                     vokale=[(0, va), (d, vb)],
                     groesse=m.groesse, rau=0.2 if m.frau else max(0.35, m.rau + 0.1), hauch=0.45 if m.frau else 0.35, jitter=0.02,
                     shimmer=0.08, neigung=m.neigung, knarren=0.2, lautstaerke=[(0, 0), (0.015, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)
    y = leer(d + 0.35)
    mix_at(y, 0.4 * hauchlaut(m, seed + 1, va, 0.03), 0.0, 1.0)
    mix_at(y, v, 0.02, 1.0)
    mix_at(y, textur(name, d + 0.15, seed + 2, [(0, 0), (0.02, 1), (d + 0.15, 0)]), 0.0, 0.12)
    return y


def tod(name: str, seed: int) -> np.ndarray:
    """Ein langer, fallender Schrei, der bricht; ein letzter Atem; die Macht des Elements verweht."""
    m = MAGIER[name]
    r = rng(seed)
    if m.frau:
        # die Frauen: ein Schrei, der bald fällt (Runde 31/32: ein Schrei, der lange hoch oben bleibt, hörte die Hörprobe bei den
        # Frauen als Krähe – gleich ob rau oder gehaucht)
        d = r.uniform(1.0, 1.3)
        v = natur.stimme(d, seed, f0=[(0, m.f0 * 1.45), (d * 0.15, m.f0 * 1.6), (d * 0.6, m.f0 * 1.0), (d, m.f0 * 0.6)],
                         vokale=[(0, "a"), (d * 0.5, "o"), (d, "ə")], groesse=m.groesse, rau=0.3, hauch=0.45, jitter=0.02, shimmer=0.1,
                         neigung=m.neigung, knarren=0.6, lautstaerke=[(0, 0), (0.04, 1), (d * 0.6, 0.7), (d, 0)], sr=SR)
    else:
        # die Männer: ein Schrei, der lange oben bleibt und dann bricht (Runde 30: einer, der gleich fiel, klang nur wie ein Seufzer)
        d = r.uniform(1.2, 1.5)
        v = natur.stimme(d, seed, f0=[(0, m.f0 * 1.55), (d * 0.12, m.f0 * 1.85), (d * 0.45, m.f0 * 1.6), (d * 0.75, m.f0 * 1.0),
                                      (d, m.f0 * 0.6)],
                         vokale=[(0, "a"), (d * 0.45, "a"), (d * 0.75, "o"), (d, "ə")], groesse=m.groesse, rau=max(0.4, m.rau + 0.1),
                         hauch=0.4, jitter=0.025, shimmer=0.1, neigung=m.neigung, knarren=0.6,
                         lautstaerke=[(0, 0), (0.04, 1), (d * 0.45, 0.85), (d * 0.75, 0.55), (d, 0)], sr=SR)
    y = leer(d + 2.0)
    mix_at(y, 0.4 * hauchlaut(m, seed + 4, "a", 0.06), 0.0, 1.0)
    mix_at(y, v, 0.04, 1.0)
    mix_at(y, 0.35 * natur.atem(0.6, seed + 1, groesse=m.groesse, vokal="ə", sr=SR), d + 0.1, 1.0)
    # (Runde 28: ein fallendes Rauschen als verwehender Zauber hörte die Hörprobe als Geräusch oder Explosion)
    if name == "ice":
        mix_at(y, eis_bruch(seed + 3, 0.6), d * 0.7, 0.22)
    mix_at(y, textur(name, d + 1.0, seed + 5, [(0, 0), (0.2, 0.5), (d, 1), (d + 1.0, 0)]), 0.0, 0.1)
    return y


def ruf(name: str, seed: int) -> np.ndarray:
    """
    Ein Zauberruf: ein kraftvolles „haa!“, „heyaa!“ oder „ho-haa!“, das fällt (wie ein Kampfruf); dazu das Element. (Runde 28:
    kurze Rufe mit hartem Einsatz hörte die Hörprobe als Knall oder Grunzen, ein steigendes Rauschen darunter als Geräusch, ein
    hohes „hya“ der Frauen als Krähe.)
    """
    m = MAGIER[name]
    r = rng(seed)
    art = seed % 3
    hoch = 1.2 if m.frau else 1.3
    d = r.uniform(0.42, 0.52)
    laut = [(0, 0), (0.03, 1), (d * 0.5, 0.85), (d, 0)]
    rau = m.rau + (0.05 if m.frau else 0.1)
    hauch = 0.4 if m.frau else 0.32
    if art == 0:
        teile = [0.5 * hauchlaut(m, seed, "a", 0.07), silbe(m, d, seed + 1, hoch, 0.95, "a", "a", fmitte=hoch + 0.12, hauch=hauch,
                                                             rau=rau, laut=laut)]
    elif art == 1:
        teile = [0.45 * hauchlaut(m, seed, "e", 0.06), silbe(m, d, seed + 1, hoch, 0.95, "e", "a", fmitte=hoch + 0.12, hauch=hauch,
                                                             rau=rau, laut=laut)]
    else:
        teile = [0.45 * hauchlaut(m, seed, "o", 0.06), silbe(m, 0.14, seed + 1, 1.05, 1.1, "o", "o", hauch=hauch), 0.05,
                 0.45 * hauchlaut(m, seed + 2, "a", 0.06), silbe(m, d * 0.85, seed + 3, hoch, 0.95, "a", "a", fmitte=hoch + 0.12,
                                                                hauch=hauch, rau=rau, laut=laut)]
    v = natur.folge(teile, SR)
    t = len(v) / SR
    y = leer(t + 0.5)
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, textur(name, t + 0.2, seed + 5, [(0, 0), (0.15, 0.5), (t, 1), (t + 0.2, 0)]), 0.05, 0.1)
    return y


def beschwoerung(name: str, seed: int) -> np.ndarray:
    """Eine Beschwörung: ein Raunen, das steigt und lauter wird und in einem langen Ruf endet; das Element wächst darunter."""
    m = MAGIER[name]
    r = rng(seed)
    d = r.uniform(1.2, 1.6)
    # (die Frauen ein wenig höher – Runde 31: Marena klang sonst wie ein Mann; noch höher klang Isolde wie Gesang)
    v1 = formel(m, d, seed, 0.98 if m.frau else 0.95, 1.18 if m.frau else 1.15, 0.5, 0.9, hauch=0.45, fluestern=0.25)
    if m.f0 < 100:
        v1 = filt(v1, "high", 110, SR, 2)
    e = r.uniform(0.5, 0.65)
    hoch = 1.2 if m.frau else 1.3
    va = ["a", "o"][seed % 2]
    tief = m.f0 < 100
    # (Runde 30–33: Gorvans Beschwörung hörte die Hörprobe als Knall – ohne das „h“ vor dem Ruf, ohne Kies und ohne Tiefen)
    v2 = natur.folge(([] if tief else [0.45 * hauchlaut(m, seed + 1, va, 0.06)])
                     + [silbe(m, e, seed + 2, hoch * 0.95, 0.95, va, "ə", fmitte=hoch + 0.1, hauch=0.4 if m.frau else 0.35,
                              rau=m.rau + (0.05 if m.frau else 0.1), laut=[(0, 0), (0.06 if tief else 0.04, 1), (e * 0.6, 0.85), (e, 0)],
                              knarren=0.2)], SR)
    y = leer(len(v1) / SR + len(v2) / SR + 0.9)
    mix_at(y, v1, 0.0, 0.9)
    t2 = len(v1) / SR + 0.05
    mix_at(y, v2, t2, 1.0)
    # (Runde 28: ein steigendes Rauschen als wachsender Zauber hörte die Hörprobe als schwappendes Wasser)
    if not tief:
        mix_at(y, textur(name, t2 + e + 0.3, seed + 4, [(0, 0), (t2, 0.6), (t2 + e * 0.3, 1), (t2 + e + 0.3, 0)]), 0.0, 0.12)
    else:
        y = filt(y, "high", 110, SR, 2)
    return y


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil), Pegel LUFS)
ARTEN = {"ambient": (ruhe, 4, (0.7, 0.14), -21.0), "hurt": (schmerz, 3, (0.7, 0.12), -15.0),
         "death": (tod, 2, (1.2, 0.18), -14.0), "cast": (ruf, 3, (0.9, 0.15), -14.0),
         "chant": (beschwoerung, 2, (1.2, 0.18), -14.0)}
SYNTH = {f"{el}_{art}": (fn, anz, raum, pegel) for el in MAGIER for art, (fn, anz, raum, pegel) in ARTEN.items()}
# Reichweite (Blöcke): Ruhe nah, Schmerz wie ein Mini-Boss, Tod und Beschwörung weit
WEIT = {"ambient": 16, "hurt": 24, "death": 48, "cast": 32, "chant": 48}
EVENTS = {f"entity.{el}_mage.{art}": (f"{el}_{art}", WEIT[art]) for el in MAGIER for art in ARTEN}


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def erzeuge(name: str, i: int) -> np.ndarray:
    fn, _count, space, level = SYNTH[name]
    el = name.rsplit("_", 1)[0]
    x = fn(el, 9400 + i * 53 + zlib.crc32(name.encode()) % 977)
    x = apply_room(x, room(SR, space[0], 5600 + i, stereo=False, damping=6000), space[1])
    x = filt(x, "high", 60.0, SR, 2)
    x = trim_tail(x, SR, -55.0)
    x = fade_edges(x, SR, 0.002, 0.05)
    return fit_lufs(x, level)


def render(name: str, preview: Path | None) -> list[str]:
    count = SYNTH[name][1]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = erzeuge(name, i)
        write_ogg(x.astype(np.float32), SR, out / f"{name}{i + 1}.ogg", quality=5.0)
        if preview is not None:
            from ambience import spectrogram
            spectrogram(x, SR, preview / f"{name}{i + 1}.png", f"{name}{i + 1}")
            from dsp import write_wav
            write_wav(x.astype(np.float32), SR, preview / f"{name}{i + 1}.wav")
    print(f"  {name}: {count} Varianten", flush=True)
    return files_of(name)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--preview", type=Path, help="Ordner für Spektrogramme")
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie fire_cast oder ein ganzes Element: ice)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    wahl = set(args.only or [])
    rendered = {}
    for name in SYNTH:
        if not wahl or name in wahl or name.rsplit("_", 1)[0] in wahl:
            rendered[name] = render(name, args.preview)
        else:
            rendered[name] = files_of(name)
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for key, (sound, reach) in EVENTS.items():
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": reach} for f in rendered[sound]],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(EVENTS)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
