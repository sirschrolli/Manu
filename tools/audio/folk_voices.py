#!/usr/bin/env python3
"""
Eigene Stimmen für die Menschen und die Wesen der Nacht (4.0.4). Bis 4.0.3 sprachen die Menschen der Mod – Dorfbewohner,
Bürger, Händler, Priester, Gildenherold, Gesandter, Reisende, Wahrsagerin, Archäologen, Baumeister – mit dem „Hrm“ der
großnasigen Dorfbewohner von Minecraft oder dem „Uff“ des Spielers, Soldaten nur mit einem Schlaggeräusch, Banditen wie
Plünderer; Vampire wie Illusionisten, Malachor und der Schattenarchivar wie Magier, der Schattenpirscher wie ein Enderman, die
Geister mit dem Seufzen aus dem Seelensandtal, der Geisterkapitän wie ein Ertrunkener, Umbrer und Kobold wie der fahrende
Händler, das Spiegelbild mit Glas und Amethyst.

- Menschen: eine Männer- und eine Frauenstimme (natur.stimme, ohne Wörter): „hm“, „hm?“, „mh-hm“, ein Seufzer, „na ja“,
  ein Räuspern; „ah!“ vor Schmerz, ein fallendes „aaah“ im Tod; „aha“ und „mh-hm!“ für Ja, „hm-hm“ und „nä“ für Nein.
- Soldaten (Männer) grunzen vor Schmerz und stöhnen im Tod (Soldatinnen nehmen die Frauenstimme); Banditen murren rau.
- Wesen der Nacht: der Vampir haucht und lacht leise, zischt vor Schmerz und zerfällt zu Asche; Malachor raunt beschwörend und
  lacht, wenn die Toten aufstehen; der Schattenarchivar flüstert zwischen raschelnden Seiten; der Schattenpirscher atmet rau
  und kreischt; der Klagegeist klagt (und schreit); die Geister im Geisterdorf seufzen; der Geisterkapitän gurgelt.
- Umbrer flüstern, der Kobold-Händler schnattert nasal und kichert, das Spiegelbild bekommt Risse und zerspringt.

Aufruf (aus dem Projektordner):
    python3 tools/audio/folk_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/folk/<stimme>_<art><n>.ogg
    Einträge "entity.<stimme>.<art>" in assets/kingdomsatwar/sounds.json (seit 4.0.4 auch entity.soldier.hurt/death und
    entity.bandit.*, die bis dahin tools/sound_events.py auf Klänge von Minecraft zeigen ließ)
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
from dungeon_voices import gurgeln, hiss, ketten, klick, leer, raunen  # noqa: E402
from monster_sounds import SR, bubbles, crackle, mix_at, norm, swept, thud, whisper  # noqa: E402
from wild_voices import eis, eis_bruch, schritt  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/folk"


# ====================================================================================================== Menschen

class P:
    """Eine Stimme: Grundton (Hz), Größe des Vokaltrakts, Neigung (Klangfarbe), Rauheit."""

    def __init__(self, f0: float, groesse: float, neigung: float, rau: float = 0.05, hauch: float = 0.18):
        self.f0, self.groesse, self.neigung, self.rau, self.hauch = f0, groesse, neigung, rau, hauch


MANN = P(118, 1.0, 0.42)
FRAU = P(212, 0.86, 0.32, hauch=0.25)
KRIEGER = P(112, 1.05, 0.42, rau=0.25)
BANDIT = P(102, 1.05, 0.45, rau=0.4, hauch=0.3)
# vor Schmerz weniger rau (rau hörte die Hörprobe ein Räuspern)
BANDIT_SCHMERZ = P(102, 1.05, 0.45, rau=0.15, hauch=0.3)


def silbe(d: float, seed: int, p: P, fa: float, fb: float, va: str, vb: str, nase: float = 0.0, hauch: float | None = None,
          rau: float | None = None, laut=None, knarren: float = 0.0) -> np.ndarray:
    """Eine Silbe: Tonhöhe von fa·f0 nach fb·f0, Vokal va → vb (mit nase = 0,95 wird es ein „m“)."""
    return natur.stimme(d, seed, f0=[(0, p.f0 * fa), (d, p.f0 * fb)], vokale=[(0, va), (d, vb)], groesse=p.groesse, nase=nase,
                        hauch=p.hauch if hauch is None else hauch, rau=p.rau if rau is None else rau, jitter=0.012, shimmer=0.05,
                        neigung=p.neigung, knarren=knarren, lautstaerke=laut or [(0, 0), (min(0.03, d * 0.2), 1), (d * 0.7, 0.8), (d, 0)],
                        sr=SR)


def raeuspern(seed: int, p: P) -> np.ndarray:
    return natur.stimme(0.14, seed, f0=[(0, p.f0 * 0.8), (0.14, p.f0 * 0.7)], vokale="ə", groesse=p.groesse, rau=1.0, unter=0.6,
                        hauch=0.8, jitter=0.1, shimmer=0.3, neigung=p.neigung, lautstaerke=[(0, 0), (0.01, 1), (0.1, 0.6), (0.14, 0)], sr=SR)


def mensch_ruhe(seed: int, p: P) -> np.ndarray:
    """Sechs Arten, ohne Wörter: „hm“, „hm?“, „mh-hm“, ein Seufzer, „na ja“, ein Räuspern."""
    r = rng(seed)
    art = seed % 6
    if art == 0:
        teile = [silbe(r.uniform(0.25, 0.35), seed, p, 1.0, 0.9, "u", "u", nase=0.95, hauch=0.1)]
    elif art == 1:
        # „hm?“ – erst gleich, erst am Ende fragend hinauf (ein durchgehendes Gleiten hörte die Hörprobe als „Boing“)
        teile = [natur.stimme(0.32, seed, f0=[(0, p.f0 * 0.98), (0.18, p.f0 * 0.96), (0.32, p.f0 * 1.17)], vokale="u", groesse=p.groesse,
                              nase=0.95, hauch=max(0.2, p.hauch), rau=p.rau, jitter=0.012, shimmer=0.05, neigung=p.neigung,
                              lautstaerke=[(0, 0), (0.03, 1), (0.22, 0.85), (0.32, 0)], sr=SR)]
    elif art == 2:
        teile = [silbe(0.16, seed, p, 0.95, 0.92, "u", "u", nase=0.95), 0.07, silbe(0.22, seed + 1, p, 1.12, 0.9, "u", "u", nase=0.95)]
    elif art == 3:
        teile = [0.5 * natur.atem(0.25, seed, ein=True, groesse=p.groesse, sr=SR), 0.05,
                 silbe(0.55, seed + 1, p, 1.1, 0.75, "a", "ə", hauch=0.6, laut=[(0, 0), (0.06, 1), (0.35, 0.6), (0.55, 0)])]
    elif art == 4:
        teile = [silbe(0.05, seed, p, 1.05, 1.05, "u", "u", nase=0.95), silbe(0.14, seed + 1, p, 1.08, 1.0, "a", "a"), 0.05,
                 silbe(0.05, seed + 2, p, 0.98, 0.98, "i", "i", nase=0.6), silbe(0.2, seed + 3, p, 0.98, 0.82, "a", "ə")]
    else:
        teile = [raeuspern(seed, p), 0.04, silbe(0.08, seed + 1, p, 1.05, 1.0, "ä", "ä"),
                 silbe(0.18, seed + 2, p, 1.0, 0.92, "ə", "u", nase=0.8)]
    return natur.folge(teile + [0.3], SR)


def mensch_schmerz(seed: int, p: P) -> np.ndarray:
    """Ein kurzes „ah!“ oder „uh!“: rasch hinauf, dann fallend, etwas rau."""
    r = rng(seed)
    d = r.uniform(0.16, 0.24)
    va, vb = [("a", "ə"), ("u", "ə"), ("ä", "ə")][seed % 3]
    v = natur.stimme(d, seed, f0=[(0, p.f0 * 1.35), (d * 0.25, p.f0 * 1.55), (d, p.f0 * 1.0)], vokale=[(0, va), (d, vb)], groesse=p.groesse,
                     rau=max(0.35, p.rau), hauch=0.35, jitter=0.02, shimmer=0.08, neigung=p.neigung,
                     lautstaerke=[(0, 0), (0.01, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)
    return natur.folge([v, 0.25], SR)


def mensch_tod(seed: int, p: P) -> np.ndarray:
    """Ein langes, fallendes „aaah“, das brüchig wird, und ein letzter Atemzug."""
    r = rng(seed)
    d = r.uniform(0.8, 1.1)
    v = natur.stimme(d, seed, f0=[(0, p.f0 * 1.45), (d * 0.15, p.f0 * 1.6), (d * 0.6, p.f0 * 1.0), (d, p.f0 * 0.6)],
                     vokale=[(0, "a"), (d * 0.5, "o"), (d, "ə")], groesse=p.groesse, rau=max(0.35, p.rau), hauch=0.45, jitter=0.02,
                     shimmer=0.1, neigung=p.neigung, knarren=0.6, lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.7), (d, 0)], sr=SR)
    aus = natur.atem(0.5, seed + 1, groesse=p.groesse, vokal="ə", sr=SR)
    return natur.folge([v, 0.05, 0.3 * aus, 0.3], SR)


def mensch_ja(seed: int, p: P) -> np.ndarray:
    """„aha“ (zwei helle Silben, die zweite höher) oder ein zustimmendes „mh-hm!“."""
    if seed % 2 == 0:
        teile = [silbe(0.12, seed, p, 1.0, 1.05, "a", "a"), 0.03, 0.3 * natur.atem(0.04, seed + 5, groesse=p.groesse, vokal="a", sr=SR),
                 silbe(0.22, seed + 1, p, 1.28, 1.05, "a", "a")]
    else:
        teile = [silbe(0.13, seed, p, 1.0, 1.0, "u", "u", nase=0.95), 0.05, silbe(0.2, seed + 1, p, 1.2, 1.35, "u", "u", nase=0.95)]
    return natur.folge(teile + [0.25], SR)


def mensch_nein(seed: int, p: P) -> np.ndarray:
    """„hm-hm“ (die erste Silbe höher, die zweite fällt) oder ein „nä“."""
    if seed % 2 == 0:
        teile = [silbe(0.14, seed, p, 1.15, 1.1, "u", "u", nase=0.95), 0.06, silbe(0.2, seed + 1, p, 1.0, 0.85, "u", "u", nase=0.95)]
    else:
        teile = [silbe(0.05, seed, p, 1.1, 1.1, "u", "u", nase=0.95), silbe(0.26, seed + 1, p, 1.1, 0.85, "ä", "ä")]
    return natur.folge(teile + [0.25], SR)


def krieger_schmerz(seed: int) -> np.ndarray:
    """Ein Soldat wird getroffen: ein gepresstes Grunzen durch die Zähne."""
    r = rng(seed)
    d = r.uniform(0.2, 0.3)
    f = KRIEGER.f0 * r.uniform(1.15, 1.3)
    v = natur.stimme(d, seed, f0=[(0, f * 0.9), (d * 0.3, f * 1.1), (d, f * 0.75)], vokale=[(0, "ʌ"), (d, "ə")], groesse=KRIEGER.groesse,
                     rau=0.5, unter=0.25, hauch=0.4, jitter=0.03, shimmer=0.12, neigung=0.38, knarren=0.4,
                     lautstaerke=[(0, 0), (0.015, 1), (d * 0.5, 0.8), (d, 0)], sr=SR)
    return natur.folge([v, 0.25], SR)


def krieger_tod(seed: int) -> np.ndarray:
    """Er stöhnt auf, sinkt zu Boden, die Rüstung klirrt."""
    r = rng(seed)
    y = mensch_tod(seed, KRIEGER)
    mix_at(y, ketten(0.4, seed + 7, 3, 0.45), len(y) / SR * 0.55, 0.45)
    mix_at(y, thud(0.4, 95, 60, seed + 8, noise_hi=400, grit=0.7), len(y) / SR * 0.58, 0.45 * r.uniform(0.9, 1.1))
    return y


def krieger_ruf(seed: int) -> np.ndarray:
    """
    Ein Kampfschrei (seit 4.0.6, der Fürst eines Reichs gerät in Zorn): ein langes, raues „raaah!“ oder „hoo-aaah!“, das oben
    bleibt und am Ende fällt; davor ein scharfer Atemzug.
    """
    r = rng(seed)
    f = KRIEGER.f0
    # zwei Silben wie „hu-raah!“, die zweite hoch geschrien (um 210 Hz), kaum rau und fallend (Runde 34–37: ein einziger, lang
    # gehaltener Vokal – tief und rau oder hoch – hörte die Hörprobe als Hund oder Krähe, ein rauer Schrei als Ente)
    d1, d2 = r.uniform(0.15, 0.2), r.uniform(0.55, 0.65)
    v1 = natur.stimme(d1, seed, f0=[(0, f * 1.35), (d1, f * 1.5)], vokale=[(0, "u"), (d1, "o")], groesse=KRIEGER.groesse, rau=0.12,
                      hauch=0.35, jitter=0.03, shimmer=0.08, neigung=0.4, lautstaerke=[(0, 0), (0.03, 0.8), (d1 * 0.7, 0.7), (d1, 0)], sr=SR)
    v2 = natur.stimme(d2, seed + 3, f0=[(0, f * 1.7), (d2 * 0.25, f * 1.9), (d2 * 0.6, f * 1.75), (d2, f * 1.3)],
                      vokale=[(0, "a"), (d2 * 0.7, "a"), (d2, "ʌ")], groesse=KRIEGER.groesse, rau=0.12, hauch=0.35, jitter=0.03,
                      shimmer=0.1, neigung=0.4, knarren=0.15, lautstaerke=[(0, 0), (0.03, 1), (d2 * 0.55, 0.85), (d2, 0)], sr=SR)
    teile = [0.5 * natur.atem(0.18, seed + 1, ein=True, groesse=KRIEGER.groesse, sr=SR), 0.04,
             0.4 * natur.atem(0.05, seed + 2, groesse=KRIEGER.groesse, vokal="u", sr=SR), v1, 0.03,
             0.45 * natur.atem(0.05, seed + 4, groesse=KRIEGER.groesse, vokal="a", sr=SR), v2]
    return natur.folge(teile + [0.3], SR)


def bandit_ruhe(seed: int) -> np.ndarray:
    """Ein Bandit murrt: ein raues „hmpf“, ein kurzes, hämisches „heh“ oder ein Räuspern und Ausspucken."""
    r = rng(seed)
    art = seed % 4
    if art == 0:
        teile = [silbe(0.22, seed, BANDIT, 1.0, 0.85, "u", "u", nase=0.9, rau=0.6), 0.04,
                 0.5 * natur.atem(0.12, seed + 3, groesse=BANDIT.groesse, schnauben=True, sr=SR)]
    elif art == 1:
        teile = []
        for k in range(int(r.integers(2, 4))):
            teile += [silbe(0.09, seed + k, BANDIT, 1.25 - 0.06 * k, 1.1 - 0.06 * k, "ä", "ə", hauch=0.6), 0.07]
    elif art == 2:
        teile = [raeuspern(seed, BANDIT), 0.12, 0.6 * natur.atem(0.08, seed + 4, groesse=0.8, vokal="u", sr=SR)]
    else:
        teile = [silbe(0.3, seed, BANDIT, 0.95, 0.8, "ʌ", "ə", rau=0.6, knarren=0.4)]
    return natur.folge(teile + [0.3], SR)


# ====================================================================================================== Wesen der Nacht

def vampir_ruhe(seed: int) -> np.ndarray:
    """Er haucht durch die Zähne oder lacht leise und kalt in sich hinein."""
    r = rng(seed)
    if seed % 2 == 0:
        y = leer(1.4)
        a = filt(natur.atem(r.uniform(0.6, 0.9), seed, groesse=0.9, vokal="i", sr=SR), "high", 1500, SR, 2)
        mix_at(y, norm(a), 0.0, 0.7)
        return y
    # ein leises Lachen in sich hinein: weich einsetzende, gehauchte Silben (hart einsetzende klangen wie Klopfen)
    teile = [0.4 * natur.atem(0.15, seed + 9, ein=True, groesse=1.0, vokal="ä", sr=SR), 0.03]
    for k in range(int(r.integers(3, 5))):
        d = r.uniform(0.11, 0.15)
        teile += [natur.stimme(d, seed * 3 + k, f0=[(0, 112 - 4 * k), (d, 100 - 4 * k)], vokale=[(0, "ä"), (d, "ə")], groesse=1.0,
                               hauch=0.85, rau=0.2, jitter=0.02, shimmer=0.08, neigung=0.45,
                               lautstaerke=[(0, 0), (0.035, 1), (d * 0.6, 0.5), (d, 0)], sr=SR), r.uniform(0.05, 0.08)]
    return natur.folge(teile + [0.3], SR)


def vampir_schmerz(seed: int) -> np.ndarray:
    """Er faucht: ein scharfes Zischen durch die Fänge, rau angestimmt."""
    r = rng(seed)
    y = leer(0.7)
    a = filt(natur.atem(0.3, seed, groesse=0.85, vokal="i", schnauben=False, sr=SR), "high", 1200, SR, 2)
    mix_at(y, norm(a), 0.0, 0.8)
    d = r.uniform(0.16, 0.22)
    mix_at(y, natur.stimme(d, seed + 1, f0=[(0, 180), (d * 0.3, 210), (d, 140)], vokale=[(0, "ä"), (d, "ə")], groesse=1.0, rau=0.7,
                           hauch=0.7, jitter=0.04, shimmer=0.15, neigung=0.35, lautstaerke=[(0, 0), (0.01, 1), (d * 0.5, 0.6), (d, 0)],
                           sr=SR), 0.01, 0.7)
    return y


def vampir_tod(seed: int) -> np.ndarray:
    """Ein langgezogenes, zischendes Stöhnen – und er zerfällt zu Asche."""
    d = 1.0
    y = leer(2.4)
    v = natur.stimme(d, seed, f0=[(0, 170), (d * 0.2, 190), (d, 85)], vokale=[(0, "a"), (d * 0.6, "o"), (d, "ə")], groesse=1.0, rau=0.5,
                     hauch=0.75, jitter=0.03, shimmer=0.12, neigung=0.4, knarren=0.6, lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.6), (d, 0)],
                     sr=SR)
    mix_at(y, v, 0.0, 0.8)
    h = hiss(1.4, seed + 1, 1500, 7000, wellen=1)
    mix_at(y, h * natur.kurve(len(h), SR, [(0, 0.3), (0.4, 1), (1.4, 0)]), 0.3, 0.5)
    c = crackle(1.2, seed + 2, 220, lo=800, hi=6000)
    mix_at(y, c * natur.kurve(len(c), SR, [(0, 0), (0.2, 1), (1.2, 0)]), 0.6, 0.5)       # Asche rieselt
    return y


def malachor_raunen(d: float, seed: int, f0: float) -> np.ndarray:
    """Er raunt eine Beschwörung: alte, raue Silben, halb geflüstert."""
    r = rng(seed)
    teile = []
    t = 0.0
    k = 0
    while t < d:
        sd = r.uniform(0.14, 0.26)
        va, vb = r.choice(["a", "o", "u", "ʌ", "ä"]), r.choice(["ə", "u", "a"])
        teile += [natur.stimme(sd, seed * 7 + k, f0=[(0, f0 * r.uniform(1.0, 1.15)), (sd, f0 * r.uniform(0.85, 0.95))], vokale=[(0, va), (sd, vb)],
                               groesse=1.05, rau=0.6, unter=0.2, hauch=0.7, jitter=0.03, shimmer=0.12, neigung=0.45, knarren=0.2,
                               lautstaerke=[(0, 0), (0.02, 1), (sd * 0.6, 0.7), (sd, 0)], sr=SR), r.uniform(0.04, 0.1)]
        t += sd + 0.07
        k += 1
    return natur.folge(teile, SR)


def malachor_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    v = malachor_raunen(r.uniform(1.0, 1.5), seed, r.uniform(92, 104))
    y = leer(len(v) / SR + 0.6)
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, whisper(len(v) / SR, seed + 1, [(0, 0), (0.2, 1), (0.8, 0.8), (1, 0)], rate=4.5, shift=1.1), 0.05, 0.3)
    return y


def malachor_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.8)
    mix_at(y, raunen(0.4, seed, r.uniform(120, 135), 1.05, [(0, "a"), (0.4, "ə")], rau=0.85, knarren=0.5, atem=0.5), 0.0, 1.0)
    return y


def malachor_tod(seed: int) -> np.ndarray:
    """Ein langes, brechendes Stöhnen; die Seelen, die er band, entweichen."""
    y = leer(2.6)
    mix_at(y, raunen(1.4, seed, 110, 1.05, [(0, "a"), (0.7, "o"), (1.4, "u")], rau=0.8, knarren=0.8, atem=0.8), 0.0, 1.0)
    w = swept(1.6, [(0, 600), (0.5, 1400), (1, 2600)], 1.2, [(0, 0), (0.3, 0.8), (1, 0)], seed + 1, flicker=0.4)
    mix_at(y, w, 0.6, 0.45)
    return y


def malachor_lachen(seed: int) -> np.ndarray:
    """Die Toten stehen auf, und er lacht: ein trockenes, heiseres „ha-ha-ha“, das abfällt."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(4, 7))):
        d = r.uniform(0.1, 0.14)
        f = r.uniform(118, 128) * (1 - 0.04 * k)
        teile += [natur.stimme(d, seed * 3 + k, f0=[(0, f * 1.08), (d, f * 0.9)], vokale=[(0, "a"), (d, "ʌ")], groesse=1.05, hauch=0.6,
                               rau=0.55, unter=0.2, jitter=0.03, shimmer=0.12, neigung=0.42,
                               lautstaerke=[(0, 0), (0.012, 1), (d * 0.6, 0.6), (d, 0)], sr=SR) * (1.0 - 0.08 * k), r.uniform(0.05, 0.08)]
    return natur.folge(teile + [0.4], SR)


def seiten(d: float, seed: int, staerke: float = 0.7) -> np.ndarray:
    """Seiten blättern und rascheln: kurze, trockene Stöße hellen Rauschens."""
    r = rng(seed)
    y = leer(d + 0.1)
    t = r.uniform(0.0, 0.05)
    while t < d:
        n = int(r.uniform(0.04, 0.09) * SR)
        z = filt(r.standard_normal(n), "band", [1500, 7000], SR, 2) * natur.kurve(n, SR, [(0, 0), (0.005, 1), (n / SR, 0)])
        mix_at(y, norm(z), t, r.uniform(0.4, 1.0) * staerke)
        t += r.uniform(0.07, 0.2)
    return y


ARCHIVAR = P(125, 1.0, 0.42, hauch=0.97)


def fluester_silbe(d: float, seed: int, p: P, va: str, vb: str) -> np.ndarray:
    """Eine geflüsterte Silbe: nur Atem (keine Stimmlippen), durch den Trakt geformt – so flüstert ein Mensch wirklich."""
    r = rng(seed)
    n = int(d * SR)
    nz = filt(r.standard_normal(n), "band", [300, 8000], SR, 2)
    env = natur.kurve(n, SR, [(0, 0), (min(0.025, d * 0.2), 1), (d * 0.6, 0.75), (d, 0)])
    y = natur.vokaltrakt(nz * env, SR, [(0, va), (d, vb)], groesse=p.groesse, seed=seed + 3)
    return y / (np.max(np.abs(y)) + 1e-9)


def zischlaut(seed: int, hoch: bool) -> np.ndarray:
    """Ein geflüstertes „s“ (hoch) oder „sch“."""
    r = rng(seed)
    d = r.uniform(0.04, 0.08)
    n = int(d * SR)
    z = filt(r.standard_normal(n), "band", [4200, 9500] if hoch else [1800, 5200], SR, 2)
    return norm(z * natur.kurve(n, SR, [(0, 0), (d * 0.45, 1), (d, 0.2)]))


def fluestern(seed: int, p: P, silben=(4, 7)) -> np.ndarray:
    """
    Geflüsterte Wörter: Silben aus reinem Atem, ab und zu ein „s“ oder „sch“ davor, unregelmäßige Pausen. (4.0.4, Runde 21:
    gefiltertes Rauschen allein hörte die Hörprobe als Geräusch, eine stark gehauchte Stimme als Musik.)
    """
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(*silben))):
        if r.random() < 0.45:
            teile += [0.45 * zischlaut(seed * 7 + k, r.random() < 0.55)]
        d = r.uniform(0.09, 0.2)
        va, vb = r.choice(["a", "o", "e", "u", "i", "ä"]), r.choice(["ə", "a", "i", "e"])
        teile += [fluester_silbe(d, seed * 5 + k, p, va, vb), r.uniform(0.02, 0.16)]
    return natur.folge(teile, SR)


def archivar_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    w = fluestern(seed, ARCHIVAR)
    d = len(w) / SR
    y = leer(d + 0.6)
    mix_at(y, w, 0.0, 0.9)
    if seed % 2 == 0:
        mix_at(y, seiten(r.uniform(0.2, 0.4), seed + 1, 0.6), r.uniform(0.1, d * 0.7), 0.25)
    return y


def archivar_schmerz(seed: int) -> np.ndarray:
    y = leer(0.7)
    a = filt(natur.atem(0.25, seed, groesse=0.9, vokal="ä", sr=SR), "high", 900, SR, 2)
    mix_at(y, norm(a), 0.0, 0.8)
    mix_at(y, seiten(0.25, seed + 1, 1.0), 0.0, 0.6)
    return y


def archivar_tod(seed: int) -> np.ndarray:
    """Das Flüstern verweht, und unzählige Seiten flattern davon."""
    y = leer(2.6)
    w = fluestern(seed, ARCHIVAR, (5, 8))
    mix_at(y, w * natur.kurve(len(w), SR, [(0, 1), (len(w) / SR, 0.1)]), 0.0, 0.85)
    s = seiten(1.2, seed + 1, 1.0)
    mix_at(y, s * natur.kurve(len(s), SR, [(0, 0.3), (0.3, 1), (1.2, 0)]), 0.5, 0.35)
    return y


def pirscher_ruhe(seed: int) -> np.ndarray:
    """Rauer, langsamer Atem aus der Dunkelheit, ein- und aus."""
    r = rng(seed)
    ein = natur.atem(r.uniform(0.5, 0.7), seed, ein=True, groesse=1.3, vokal="o", sr=SR)
    aus = natur.stimme(r.uniform(0.6, 0.8), seed + 1, f0=[(0, 70), (0.7, 60)], vokale="ə", groesse=1.3, rau=0.9, unter=0.5, hauch=0.95,
                       jitter=0.08, shimmer=0.3, neigung=0.5, lautstaerke=[(0, 0), (0.1, 1), (0.5, 0.6), (0.7, 0)], sr=SR)
    return natur.folge([0.6 * ein, 0.1, aus, 0.4], SR)


def pirscher_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.25, 0.32)
    v = natur.stimme(d, seed, f0=[(0, 380), (d * 0.3, 450), (d, 300)], vokale=[(0, "ä"), (d, "a")], groesse=1.1, rau=1.0, unter=0.3,
                     hauch=0.95, jitter=0.08, shimmer=0.35, neigung=0.2, lautstaerke=[(0, 0), (0.015, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)
    return natur.folge([v, 0.3], SR)


def pirscher_tod(seed: int) -> np.ndarray:
    """Er löst sich auf: ein Schrei, der in einem Zischen versinkt."""
    y = leer(2.0)
    d = 0.6
    mix_at(y, natur.stimme(d, seed, f0=[(0, 420), (d * 0.2, 480), (d, 200)], vokale=[(0, "ä"), (d, "o")], groesse=1.1, rau=1.0, hauch=0.95,
                           jitter=0.08, shimmer=0.35, neigung=0.25, knarren=0.5, lautstaerke=[(0, 0), (0.02, 1), (d * 0.6, 0.6), (d, 0)], sr=SR),
           0.0, 0.8)
    h = hiss(1.4, seed + 1, 800, 6000, wellen=1)
    mix_at(y, h * natur.kurve(len(h), SR, [(0, 0.2), (0.3, 1), (1.4, 0)]), 0.2, 0.6)
    return y


def klagen(d: float, seed: int, f0: float, steigen: float = 1.15) -> np.ndarray:
    """Ein klagender, gehauchter Laut: „uuuh-oooh“, er schwankt und zittert, aber rau genug, dass es kein Gesang wird."""
    return natur.stimme(d, seed, f0=[(0, f0), (d * 0.4, f0 * steigen), (d, f0 * 0.8)], vokale=[(0, "u"), (d * 0.5, "o"), (d, "u")], groesse=0.85,
                        hauch=0.85, rau=0.45, jitter=0.03, shimmer=0.15, neigung=0.35, vibrato=0.02, vibrato_hz=5.0,
                        lautstaerke=[(0, 0), (d * 0.3, 1), (d * 0.75, 0.8), (d, 0)], sr=SR)


def klagegeist_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    return natur.folge([klagen(r.uniform(1.2, 1.6), seed, r.uniform(250, 290)), 0.4], SR)


def klagegeist_schmerz(seed: int) -> np.ndarray:
    """Ein gehauchtes „ooh!“ (ein heller Schrei auf „a“ klang wie eine Krähe)."""
    r = rng(seed)
    d = r.uniform(0.25, 0.32)
    v = natur.stimme(d, seed, f0=[(0, 360), (d * 0.3, 450), (d, 300)], vokale=[(0, "o"), (d, "u")], groesse=0.85, rau=0.3, hauch=0.95,
                     jitter=0.03, shimmer=0.12, neigung=0.35, lautstaerke=[(0, 0), (0.03, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)
    return natur.folge([v, 0.3], SR)


def klagegeist_tod(seed: int) -> np.ndarray:
    v = klagen(1.6, seed, 320, steigen=1.2)
    return natur.folge([v * natur.kurve(len(v), SR, [(0, 1), (0.8, 0.9), (1.6, 0.2)]), 0.4], SR)


def klagegeist_schrei(seed: int) -> np.ndarray:
    """Sein Klageschrei: hoch, gehaucht und rau, er steigt und bricht ab."""
    r = rng(seed)
    d = r.uniform(1.0, 1.3)
    v = natur.stimme(d, seed, f0=[(0, 420), (d * 0.3, 640), (d * 0.7, 600), (d, 380)], vokale=[(0, "a"), (d * 0.5, "ä"), (d, "o")], groesse=0.85,
                     rau=0.55, hauch=0.8, jitter=0.04, shimmer=0.18, neigung=0.25, vibrato=0.02, vibrato_hz=6.0,
                     lautstaerke=[(0, 0), (d * 0.2, 1), (d * 0.8, 0.85), (d, 0)], sr=SR)
    return natur.folge([v, 0.4], SR)


def geist_seufzen(seed: int) -> np.ndarray:
    """Ein Geist seufzt: ein langes, fast tonloses „haaa“, kaum Stimme darin."""
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    a = natur.atem(d, seed, groesse=0.95, vokal="a", sr=SR)
    v = natur.stimme(d, seed + 1, f0=[(0, 190), (d, 150)], vokale=[(0, "a"), (d, "o")], groesse=0.95, hauch=0.95, rau=0.2, jitter=0.02,
                     shimmer=0.1, neigung=0.5, lautstaerke=[(0, 0), (d * 0.25, 1), (d, 0)], sr=SR)
    return natur.folge([norm(norm(a) + 0.3 * v), 0.4], SR)


def kapitaen_ruhe(seed: int) -> np.ndarray:
    """Der Geisterkapitän murrt durch das Wasser in seiner Kehle; Blasen steigen, Planken knarren."""
    r = rng(seed)
    d = r.uniform(1.0, 1.4)
    y = leer(d + 0.6)
    mix_at(y, gurgeln(d, seed, r.uniform(88, 100), knarren=0.4), 0.0, 1.0)
    mix_at(y, bubbles(d, seed + 1, 8, 200, 600, cycles=(4, 8)), 0.0, 0.25)
    return y


def kapitaen_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    return natur.folge([gurgeln(r.uniform(0.3, 0.4), seed, r.uniform(125, 140), knarren=0.4), 0.3], SR)


def kapitaen_tod(seed: int) -> np.ndarray:
    y = leer(2.6)
    mix_at(y, gurgeln(1.4, seed, 110, knarren=0.8), 0.0, 1.0)
    mix_at(y, bubbles(1.4, seed + 1, 20, 150, 600, cycles=(4, 8)), 0.6, 0.35)
    mix_at(y, thud(0.5, 85, 50, seed + 2, noise_hi=350, grit=0.7), 1.3, 0.5)
    mix_at(y, ketten(0.6, seed + 3, 4, 0.45), 1.3, 0.35)
    return y


def kapitaen_schritt(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, schritt(seed, "wasser", "fuss", 2.0, schleifen=0.15), 0.0, 0.8)
    mix_at(y, natur.aufschlag("holz", seed + 1, groesse=1.0, sr=SR, dauer=0.2) * np.exp(-np.arange(int(0.2 * SR)) / SR / 0.02), 0.0, 0.25)
    return y


# ====================================================================================================== Umbrer, Kobold, Spiegelbild

UMBRER = P(150, 0.95, 0.4, hauch=0.95)
# nicht zu nasal: hoch und durch die Nase hörte die Hörprobe eine Ente („Quack“)
KOBOLD = P(245, 0.72, 0.3, rau=0.3, hauch=0.35)
KOBOLD_NASE = 0.15


def umbrer_ruhe(seed: int) -> np.ndarray:
    """Umbrer flüstern: Silben ohne Stimme, nur Atem durch den Mund, leise und rasch."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(3, 6))):
        d = r.uniform(0.1, 0.18)
        va, vb = r.choice(["a", "o", "e", "u"]), r.choice(["ə", "a", "i"])
        teile += [silbe(d, seed * 5 + k, UMBRER, r.uniform(0.95, 1.1), r.uniform(0.85, 0.95), va, vb, hauch=0.98, rau=0.1),
                  r.uniform(0.04, 0.1)]
    return natur.folge(teile + [0.3], SR)


def umbrer_schmerz(seed: int) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, norm(filt(natur.atem(0.25, seed, ein=True, groesse=0.95, vokal="a", sr=SR), "high", 500, SR, 2)), 0.0, 0.9)
    return y


def umbrer_tod(seed: int) -> np.ndarray:
    y = leer(2.0)
    a = natur.atem(1.2, seed, groesse=0.95, vokal="a", sr=SR)
    mix_at(y, norm(a) * natur.kurve(len(a), SR, [(0, 0), (0.1, 1), (1.2, 0)]), 0.0, 0.8)
    mix_at(y, whisper(1.0, seed + 1, [(0, 0), (0.1, 1), (1, 0)], rate=3.0, shift=1.0), 0.0, 0.5)
    return y


def umbrer_ja(seed: int) -> np.ndarray:
    """Ein gehauchtes „a-ha“ – mit hörbarem „h“ (ohne hörte die Hörprobe eine Ente)."""
    return natur.folge([0.35 * natur.atem(0.05, seed + 5, groesse=UMBRER.groesse, vokal="a", sr=SR),
                        silbe(0.12, seed, UMBRER, 1.0, 1.0, "a", "a", hauch=0.98), 0.03,
                        0.35 * natur.atem(0.05, seed + 6, groesse=UMBRER.groesse, vokal="a", sr=SR),
                        silbe(0.2, seed + 1, UMBRER, 1.12, 0.98, "a", "ə", hauch=0.98), 0.25], SR)


def umbrer_nein(seed: int) -> np.ndarray:
    return natur.folge([silbe(0.14, seed, UMBRER, 1.15, 1.1, "u", "u", hauch=0.98), 0.06, silbe(0.2, seed + 1, UMBRER, 1.0, 0.85, "u", "u", hauch=0.98),
                        0.25], SR)


def kobold_schnattern(seed: int) -> np.ndarray:
    """Der Kobold schnattert: rasche Silben, auf und ab."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(4, 7))):
        d = r.uniform(0.06, 0.1)
        va, vb = r.choice(["ä", "a", "e", "i"]), r.choice(["ə", "a", "e"])
        teile += [silbe(d, seed * 5 + k, KOBOLD, r.uniform(0.9, 1.25), r.uniform(0.85, 1.05), va, vb, nase=KOBOLD_NASE), r.uniform(0.03, 0.07)]
    return natur.folge(teile + [0.3], SR)


def kobold_kichern(seed: int) -> np.ndarray:
    """Kichern: kurze helle Silben, jede mit einem Hauch davor („hi-hi-hi“; ohne Hauch hörte die Hörprobe ein „Boing“)."""
    r = rng(seed)
    teile = []
    for k in range(int(r.integers(3, 5))):
        d = r.uniform(0.06, 0.08)
        teile += [0.4 * natur.atem(0.035, seed * 3 + k + 50, groesse=KOBOLD.groesse, vokal="i", sr=SR),
                  silbe(d, seed * 3 + k, KOBOLD, 1.25 - 0.05 * k, 1.15 - 0.05 * k, "i", "e", nase=KOBOLD_NASE, hauch=0.6),
                  r.uniform(0.04, 0.06)]
    return natur.folge(teile + [0.3], SR)


def kobold_ruhe(seed: int) -> np.ndarray:
    return kobold_kichern(seed) if seed % 3 == 0 else kobold_schnattern(seed)


def kobold_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.12, 0.16)
    return natur.folge([silbe(d, seed, KOBOLD, 1.5, 1.2, "i", "ä", nase=KOBOLD_NASE, rau=0.4,
                              laut=[(0, 0), (0.008, 1), (d * 0.5, 0.7), (d, 0)]), 0.25], SR)


def kobold_tod(seed: int) -> np.ndarray:
    """
    Ein spitzer Schrei, der in ein heiseres Stöhnen kippt; dann sackt er zusammen. (Runde 21: ein langer gleitender Ton mit
    dumpfem Aufschlag hörte die Hörprobe als Musik und Trommel.)
    """
    y = leer(1.3)
    d1 = 0.2
    mix_at(y, silbe(d1, seed, KOBOLD, 1.55, 1.35, "i", "ä", nase=KOBOLD_NASE, rau=0.5, hauch=0.45,
                    laut=[(0, 0), (0.008, 1), (d1 * 0.6, 0.8), (d1, 0)]), 0.0, 0.9)
    d2 = 0.42
    mix_at(y, silbe(d2, seed + 2, KOBOLD, 1.05, 0.75, "ä", "ə", nase=KOBOLD_NASE, rau=0.45, hauch=0.7, knarren=0.6,
                    laut=[(0, 0), (0.02, 0.8), (d2 * 0.5, 0.5), (d2, 0)]), d1 + 0.03, 0.75)
    mix_at(y, 0.5 * natur.atem(0.35, seed + 4, groesse=KOBOLD.groesse, vokal="ə", sr=SR), d1 + d2 + 0.02, 0.5)
    return y


def kobold_ja(seed: int) -> np.ndarray:
    """Ein zufriedenes „hehe!“ (zwei kurze Silben mit Hauch davor, die zweite höher)."""
    return natur.folge([0.4 * natur.atem(0.04, seed + 5, groesse=KOBOLD.groesse, vokal="e", sr=SR),
                        silbe(0.09, seed, KOBOLD, 1.1, 1.05, "e", "ə", nase=KOBOLD_NASE, hauch=0.55), 0.05,
                        0.4 * natur.atem(0.04, seed + 6, groesse=KOBOLD.groesse, vokal="e", sr=SR),
                        silbe(0.12, seed + 1, KOBOLD, 1.3, 1.1, "e", "ə", nase=KOBOLD_NASE, hauch=0.55), 0.25], SR)


def kobold_nein(seed: int) -> np.ndarray:
    return natur.folge([silbe(0.12, seed, KOBOLD, 1.2, 1.15, "a", "a", nase=KOBOLD_NASE), 0.05,
                        silbe(0.16, seed + 1, KOBOLD, 1.05, 0.85, "a", "ə", nase=KOBOLD_NASE), 0.25], SR)


def spiegel_schmerz(seed: int) -> np.ndarray:
    """Das Spiegelbild bekommt einen Riss: ein heller, kurzer Sprung im Glas."""
    r = rng(seed)
    y = leer(0.5)
    mix_at(y, eis(0.12, seed, 300), 0.0, 0.8)
    mix_at(y, klick(seed + 1, r.uniform(4500, 6000), 0.003, q=8), 0.0, 0.5)
    return y


def spiegel_tod(seed: int) -> np.ndarray:
    """Es zerspringt."""
    return eis_bruch(seed, 0.6)


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil) oder None, Pegel LUFS)
SYNTH = {}
for _name, _p in (("human_male", MANN), ("human_female", FRAU)):
    SYNTH.update({
        f"{_name}_ambient": (lambda s, p=_p: mensch_ruhe(s, p), 6, (0.6, 0.1), -20.0),
        f"{_name}_hurt": (lambda s, p=_p: mensch_schmerz(s, p), 3, (0.5, 0.08), -16.0),
        f"{_name}_death": (lambda s, p=_p: mensch_tod(s, p), 2, (0.6, 0.1), -15.5),
        f"{_name}_yes": (lambda s, p=_p: mensch_ja(s, p), 2, (0.5, 0.08), -19.0),
        f"{_name}_no": (lambda s, p=_p: mensch_nein(s, p), 2, (0.5, 0.08), -19.0),
    })
SYNTH.update({
    "soldier_hurt": (krieger_schmerz, 3, (0.5, 0.08), -16.0),
    "soldier_death": (krieger_tod, 2, (0.6, 0.1), -15.5),
    "soldier_warcry": (krieger_ruf, 3, (0.8, 0.14), -14.0),
    "bandit_ambient": (bandit_ruhe, 4, (0.6, 0.1), -20.0),
    "bandit_hurt": (lambda s: mensch_schmerz(s, BANDIT_SCHMERZ), 3, (0.5, 0.08), -16.0),
    "bandit_death": (lambda s: mensch_tod(s, BANDIT), 2, (0.6, 0.1), -15.5),
    "vampire_ambient": (vampir_ruhe, 4, (0.7, 0.12), -21.0),
    "vampire_hurt": (vampir_schmerz, 3, (0.6, 0.1), -16.0),
    "vampire_death": (vampir_tod, 2, (0.7, 0.12), -15.5),
    "necromancer_ambient": (malachor_ruhe, 4, (1.0, 0.18), -19.5),
    "necromancer_hurt": (malachor_schmerz, 3, (0.9, 0.16), -15.5),
    "necromancer_death": (malachor_tod, 2, (1.0, 0.18), -15.0),
    "necromancer_laugh": (malachor_lachen, 3, (1.0, 0.18), -16.5),
    "shadow_archivist_ambient": (archivar_ruhe, 4, (1.0, 0.18), -20.0),
    "shadow_archivist_hurt": (archivar_schmerz, 3, (0.9, 0.16), -16.0),
    "shadow_archivist_death": (archivar_tod, 2, (1.0, 0.18), -15.5),
    "shade_stalker_ambient": (pirscher_ruhe, 4, (0.8, 0.14), -21.0),
    "shade_stalker_hurt": (pirscher_schmerz, 3, (0.7, 0.12), -16.0),
    "shade_stalker_death": (pirscher_tod, 2, (0.8, 0.14), -15.5),
    "wailing_spirit_ambient": (klagegeist_ruhe, 4, (1.0, 0.2), -21.0),
    "wailing_spirit_hurt": (klagegeist_schmerz, 3, (0.8, 0.16), -16.5),
    "wailing_spirit_death": (klagegeist_tod, 2, (1.0, 0.2), -16.0),
    "wailing_spirit_wail": (klagegeist_schrei, 2, (1.2, 0.22), -14.5),
    "village_ghost_ambient": (geist_seufzen, 4, (1.0, 0.2), -22.0),
    "ghost_captain_ambient": (kapitaen_ruhe, 4, (1.0, 0.18), -19.5),
    "ghost_captain_hurt": (kapitaen_schmerz, 3, (0.9, 0.16), -15.5),
    "ghost_captain_death": (kapitaen_tod, 2, (1.0, 0.18), -15.0),
    "ghost_captain_step": (kapitaen_schritt, 4, None, -21.0),
    "umbrer_ambient": (umbrer_ruhe, 4, (0.6, 0.1), -22.0),
    "umbrer_hurt": (umbrer_schmerz, 3, (0.5, 0.08), -17.0),
    "umbrer_death": (umbrer_tod, 2, (0.6, 0.1), -16.5),
    "umbrer_yes": (umbrer_ja, 2, (0.5, 0.08), -20.0),
    "umbrer_no": (umbrer_nein, 2, (0.5, 0.08), -20.0),
    "goblin_ambient": (kobold_ruhe, 4, (0.6, 0.1), -20.5),
    "goblin_hurt": (kobold_schmerz, 3, (0.5, 0.08), -16.5),
    "goblin_death": (kobold_tod, 2, (0.6, 0.1), -16.0),
    "goblin_yes": (kobold_ja, 2, (0.5, 0.08), -19.5),
    "goblin_no": (kobold_nein, 2, (0.5, 0.08), -19.5),
    "mirror_image_hurt": (spiegel_schmerz, 3, (0.6, 0.1), -17.0),
    "mirror_image_death": (spiegel_tod, 2, (0.8, 0.14), -16.0),
})
WESEN = sorted({k.rsplit("_", 1)[0] for k in SYNTH})
# Reichweite (Blöcke): die Mini-Bosse weiter
GROSS = {"necromancer", "shadow_archivist", "ghost_captain"}
WEIT = {"ambient": (16, 24), "hurt": (16, 24), "death": (24, 32), "step": (12, 16), "yes": (12, 12), "no": (12, 12),
        "laugh": (32, 32), "wail": (32, 32), "warcry": (48, 48)}
EVENTS = {}
for _w in WESEN:
    for _art, (_klein, _gross) in WEIT.items():
        if f"{_w}_{_art}" in SYNTH:
            EVENTS[f"entity.{_w}.{_art}"] = (f"{_w}_{_art}", _gross if _w in GROSS else _klein)


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level = SYNTH[name]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = fn(8200 + i * 59 + zlib.crc32(name.encode()) % 983)
        if space is not None:
            x = apply_room(x, room(SR, space[0], 4100 + i, stereo=False, damping=5000), space[1])
        x = filt(x, "high", 40.0, SR, 2)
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
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie human_male_hurt oder eine ganze Stimme: vampire)")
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
