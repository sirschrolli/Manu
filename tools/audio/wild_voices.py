#!/usr/bin/env python3
"""
Eigene Stimmen für die Wesen aus Wildnis, Wüste und Meer (4.0.3). Bis 4.0.2 liehen sie sich Klänge von Minecraft – Verwüster,
Fuchs, Wüstenzombie, Silberfischchen, Spinne, Amethyst, Glas, Schildkröte, Koralle, Ertrunkener, Wächter, Tintenfisch,
Fledermaus, Phantom, Plagegeist, Azalee, Enderman. Jetzt hat jedes Wesen eigene Laute für Ruhe, Schmerz, Tod und Schritt
(was fliegt oder schwebt, ohne Schritt), gebaut aus den natürlicheren Bausteinen (natur.py) und denen der Dungeon-Stimmen
(dungeon_voices.py).

- Asterion der Minotaurus: Schnauben, ein tiefes, nasales Stierbrüllen, Hufe auf Stein; Schnarchen im Schlaf, ein Gebrüll.
- Wüste: der Sandpharao raunt trocken, seine Binden rascheln, er zerfällt zu Sand; der Sandgeist flüstert im Wind; der
  Skarabäus klickt und zirpt; der Schakalwächter knurrt, jault und heult.
- Eis: die Eisspinne zischt zwischen knackendem Eis, der Frostgeist haucht kalt und zerspringt, der Frostpanzer zischt und grunzt.
- Meer: der Korallengolem mahlt und brummt tief, der Muschelkrieger gurgelt, der Tiefenaal zischt und gleitet, der Schlickkrake
  schmatzt und ploppt.
- Flügel: der Mondfalter flattert, die Nachtschwinge kreischt, die Rußschwinge fiept zwischen knisternder Glut, der
  Funkenkobold kichert.
- Und: der Rankling raschelt und knackt, der Kristallkriecher klickt und klirrt, der Gartenhüter im End raunt mit schwankender
  Stimme und schreit, der Sternspinnling (Schmerz, Tod, Schritt; seine Ruhe kam schon mit der Sternenweberin).

Aufruf (aus dem Projektordner):
    python3 tools/audio/wild_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/wild/<wesen>_<art><n>.ogg
    Einträge "entity.<wesen>.<art>" in assets/kingdomsatwar/sounds.json
    (Untertitel subtitles.kingdomsatwar.entity.<wesen>.<art>, Texte in datagen/VoiceLang.java)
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
from dungeon_voices import (gurgeln, hiss, klick, klirr, knochenschlag, leer, matsch, puff, raunen, salve, schmatz,  # noqa: E402
                            spinne_ruhe, spinne_schmerz, spinne_schritt, spinne_tod)
from monster_sounds import SR, bubbles, crackle, mix_at, norm, swept, thud, whisper  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/wild"


# ====================================================================================================== Bausteine

def flattern(d: float, seed: int, rate=(22.0, 30.0), lo: float = 150.0, hi: float = 2500.0, staerke=None, schwund: float = 0.0,
             spitz: float = 2.5) -> np.ndarray:
    """Flügel schlagen: Luft, die im Takt der Schläge stößt (Rauschen in kurzen, weichen Stößen); schwund > 0: langsamer werdend.
    spitz: wie kurz die Stöße sind – kleine Flügel weich (1), sonst klingt ein schneller Takt wie ein Maschinengewehr."""
    r = rng(seed)
    n = int(d * SR)
    t = np.arange(n) / SR
    f = r.uniform(*rate) * natur.drift(n, SR, seed + 1, 0.05, 2.0) * (1 - schwund * t / d)
    ph = 2 * np.pi * np.cumsum(f) / SR + r.uniform(0, 6.3)
    stoesse = (0.5 - 0.5 * np.cos(ph)) ** spitz
    z = filt(r.standard_normal(n), "band", [lo, hi], SR, 2)
    env = natur.kurve(n, SR, staerke or [(0, 0), (min(0.05, d * 0.2), 1), (d * 0.8, 0.9), (d, 0)])
    return norm(z * stoesse * env)


def sand(d: float, seed: int, dichte: float = 300.0, staerke=None) -> np.ndarray:
    """Rieselnder Sand: unzählige winzige Körner über einem weichen Rauschen."""
    n = int(d * SR)
    k = crackle(d, seed, dichte, lo=1500, hi=9000)
    z = filt(rng(seed + 1).standard_normal(n), "band", [800, 7000], SR, 2)
    env = natur.kurve(n, SR, staerke or [(0, 0), (d * 0.1, 1), (d * 0.7, 0.8), (d, 0)])
    return norm((0.7 * norm(k[:n]) + 0.3 * norm(z)) * env)


def binden(d: float, seed: int, staerke: float = 0.6) -> np.ndarray:
    """Trockene Leinenbinden reiben aneinander: ein helles, flackerndes Rascheln."""
    return swept(d, [(0, 2500), (0.5, 3500), (1, 2200)], 1.4, [(0, 0), (0.2, staerke), (0.8, staerke * 0.7), (1, 0)], seed, flicker=0.7,
                 flicker_rate=(18, 30))


def plopp(seed: int, f: float = 600.0, d: float = 0.06) -> np.ndarray:
    """Ein Saugnapf löst sich: ein kurzes, dumpfes „plopp“ – ein Rauschstoß durch eine rasch fallende Resonanz."""
    r = rng(seed)
    n = int(d * SR)
    t = np.arange(n) / SR
    ff = f * r.uniform(0.85, 1.15) * (1 - 0.5 * t / d)
    exc = r.standard_normal(n) * np.exp(-t / 0.004)
    y = natur._resonator_block(exc, SR, ff, ff / 6)
    return norm(y * np.exp(-t / (d / 3)))


def eis(d: float, seed: int, dichte: float = 40.0) -> np.ndarray:
    """Eis knistert und knackt: helle, trockene Knackser (Eis, das nachklingt, hört man als Glocke)."""
    return crackle(d, seed, dichte, lo=2500, hi=9500)


def eis_bruch(seed: int, d: float = 0.5) -> np.ndarray:
    """Eis zerspringt: ein dichter, heller Knackser-Schauer, der rasch abnimmt, dazu ein paar fallende Splitter."""
    r = rng(seed)
    y = leer(d + 0.4)
    n = int(d * SR)
    mix_at(y, crackle(d, seed, 400, lo=2000, hi=9500)[:n] * natur.kurve(n, SR, [(0, 1), (d * 0.3, 0.5), (d, 0)]), 0.0, 1.0)
    for j in range(int(r.integers(4, 8))):
        mix_at(y, klick(seed + 10 + j, r.uniform(4500, 7500), 0.0025, q=6), r.uniform(0.05, d + 0.3), r.uniform(0.2, 0.5))
    return norm(y)


def spritzer(seed: int, d: float = 0.25, groesse: float = 1.0) -> np.ndarray:
    """Wasser spritzt: ein Rauschstoß, der rasch verebbt, mit ein paar Tropfen."""
    r = rng(seed)
    n = int(d * SR)
    z = filt(r.standard_normal(n), "band", [300 / groesse ** 0.3, 5000], SR, 2) * natur.kurve(n, SR, [(0, 0), (0.008, 1), (d * 0.3, 0.4), (d, 0)])
    return norm(norm(z) + 0.3 * bubbles(d, seed + 1, 30, 400, 1400, cycles=(5, 10))[:n])


def gleiten(d: float, seed: int, staerke: float = 0.8) -> np.ndarray:
    """Ein nasser Leib gleitet über Stein: viele kleine, weiche Schmatzer über einem dumpfen, nassen Schleifen (helles Rauschen
    allein hört man als Rauschen im Radio)."""
    r = rng(seed)
    n = int(d * SR)
    y = leer(d + 0.3)
    z = filt(r.standard_normal(n), "band", [250, 1400], SR, 2) * (0.6 + 0.4 * natur.drift(n, SR, seed + 1, 1.0, 6.0).clip(0, 2) / 2)
    mix_at(y, norm(z) * natur.kurve(n, SR, [(0, 0), (d * 0.2, 1), (d * 0.8, 0.75), (d, 0)]), 0.0, 0.5 * staerke)
    t = r.uniform(0.0, 0.05)
    k = 0
    while t < d:
        mix_at(y, schmatz(r.uniform(0.1, 0.18), seed + 10 + k, hi=r.uniform(900, 1300), lo=r.uniform(250, 350)), t, r.uniform(0.4, 0.9) * staerke)
        t += r.uniform(0.08, 0.16)
        k += 1
    return norm(y)


def schritt(seed: int, boden: str, fuss: str, gewicht: float, schleifen: float = 0.5) -> np.ndarray:
    return natur.schritt(seed, gewicht=gewicht, boden=boden, fuss=fuss, schleifen=schleifen, sr=SR)


def panzer(seed: int, groesse: float = 1.0, abkl: float = 0.03) -> np.ndarray:
    """Ein Schlag auf einen Panzer oder eine Muschel: hohl und kurz."""
    m = natur.aufschlag("panzer", seed, groesse=groesse, sr=SR, dauer=0.3)
    return m * np.exp(-np.arange(len(m)) / SR / abkl)


# ====================================================================================================== Asterion, der Minotaurus

def stier(d: float, seed: int, f0: float, groesse: float = 2.1, rau: float = 0.6, knarren: float = 0.3, hauch: float = 0.35) -> np.ndarray:
    """Ein Stier brüllt: tief, nasal, rau, mit Unterharmonischen aus der großen Brust – „u-o-u“."""
    return natur.stimme(d, seed, f0=[(0, f0 * 0.85), (d * 0.3, f0 * 1.15), (d * 0.75, f0 * 1.0), (d, f0 * 0.75)],
                        vokale=[(0, "u"), (d * 0.4, "o"), (d, "u")], groesse=groesse, nase=0.5, rau=rau, unter=0.35, hauch=hauch,
                        jitter=0.035, shimmer=0.14, neigung=0.3, knarren=knarren,
                        lautstaerke=[(0, 0), (min(0.08, d * 0.2), 1), (d * 0.7, 0.85), (d, 0)], sr=SR)


def schnauben(seed: int, groesse: float = 2.0, d: float = 0.35) -> np.ndarray:
    """Luft durch die Nüstern – ohne den tiefen Stoß (der klingt wie eine Explosion)."""
    return filt(natur.atem(d, seed, groesse=groesse, schnauben=True, sr=SR), "high", 250, SR, 2)


def mino_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    teile = []
    if r.random() < 0.75:
        teile += [0.7 * schnauben(seed + 1), r.uniform(0.15, 0.35)]
    if r.random() < 0.4:
        teile += [0.5 * schnauben(seed + 2, d=0.3), r.uniform(0.2, 0.4)]
    teile += [stier(r.uniform(0.5, 0.9), seed, r.uniform(82, 96), knarren=0.4), 0.3]
    return natur.folge(teile, SR)


def mino_schnarchen(seed: int) -> np.ndarray:
    """Er schläft: ein langes, flatterndes Einatmen durch den Rachen, dann ein schweres Ausatmen."""
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    ein = natur.knurren(d, seed, puls=r.uniform(22, 30), groesse=2.0, hauch=0.95, nase=0.7, dicht=1.0,
                        lautstaerke=[(0, 0), (d * 0.6, 1), (d * 0.9, 0.7), (d, 0)], sr=SR)
    aus = natur.atem(r.uniform(0.9, 1.2), seed + 1, groesse=2.0, vokal="ə", sr=SR)
    return natur.folge([0.8 * filt(ein, "low", 1800, SR, 2), r.uniform(0.2, 0.35), 0.4 * aus, 0.3], SR)


def mino_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    teile = [stier(r.uniform(0.3, 0.45), seed, r.uniform(130, 150), rau=0.75, knarren=0.5, hauch=0.4)]
    if r.random() < 0.4:
        teile += [0.05, 0.45 * schnauben(seed + 1, d=0.25)]
    return natur.folge(teile + [0.25], SR)


def mino_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.6, 2.0)
    v = natur.stimme(d, seed, f0=[(0, 125), (d * 0.2, 150), (d * 0.6, 105), (d, 62)], vokale=[(0, "o"), (d * 0.3, "a"), (d * 0.7, "o"), (d, "u")],
                     groesse=2.1, nase=0.4, rau=0.75, unter=0.4, hauch=0.45, jitter=0.04, shimmer=0.16, neigung=0.35, knarren=0.7,
                     lautstaerke=[(0, 0), (0.06, 1), (d * 0.55, 0.8), (d * 0.85, 0.35), (d, 0)], sr=SR)
    y = leer(d + 1.4)
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, filt(natur.atem(0.7, seed + 1, groesse=2.0, vokal="o", sr=SR), "high", 400, SR, 2), d * 0.92, 0.3)
    mix_at(y, thud(0.8, 60, 35, seed + 2, noise_hi=350, grit=0.8), d * 0.95, 0.85)
    return y


def mino_schritt(seed: int) -> np.ndarray:
    return schritt(seed, "stein", "huf", 6.0)


def mino_gebruell(seed: int) -> np.ndarray:
    """Sein Gebrüll: ein Schnauben, dann ein langes, raues Stierbrüllen, das anschwillt und abfällt."""
    r = rng(seed)
    d = r.uniform(1.3, 1.7)
    v = natur.stimme(d, seed, f0=[(0, 95), (d * 0.15, 150), (d * 0.6, 142), (d, 88)], vokale=[(0, "o"), (d * 0.3, "a"), (d * 0.8, "o"), (d, "u")],
                     groesse=2.2, nase=0.35, rau=0.85, unter=0.45, hauch=0.45, jitter=0.04, shimmer=0.18, neigung=0.25, knarren=0.3,
                     lautstaerke=[(0, 0), (0.1, 0.8), (d * 0.3, 1), (d * 0.8, 0.85), (d, 0)], sr=SR)
    v = np.tanh(1.6 * v) / np.tanh(1.6)
    return natur.folge([0.6 * schnauben(seed + 1, d=0.3), 0.08, v, 0.4], SR)


# ====================================================================================================== Wüste

def pharao_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.4, 1.9)
    y = leer(d + 0.6)
    mix_at(y, raunen(d, seed, r.uniform(70, 80), 1.3, [(0, "a"), (d * 0.5, "o"), (d, "ə")], rau=0.8, knarren=0.4, atem=0.9), 0.0, 1.0)
    mix_at(y, binden(d * 0.7, seed + 1, 0.5), r.uniform(0.0, d * 0.3), 0.35)
    mix_at(y, sand(r.uniform(0.6, 1.0), seed + 2, 200), r.uniform(0.2, d * 0.6), 0.3)
    return y


def pharao_schmerz(seed: int) -> np.ndarray:
    y = leer(0.9)
    mix_at(y, raunen(0.4, seed, 110, 1.25, [(0, "a"), (0.4, "ə")], rau=0.9, knarren=0.5, atem=0.6), 0.0, 1.0)
    mix_at(y, sand(0.4, seed + 1, 400, [(0, 0), (0.07, 1), (0.4, 0)]), 0.0, 0.35)       # weich einsetzend, sonst ein Knall
    mix_at(y, binden(0.25, seed + 2, 0.8), 0.0, 0.4)
    return y


def pharao_tod(seed: int) -> np.ndarray:
    """Ein langes, trockenes Ausatmen – dann zerfällt er zu Sand, die Binden sinken in sich zusammen."""
    r = rng(seed)
    d = r.uniform(1.4, 1.8)
    y = leer(d + 1.6)
    mix_at(y, raunen(d, seed, 95, 1.3, [(0, "a"), (d * 0.5, "o"), (d, "u")], rau=0.8, knarren=0.8, atem=0.9), 0.0, 1.0)
    mix_at(y, sand(1.6, seed + 1, 500, [(0, 0), (0.2, 1), (1.2, 0.6), (1.6, 0)]), d * 0.6, 0.6)
    mix_at(y, binden(0.8, seed + 2, 0.7), d * 0.5, 0.4)
    mix_at(y, thud(0.5, 90, 55, seed + 3, noise_hi=400, grit=0.7), d * 0.85, 0.5)
    return y


def pharao_schritt(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, schritt(seed, "sand", "fuss", 1.6, schleifen=1.0), 0.0, 0.85)
    mix_at(y, binden(0.18, seed + 1, 0.6), 0.02, 0.25)
    return y


def sandgeist_ruhe(seed: int) -> np.ndarray:
    """Er flüstert im Wind: gehauchte Silben, ein Zischen von Sand, der um ihn kreist."""
    r = rng(seed)
    d = r.uniform(1.2, 1.7)
    y = leer(d + 0.5)
    mix_at(y, whisper(d, seed, [(0, 0), (0.2, 1), (0.8, 0.8), (1, 0)], rate=r.uniform(3.5, 5.0), shift=1.15), 0.0, 0.7)
    mix_at(y, hiss(d, seed + 1, 1500, 7000, wellen=2), 0.0, 0.45)
    mix_at(y, sand(d * 0.8, seed + 2, 150), d * 0.1, 0.3)
    return y


def sandgeist_schmerz(seed: int) -> np.ndarray:
    y = leer(0.8)
    mix_at(y, puff(seed, 1.2, d=0.35), 0.0, 0.5)
    mix_at(y, sand(0.35, seed + 1, 500, [(0, 0), (0.06, 1), (0.35, 0)]), 0.0, 0.5)
    mix_at(y, whisper(0.35, seed + 2, [(0, 0), (0.15, 1), (1, 0)], rate=5.0, shift=1.2), 0.0, 0.8)
    return y


def sandgeist_tod(seed: int) -> np.ndarray:
    """Der Wind legt sich, das Flüstern verweht, und der Sand rieselt zu Boden."""
    r = rng(seed)
    d = r.uniform(1.4, 1.8)
    y = leer(d + 0.8)
    w = hiss(d, seed, 1200, 6500, wellen=1)
    mix_at(y, w * natur.kurve(len(w), SR, [(0, 1), (d, 0)]), 0.0, 0.6)
    mix_at(y, whisper(d * 0.7, seed + 1, [(0, 0), (0.1, 1), (1, 0)], rate=3.0, shift=1.0), 0.0, 0.6)
    mix_at(y, sand(1.4, seed + 2, 600, [(0, 0), (0.1, 1), (1.0, 0.5), (1.4, 0)]), d * 0.4, 0.7)
    return y


def sandgeist_schritt(seed: int) -> np.ndarray:
    return 0.8 * schritt(seed, "sand", "fuss", 0.4, schleifen=0.3)


def skarabaeus_ruhe(seed: int) -> np.ndarray:
    """Er klickt mit den Mundwerkzeugen und zirpt (die Flügeldecken reiben: ein kurzes „krrr“)."""
    r = rng(seed)
    d = r.uniform(0.8, 1.2)
    y = leer(d + 0.3)
    for k in range(int(r.integers(1, 3))):
        mix_at(y, salve(r.uniform(0.12, 0.3), seed + k, r.uniform(16, 26), 2300), r.uniform(0.0, d * 0.7), 0.8)
    if r.random() < 0.7:
        mix_at(y, salve(r.uniform(0.15, 0.25), seed + 5, r.uniform(65, 80), 3200, abkl=0.0015), r.uniform(0.0, d * 0.6), 0.6)
    return y


def skarabaeus_schmerz(seed: int) -> np.ndarray:
    y = leer(0.5)
    mix_at(y, knochenschlag(seed, 0.3), 0.0, 0.6)
    mix_at(y, salve(0.15, seed + 1, 80, 3400, abkl=0.0015), 0.01, 0.8)
    return y


def skarabaeus_tod(seed: int) -> np.ndarray:
    y = leer(1.2)
    mix_at(y, knochenschlag(seed, 0.35), 0.0, 0.7)
    mix_at(y, crackle(0.2, seed + 1, 150, lo=2000, hi=7000), 0.0, 0.5)
    mix_at(y, salve(0.8, seed + 2, 22, 2300, schwund=0.85), 0.08, 0.6)         # die Beine zucken, immer langsamer
    return y


def skarabaeus_schritt(seed: int) -> np.ndarray:
    return spinne_schritt(seed, 0.35)


def schakal_knurren(d: float, seed: int) -> np.ndarray:
    """Ein Schakal knurrt mit gefletschten Zähnen: rascher als ein großer Hund (langsame, tiefe Pulse klingen nach Rülpsen),
    der Mund halb offen, dazu das Zischen der Luft durch die Zähne."""
    r = rng(seed)
    k = natur.knurren(d, seed, puls=r.uniform(55, 70), groesse=0.8, hauch=0.85, nase=0.3, vokale=[(0, "ʌ"), (d * 0.5, "ä"), (d, "ʌ")],
                      sr=SR)
    z = hiss(d, seed + 1, 2000, 6000, wellen=1, flackern=0.6)[:len(k)]
    return norm(norm(k) + 0.22 * z * np.abs(k) / (np.max(np.abs(k)) + 1e-9))


def schakal_ruhe(seed: int) -> np.ndarray:
    """Ein leises, drohendes Knurren; manchmal klirrt sein goldener Halsschmuck."""
    r = rng(seed)
    d = r.uniform(1.1, 1.5)
    y = leer(d + 0.4)
    mix_at(y, schakal_knurren(d, seed), 0.0, 1.0)
    if r.random() < 0.5:
        for k in range(int(r.integers(1, 3))):
            mix_at(y, klirr(seed + 10 + k, r.uniform(3500, 4500), 0.012), r.uniform(0.1, d), 0.25)
    return y


def jaulen(d: float, seed: int, f0: float) -> np.ndarray:
    return natur.stimme(d, seed, f0=[(0, f0), (d * 0.3, f0 * 1.3), (d, f0 * 0.75)], vokale=[(0, "a"), (d, "u")], groesse=0.75, nase=0.3,
                        hauch=0.45, rau=0.4, jitter=0.03, shimmer=0.12, neigung=0.25, lautstaerke=[(0, 0), (0.01, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)


def schakal_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    teile = [jaulen(r.uniform(0.16, 0.24), seed, r.uniform(500, 600))]
    if r.random() < 0.5:
        teile += [r.uniform(0.06, 0.1), 0.6 * jaulen(0.14, seed + 1, r.uniform(450, 520))]
    return natur.folge(teile + [0.25], SR)


def winseln(d: float, seed: int, f0: float) -> np.ndarray:
    """Ein kurzes, nasales Winseln (ein langer, gleitender Ton klänge wie Musik)."""
    return natur.stimme(d, seed, f0=[(0, f0), (d * 0.3, f0 * 1.12), (d, f0 * 0.72)], vokale=[(0, "i"), (d, "u")], groesse=0.75, nase=0.75,
                        hauch=0.65, rau=0.55, jitter=0.04, shimmer=0.16, neigung=0.3, lautstaerke=[(0, 0), (0.015, 1), (d * 0.5, 0.6), (d, 0)],
                        sr=SR)


def schakal_tod(seed: int) -> np.ndarray:
    """Er winselt zwei-, dreimal, immer schwächer, dann bricht er zusammen, sein Schmuck klirrt."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(2, 4))):
        teile += [(1.0 - 0.25 * k) * winseln(r.uniform(0.16, 0.24), seed * 3 + k, r.uniform(620, 700) * (1 - 0.08 * k)), r.uniform(0.1, 0.18)]
    v = natur.folge(teile, SR)
    d = len(v) / SR
    y = leer(d + 1.0)
    mix_at(y, v, 0.0, 0.9)
    mix_at(y, thud(0.5, 95, 60, seed + 1, noise_hi=400, grit=0.7), d, 0.6)
    for k in range(3):
        mix_at(y, klirr(seed + 5 + k, r.uniform(3200, 4400), 0.015), d + 0.02 + 0.05 * k, 0.3)
    return y


def schakal_schritt(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.5)
    mix_at(y, schritt(seed, "stein", "tatze", 2.2), 0.0, 0.85)
    if r.random() < 0.4:
        mix_at(y, klirr(seed + 1, r.uniform(3500, 4500), 0.01), 0.01, 0.15)
    return y


def schakal_heulen(seed: int) -> np.ndarray:
    """Sein Heulen ruft die Wächter des Grabes: setzt an, steigt, hält zitternd und sinkt."""
    r = rng(seed)
    d = r.uniform(2.0, 2.4)
    k = r.uniform(0.95, 1.05)
    v = natur.stimme(d, seed, f0=[(0, 420 * k), (d * 0.12, 560 * k), (d * 0.5, 600 * k), (d * 0.85, 560 * k), (d, 430 * k)],
                     vokale=[(0, "u"), (d * 0.3, "o"), (d, "u")], groesse=0.85, hauch=0.3, rau=0.2, jitter=0.02, shimmer=0.08,
                     neigung=0.3, vibrato=0.012, vibrato_hz=5.5, lautstaerke=[(0, 0), (d * 0.15, 1), (d * 0.8, 0.9), (d, 0)], sr=SR)
    return natur.folge([v, 0.5], SR)


# ====================================================================================================== Eis

def eisspinne_ruhe(seed: int) -> np.ndarray:
    y = spinne_ruhe(seed, 1.1)
    mix_at(y, eis(len(y) / SR * 0.8, seed + 50, 25), 0.0, 0.2)
    return y


def eisspinne_schmerz(seed: int) -> np.ndarray:
    y = spinne_schmerz(seed, 1.1)
    mix_at(y, eis(0.2, seed + 50, 200), 0.0, 0.35)
    return y


def eisspinne_tod(seed: int) -> np.ndarray:
    y = spinne_tod(seed, 1.1)
    mix_at(y, eis_bruch(seed + 50, 0.4), len(y) / SR * 0.45, 0.45)
    return y


def eisspinne_schritt(seed: int) -> np.ndarray:
    y = spinne_schritt(seed, 1.1)
    mix_at(y, eis(0.08, seed + 50, 120), 0.0, 0.25)
    return y


def frost_atem(d: float, seed: int) -> np.ndarray:
    """Kalter Atem: ein langes, gehauchtes „huuu“, darüber das helle Zischen des Frostes."""
    a = filt(natur.atem(d, seed, groesse=0.8, vokal="u", sr=SR), "low", 3500, SR, 2)
    return norm(norm(a) + 0.35 * hiss(d, seed + 1, 3000, 9000, wellen=1)[:len(a)])


def frostgeist_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.4, 1.9)
    y = leer(d + 0.5)
    mix_at(y, frost_atem(d, seed), 0.0, 0.8)
    mix_at(y, eis(d, seed + 2, 18), 0.0, 0.25)
    return y


def frostgeist_schmerz(seed: int) -> np.ndarray:
    y = leer(0.8)
    mix_at(y, eis_bruch(seed, 0.25), 0.0, 0.8)
    mix_at(y, natur.atem(0.3, seed + 1, ein=True, groesse=0.8, sr=SR), 0.02, 0.6)
    return y


def frostgeist_tod(seed: int) -> np.ndarray:
    """Er zerspringt: Eis birst, Splitter fallen, und ein letzter kalter Hauch verweht."""
    y = leer(2.4)
    mix_at(y, eis_bruch(seed, 0.6), 0.0, 0.9)
    a = frost_atem(1.4, seed + 3)
    mix_at(y, a * natur.kurve(len(a), SR, [(0, 1), (1.4, 0)]), 0.1, 0.5)
    return y


def panzer_zischen(d: float, seed: int) -> np.ndarray:
    """Eine Schildkröte zischt: ein kräftiges, gleichmäßiges Ausatmen (ohne das Flattern eines Schnaubens – das klang nach Krähe)."""
    return filt(natur.atem(d, seed, groesse=1.2, vokal="ə", sr=SR), "high", 700, SR, 2)


def frostpanzer_ruhe(seed: int) -> np.ndarray:
    """Er zischt ein-, zweimal langsam aus; das Eis auf seinem Panzer knackt, und manchmal knarrt der Panzer selbst."""
    r = rng(seed)
    teile = [norm(panzer_zischen(r.uniform(0.6, 0.9), seed)), r.uniform(0.3, 0.5)]
    if r.random() < 0.5:
        teile += [0.6 * norm(panzer_zischen(r.uniform(0.4, 0.6), seed + 1)), 0.2]
    y = natur.folge(teile + [0.4], SR)
    mix_at(y, eis(len(y) / SR, seed + 2, 12), 0.0, 0.2)
    if r.random() < 0.5:
        mix_at(y, panzer(seed + 3, 1.6, 0.02), r.uniform(0.2, len(y) / SR * 0.7), 0.2)
    return y


def frostpanzer_schmerz(seed: int) -> np.ndarray:
    y = leer(0.9)
    mix_at(y, panzer(seed, 1.4), 0.0, 0.7)
    mix_at(y, norm(panzer_zischen(0.4, seed + 1)), 0.01, 0.9)
    mix_at(y, eis(0.2, seed + 3, 150), 0.0, 0.3)
    return y


def frostpanzer_tod(seed: int) -> np.ndarray:
    y = leer(2.6)
    z = norm(panzer_zischen(1.4, seed))
    mix_at(y, z * natur.kurve(len(z), SR, [(0, 1), (1.4, 0)]), 0.0, 0.8)
    mix_at(y, thud(0.7, 70, 40, seed + 2, noise_hi=350, grit=0.7), 1.1, 0.8)
    mix_at(y, panzer(seed + 3, 1.6), 1.1, 0.5)
    mix_at(y, eis_bruch(seed + 4, 0.35), 1.15, 0.4)
    return y


def frostpanzer_schritt(seed: int) -> np.ndarray:
    y = leer(0.7)
    mix_at(y, schritt(seed, "schnee", "tatze", 4.0), 0.0, 0.9)
    mix_at(y, panzer(seed + 1, 1.5, 0.02), 0.02, 0.15)
    return y


# ====================================================================================================== Meer

def koralle_brummen(d: float, seed: int, f0: float) -> np.ndarray:
    """Ein tiefes, hohles Brummen aus dem Riff in seinem Leib."""
    v = natur.stimme(d, seed, f0=[(0, f0), (d * 0.5, f0 * 1.08), (d, f0 * 0.9)], vokale=[(0, "u"), (d * 0.5, "o"), (d, "u")], groesse=2.3,
                     hauch=0.7, rau=0.5, unter=0.3, offen=0.3, jitter=0.06, shimmer=0.25, neigung=0.5,
                     lautstaerke=[(0, 0), (d * 0.3, 1), (d * 0.8, 0.8), (d, 0)], sr=SR)
    return filt(v, "low", 1500, SR, 2)


def korallengolem_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.6, 2.1)
    y = leer(d + 0.6)
    mix_at(y, koralle_brummen(d, seed, r.uniform(55, 65)), 0.0, 0.8)
    mix_at(y, crackle(d, seed + 1, 30, lo=400, hi=2500), 0.0, 0.3)                 # Korallenstein mahlt
    mix_at(y, bubbles(d, seed + 2, 6, 150, 500, cycles=(4, 8)), 0.0, 0.3)
    return y


def korallengolem_schmerz(seed: int) -> np.ndarray:
    """Ein dumpfer Schlag auf Stein und ein Brummen (ein heller Knackser-Schauer dazu klang wie ein Feuerwerk)."""
    y = leer(0.9)
    s = natur.aufschlag("stein", seed, groesse=1.6, sr=SR, dauer=0.4)
    mix_at(y, s * np.exp(-np.arange(len(s)) / SR / 0.03), 0.0, 0.7)
    mix_at(y, koralle_brummen(0.45, seed + 3, 85), 0.01, 1.0)
    mix_at(y, bubbles(0.4, seed + 2, 15, 200, 600, cycles=(4, 8)), 0.05, 0.25)
    return y


def korallengolem_tod(seed: int) -> np.ndarray:
    """Das Riff bricht: Brocken poltern dumpf, Blasen steigen, ein letztes Brummen."""
    r = rng(seed)
    y = leer(2.8)
    mix_at(y, koralle_brummen(1.4, seed, 70), 0.0, 0.7)
    mix_at(y, crackle(0.7, seed + 1, 120, lo=600, hi=5000), 0.2, 0.5)
    for k in range(int(r.integers(4, 7))):
        s = natur.aufschlag("stein", seed + 10 + k, groesse=1.3 * r.uniform(0.8, 1.2), sr=SR, dauer=0.4)
        mix_at(y, s * np.exp(-np.arange(len(s)) / SR / 0.03), 0.4 + 0.15 * k + r.uniform(0, 0.08), 0.75 - 0.08 * k)
    mix_at(y, thud(0.8, 65, 38, seed + 30, noise_hi=300, grit=0.8), 0.45, 0.7)
    mix_at(y, bubbles(1.4, seed + 31, 20, 150, 600, cycles=(4, 8)), 0.6, 0.35)
    return y


def korallengolem_schritt(seed: int) -> np.ndarray:
    y = leer(0.8)
    mix_at(y, schritt(seed, "stein", "fuss", 5.0), 0.0, 0.9)
    mix_at(y, crackle(0.15, seed + 1, 150, lo=600, hi=3000), 0.005, 0.3)
    mix_at(y, bubbles(0.3, seed + 2, 12, 250, 700, cycles=(4, 8)), 0.02, 0.15)
    return y


def muschelkrieger_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    y = leer(d + 0.5)
    mix_at(y, gurgeln(d, seed, r.uniform(125, 145), knarren=0.3), 0.0, 1.0)
    if r.random() < 0.6:
        mix_at(y, panzer(seed + 1, 0.8), r.uniform(0.1, d), 0.3)
    return y


def muschelkrieger_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.7)
    mix_at(y, gurgeln(r.uniform(0.28, 0.36), seed, r.uniform(165, 180), knarren=0.4), 0.0, 0.9)
    mix_at(y, panzer(seed + 1, 0.8), 0.0, 0.5)
    return y


def muschelkrieger_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.2, 1.5)
    y = leer(d + 1.0)
    mix_at(y, gurgeln(d, seed, 140, knarren=0.8), 0.0, 1.0)
    mix_at(y, bubbles(0.9, seed + 1, 18, 180, 600, cycles=(4, 8)), d * 0.5, 0.25)
    for k in range(int(r.integers(2, 4))):
        mix_at(y, panzer(seed + 5 + k, 0.9), d * 0.85 + 0.09 * k, 0.5 - 0.1 * k)
    mix_at(y, thud(0.5, 85, 50, seed + 2, noise_hi=300, grit=0.7), d * 0.88, 0.5)
    return y


def muschelkrieger_schritt(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, schritt(seed, "wasser", "fuss", 1.4, schleifen=0.15), 0.0, 0.85)
    mix_at(y, panzer(seed + 1, 0.8, 0.015), 0.01, 0.15)
    return y


def gluckern(d: float, seed: int, rate: float = 8.0) -> np.ndarray:
    """Wasser gluckert um ihn: tiefe, runde Blasen."""
    return bubbles(d, seed, rate, 160, 520, cycles=(4, 8))


def aal_ruhe(seed: int) -> np.ndarray:
    """Er gleitet: nasses Schmatzen, gluckernde Blasen (ein Zischen hörte man als Rauschen im Radio)."""
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    y = leer(d + 0.4)
    mix_at(y, gleiten(d, seed + 1, 0.8), 0.0, 0.8)
    mix_at(y, gluckern(d, seed + 2, r.uniform(5, 9)), 0.0, 0.35)
    return y


def aal_schmerz(seed: int) -> np.ndarray:
    """Er windet sich: das Wasser spritzt zweimal auf, dann schlägt er um sich."""
    r = rng(seed)
    y = leer(0.8)
    mix_at(y, spritzer(seed + 1, 0.25), 0.0, 0.8)
    mix_at(y, spritzer(seed + 3, 0.2, 0.8), r.uniform(0.1, 0.16), 0.55)
    mix_at(y, gleiten(0.3, seed + 2, 1.0), 0.02, 0.5)
    return y


def aal_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(2.0)
    mix_at(y, gleiten(0.6, seed, 0.9), 0.0, 0.6)
    mix_at(y, gluckern(1.4, seed + 1, 10), 0.3, 0.3)
    for k in range(2):
        t = 0.5 + 0.35 * k + r.uniform(0, 0.08)
        mix_at(y, thud(0.25, 140, 90, seed + 10 + k, noise_hi=600, grit=0.6), t, 0.5 - 0.15 * k)
        mix_at(y, matsch(0.25, seed + 20 + k, 0.8), t, 0.45 - 0.15 * k)
    return y


def aal_schritt(seed: int) -> np.ndarray:
    return gleiten(0.3, seed, 0.8)


def krake_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.9, 1.3)
    y = leer(d + 0.4)
    for k in range(int(r.integers(2, 5))):
        mix_at(y, plopp(seed + k, r.uniform(450, 750)), r.uniform(0.0, d), r.uniform(0.5, 1.0))
    mix_at(y, schmatz(0.3, seed + 10, hi=1100, lo=300), r.uniform(0.0, d * 0.6), 0.6)
    mix_at(y, bubbles(d, seed + 11, 6, 300, 900, cycles=(4, 9)), 0.0, 0.2)
    return y


def krake_schmerz(seed: int) -> np.ndarray:
    y = leer(0.7)
    mix_at(y, schmatz(0.25, seed, hi=1300, lo=350), 0.0, 0.8)
    mix_at(y, hiss(0.2, seed + 1, 1500, 6000, wellen=1), 0.02, 0.45)         # er spritzt
    mix_at(y, plopp(seed + 2, 650), 0.05, 0.6)
    return y


def krake_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(2.0)
    mix_at(y, schmatz(0.8, seed, hi=900, lo=200), 0.0, 0.8)
    mix_at(y, bubbles(1.0, seed + 1, 18, 250, 800, cycles=(4, 8)), 0.2, 0.3)
    t = 0.3
    for k in range(int(r.integers(3, 5))):
        mix_at(y, plopp(seed + 5 + k, r.uniform(400, 600)), t, 0.6 - 0.1 * k)
        t += 0.12 + 0.08 * k
    mix_at(y, matsch(0.4, seed + 20, 0.9), 0.9, 0.5)
    return y


def krake_schritt(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.4)
    for k in range(int(r.integers(2, 4))):
        mix_at(y, plopp(seed + k, r.uniform(500, 800), 0.05), r.uniform(0.0, 0.15), r.uniform(0.5, 1.0))
    return y


# ====================================================================================================== Flügel und Funken

def falter_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.8, 1.2)
    return natur.folge([flattern(d, seed, rate=(18, 24), lo=150, hi=1600, spitz=1.0), 0.2], SR)


def falter_schmerz(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, flattern(0.3, seed, rate=(26, 32), lo=150, hi=1800, spitz=1.0), 0.0, 0.9)
    mix_at(y, puff(seed + 1, 0.6, d=0.25), 0.0, 0.35)                              # Schuppenstaub
    return y


def falter_tod(seed: int) -> np.ndarray:
    y = leer(1.6)
    mix_at(y, flattern(1.1, seed, rate=(22, 28), lo=150, hi=1600, staerke=[(0, 0), (0.03, 1), (1.1, 0)], schwund=0.6, spitz=1.0), 0.0, 0.9)
    mix_at(y, puff(seed + 1, 0.6, d=0.4), 0.0, 0.3)
    return y


def kreischen(d: float, seed: int, f0: float, groesse: float = 0.8) -> np.ndarray:
    """Ein rauer, hauchiger Schrei (hoch genug, dass er nicht zum Rülpsen wird)."""
    return natur.stimme(d, seed, f0=[(0, f0 * 0.9), (d * 0.2, f0 * 1.15), (d, f0 * 0.7)], vokale=[(0, "ä"), (d, "a")], groesse=groesse,
                        rau=1.0, unter=0.25, hauch=0.95, jitter=0.08, shimmer=0.35, neigung=0.2,
                        lautstaerke=[(0, 0), (0.02, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)


def schwinge(d: float, seed: int) -> np.ndarray:
    """Große Flügel: langsame, tiefe Stöße von Luft."""
    return flattern(d, seed, rate=(4.0, 6.0), lo=80, hi=1200)


def nachtschwinge_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(1.6)
    mix_at(y, kreischen(r.uniform(0.5, 0.8), seed, r.uniform(650, 800)), 0.0, 0.9)
    mix_at(y, schwinge(1.2, seed + 1), 0.3, 0.45)
    return y


def nachtschwinge_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.7)
    mix_at(y, kreischen(r.uniform(0.22, 0.3), seed, r.uniform(850, 950)), 0.0, 0.9)
    mix_at(y, schwinge(0.35, seed + 1), 0.0, 0.5)
    return y


def nachtschwinge_tod(seed: int) -> np.ndarray:
    y = leer(2.0)
    d = 1.1
    v = natur.stimme(d, seed, f0=[(0, 850), (d * 0.15, 950), (d, 380)], vokale=[(0, "ä"), (d * 0.5, "a"), (d, "o")], groesse=0.85, rau=0.9,
                     unter=0.25, hauch=0.85, jitter=0.06, shimmer=0.3, neigung=0.25, knarren=0.4,
                     lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.6), (d, 0)], sr=SR)
    mix_at(y, v, 0.0, 0.9)
    s = schwinge(1.2, seed + 1)
    mix_at(y, s * natur.kurve(len(s), SR, [(0, 1), (1.2, 0)]), 0.1, 0.5)
    mix_at(y, thud(0.3, 120, 80, seed + 2, noise_hi=500, grit=0.6), 1.3, 0.35)
    return y


def fiepen(seed: int, f: float = 4000.0, d: float = 0.04) -> np.ndarray:
    return natur.pfiff(d, seed, f=[(0, f * 1.2), (d, f * 0.75)], amp=[(0, 0), (0.004, 1), (d, 0)], oberton=0.3, hauch=0.15, zittern=0.01, sr=SR)


def russ_ruhe(seed: int) -> np.ndarray:
    """Sie fiept in kurzen Folgen, ihre Flughäute rascheln, und die Glut in ihren Adern knistert."""
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    y = leer(d + 0.4)
    t = r.uniform(0.0, 0.2)
    for _ in range(int(r.integers(2, 4))):
        for k in range(int(r.integers(2, 5))):
            mix_at(y, fiepen(seed + int(t * 1000) + k, r.uniform(3200, 4600)), t + k * r.uniform(0.06, 0.09), r.uniform(0.5, 1.0))
        t += r.uniform(0.35, 0.5)
    mix_at(y, crackle(d, seed + 7, 25, lo=900, hi=4000), 0.0, 0.25)
    mix_at(y, flattern(d, seed + 8, rate=(9, 12), lo=150, hi=2000), 0.0, 0.3)
    return y


def russ_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = 0.16
    y = leer(0.6)
    f = r.uniform(3000, 3600)
    mix_at(y, natur.pfiff(d, seed, f=[(0, f * 1.15), (d, f * 0.7)], amp=[(0, 0), (0.005, 1), (d, 0)], oberton=0.35, hauch=0.25,
                          flattern=0.5, flattern_hz=40, zittern=0.015, sr=SR), 0.0, 0.9)
    mix_at(y, crackle(0.25, seed + 1, 150, lo=900, hi=5000), 0.0, 0.5)
    return y


def russ_tod(seed: int) -> np.ndarray:
    """Zwei, drei schwächer werdende Quieker (ein langer, gleitender Pfiff klang künstlich), Asche stiebt, die Glut erlischt."""
    r = rng(seed)
    y = leer(1.6)
    t = 0.0
    for k in range(int(r.integers(2, 4))):
        d = r.uniform(0.1, 0.16)
        f = r.uniform(3000, 3400) * (1 - 0.12 * k)
        mix_at(y, natur.pfiff(d, seed + k, f=[(0, f * 1.1), (d, f * 0.7)], amp=[(0, 0), (0.006, 1), (d, 0)], oberton=0.35, hauch=0.6,
                              flattern=0.5, flattern_hz=40, zittern=0.03, sr=SR), t, 0.8 - 0.2 * k)
        t += d + r.uniform(0.08, 0.15)
    mix_at(y, puff(seed + 10, 1.0, d=0.6), t, 0.5)                                    # Asche stiebt
    c = crackle(1.0, seed + 2, 60, lo=900, hi=4000)
    mix_at(y, c * natur.kurve(len(c), SR, [(0, 1), (1.0, 0)]), 0.1, 0.4)
    return y


def kichern(seed: int, f0: float) -> np.ndarray:
    """Ein helles, boshaftes „hi-hi-hi“."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(3, 6))):
        d = r.uniform(0.07, 0.1)
        f = f0 * r.uniform(0.95, 1.05) * (1 - 0.03 * k)
        teile += [natur.stimme(d, seed * 7 + k, f0=[(0, f * 1.05), (d, f * 0.92)], vokale=[(0, "i"), (d, "ä")], groesse=0.55, hauch=0.45,
                               jitter=0.015, shimmer=0.08, neigung=0.3, lautstaerke=[(0, 0), (0.01, 1), (d * 0.6, 0.6), (d, 0)], sr=SR),
                  r.uniform(0.05, 0.08)]
    return natur.folge(teile, SR)


def kobold_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    k = kichern(seed, r.uniform(460, 540))
    y = leer(len(k) / SR + 0.5)
    mix_at(y, k, 0.0, 1.0)
    mix_at(y, crackle(len(y) / SR, seed + 1, 30, lo=2000, hi=8000), 0.0, 0.25)
    return y


def kobold_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.13, 0.17)
    y = leer(0.6)
    mix_at(y, natur.stimme(d, seed, f0=[(0, 650), (d * 0.3, 800), (d, 560)], vokale=[(0, "i"), (d, "ä")], groesse=0.55, rau=0.5, hauch=0.45,
                           jitter=0.03, shimmer=0.12, neigung=0.25, lautstaerke=[(0, 0), (0.008, 1), (d * 0.5, 0.7), (d, 0)], sr=SR), 0.0, 0.9)
    mix_at(y, crackle(0.25, seed + 1, 250, lo=2000, hi=8000), 0.0, 0.5)
    return y


def kobold_tod(seed: int) -> np.ndarray:
    """Ein langgezogenes „iiieek“, dann verzischt er wie ein Funke, der ins Wasser fällt."""
    y = leer(1.8)
    d = 0.5
    mix_at(y, natur.stimme(d, seed, f0=[(0, 700), (d * 0.2, 820), (d, 420)], vokale=[(0, "i"), (d, "ä")], groesse=0.55, rau=0.5, hauch=0.5,
                           jitter=0.03, shimmer=0.12, neigung=0.25, knarren=0.3, lautstaerke=[(0, 0), (0.01, 1), (d * 0.6, 0.6), (d, 0)],
                           sr=SR), 0.0, 0.8)
    h = hiss(0.9, seed + 1, 2000, 8000, wellen=1)
    mix_at(y, h * natur.kurve(len(h), SR, [(0, 1), (0.9, 0)]), 0.35, 0.5)
    c = crackle(1.0, seed + 2, 80, lo=2000, hi=8000)
    mix_at(y, c * natur.kurve(len(c), SR, [(0, 1), (1.0, 0)]), 0.3, 0.4)
    mix_at(y, puff(seed + 3, 0.7, d=0.3), 0.4, 0.4)
    return y


# ====================================================================================================== Rankling, Kristallkriecher, Gartenhüter, Sternspinnling

def laub(d: float, seed: int, staerke=None, dichte: float = 500.0) -> np.ndarray:
    """Laub raschelt: viele winzige, trockene Knackser über einem leisen Rauschen, in Wellen (Blätter, die aneinander reiben)."""
    r = rng(seed)
    n = int(d * SR)
    k = crackle(d, seed, dichte, lo=1200, hi=8000)[:n]
    z = filt(r.standard_normal(n), "band", [2000, 7000], SR, 2)
    welle = 0.5 + 0.5 * natur.drift(n, SR, seed + 2, 1.0, 5.0).clip(0, 2) / 2
    env = natur.kurve(n, SR, staerke or [(0, 0), (d * 0.15, 1), (d * 0.7, 0.8), (d, 0)])
    return norm((norm(k) + 0.25 * norm(z)) * welle * env)


def rankling_ruhe(seed: int) -> np.ndarray:
    """Seine Blätter rascheln, ein Zweig knackt leise (ein dünnes Knarren hörte man als Stimme)."""
    r = rng(seed)
    d = r.uniform(0.9, 1.3)
    y = leer(d + 0.4)
    mix_at(y, laub(r.uniform(0.5, 0.9), seed), r.uniform(0.0, 0.3), 0.8)
    if r.random() < 0.6:
        mix_at(y, zweig(seed + 2, 0.3), r.uniform(0.1, d), 0.25)
    return y


def zweig(seed: int, groesse: float = 0.4) -> np.ndarray:
    """Ein Zweig knackt: trocken und kurz (klingen die Zweige nach, wird aus mehreren eine Tonfolge)."""
    y = leer(0.3)
    h = natur.aufschlag("holz", seed, groesse=groesse, sr=SR, dauer=0.15)
    mix_at(y, h * np.exp(-np.arange(len(h)) / SR / 0.012), 0.0, 0.7)
    mix_at(y, crackle(0.05, seed + 1, 600, lo=1500, hi=7000), 0.0, 0.7)
    return norm(y)


def rankling_schmerz(seed: int) -> np.ndarray:
    y = leer(0.7)
    mix_at(y, zweig(seed), 0.0, 0.9)
    mix_at(y, laub(0.35, seed + 1, [(0, 0), (0.03, 1), (0.35, 0)], 800), 0.0, 0.7)
    return y


def rankling_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(2.0)
    for k in range(int(r.integers(3, 5))):
        mix_at(y, zweig(seed + 3 * k, r.uniform(0.35, 0.55)), 0.05 + k * r.uniform(0.15, 0.25), 0.8 - 0.1 * k)
    mix_at(y, laub(1.3, seed + 20, [(0, 0), (0.05, 1), (1.3, 0)], 600), 0.0, 0.7)
    mix_at(y, thud(0.3, 140, 90, seed + 21, noise_hi=500, grit=0.6), 0.9, 0.35)
    return y


def rankling_schritt(seed: int) -> np.ndarray:
    y = leer(0.5)
    mix_at(y, schritt(seed, "gras", "fuss", 0.8), 0.0, 0.8)
    mix_at(y, laub(0.15, seed + 1, [(0, 0), (0.01, 1), (0.15, 0)], 500), 0.0, 0.3)
    return y


def kristall_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.9, 1.3)
    y = leer(d + 0.3)
    for k in range(int(r.integers(1, 3))):
        mix_at(y, salve(r.uniform(0.15, 0.3), seed + k, r.uniform(16, 24), 2200), r.uniform(0.0, d * 0.7), 0.8)
    for k in range(int(r.integers(2, 5))):
        mix_at(y, klirr(seed + 10 + k, r.uniform(5000, 7000), 0.006), r.uniform(0.0, d), r.uniform(0.15, 0.35))
    return y


def kristall_schmerz(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, eis(0.15, seed, 300), 0.0, 0.7)
    mix_at(y, salve(0.15, seed + 1, 45, 2400), 0.0, 0.7)
    mix_at(y, klirr(seed + 2, 6000, 0.006), 0.01, 0.3)
    return y


def kristall_tod(seed: int) -> np.ndarray:
    y = leer(1.6)
    mix_at(y, eis_bruch(seed, 0.45), 0.0, 0.8)
    mix_at(y, salve(0.9, seed + 1, 24, 2200, schwund=0.85), 0.1, 0.5)
    return y


def kristall_schritt(seed: int) -> np.ndarray:
    r = rng(seed)
    y = spinne_schritt(seed, 0.6)
    if r.random() < 0.4:
        mix_at(y, klirr(seed + 1, r.uniform(5000, 7000), 0.005), r.uniform(0.0, 0.08), 0.2)
    return y


def chorus_stimme(d: float, seed: int, f0: float, rau: float = 0.5, groesse: float = 1.6) -> np.ndarray:
    """Eine Stimme aus dem End: schwankend (ein langsames Vibrato), hauchig, sie schwillt an und bricht ab – nicht zu tief (tief
    und rau hörte man sie als Bauchgrummeln)."""
    v = natur.stimme(d, seed, f0=[(0, f0), (d * 0.3, f0 * 1.2), (d * 0.6, f0 * 0.9), (d, f0 * 0.8)],
                     vokale=[(0, "a"), (d * 0.4, "o"), (d * 0.7, "u"), (d, "o")], groesse=groesse, rau=rau, hauch=0.7, unter=0.1,
                     vibrato=0.03, vibrato_hz=6.5, jitter=0.03, shimmer=0.15, neigung=0.35,
                     lautstaerke=[(0, 0), (d * 0.5, 1), (d * 0.9, 0.8), (d, 0)], sr=SR)
    return filt(v, "high", 150, SR, 2)


def chorus_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.2, 1.7)
    y = leer(d + 0.5)
    mix_at(y, chorus_stimme(d, seed, r.uniform(115, 135)), 0.0, 0.9)
    mix_at(y, crackle(d, seed + 1, 25, lo=600, hi=3500), 0.0, 0.25)               # Chorus knackt
    return y


def chorus_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.3, 0.4)
    y = leer(0.8)
    v = natur.stimme(d, seed, f0=[(0, 170), (d * 0.3, 200), (d, 135)], vokale=[(0, "a"), (d, "ə")], groesse=1.6, rau=0.7, hauch=0.65,
                     unter=0.1, vibrato=0.04, vibrato_hz=7.0, jitter=0.04, shimmer=0.18, neigung=0.3,
                     lautstaerke=[(0, 0), (0.02, 1), (d * 0.6, 0.7), (d, 0)], sr=SR)
    mix_at(y, filt(v, "high", 150, SR, 2), 0.0, 0.9)
    mix_at(y, crackle(0.2, seed + 1, 200, lo=600, hi=4000), 0.0, 0.4)
    return y


def chorus_tod(seed: int) -> np.ndarray:
    d = 1.8
    y = leer(d + 1.0)
    mix_at(y, natur.stimme(d, seed, f0=[(0, 130), (d * 0.2, 150), (d * 0.6, 95), (d, 55)], vokale=[(0, "a"), (d * 0.5, "o"), (d, "u")],
                           groesse=1.6, rau=0.7, hauch=0.6, unter=0.3, vibrato=0.04, vibrato_hz=6.0, jitter=0.04, shimmer=0.2,
                           neigung=0.35, knarren=0.6, lautstaerke=[(0, 0), (0.05, 1), (d * 0.6, 0.7), (d, 0)], sr=SR), 0.0, 0.9)
    c = crackle(1.2, seed + 1, 150, lo=600, hi=4000)
    mix_at(y, c * natur.kurve(len(c), SR, [(0, 0.3), (0.3, 1), (1.2, 0)]), d * 0.6, 0.5)    # er zerfällt wie welkender Chorus
    mix_at(y, thud(0.6, 85, 50, seed + 2, noise_hi=400, grit=0.7), d * 0.85, 0.6)
    return y


def chorus_schritt(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, schritt(seed, "stein", "fuss", 2.5), 0.0, 0.85)
    mix_at(y, crackle(0.1, seed + 1, 150, lo=600, hi=3500), 0.01, 0.2)
    return y


def chorus_schrei(seed: int) -> np.ndarray:
    """Sein Schrei: steigt schwankend auf, hält und fällt – eine Stimme, die nicht ganz aus dieser Welt ist."""
    r = rng(seed)
    d = r.uniform(1.3, 1.6)
    v = natur.stimme(d, seed, f0=[(0, 220), (d * 0.3, 430), (d * 0.7, 400), (d, 260)], vokale=[(0, "a"), (d * 0.5, "o"), (d, "u")],
                     groesse=1.4, rau=0.75, hauch=0.6, unter=0.2, vibrato=0.035, vibrato_hz=7.5, jitter=0.04, shimmer=0.18, neigung=0.3,
                     lautstaerke=[(0, 0), (d * 0.25, 1), (d * 0.8, 0.85), (d, 0)], sr=SR)
    return natur.folge([v, 0.4], SR)


def stern_funkeln(d: float, seed: int) -> np.ndarray:
    return crackle(d, seed, 30, lo=5000, hi=11000)


def sternspinnling_schmerz(seed: int) -> np.ndarray:
    y = spinne_schmerz(seed, 0.45)
    mix_at(y, stern_funkeln(0.3, seed + 50), 0.0, 0.2)
    return y


def sternspinnling_tod(seed: int) -> np.ndarray:
    y = spinne_tod(seed, 0.45)
    f = stern_funkeln(0.8, seed + 50)
    mix_at(y, f * natur.kurve(len(f), SR, [(0, 1), (0.8, 0)]), len(y) / SR * 0.4, 0.3)
    return y


def sternspinnling_schritt(seed: int) -> np.ndarray:
    return spinne_schritt(seed, 0.45)


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil) oder None, Pegel LUFS)
SYNTH = {
    "minotaur_ambient": (mino_ruhe, 4, (1.0, 0.18), -19.5),
    "minotaur_hurt": (mino_schmerz, 3, (0.9, 0.16), -15.5),
    "minotaur_death": (mino_tod, 2, (1.0, 0.18), -15.0),
    "minotaur_step": (mino_schritt, 4, None, -20.5),
    "minotaur_roar": (mino_gebruell, 3, (1.2, 0.2), -13.5),
    "minotaur_snore": (mino_schnarchen, 3, (1.0, 0.16), -22.0),
    "sand_pharaoh_ambient": (pharao_ruhe, 4, (1.0, 0.18), -20.0),
    "sand_pharaoh_hurt": (pharao_schmerz, 3, (0.9, 0.16), -15.5),
    "sand_pharaoh_death": (pharao_tod, 2, (1.0, 0.18), -15.0),
    "sand_pharaoh_step": (pharao_schritt, 4, None, -21.0),
    "sand_wraith_ambient": (sandgeist_ruhe, 4, (0.8, 0.14), -21.0),
    "sand_wraith_hurt": (sandgeist_schmerz, 3, (0.6, 0.12), -16.5),
    "sand_wraith_death": (sandgeist_tod, 2, (0.8, 0.14), -16.0),
    "sand_wraith_step": (sandgeist_schritt, 4, None, -24.0),
    "scarab_ambient": (skarabaeus_ruhe, 4, (0.6, 0.12), -22.0),
    "scarab_hurt": (skarabaeus_schmerz, 3, (0.5, 0.1), -17.0),
    "scarab_death": (skarabaeus_tod, 2, (0.6, 0.12), -16.5),
    "scarab_step": (skarabaeus_schritt, 4, None, -24.0),
    "jackal_warden_ambient": (schakal_ruhe, 4, (1.0, 0.18), -19.5),
    "jackal_warden_hurt": (schakal_schmerz, 3, (0.9, 0.16), -15.5),
    "jackal_warden_death": (schakal_tod, 2, (1.0, 0.18), -15.0),
    "jackal_warden_step": (schakal_schritt, 4, None, -21.0),
    "jackal_warden_howl": (schakal_heulen, 2, (1.4, 0.24), -14.0),
    "ice_spider_ambient": (eisspinne_ruhe, 4, (0.7, 0.13), -20.5),
    "ice_spider_hurt": (eisspinne_schmerz, 3, (0.6, 0.12), -16.5),
    "ice_spider_death": (eisspinne_tod, 2, (0.7, 0.13), -16.0),
    "ice_spider_step": (eisspinne_schritt, 4, None, -22.5),
    "frost_spirit_ambient": (frostgeist_ruhe, 4, (0.8, 0.14), -21.0),
    "frost_spirit_hurt": (frostgeist_schmerz, 3, (0.6, 0.12), -16.5),
    "frost_spirit_death": (frostgeist_tod, 2, (0.8, 0.14), -16.0),
    "frost_tortoise_ambient": (frostpanzer_ruhe, 4, (0.8, 0.14), -20.5),
    "frost_tortoise_hurt": (frostpanzer_schmerz, 3, (0.7, 0.12), -16.0),
    "frost_tortoise_death": (frostpanzer_tod, 2, (0.8, 0.14), -15.5),
    "frost_tortoise_step": (frostpanzer_schritt, 4, None, -21.5),
    "coral_golem_ambient": (korallengolem_ruhe, 4, (1.0, 0.18), -20.0),
    "coral_golem_hurt": (korallengolem_schmerz, 3, (0.9, 0.16), -15.5),
    "coral_golem_death": (korallengolem_tod, 2, (1.0, 0.18), -15.0),
    "coral_golem_step": (korallengolem_schritt, 4, None, -21.0),
    "shell_warrior_ambient": (muschelkrieger_ruhe, 4, (0.8, 0.14), -20.5),
    "shell_warrior_hurt": (muschelkrieger_schmerz, 3, (0.7, 0.12), -16.0),
    "shell_warrior_death": (muschelkrieger_tod, 2, (0.8, 0.14), -15.5),
    "shell_warrior_step": (muschelkrieger_schritt, 4, None, -22.0),
    "deep_eel_ambient": (aal_ruhe, 4, (0.7, 0.13), -21.0),
    "deep_eel_hurt": (aal_schmerz, 3, (0.6, 0.12), -16.5),
    "deep_eel_death": (aal_tod, 2, (0.7, 0.13), -16.0),
    "deep_eel_step": (aal_schritt, 4, None, -23.0),
    "silt_kraken_ambient": (krake_ruhe, 4, (0.7, 0.13), -21.5),
    "silt_kraken_hurt": (krake_schmerz, 3, (0.6, 0.12), -16.5),
    "silt_kraken_death": (krake_tod, 2, (0.7, 0.13), -16.0),
    "silt_kraken_step": (krake_schritt, 4, None, -23.5),
    "moon_moth_ambient": (falter_ruhe, 4, (0.4, 0.06), -23.0),
    "moon_moth_hurt": (falter_schmerz, 3, (0.4, 0.06), -18.0),
    "moon_moth_death": (falter_tod, 2, (0.4, 0.06), -17.5),
    "night_wing_ambient": (nachtschwinge_ruhe, 4, (0.6, 0.1), -20.0),
    "night_wing_hurt": (nachtschwinge_schmerz, 3, (0.5, 0.1), -16.0),
    "night_wing_death": (nachtschwinge_tod, 2, (0.6, 0.1), -15.5),
    "soot_wing_ambient": (russ_ruhe, 4, (0.7, 0.13), -21.0),
    "soot_wing_hurt": (russ_schmerz, 3, (0.6, 0.12), -16.5),
    "soot_wing_death": (russ_tod, 2, (0.7, 0.13), -16.0),
    "spark_imp_ambient": (kobold_ruhe, 4, (0.7, 0.13), -21.0),
    "spark_imp_hurt": (kobold_schmerz, 3, (0.6, 0.12), -16.5),
    "spark_imp_death": (kobold_tod, 2, (0.7, 0.13), -16.0),
    "vineling_ambient": (rankling_ruhe, 4, (0.5, 0.08), -21.5),
    "vineling_hurt": (rankling_schmerz, 3, (0.5, 0.08), -16.5),
    "vineling_death": (rankling_tod, 2, (0.5, 0.08), -16.0),
    "vineling_step": (rankling_schritt, 4, None, -23.0),
    "crystal_crawler_ambient": (kristall_ruhe, 4, (0.7, 0.13), -21.5),
    "crystal_crawler_hurt": (kristall_schmerz, 3, (0.6, 0.12), -16.5),
    "crystal_crawler_death": (kristall_tod, 2, (0.7, 0.13), -16.0),
    "crystal_crawler_step": (kristall_schritt, 4, None, -23.5),
    "chorus_warden_ambient": (chorus_ruhe, 4, (1.0, 0.18), -20.0),
    "chorus_warden_hurt": (chorus_schmerz, 3, (0.9, 0.16), -15.5),
    "chorus_warden_death": (chorus_tod, 2, (1.0, 0.18), -15.0),
    "chorus_warden_step": (chorus_schritt, 4, None, -21.0),
    "chorus_warden_scream": (chorus_schrei, 2, (1.2, 0.2), -14.0),
    "star_spiderling_hurt": (sternspinnling_schmerz, 3, (0.6, 0.12), -17.0),
    "star_spiderling_death": (sternspinnling_tod, 2, (0.7, 0.13), -16.5),
    "star_spiderling_step": (sternspinnling_schritt, 4, None, -24.0),
}
WESEN = sorted({k.rsplit("_", 1)[0] for k in SYNTH})
# Reichweite (Blöcke): Mini-Bosse und große Wesen weiter
GROSS = {"minotaur", "sand_pharaoh", "jackal_warden", "chorus_warden", "coral_golem", "frost_tortoise"}
EXTRA = {"roar": 48, "howl": 48, "scream": 40, "snore": 12}
EVENTS = {}
for _w in WESEN:
    _gross = _w in GROSS
    for _art, (_klein, _grossw) in (("ambient", (16, 24)), ("hurt", (16, 24)), ("death", (24, 32)), ("step", (12, 16))):
        if f"{_w}_{_art}" in SYNTH:
            EVENTS[f"entity.{_w}.{_art}"] = (f"{_w}_{_art}", _grossw if _gross else _klein)
    for _art, _weit in EXTRA.items():
        if f"{_w}_{_art}" in SYNTH:
            EVENTS[f"entity.{_w}.{_art}"] = (f"{_w}_{_art}", _weit)


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level = SYNTH[name]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = fn(7300 + i * 53 + zlib.crc32(name.encode()) % 997)
        if space is not None:
            x = apply_room(x, room(SR, space[0], 3100 + i, stereo=False, damping=5000), space[1])
        x = filt(x, "high", 30.0, SR, 2)
        x = trim_tail(x, SR, -55.0)
        x = fade_edges(x, SR, 0.002, 0.05)
        x = fit_lufs(x, level)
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
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie minotaur_roar oder ein ganzes Wesen: minotaur)")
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
