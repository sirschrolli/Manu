#!/usr/bin/env python3
"""
Natürlichere Stimmen für die Bosse in Menschengestalt (4.0.7). Die Hörprobe aller Bossstimmen (Runde 29) hörte bei ihnen
Glocken, Theremin, Musik, Motor oder Explosion, wo eine Stimme sein sollte – hier entstehen ihre Stimmen neu aus natur.py
(Stimmlippen, Vokaltrakt, Atem), mit dem, was ihr Wesen ausmacht, leise darunter:

- der Zyklop: ein riesiger Mann – Murmeln und Schnüffeln, Schnarchen, Gebrüll, Grunzen, ein gequältes Heulen, ein „Hraah!“
- Malleus, der Glutschmied: tief und rau, ein schwerer Atem, darunter die Glut seiner Esse
- der Zerbrochene König: hohl und gebrochen, darunter Stein und Marmor
- Phasmor, der Leerwandlerkönig: hohl, mit Flüstern aus der Leere
- der Seelenhirte: ein hohler Atem durch den Widderschädel
- Kuno, der Raubritter: ein Krieger in Rüstung
- Sordin, der Kantor der Stille: summt ein tiefes „u“, stöhnt, seufzt
- Ignara, die Flammenpriesterin: betet, ruft, schreit – mit knisternden Flammen
- die Meerhexe: eine alte, raue Stimme, ein meckerndes Lachen, Blasen
- MissMystik: summt, kichert, schreit kurz auf
- Asteria: ein kurzer Schmerzensschrei

Aufruf (aus dem Projektordner):
    python3 tools/audio/boss_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/voice/<boss>_<art><n>.ogg
    Einträge "entity.<boss>.<art>" in assets/kingdomsatwar/sounds.json (die übrigen Klänge der Bosse bleiben bei ihren Skripten)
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
from dragon_sounds import fit_lufs  # noqa: E402
from dsp import write_ogg  # noqa: E402
from dungeon_voices import hiss, ketten, knochen, leer, stein  # noqa: E402
from folk_voices import P, fluester_silbe, mensch_ruhe, zischlaut  # noqa: E402
from monster_sounds import SR, bubbles, crackle, mix_at, norm, whisper  # noqa: E402
from wild_voices import sand  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/voice"


class V:
    """Eine Stimme: Grundton (Hz), Größe des Vokaltrakts, Klangfarbe (Neigung), Rauheit, Hauch, Unterharmonische, Zittern."""

    def __init__(self, f0: float, groesse: float, neigung: float, rau: float, hauch: float, unter: float = 0.0, jitter: float = 0.02,
                 frau: bool = False):
        self.f0, self.groesse, self.neigung, self.rau, self.hauch = f0, groesse, neigung, rau, hauch
        self.unter, self.jitter, self.frau = unter, jitter, frau

    def p(self) -> P:
        return P(self.f0, self.groesse, self.neigung, rau=self.rau, hauch=self.hauch)


ZYKLOP = V(100, 1.25, 0.42, 0.45, 0.35, unter=0.1)
MALLEUS = V(92, 1.3, 0.45, 0.55, 0.45, unter=0.12)
KOENIG = V(88, 1.25, 0.45, 0.6, 0.75, unter=0.15, jitter=0.04)
PHASMOR = V(104, 1.15, 0.42, 0.35, 0.65, jitter=0.03)
HIRTE = V(84, 1.3, 0.45, 0.6, 0.85, unter=0.15, jitter=0.05)
RITTER = V(112, 1.05, 0.42, 0.25, 0.3)
KANTOR = V(98, 1.1, 0.42, 0.2, 0.5)
IGNARA = V(215, 0.86, 0.33, 0.06, 0.35, frau=True)
HEXE = V(195, 0.88, 0.36, 0.3, 0.45, jitter=0.035, frau=True)
MYSTIK = V(232, 0.84, 0.31, 0.04, 0.3, frau=True)
ASTERIA = V(222, 0.86, 0.32, 0.05, 0.3, frau=True)


# ====================================================================================================== Bausteine

def stimme(v: V, d: float, seed: int, kurve, vokale, laut=None, rau: float | None = None, hauch: float | None = None, nase: float = 0.0,
           knarren: float = 0.0, vibrato: float = 0.0, groesse: float | None = None, unter: float | None = None) -> np.ndarray:
    """natur.stimme mit Kurven relativ zur Dauer (0…1) und Tonhöhe relativ zum Grundton der Stimme."""
    return natur.stimme(d, seed, f0=[(p * d, v.f0 * k) for p, k in kurve], vokale=[(p * d, x) for p, x in vokale],
                        groesse=v.groesse if groesse is None else groesse, nase=nase, rau=v.rau if rau is None else rau,
                        unter=v.unter if unter is None else unter, hauch=v.hauch if hauch is None else hauch, jitter=v.jitter,
                        shimmer=0.08, neigung=v.neigung, knarren=knarren, vibrato=vibrato, vibrato_hz=5.5,
                        lautstaerke=[(p * d, a) for p, a in (laut or [(0, 0), (0.08, 1), (0.7, 0.8), (1, 0)])], sr=SR)


def atem(v: V, d: float, seed: int, ein: bool = False, vokal: str = "a", schnauben: bool = False, hp: float = 150.0) -> np.ndarray:
    return filt(natur.atem(d, seed, ein=ein, groesse=v.groesse, vokal=vokal, schnauben=schnauben, sr=SR), "high", hp, SR, 2)


def h(v: V, seed: int, vokal: str = "a", d: float = 0.06) -> np.ndarray:
    """Ein „h“ vor dem Vokal."""
    return natur.atem(d, seed, groesse=v.groesse, vokal=vokal, sr=SR)


def schrei(v: V, d: float, seed: int, kurve, vokale, rau: float | None = None, hauch: float | None = None, knarren: float = 0.3,
           laut=None) -> np.ndarray:
    """Ein Schrei mit „h“ davor und weichem Einsatz."""
    s = stimme(v, d, seed, kurve, vokale, laut=laut or [(0, 0), (0.06, 1), (0.6, 0.85), (1, 0)], rau=rau, hauch=hauch, knarren=knarren)
    return natur.folge([0.45 * h(v, seed + 1, vokale[0][1]), s], SR)


def grunz(v: V, seed: int, d: float = 0.3, hoch: float = 1.35, rau: float | None = None, vokal: str = "ʌ") -> np.ndarray:
    """Ein kurzes, gepresstes Grunzen vor Schmerz."""
    return stimme(v, d, seed, [(0, hoch * 0.9), (0.3, hoch * 1.1), (1, hoch * 0.78)], [(0, vokal), (1, "ə")],
                  laut=[(0, 0), (0.06, 1), (0.5, 0.8), (1, 0)], rau=v.rau + 0.1 if rau is None else rau, knarren=0.35)


def hohl(v: V, d: float, seed: int, kurve, vokale, laut=None, atem_anteil: float = 0.6, knarren: float = 0.3) -> np.ndarray:
    """Eine hohle, gehauchte Stimme (Untote, Schädel): wenig Stimme, viel Atem durch einen weiten Rachen."""
    s = stimme(v, d, seed, kurve, vokale, laut=laut, hauch=0.95, knarren=knarren)
    a = natur.atem(d, seed + 1, groesse=v.groesse, vokal=vokale[0][1], sr=SR)
    n = min(len(s), len(a))
    return norm(0.55 * s[:n] + atem_anteil * a[:n])


def summen(v: V, d: float, seed: int, toene, laut=None) -> np.ndarray:
    """Mit geschlossenem Mund summen (ein „m“): Töne relativ zum Grundton, weich verbunden."""
    kurve = []
    for i, t in enumerate(toene):
        kurve += [(i / len(toene), t), ((i + 0.85) / len(toene), t)]
    return stimme(v, d, seed, kurve, [(0, "u"), (1, "u")], laut=laut or [(0, 0), (0.1, 1), (0.85, 0.85), (1, 0)], nase=0.95, rau=0.03,
                  hauch=max(0.2, v.hauch * 0.6))


def glut(d: float, seed: int, staerke=None) -> np.ndarray:
    n = int(d * SR)
    y = norm(crackle(d, seed, 50, lo=1500, hi=6500)[:n]) + 0.5 * hiss(d, seed + 1, 900, 4000, wellen=2)[:n]
    return norm(y * natur.kurve(n, SR, staerke or [(0, 0), (d * 0.2, 1), (d * 0.8, 0.8), (d, 0)]))


def ruestung(seed: int, kraft: float = 1.0) -> np.ndarray:
    """Plattenrüstung klirrt – gedämpft, mit dem Rasseln des Kettenhemds (Runde 39: der helle Panzerton klang wie eine Glocke,
    mehrere hintereinander wie Musik)."""
    p = filt(natur.aufschlag("panzer", seed, kraft=kraft, groesse=1.4), "low", 1600, SR, 2)
    k = ketten(0.18, seed + 1, 2, 0.3)
    n = max(len(p), len(k))
    return norm(np.pad(p, (0, n - len(p))) * 0.6 + np.pad(k, (0, n - len(k))) * 0.5)


def steine(d: float, seed: int, anzahl: int, groesse: float = 1.2) -> np.ndarray:
    """Gestein bröckelt: ein paar Brocken in unregelmäßigen Abständen über rieselndem Staub (Runde 39: viele gleiche Brocken in
    gleichem Abstand hörte die Hörprobe als Musik)."""
    r = rng(seed)
    y = leer(d + 0.6)
    mix_at(y, sand(d, seed + 1, 180), 0.0, 0.5)
    for k in range(anzahl):
        mix_at(y, stein(seed + 3 + k, groesse * r.uniform(0.7, 1.4)), r.uniform(0.0, d), r.uniform(0.3, 0.7))
    return norm(y)


def wasser(d: float, seed: int) -> np.ndarray:
    n = int(d * SR)
    r = rng(seed)
    z = filt(r.standard_normal(n), "band", [300, 3000], SR, 2)
    welle = 0.4 + 0.6 * natur.drift(n, SR, seed + 2, 1.0, 2.5).clip(0, 2) / 2
    return norm(norm(z * welle) + 0.3 * norm(bubbles(d, seed, 5, 200, 700, cycles=(4, 9))[:n]))


# ====================================================================================================== Zyklop

def zyklop_ruhe(seed: int) -> np.ndarray:
    """Er murmelt mit sich selbst („hmm … hoh“), schnüffelt (er wittert Menschen), grunzt, lacht tief in sich hinein."""
    v = ZYKLOP
    r = rng(seed)
    art = seed % 4
    if art == 0:
        teile = []
        for k in range(int(r.integers(2, 4))):
            teile += [0.55 * atem(v, r.uniform(0.08, 0.12), seed + k, ein=True, schnauben=True, hp=300), r.uniform(0.06, 0.12)]
        # (ein fragend steigendes „hm?“ hörte die Hörprobe als Musik)
        teile += [0.15, stimme(v, 0.35, seed, [(0, 1.0), (1, 0.9)], [(0, "u"), (1, "u")], nase=0.95, rau=0.25)]
    elif art == 1:
        teile = [stimme(v, r.uniform(0.3, 0.4), seed, [(0, 1.0), (1, 0.9)], [(0, "u"), (1, "u")], nase=0.95, rau=0.25), r.uniform(0.2, 0.35),
                 0.4 * h(v, seed + 1, "o"), stimme(v, r.uniform(0.3, 0.4), seed + 2, [(0, 1.05), (1, 0.82)], [(0, "o"), (1, "ə")])]
    elif art == 2:
        teile = [0.6 * atem(v, r.uniform(0.5, 0.7), seed, vokal="ə", hp=200), 0.05, grunz(v, seed + 1, 0.28, 1.0, vokal="ə")]
    else:
        teile = [0.3 * h(v, seed, "ʌ")]
        for k in range(int(r.integers(3, 5))):
            teile += [stimme(v, r.uniform(0.1, 0.13), seed * 3 + k, [(0, 1.1 - 0.04 * k), (1, 0.95 - 0.04 * k)], [(0, "ʌ"), (1, "ə")],
                             laut=[(0, 0), (0.25, 1), (0.6, 0.6), (1, 0)], hauch=0.6), r.uniform(0.05, 0.08)]
    return natur.folge(teile + [0.4], SR)


def zyklop_schnarchen(seed: int) -> np.ndarray:
    """Ein gewaltiges Schnarchen: das Gaumensegel flattert beim Einatmen, dann pustet er aus."""
    r = rng(seed)
    d = r.uniform(1.1, 1.5)
    ein = natur.knurren(d, seed, puls=r.uniform(24, 30), groesse=1.6, hauch=0.95, nase=0.7, dicht=1.0,
                        lautstaerke=[(0, 0), (d * 0.6, 1), (d * 0.9, 0.7), (d, 0)], sr=SR)
    aus = natur.atem(r.uniform(1.0, 1.3), seed + 1, groesse=1.6, vokal="ə", sr=SR)
    return natur.folge([0.8 * filt(ein, "low", 1800, SR, 2), r.uniform(0.2, 0.35), 0.45 * filt(aus, "high", 150, SR, 2), 0.3], SR)


def zyklop_gebruell(seed: int) -> np.ndarray:
    """Er holt tief Luft – dann brüllt er, lang und gewaltig, und es hallt über die Insel."""
    v = ZYKLOP
    r = rng(seed)
    d = r.uniform(1.5, 1.8)
    ein = 0.6 * atem(v, 0.45, seed, ein=True, hp=200)
    s = stimme(v, d, seed + 1, [(0, 1.3), (0.12, 1.75), (0.6, 1.65), (0.85, 1.35), (1, 1.0)], [(0, "o"), (0.12, "a"), (0.75, "a"), (1, "ɔ")],
               laut=[(0, 0), (0.06, 0.8), (0.15, 1), (0.75, 0.85), (1, 0)], rau=0.55, hauch=0.4, knarren=0.3)
    brust = natur.knurren(d, seed + 2, puls=34, groesse=1.5, hauch=0.7, nase=0.3,
                          lautstaerke=[(0, 0), (d * 0.15, 1), (d * 0.75, 0.8), (d, 0)], sr=SR)
    y = leer(0.5 + d + 1.0)
    mix_at(y, ein, 0.0, 1.0)
    mix_at(y, s, 0.45, 1.0)
    mix_at(y, filt(brust, "high", 120, SR, 2), 0.45, 0.35)
    return y


def zyklop_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes, wütendes „Hruh!“."""
    v = ZYKLOP
    r = rng(seed)
    return natur.folge([0.35 * h(v, seed, "u"), grunz(v, seed + 1, r.uniform(0.28, 0.36), 1.45, vokal=["ʌ", "o", "a"][seed % 3]), 0.3], SR)


def zyklop_geblendet(seed: int) -> np.ndarray:
    """Geblendet: ein langes, gequältes Heulen, das sich überschlägt und bricht – dann keucht er."""
    v = ZYKLOP
    r = rng(seed)
    d = r.uniform(1.4, 1.7)
    s = stimme(v, d, seed, [(0, 1.4), (0.1, 1.9), (0.35, 2.2), (0.6, 1.9), (0.85, 1.3), (1, 0.9)], [(0, "a"), (0.4, "a"), (0.8, "o"), (1, "u")],
               laut=[(0, 0), (0.05, 1), (0.6, 0.85), (1, 0)], rau=0.5, hauch=0.45, knarren=0.6)
    teile = [0.4 * h(v, seed + 1, "a"), s, 0.12]
    for k in range(int(r.integers(3, 5))):
        teile += [0.5 * atem(v, r.uniform(0.12, 0.18), seed + 5 + k, ein=k % 2 == 0, vokal="a", hp=250), r.uniform(0.05, 0.1)]
    return natur.folge(teile + [0.3], SR)


def zyklop_tod(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen – dann schlägt der gewaltige Leib auf, Staub rieselt."""
    v = ZYKLOP
    r = rng(seed)
    d = r.uniform(1.5, 1.9)
    s = stimme(v, d, seed, [(0, 1.4), (0.15, 1.6), (0.55, 1.1), (1, 0.6)], [(0, "a"), (0.4, "o"), (1, "u")],
               laut=[(0, 0), (0.05, 1), (0.55, 0.75), (1, 0)], rau=0.5, hauch=0.45, knarren=0.7)
    y = leer(d + 2.0)
    mix_at(y, 0.4 * h(v, seed + 1, "a"), 0.0, 1.0)
    mix_at(y, s, 0.05, 1.0)
    mix_at(y, 0.4 * atem(v, 0.7, seed + 2, vokal="ə"), d * 0.95, 1.0)
    mix_at(y, natur.aufschlag("erde", seed + 3, kraft=1.0, groesse=3.0), d + 0.45, 0.8)
    mix_at(y, sand(1.0, seed + 4, 200), d + 0.55, 0.25)
    return y


def zyklop_wurf(seed: int) -> np.ndarray:
    """
    Ein gepresstes „Hraah!“ aus voller Kraft – ein langes Grunzen wie vor Schmerz, nur mit offenem Mund. (Runde 39–41: mit einem
    „h“ davor, einem „hn“ durch die Nase oder höher gerufen hörte die Hörprobe einen Furz oder eine Krähe.)
    """
    v = ZYKLOP
    r = rng(seed)
    return natur.folge([grunz(v, seed, r.uniform(0.38, 0.45), 1.45, rau=0.55, vokal="a"), 0.3], SR)


# ====================================================================================================== Malleus

def malleus_ruhe(seed: int) -> np.ndarray:
    """Er atmet schwer und rasselnd; ab und zu brummt er; die Glut in seiner Brust knistert."""
    v = MALLEUS
    r = rng(seed)
    d = r.uniform(1.6, 2.1)
    y = leer(d + 0.6)
    mix_at(y, 0.6 * atem(v, d * 0.4, seed, ein=True, vokal="ə", hp=180), 0.0, 1.0)
    aus = natur.knurren(d * 0.55, seed + 1, puls=r.uniform(26, 32), groesse=1.3, hauch=0.85, nase=0.5,
                        lautstaerke=[(0, 0), (0.1, 1), (d * 0.4, 0.7), (d * 0.55, 0)], sr=SR)
    mix_at(y, filt(aus, "high", 140, SR, 2), d * 0.42, 0.8)
    if seed % 3 == 0:
        mix_at(y, stimme(v, 0.4, seed + 2, [(0, 1.0), (1, 0.9)], [(0, "u"), (1, "u")], nase=0.95, rau=0.4), d * 0.42, 0.5)
    mix_at(y, glut(d + 0.4, seed + 3), 0.0, 0.22)
    return y


def malleus_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes, wütendes Aufgrollen (kein Amboss mehr)."""
    v = MALLEUS
    r = rng(seed)
    g = grunz(v, seed, r.uniform(0.32, 0.42), 1.55, rau=0.5, vokal=["ʌ", "a", "o"][seed % 3])
    y = leer(len(g) / SR + 0.4)
    mix_at(y, 0.35 * h(v, seed + 1, "ʌ"), 0.0, 1.0)
    mix_at(y, g, 0.04, 1.0)
    mix_at(y, glut(0.5, seed + 2, [(0, 0), (0.02, 1), (0.5, 0)]), 0.0, 0.08)
    return y


def malleus_tod(seed: int) -> np.ndarray:
    """Ein letztes, sinkendes Brüllen wie sein Gebrüll, das bricht; die Esse in seiner Brust erlischt zischend, Staub rieselt."""
    v = MALLEUS
    d = 2.2
    laut = [(0, 0), (0.07, 1), (0.45, 0.85), (0.8, 0.4), (1, 0)]
    s = stimme(v, d, seed, [(0, 1.7), (0.15, 2.15), (0.45, 1.95), (0.75, 1.45), (1, 1.0)], [(0, "o"), (0.15, "a"), (0.45, "a"), (0.75, "o"), (1, "u")],
               laut=laut, rau=0.75, hauch=0.65, knarren=0.7, vibrato=0.03, groesse=1.55, unter=0.15)
    brust = natur.knurren(d, seed + 4, puls=34, groesse=1.6, hauch=0.7, nase=0.3, lautstaerke=[(p * d, a) for p, a in laut], sr=SR)
    y = leer(d + 2.2)
    mix_at(y, filt(s, "high", 120, SR, 2), 0.0, 1.0)
    mix_at(y, brust, 0.0, 0.35)
    mix_at(y, 0.6 * atem(v, 1.2, seed + 6, vokal="ə", hp=200), d * 0.95, 0.6)
    mix_at(y, hiss(1.6, seed + 2, 1200, 6000, wellen=1) * natur.kurve(int(1.6 * SR), SR, [(0, 0), (0.2, 1), (1.6, 0)]), d * 0.7, 0.3)
    mix_at(y, sand(1.2, seed + 5, 200), d * 0.8, 0.3)
    mix_at(y, glut(d, seed + 3, [(0, 0.6), (d * 0.6, 1), (d, 0)]), 0.0, 0.18)
    return y


def malleus_gebruell(seed: int) -> np.ndarray:
    """
    Sein Brüllen wie das eines großen Tiers: ein rauer, gehauchter Schrei um 200 Hz durch einen weiten Rachen, mit leichtem
    Zittern, darunter ein Knurren aus der Brust und die fauchende Esse. (Runde 39/40: ein menschlich tiefes Brüllen um
    120–200 Hz hörte die Hörprobe als Geräusch – wie bei den Drachen kommt die Größe aus Knurren und Atem.)
    """
    v = MALLEUS
    r = rng(seed)
    d = r.uniform(1.6, 2.0)
    s = stimme(v, d, seed, [(0, 1.6), (0.15, 2.2), (0.6, 2.1), (0.85, 1.75), (1, 1.3)], [(0, "o"), (0.15, "a"), (0.75, "a"), (1, "ɔ")],
               laut=[(0, 0), (0.08, 0.7), (0.18, 1), (0.75, 0.85), (1, 0)], rau=0.75, hauch=0.65, knarren=0.3, vibrato=0.03,
               groesse=1.55, unter=0.15)
    brust = natur.knurren(d, seed + 1, puls=36, groesse=1.6, hauch=0.7, nase=0.3, lautstaerke=[(0, 0), (d * 0.18, 1), (d * 0.8, 0.8), (d, 0)], sr=SR)
    y = leer(d + 1.2)
    mix_at(y, filt(s, "high", 120, SR, 2), 0.0, 1.0)
    mix_at(y, brust, 0.0, 0.4)
    mix_at(y, atem(v, d, seed + 4, vokal="a", hp=200), 0.0, 0.3)
    mix_at(y, glut(d + 0.4, seed + 2), 0.0, 0.18)
    return y


def malleus_ruf(seed: int) -> np.ndarray:
    """Er ruft seine Gesellen: ein tiefer, hallender Ruf in zwei Silben („Hoo-oo!“)."""
    v = MALLEUS
    r = rng(seed)
    d1, d2 = r.uniform(0.25, 0.32), r.uniform(0.7, 0.9)
    a = stimme(v, d1, seed, [(0, 1.3), (1, 1.4)], [(0, "o"), (1, "o")], laut=[(0, 0), (0.15, 1), (0.8, 0.8), (1, 0)], rau=0.4)
    b = stimme(v, d2, seed + 1, [(0, 1.5), (0.3, 1.6), (1, 1.2)], [(0, "o"), (0.5, "a"), (1, "o")], laut=[(0, 0), (0.08, 1), (0.7, 0.85), (1, 0)],
               rau=0.45, knarren=0.2)
    return natur.folge([0.4 * h(v, seed + 2, "o"), a, 0.06, b, 0.6], SR)


# ====================================================================================================== Zerbrochener König

def koenig_ruhe(seed: int) -> np.ndarray:
    """Ein tiefes, trauerndes Raunen; Steinsplitter rieseln von ihm (kein Chor, keine Glocken mehr)."""
    v = KOENIG
    r = rng(seed)
    d = r.uniform(1.6, 2.1)
    y = leer(d + 0.7)
    mix_at(y, hohl(v, d, seed, [(0, 1.0), (0.4, 1.1), (1, 0.85)], [(0, "o"), (0.5, "a"), (1, "u")], laut=[(0, 0), (0.2, 1), (0.75, 0.8), (1, 0)]),
           0.0, 1.0)
    mix_at(y, sand(d * 0.6, seed + 1, 120), r.uniform(0.2, d * 0.4), 0.2)
    return y


def koenig_schmerz(seed: int) -> np.ndarray:
    """Marmor bricht, dazu ein kurzes, tiefes, hohles Stöhnen."""
    v = KOENIG
    r = rng(seed)
    y = leer(0.9)
    # nur Staub rieselt (Runde 39–41: ein Steinbrocken oder knackender Marmor dazu klang wie eine Explosion)
    mix_at(y, sand(0.5, seed, 160), 0.05, 0.2)
    mix_at(y, hohl(v, r.uniform(0.4, 0.5), seed + 1, [(0, 1.4), (0.3, 1.55), (1, 1.05)], [(0, "a"), (1, "ə")],
                   laut=[(0, 0), (0.08, 1), (0.5, 0.8), (1, 0)], atem_anteil=0.45, knarren=0.5), 0.02, 1.0)
    return y


def koenig_tod(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Klagen, das bricht; Stein bricht, Trümmer fallen."""
    v = KOENIG
    d = 1.6
    y = leer(d + 2.0)
    # mehr Stimme als Atem, nur Staub (Runde 39: fast nur gehaucht klang es nicht natürlich, Runde 40: mit Steinbrocken nach Musik)
    mix_at(y, 0.4 * h(v, seed + 1, "a"), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed, [(0, 1.5), (0.15, 1.75), (0.6, 1.1), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "u")],
                     laut=[(0, 0), (0.05, 1), (0.6, 0.75), (1, 0)], hauch=0.6, knarren=0.7), 0.05, 1.0)
    mix_at(y, sand(1.6, seed + 3, 260), d * 0.6, 0.35)
    return y


def koenig_erwachen(seed: int) -> np.ndarray:
    """Er erwacht: ein tiefer Atemzug, Trümmer rücken zusammen, dann erhebt sich seine Stimme zu einem Schrei."""
    v = KOENIG
    y = leer(4.2)
    mix_at(y, 0.6 * atem(v, 0.9, seed, ein=True, vokal="o", hp=150), 0.0, 1.0)
    mix_at(y, steine(1.0, seed + 5, 5, 0.8), 0.2, 0.4)
    mix_at(y, hohl(v, 1.8, seed + 1, [(0, 1.2), (0.2, 1.7), (0.7, 1.6), (1, 1.1)], [(0, "o"), (0.2, "a"), (1, "a")],
                   laut=[(0, 0), (0.15, 1), (0.8, 0.85), (1, 0)], atem_anteil=0.4, knarren=0.3), 1.2, 1.0)
    return y


def koenig_gebruell(seed: int) -> np.ndarray:
    """Ein gewaltiger, rauer, hohler Schrei mit Atem."""
    v = KOENIG
    r = rng(seed)
    d = r.uniform(1.4, 1.8)
    s = hohl(v, d, seed, [(0, 1.3), (0.15, 1.8), (0.6, 1.7), (1, 1.0)], [(0, "o"), (0.15, "a"), (0.8, "a"), (1, "ɔ")],
             laut=[(0, 0), (0.1, 1), (0.75, 0.85), (1, 0)], atem_anteil=0.35, knarren=0.3)
    brust = natur.knurren(d, seed + 1, puls=30, groesse=1.5, hauch=0.8, nase=0.3, lautstaerke=[(0, 0), (d * 0.15, 1), (d * 0.8, 0.8), (d, 0)], sr=SR)
    y = leer(d + 1.0)
    mix_at(y, s, 0.0, 1.0)
    mix_at(y, filt(brust, "high", 120, SR, 2), 0.0, 0.3)
    return y


# ====================================================================================================== Phasmor

def phasmor_ruhe(seed: int) -> np.ndarray:
    """Er atmet hohl durch den Helm; aus der Leere flüstert es."""
    v = PHASMOR
    r = rng(seed)
    d = r.uniform(1.5, 2.0)
    y = leer(d + 0.6)
    if seed % 2 == 0:
        mix_at(y, hohl(v, d * 0.7, seed, [(0, 1.0), (0.5, 1.05), (1, 0.85)], [(0, "o"), (1, "ə")], laut=[(0, 0), (0.25, 1), (0.8, 0.7), (1, 0)]),
               0.0, 1.0)
    else:
        mix_at(y, 0.7 * atem(v, d * 0.4, seed, ein=True, vokal="o"), 0.0, 1.0)
        mix_at(y, 0.7 * atem(v, d * 0.5, seed + 1, vokal="ə"), d * 0.45, 1.0)
    mix_at(y, whisper(d, seed + 2, [(0, 0), (0.3, 1), (0.8, 0.8), (1, 0)], rate=4.0, shift=1.0), 0.1, 0.3)
    return y


def phasmor_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes, gepresstes Knurren hinter dem Helm."""
    v = PHASMOR
    r = rng(seed)
    return natur.folge([0.3 * h(v, seed, "ʌ"), grunz(v, seed + 1, r.uniform(0.28, 0.36), 1.45, rau=0.55, vokal=["ʌ", "a", "o"][seed % 3]), 0.3], SR)


def phasmor_tod(seed: int) -> np.ndarray:
    """Ein langes, fallendes Stöhnen; die Leere saugt ihn ein (ein Flüstern, das verweht)."""
    v = PHASMOR
    d = 1.8
    y = leer(d + 1.6)
    mix_at(y, 0.4 * h(v, seed, "a"), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.55), (0.12, 1.8), (0.55, 1.2), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "u")],
                     laut=[(0, 0), (0.05, 1), (0.6, 0.75), (1, 0)], rau=0.45, hauch=0.55, knarren=0.7), 0.05, 1.0)
    mix_at(y, whisper(2.4, seed + 2, [(0, 0), (0.3, 1), (0.7, 0.6), (1, 0)], rate=4.5, shift=0.9), d * 0.4, 0.35)
    return y


def phasmor_erwachen(seed: int) -> np.ndarray:
    """Er holt Atem, reißt die Klinge aus dem Stein (Knirschen) und brüllt."""
    v = PHASMOR
    y = leer(3.6)
    mix_at(y, 0.6 * atem(v, 0.7, seed, ein=True, vokal="a"), 0.0, 1.0)
    mix_at(y, sand(0.5, seed + 1, 300), 0.65, 0.35)
    mix_at(y, stein(seed + 2, 0.9), 0.75, 0.4)
    s = stimme(v, 1.4, seed + 3, [(0, 1.3), (0.12, 1.8), (0.65, 1.7), (1, 1.1)], [(0, "o"), (0.12, "a"), (0.8, "a"), (1, "ɔ")],
               laut=[(0, 0), (0.08, 1), (0.75, 0.85), (1, 0)], rau=0.5, hauch=0.5, knarren=0.3)
    mix_at(y, s, 0.95, 1.0)
    return y


# ====================================================================================================== Seelenhirte

def hirte_ruhe(seed: int) -> np.ndarray:
    """Ein tiefer, hohler Atemzug durch den Widderschädel, ein und aus; Seelen flüstern."""
    v = HIRTE
    r = rng(seed)
    d = r.uniform(1.8, 2.3)
    y = leer(d + 0.6)
    mix_at(y, 0.7 * atem(v, d * 0.4, seed, ein=True, vokal="o", hp=120), 0.0, 1.0)
    mix_at(y, hohl(v, d * 0.55, seed + 1, [(0, 1.0), (1, 0.85)], [(0, "o"), (1, "u")], laut=[(0, 0), (0.2, 1), (0.7, 0.7), (1, 0)],
                   atem_anteil=0.8), d * 0.42, 0.9)
    mix_at(y, whisper(d, seed + 2, [(0, 0), (0.3, 1), (0.8, 0.8), (1, 0)], rate=4.5, shift=1.1), 0.2, 0.22)
    return y


def hirte_schmerz(seed: int) -> np.ndarray:
    """Knochen knacken, ein kurzes, hohles Stöhnen."""
    v = HIRTE
    r = rng(seed)
    y = leer(0.9)
    # (Runde 39: lautes Knochenknacken hörte die Hörprobe als Geräusch)
    mix_at(y, knochen(0.15, seed, int(r.integers(2, 4)), 0.6, (1, 2)), 0.0, 0.25)
    mix_at(y, hohl(v, r.uniform(0.4, 0.5), seed + 1, [(0, 1.5), (0.3, 1.65), (1, 1.1)], [(0, "o"), (1, "ə")],
                   laut=[(0, 0), (0.08, 1), (0.5, 0.8), (1, 0)], atem_anteil=0.45, knarren=0.5), 0.02, 1.0)
    return y


def hirte_tod(seed: int) -> np.ndarray:
    """Ein langer, sinkender Klagelaut, der in Wind zerfließt; die Seelen entweichen flüsternd."""
    v = HIRTE
    d = 2.2
    y = leer(d + 2.0)
    mix_at(y, hohl(v, d, seed, [(0, 1.6), (0.15, 1.8), (0.6, 1.2), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "u")],
                   laut=[(0, 0), (0.05, 1), (0.6, 0.75), (1, 0)], atem_anteil=0.5, knarren=0.7), 0.0, 1.0)
    mix_at(y, whisper(2.6, seed + 1, [(0, 0), (0.3, 1), (0.7, 0.7), (1, 0)], rate=5.0, shift=1.2), d * 0.5, 0.35)
    mix_at(y, knochen(0.8, seed + 2, 8, 0.6, (1.0, 2.6)), d * 0.85, 0.5)
    return y


def hirte_erwachen(seed: int) -> np.ndarray:
    """Ein langer Atemzug – dann ein anschwellendes, hohles Grollen."""
    v = HIRTE
    y = leer(3.4)
    mix_at(y, 0.7 * atem(v, 0.9, seed, ein=True, vokal="o", hp=120), 0.0, 1.0)
    mix_at(y, hohl(v, 1.6, seed + 1, [(0, 1.0), (0.4, 1.35), (1, 1.15)], [(0, "o"), (0.5, "a"), (1, "o")], laut=[(0, 0), (0.4, 1), (0.85, 0.9), (1, 0)],
                   atem_anteil=0.5, knarren=0.3), 0.95, 1.0)
    return y


def hirte_zorn(seed: int) -> np.ndarray:
    """Sein Zorn: ein rauer, hohler Schrei."""
    v = HIRTE
    d = 1.5
    y = leer(d + 1.0)
    mix_at(y, 0.4 * h(v, seed, "a"), 0.0, 1.0)
    # mehr Stimme (Runde 39: fast nur Atem hörte die Hörprobe als Schnauben)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.5), (0.12, 2.1), (0.6, 1.95), (1, 1.3)], [(0, "a"), (0.7, "a"), (1, "ɔ")],
                     laut=[(0, 0), (0.08, 1), (0.75, 0.85), (1, 0)], hauch=0.6, rau=0.55, knarren=0.4), 0.05, 1.0)
    mix_at(y, 0.4 * atem(v, d, seed + 2, vokal="a"), 0.05, 1.0)
    return y


# ====================================================================================================== Raubritter

def ritter_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes, raues Grunzen (Runde 39–41: jeder Ton der Rüstung klang wie eine Glocke, ein dumpfer Schlag wie ein Knall)."""
    v = RITTER
    r = rng(seed)
    return natur.folge([grunz(v, seed + 1, r.uniform(0.22, 0.3), 1.3, rau=0.35, vokal=["ʌ", "a", "o"][seed % 3]), 0.3], SR)


def ritter_tod(seed: int) -> np.ndarray:
    """Ein langes Stöhnen, das absinkt; er bricht dumpf zusammen."""
    v = RITTER
    d = 1.2
    y = leer(d + 1.6)
    mix_at(y, 0.4 * h(v, seed, "a"), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.45), (0.15, 1.6), (0.6, 1.0), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "ə")],
                     laut=[(0, 0), (0.04, 1), (0.6, 0.7), (1, 0)], rau=0.35, hauch=0.45, knarren=0.6), 0.04, 1.0)
    # er fällt zu Boden (Runde 41/42: dumpfe Schläge hörte die Hörprobe als Trommel und Musik)
    mix_at(y, natur.aufschlag("erde", seed + 7, kraft=0.7, groesse=2.0), d * 0.8, 0.45)
    return y


def ritter_ansturm(seed: int) -> np.ndarray:
    """Der Ansturm: ein Schlachtruf „hu-raah!“; die Rüstung klirrt."""
    v = RITTER
    r = rng(seed)
    d1, d2 = r.uniform(0.15, 0.2), r.uniform(0.6, 0.7)
    a = stimme(v, d1, seed, [(0, 1.35), (1, 1.5)], [(0, "u"), (1, "o")], laut=[(0, 0), (0.2, 0.8), (0.7, 0.7), (1, 0)], rau=0.12, hauch=0.35)
    b = stimme(v, d2, seed + 1, [(0, 1.7), (0.25, 1.9), (0.6, 1.75), (1, 1.3)], [(0, "a"), (0.7, "a"), (1, "ʌ")],
               laut=[(0, 0), (0.05, 1), (0.55, 0.85), (1, 0)], rau=0.12, hauch=0.35, knarren=0.15)
    v1 = natur.folge([0.4 * h(v, seed + 2, "u", 0.05), a, 0.03, 0.45 * h(v, seed + 3, "a", 0.05), b], SR)
    y = leer(len(v1) / SR + 0.5)
    mix_at(y, v1, 0.0, 1.0)
    # (Runde 39/40: Rüstungsschläge im Takt und rasselnde Ketten darunter hörte die Hörprobe als Musik – nur die Stimme)
    return y


# ====================================================================================================== Kantor

def kantor_ruhe(seed: int) -> np.ndarray:
    """Er summt ein tiefes „u“, lang und ruhig, das langsam sinkt; Tuch raschelt."""
    v = KANTOR
    r = rng(seed)
    d = r.uniform(1.6, 2.2)
    toene = [[1.0, 0.94], [1.0, 1.06, 1.0], [1.06, 1.0, 0.94]][seed % 3]
    y = leer(d + 0.6)
    mix_at(y, summen(v, d, seed, toene), 0.0, 1.0)
    return y


def kantor_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes Aufstöhnen."""
    v = KANTOR
    r = rng(seed)
    return natur.folge([0.35 * h(v, seed, "a"), grunz(v, seed + 1, r.uniform(0.3, 0.4), 1.45, rau=0.3, vokal=["a", "o", "ʌ"][seed % 3]), 0.3], SR)


def kantor_tod(seed: int) -> np.ndarray:
    """Ein letzter, langer Ton, der bricht, und ein Seufzen."""
    v = KANTOR
    d = 1.8
    y = leer(d + 1.6)
    mix_at(y, stimme(v, d, seed, [(0, 1.5), (0.5, 1.45), (0.8, 1.1), (1, 0.7)], [(0, "a"), (0.6, "a"), (1, "o")],
                     laut=[(0, 0), (0.08, 1), (0.6, 0.8), (1, 0)], rau=0.25, hauch=0.45, knarren=0.6, vibrato=0.012), 0.0, 1.0)
    mix_at(y, 0.5 * atem(v, 0.8, seed + 1, vokal="ə"), d + 0.1, 1.0)
    return y


# ====================================================================================================== Ignara

def ignara_gebet(seed: int) -> np.ndarray:
    """Sie betet vor dem Altar: eine geraunte Formel, die in einem gehaltenen Ton endet; die Flammen knistern."""
    v = IGNARA
    r = rng(seed)
    teile = []
    t = 0.0
    k = 0
    d = r.uniform(1.8, 2.3)
    while t < d:
        sd = r.uniform(0.14, 0.24)
        va, vb = r.choice(["a", "o", "e", "i", "ä"]), r.choice(["ə", "a", "e"])
        teile += [stimme(v, sd, seed * 7 + k, [(0, 1.0 + 0.02 * k), (1, 0.92 + 0.02 * k)], [(0, va), (1, vb)],
                         laut=[(0, 0), (0.25, 1), (0.7, 0.8), (1, 0)], hauch=0.5), r.uniform(0.04, 0.1)]
        t += sd + 0.07
        k += 1
    teile += [stimme(v, 0.7, seed + 99, [(0, 1.1), (0.7, 1.08), (1, 0.95)], [(0, "a"), (1, "ə")], laut=[(0, 0), (0.1, 1), (0.7, 0.8), (1, 0)],
                     hauch=0.45, vibrato=0.01)]
    s = natur.folge(teile + [0.4], SR)
    y = leer(len(s) / SR)
    mix_at(y, s, 0.0, 1.0)
    mix_at(y, glut(len(s) / SR, seed + 3), 0.0, 0.12)
    return y


def ignara_schmerz(seed: int) -> np.ndarray:
    """Ein scharfes Einatmen und ein kurzer Schmerzlaut; die Flammen fauchen auf."""
    v = IGNARA
    r = rng(seed)
    d = r.uniform(0.22, 0.28)
    s = stimme(v, d, seed, [(0, 1.3), (0.25, 1.45), (1, 1.0)], [(0, ["a", "ä", "ʌ"][seed % 3]), (1, "ə")],
               laut=[(0, 0), (0.06, 1), (0.5, 0.7), (1, 0)], rau=0.15, hauch=0.45, knarren=0.2)
    y = leer(d + 0.5)
    mix_at(y, 0.45 * atem(v, 0.1, seed + 1, ein=True, vokal="i", hp=300), 0.0, 1.0)
    mix_at(y, s, 0.1, 1.0)
    mix_at(y, glut(0.5, seed + 2, [(0, 0), (0.03, 1), (0.5, 0)]), 0.08, 0.12)
    return y


def ignara_tod(seed: int) -> np.ndarray:
    """Ein langer Klagelaut, der bald fällt; die Flammen verlöschen zischend."""
    v = IGNARA
    d = 1.3
    y = leer(d + 1.8)
    mix_at(y, 0.4 * h(v, seed, "a"), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.45), (0.15, 1.6), (0.6, 1.0), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "ə")],
                     laut=[(0, 0), (0.04, 1), (0.6, 0.7), (1, 0)], rau=0.3, hauch=0.45, knarren=0.6), 0.05, 1.0)
    mix_at(y, hiss(1.4, seed + 2, 1500, 7000, wellen=1) * natur.kurve(int(1.4 * SR), SR, [(0, 0), (0.2, 1), (1.4, 0)]), d * 0.6, 0.25)
    mix_at(y, glut(d + 0.5, seed + 3, [(0, 0.8), (d, 1), (d + 0.5, 0)]), 0.0, 0.15)
    return y


def ignara_erwachen(seed: int) -> np.ndarray:
    """Sie holt tief Atem, ihre Stimme steigt zu einem Ruf – und die Flammen schießen empor."""
    v = IGNARA
    y = leer(3.4)
    mix_at(y, 0.5 * atem(v, 0.6, seed, ein=True, vokal="a"), 0.0, 1.0)
    s = stimme(v, 1.4, seed + 1, [(0, 1.0), (0.5, 1.2), (0.8, 1.25), (1, 1.0)], [(0, "a"), (0.6, "a"), (1, "ə")],
               laut=[(0, 0), (0.3, 0.8), (0.6, 1), (1, 0)], hauch=0.4, vibrato=0.01)
    mix_at(y, s, 0.6, 1.0)
    mix_at(y, glut(2.0, seed + 2, [(0, 0), (1.0, 0.4), (1.4, 1), (2.0, 0)]), 0.8, 0.3)
    return y


def ignara_ruf(seed: int) -> np.ndarray:
    """Sie ruft die Glutgeister: ein befehlender Ruf in zwei Silben („he-yaa!“)."""
    v = IGNARA
    r = rng(seed)
    a = stimme(v, 0.14, seed, [(0, 1.15), (1, 1.2)], [(0, "e"), (1, "e")], laut=[(0, 0), (0.2, 0.9), (0.8, 0.8), (1, 0)], hauch=0.4)
    b = stimme(v, r.uniform(0.5, 0.6), seed + 1, [(0, 1.25), (0.3, 1.32), (1, 0.95)], [(0, "a"), (0.7, "a"), (1, "ə")],
               laut=[(0, 0), (0.05, 1), (0.55, 0.85), (1, 0)], hauch=0.4, rau=0.1)
    s = natur.folge([0.45 * h(v, seed + 2, "e"), a, 0.03, b, 0.4], SR)
    y = leer(len(s) / SR)
    mix_at(y, s, 0.0, 1.0)
    mix_at(y, glut(len(s) / SR, seed + 3), 0.1, 0.18)
    return y


# ====================================================================================================== Meerhexe

def hexe_ruhe(seed: int) -> np.ndarray:
    """Sie murmelt eine Beschwörung, halb geflüstert, rau und alt; ein paar Blasen steigen."""
    v = HEXE
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(5, 8))):
        sd = r.uniform(0.12, 0.2)
        va, vb = r.choice(["a", "o", "e", "i", "u"]), r.choice(["ə", "a", "i"])
        if r.random() < 0.4:
            teile += [0.35 * zischlaut(seed * 7 + k, r.random() < 0.5)]
        if r.random() < 0.45:
            teile += [fluester_silbe(sd, seed * 5 + k, v.p(), va, vb)]
        else:
            teile += [stimme(v, sd, seed * 3 + k, [(0, 1.05), (1, 0.92)], [(0, va), (1, vb)], laut=[(0, 0), (0.25, 0.8), (0.7, 0.7), (1, 0)],
                             hauch=0.6)]
        teile += [r.uniform(0.04, 0.14)]
    s = natur.folge(teile + [0.4], SR)
    y = leer(len(s) / SR)
    mix_at(y, s, 0.0, 1.0)
    mix_at(y, wasser(len(s) / SR, seed + 3), 0.0, 0.12)
    return y


def hexe_schmerz(seed: int) -> np.ndarray:
    """Sie faucht und schreit kurz auf."""
    v = HEXE
    r = rng(seed)
    d = r.uniform(0.22, 0.28)
    y = leer(d + 0.6)
    mix_at(y, 0.5 * filt(natur.atem(0.22, seed, groesse=v.groesse, vokal="i", sr=SR), "high", 1200, SR, 2), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.3), (0.25, 1.45), (1, 1.0)], [(0, "a"), (1, "ə")], laut=[(0, 0), (0.06, 1), (0.5, 0.7), (1, 0)],
                     rau=0.25, hauch=0.5, knarren=0.3), 0.12, 0.9)
    return y


def hexe_tod(seed: int) -> np.ndarray:
    """Ein langer Klagelaut, der in Gurgeln und aufsteigende Blasen zerfließt."""
    v = HEXE
    d = 1.3
    y = leer(d + 2.0)
    mix_at(y, 0.4 * h(v, seed, "a"), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.45), (0.15, 1.6), (0.6, 1.0), (1, 0.6)], [(0, "a"), (0.5, "o"), (1, "u")],
                     laut=[(0, 0), (0.04, 1), (0.6, 0.7), (1, 0)], rau=0.3, hauch=0.5, knarren=0.6), 0.05, 1.0)
    mix_at(y, norm(bubbles(1.6, seed + 2, 14, 200, 800, cycles=(4, 9))), d * 0.8, 0.35)
    return y


def hexe_erwachen(seed: int) -> np.ndarray:
    """Ein tiefer Atemzug und ein steigendes, raues Summen – sie öffnet die Augen."""
    v = HEXE
    y = leer(3.0)
    mix_at(y, 0.5 * atem(v, 0.7, seed, ein=True, vokal="o"), 0.0, 1.0)
    mix_at(y, stimme(v, 1.4, seed + 1, [(0, 0.9), (0.6, 1.05), (1, 1.0)], [(0, "u"), (1, "u")], laut=[(0, 0), (0.3, 0.9), (0.85, 0.9), (1, 0)],
                     nase=0.95, rau=0.2, hauch=0.4), 0.65, 1.0)
    mix_at(y, wasser(2.2, seed + 2), 0.4, 0.12)
    return y


def hexe_lachen(seed: int) -> np.ndarray:
    """Ein meckerndes Lachen: kurze, gehauchte, fallende Silben („he-he-he“), heiser."""
    v = HEXE
    r = rng(seed)
    teile = [0.4 * atem(v, 0.12, seed + 9, ein=True, vokal="e"), 0.03]
    for k in range(int(r.integers(5, 8))):
        d = r.uniform(0.09, 0.12)
        teile += [natur.folge([0.35 * h(v, seed * 5 + k, "e", 0.03),
                               stimme(v, d, seed * 3 + k, [(0, 1.35 - 0.04 * k), (1, 1.2 - 0.04 * k)], [(0, "e"), (1, "ə")],
                                      laut=[(0, 0), (0.2, 1), (0.6, 0.6), (1, 0)], rau=0.3, hauch=0.65)], SR) * (1.0 - 0.06 * k),
                  r.uniform(0.04, 0.07)]
    s = natur.folge(teile + [0.4], SR)
    y = leer(len(s) / SR)
    mix_at(y, s, 0.0, 1.0)
    return y


def hexe_zorn(seed: int) -> np.ndarray:
    """Ihr Zorn: ein rauer Schrei, der bald fällt; darunter gurgelt das Wasser."""
    v = HEXE
    d = 0.9
    y = leer(d + 1.0)
    # ein Fauchen, dann ein Schrei, der bald fällt (Runde 39: lange oben klang er nach Krähe)
    mix_at(y, 0.6 * filt(natur.atem(0.3, seed + 3, groesse=v.groesse, vokal="i", sr=SR), "high", 1200, SR, 2), 0.0, 1.0)
    mix_at(y, stimme(v, d, seed + 1, [(0, 1.4), (0.12, 1.6), (0.45, 1.25), (1, 0.85)], [(0, "a"), (0.5, "a"), (1, "ə")],
                     laut=[(0, 0), (0.05, 1), (0.5, 0.75), (1, 0)], rau=0.2, hauch=0.55, knarren=0.4), 0.2, 1.0)
    mix_at(y, wasser(d + 0.6, seed + 2), 0.0, 0.12)
    return y


# ====================================================================================================== MissMystik

def mystik_ruhe(seed: int) -> np.ndarray:
    """
    Die Laute der Frauenstimme aus 4.0.4 („hm“, „hm?“, „mh-hm“, ein Seufzer, „na ja“) in ihrer hellen Stimmlage. (Runde 39–42: eine
    gesummte Melodie – hoch und nasal wie eine Mücke, tiefer und gehaucht wie Musik – und eigene „mm-hm“ oder ein gehauchtes Lachen
    hörte die Hörprobe als Musik, Mann oder Geräusch.)
    """
    return mensch_ruhe(seed, MYSTIK.p())


def mystik_lachen(seed: int) -> np.ndarray:
    """Ihr Kichern: vier, fünf helle, gehauchte Silben („hi-hi-hi“), fallend."""
    v = MYSTIK
    r = rng(seed)
    teile = [0.4 * atem(v, 0.12, seed + 9, ein=True, vokal="i"), 0.03]
    for k in range(int(r.integers(4, 6))):
        d = r.uniform(0.08, 0.11)
        teile += [natur.folge([0.4 * h(v, seed * 5 + k, "i", 0.03),
                               stimme(v, d, seed * 3 + k, [(0, 1.3 - 0.05 * k), (1, 1.18 - 0.05 * k)], [(0, "i"), (1, "ə")],
                                      laut=[(0, 0), (0.2, 1), (0.6, 0.6), (1, 0)], hauch=0.6)], SR) * (1.0 - 0.07 * k),
                  r.uniform(0.04, 0.07)]
    return natur.folge(teile + [0.3], SR)


def mystik_schmerz(seed: int) -> np.ndarray:
    """Ein kurzer, heller Aufschrei („ah!“) – ohne Glockenton."""
    v = MYSTIK
    r = rng(seed)
    d = r.uniform(0.2, 0.26)
    s = stimme(v, d, seed, [(0, 1.3), (0.25, 1.45), (1, 1.0)], [(0, ["a", "ä", "ʌ"][seed % 3]), (1, "ə")],
               laut=[(0, 0), (0.06, 1), (0.5, 0.7), (1, 0)], rau=0.12, hauch=0.45, knarren=0.2)
    return natur.folge([0.4 * h(v, seed + 1, "a", 0.04), s, 0.3], SR)


# ====================================================================================================== Asteria

def asteria_schmerz(seed: int) -> np.ndarray:
    """Ein kurzer Schmerzensschrei; die Rüstung klirrt leise."""
    v = ASTERIA
    r = rng(seed)
    d = r.uniform(0.22, 0.28)
    s = stimme(v, d, seed, [(0, 1.3), (0.25, 1.45), (1, 1.0)], [(0, ["a", "ä", "ʌ"][seed % 3]), (1, "ə")],
               laut=[(0, 0), (0.06, 1), (0.5, 0.7), (1, 0)], rau=0.15, hauch=0.45, knarren=0.2)
    y = leer(d + 0.5)
    mix_at(y, 0.4 * h(v, seed + 1, "a", 0.04), 0.0, 1.0)
    mix_at(y, s, 0.04, 1.0)
    mix_at(y, ruestung(seed + 2, 0.5), 0.0, 0.2)
    return y


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil), Pegel LUFS, Reichweite in Blöcken)
SYNTH = {
    "cyclops_ambient": (zyklop_ruhe, 4, (0.8, 0.14), -20.0, 24),
    "cyclops_snore": (zyklop_schnarchen, 3, (0.8, 0.16), -21.0, 16),
    "cyclops_roar": (zyklop_gebruell, 2, (1.4, 0.22), -14.0, 64),
    "cyclops_hurt": (zyklop_schmerz, 3, (0.7, 0.12), -16.0, 24),
    "cyclops_blind": (zyklop_geblendet, 2, (1.2, 0.2), -14.5, 48),
    "cyclops_death": (zyklop_tod, 2, (1.1, 0.18), -15.0, 32),
    "cyclops_throw": (zyklop_wurf, 3, (0.7, 0.12), -16.0, 24),
    "glutschmied_ambient": (malleus_ruhe, 3, (1.2, 0.22), -22.0, 24),
    "glutschmied_hurt": (malleus_schmerz, 3, (1.0, 0.18), -17.0, 32),
    "glutschmied_death": (malleus_tod, 1, (1.8, 0.3), -14.0, 64),
    "glutschmied_roar": (malleus_gebruell, 2, (1.8, 0.3), -14.0, 64),
    "glutschmied_call": (malleus_ruf, 2, (1.4, 0.25), -15.0, 64),
    "shattered_king_ambient": (koenig_ruhe, 3, (2.2, 0.32), -17.0, 48),
    "shattered_king_hurt": (koenig_schmerz, 3, (1.2, 0.2), -14.0, 40),
    "shattered_king_death": (koenig_tod, 1, (2.6, 0.35), -13.0, 96),
    "shattered_king_awaken": (koenig_erwachen, 1, (2.6, 0.35), -13.0, 96),
    "shattered_king_roar": (koenig_gebruell, 2, (2.4, 0.3), -12.0, 96),
    "phasmor_ambient": (phasmor_ruhe, 3, (1.4, 0.28), -20.0, 24),
    "phasmor_hurt": (phasmor_schmerz, 3, (0.8, 0.16), -16.0, 32),
    "phasmor_death": (phasmor_tod, 1, (2.0, 0.32), -15.0, 64),
    "phasmor_awaken": (phasmor_erwachen, 1, (2.0, 0.32), -14.0, 64),
    "soul_shepherd_ambient": (hirte_ruhe, 2, (1.6, 0.28), -22.0, 24),
    "soul_shepherd_hurt": (hirte_schmerz, 3, (1.0, 0.2), -17.0, 32),
    "soul_shepherd_death": (hirte_tod, 1, (2.4, 0.35), -14.0, 64),
    "soul_shepherd_awaken": (hirte_erwachen, 1, (2.2, 0.35), -16.0, 48),
    "soul_shepherd_fury": (hirte_zorn, 1, (2.2, 0.35), -13.0, 64),
    "robber_knight_hurt": (ritter_schmerz, 3, (0.8, 0.14), -16.0, 32),
    "robber_knight_death": (ritter_tod, 1, (1.2, 0.2), -15.0, 64),
    "robber_knight_charge": (ritter_ansturm, 2, (1.2, 0.2), -14.0, 56),
    "sordin_ambient": (kantor_ruhe, 3, (2.0, 0.35), -20.0, 24),
    "sordin_hurt": (kantor_schmerz, 3, (1.4, 0.28), -16.0, 32),
    "sordin_death": (kantor_tod, 1, (2.6, 0.4), -14.0, 64),
    "ignara_pray": (ignara_gebet, 2, (2.2, 0.35), -19.0, 32),
    "ignara_hurt": (ignara_schmerz, 3, (0.9, 0.18), -17.0, 32),
    "ignara_death": (ignara_tod, 1, (2.2, 0.35), -14.0, 64),
    "ignara_awaken": (ignara_erwachen, 1, (2.2, 0.35), -14.0, 64),
    "ignara_call": (ignara_ruf, 2, (2.2, 0.35), -15.0, 64),
    "sea_witch_ambient": (hexe_ruhe, 2, (1.4, 0.26), -22.0, 24),
    "sea_witch_hurt": (hexe_schmerz, 3, (1.0, 0.2), -17.0, 32),
    "sea_witch_death": (hexe_tod, 1, (2.2, 0.35), -14.0, 64),
    "sea_witch_awaken": (hexe_erwachen, 1, (2.0, 0.35), -16.0, 48),
    "sea_witch_laugh": (hexe_lachen, 2, (1.6, 0.3), -16.0, 48),
    "sea_witch_fury": (hexe_zorn, 1, (2.0, 0.35), -13.0, 64),
    "miss_mystik_ambient": (mystik_ruhe, 3, (1.4, 0.26), -22.0, 32),
    "miss_mystik_laugh": (mystik_lachen, 3, (1.2, 0.24), -17.0, 48),
    "miss_mystik_hurt": (mystik_schmerz, 3, (0.9, 0.18), -17.0, 32),
    "asteria_hurt": (asteria_schmerz, 3, (1.0, 0.2), -17.0, 32),
}


def event_of(name: str) -> str:
    for boss in ("shattered_king", "soul_shepherd", "robber_knight", "sea_witch", "miss_mystik"):
        if name.startswith(boss + "_"):
            return f"entity.{boss}.{name[len(boss) + 1:]}"
    boss, art = name.split("_", 1)
    return f"entity.{boss}.{art}"


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def erzeuge(name: str, i: int) -> np.ndarray:
    fn, _count, space, level, _reach = SYNTH[name]
    x = fn(9700 + i * 47 + zlib.crc32(name.encode()) % 991)
    x = apply_room(x, room(SR, space[0], 6100 + i, stereo=False, damping=5500), space[1])
    x = filt(x, "high", 50.0, SR, 2)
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
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie cyclops_roar oder einen ganzen Boss: ignara)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    wahl = set(args.only or [])
    rendered = {}
    for name in SYNTH:
        boss = event_of(name).split(".")[1]
        if not wahl or name in wahl or boss in wahl:
            rendered[name] = render(name, args.preview)
        else:
            rendered[name] = files_of(name)
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for name, files in rendered.items():
        key = event_of(name)
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": SYNTH[name][4]} for f in files],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(rendered)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
