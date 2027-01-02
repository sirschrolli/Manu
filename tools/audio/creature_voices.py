#!/usr/bin/env python3
"""
Natürlichere Stimmen für die Ungeheuer (4.0.8). Die Hörprobe aller Bossstimmen (Runde 29) hörte bei ihnen Glocken, Pfeifen,
Rauschen, Explosion, Motor, Kettensäge oder Furz, wo ein Tier sein sollte; zwei Wesen liehen sich noch Klänge von Minecraft.
Ihre Stimmen entstehen hier neu aus natur.py (Stimmlippen, Rachen, Atem), den Stimmen der Drachen (4.0.5) und den Tierklängen
aus 4.0.2/4.0.3 (Runden 45–48 der Hörprobe):

- die Mottenkönigin: Flügelschläge, Kieferklicken, ein schriller, rauer Schrei
- Quetzara, die Federschlange: ein Zischen aus dem Rachen, Federn, ein Raubvogelschrei
- der Steinhüter: Atem und Knurren, mahlender Fels, ein Brüllen aus Stein
- der Yeti: Schnaufen, Knurren, ein Brüllen aus voller Kehle (sein Schmerzlaut bleibt in creature_sounds.py)
- der Basilisk: ein Zischen, das Rasseln in der Kehle, ein rauer Schrei
- die Sternenweberin: Kieferklappern und Zischen einer riesigen Spinne
- die großen Ungeheuer – Weltenfresser, Riffkoloss, Kraken, Steinhüter, Yeti, Trolle – mit den Stimmen der Drachen: Atem,
  Knurren, Gebrüll; der Kraken ruft wie ein Wal, Blasen steigen, beim Riffkoloss knirscht Korallenstein
- der Höhlentroll stirbt mit einem letzten Brüllen; der Trollvater schnarcht und brüllt selbst
- der Scherbenwächter (Schmerz, Tod, Schritt, Splitterschuss, Stampfen, der Treffer seiner Splitter) und das Irrlicht mit
  eigenen Klängen statt Amethyst, Eisengolem, Wärter und Hilfsgeist von Minecraft

Aufruf (aus dem Projektordner):
    python3 tools/audio/creature_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/voice/<wesen>_<art><n>.ogg
    Einträge "entity.<wesen>.<art>" in assets/kingdomsatwar/sounds.json (die übrigen Klänge bleiben bei ihren Skripten)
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
from dragon_voices import E, ruf  # noqa: E402
from dsp import write_ogg  # noqa: E402
from dungeon_voices import leer, salve, stein, zischen  # noqa: E402
from monster_sounds import SR, bubbles, crackle, mix_at, norm, thud, whisper  # noqa: E402
from wild_voices import eis, eis_bruch, flattern, sand  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/voice"


# ====================================================================================================== Bausteine

def stimme(d: float, seed: int, f0: float, kurve, vokale, groesse: float, rau: float, hauch: float, laut=None, unter: float = 0.1,
           knarren: float = 0.3, vibrato: float = 0.0, nase: float = 0.0, jitter: float = 0.04, neigung: float = 0.3) -> np.ndarray:
    """natur.stimme mit Kurven relativ zur Dauer (0…1) und Tonhöhe relativ zu f0."""
    return natur.stimme(d, seed, f0=[(p * d, f0 * k) for p, k in kurve], vokale=[(p * d, x) for p, x in vokale], groesse=groesse,
                        nase=nase, rau=rau, unter=unter, hauch=hauch, jitter=jitter, shimmer=0.16, neigung=neigung, knarren=knarren,
                        vibrato=vibrato, vibrato_hz=6.0, lautstaerke=[(p * d, a) for p, a in (laut or [(0, 0), (0.1, 1), (0.7, 0.8), (1, 0)])],
                        sr=SR)


def atem(d: float, seed: int, groesse: float, ein: bool = False, vokal: str = "a", hp: float = 200.0) -> np.ndarray:
    return filt(natur.atem(d, seed, ein=ein, groesse=groesse, vokal=vokal, sr=SR), "high", hp, SR, 2)


def gebruell(d: float, seed: int, f0: float, groesse: float = 1.6, rau: float = 0.75, hauch: float = 0.65, brust_anteil: float = 0.4,
             atem_anteil: float = 0.3, vokale=None) -> np.ndarray:
    """Das Gebrüll eines großen Tiers (wie bei den Drachen): rau, gehaucht, mit Zittern, darunter Brust und Atem."""
    laut = [(0, 0), (0.08, 0.6), (0.2, 1), (0.75, 0.85), (0.9, 0.5), (1, 0)]
    s = stimme(d, seed, f0, [(0, 0.7), (0.15, 0.95), (0.35, 1.0), (0.65, 0.95), (0.85, 0.8), (1, 0.6)],
               vokale or [(0, "o"), (0.15, "a"), (0.7, "a"), (1, "ɔ")], groesse, rau, hauch, laut=laut, unter=0.15, knarren=0.35,
               vibrato=0.03)
    y = leer(d + 0.5)
    mix_at(y, filt(s, "high", 120, SR, 2), 0.0, 1.0)
    mix_at(y, brust(d, seed + 5, laut), 0.0, brust_anteil)
    mix_at(y, atem(d, seed + 1, groesse), 0.0, atem_anteil)
    return y


def schrei(d: float, seed: int, f0: float, groesse: float, rau: float = 0.8, hauch: float = 0.85, kurve=None, laut=None) -> np.ndarray:
    """Ein rauer, schriller Tierschrei (Kreischen): hoch, mit viel Hauch (rein und hoch klingt es wie eine Pfeife)."""
    return stimme(d, seed, f0, kurve or [(0, 1.0), (0.3, 1.15), (1, 0.75)], [(0, "ä"), (0.5, "e"), (1, "ə")], groesse, rau, hauch,
                  laut=laut or [(0, 0), (0.03, 1), (0.5, 0.75), (1, 0)], unter=0.2, knarren=0.3, jitter=0.07)


def aufschlag(seed: int, groesse: float = 2.5, kraft: float = 1.0) -> np.ndarray:
    return natur.aufschlag("erde", seed, kraft=kraft, groesse=groesse)


# ====================================================================================================== Große Tiere (wie die Drachen)

# Runde 45: tief (175 Hz) durch einen großen Rachen (1,75) mit großem Hall hörte die Hörprobe beim Weltenfresser und beim Kraken
# als Explosion, Motor oder Geräusch, ein kurzes Brummen als Furz. Wie bei den Drachen (4.0.5) kommt die Größe aus Knurren, Atem
# und Hall, nicht aus der Tonhöhe: die großen Ungeheuer rufen mit den Stimmen der Drachen (dragon_voices.ruf) – je mit eigenem
# Grundton, Rachen und Beiwerk.
FRESSER = E(210, 1.8, 0.85, 0.2, 0.6)
HUETER = E(195, 1.7, 0.85, 0.2, 0.7)
KRAKE = E(225, 1.8, 0.5, 0.12, 0.7, nase=0.2)
RIFF = E(235, 1.7, 0.75, 0.18, 0.6, nase=0.15)
TROLL = E(215, 1.55, 0.75, 0.15, 0.6)
YETI = E(205, 1.55, 0.8, 0.15, 0.6)


def e_atem(e: E, d: float, seed: int, ein: bool = False, vokal: str = "a") -> np.ndarray:
    """Der Atem eines großen Rachens (ohne den tiefen Stoß, der wie eine Explosion klingt)."""
    return filt(natur.atem(d, seed, ein=ein, groesse=e.groesse + 0.1, vokal=vokal, sr=SR), "high", 200, SR, 2)


def e_knurren(d: float, seed: int, puls: float) -> np.ndarray:
    """Ein leises Knurren – mit kleinem Rachen (mit einem großen hörte die Hörprobe ein Motorrad oder ein Maschinengewehr)."""
    return natur.knurren(d, seed, puls=puls, groesse=1.35, hauch=0.75, nase=0.4, sr=SR)


def brust(d: float, seed: int, laut, puls: float = 36.0) -> np.ndarray:
    """Ein Knurren aus der Brust unter einem Gebrüll (mittelgroßer Rachen – ein großer klang wie ein Motor)."""
    return natur.knurren(d, seed, puls=puls, groesse=1.6, hauch=0.7, nase=0.3, lautstaerke=[(p * d, a) for p, a in laut], sr=SR)


def beiwerk(textur, d: float, seed: int, staerke=None) -> np.ndarray:
    """Was das Wesen mitbringt (Blasen, Kies, Splitter …) unter einer Hüllkurve; textur(d, seed) liefert den Klang."""
    n = int(d * SR)
    y = textur(d, seed)[:n]
    y = np.pad(y, (0, max(0, n - len(y))))
    return norm(y * natur.kurve(n, SR, staerke or [(0, 0), (d * 0.15, 1), (d * 0.75, 0.8), (d, 0)]))


def tier_ruhe(e: E, seed: int, textur=None, wal: bool = False, beim_ruf: bool = True) -> np.ndarray:
    """Vier Arten wie bei den Drachen: Atem mit leisem Knurren, Schnauben und Knurren, ein Knurren, ein ferner Ruf (wal: lang
    und gleitend wie ein Wal; beim_ruf: auch unter dem Ruf das Beiwerk)."""
    r = rng(seed)
    art = seed % 4
    if art == 0:
        d = r.uniform(1.6, 2.1)
        y = leer(d + 1.0)
        mix_at(y, 0.6 * e_atem(e, d * 0.45, seed, ein=True), 0.0, 1.0)
        mix_at(y, e_knurren(d * 0.6, seed + 1, r.uniform(26, 34)), d * 0.42, 0.7)
        mix_at(y, 0.7 * e_atem(e, d * 0.6, seed + 2), d * 0.45, 0.8)
    elif art == 1:
        schnauf = filt(natur.atem(0.4, seed + 1, groesse=e.groesse + 0.1, schnauben=True, sr=SR), "high", 250, SR, 2)
        y = natur.folge([0.8 * schnauf, r.uniform(0.12, 0.25), e_knurren(r.uniform(0.6, 0.9), seed, r.uniform(30, 36)), 0.4], SR)
    elif art == 2:
        d = r.uniform(1.1, 1.5)
        y = leer(d + 0.6)
        mix_at(y, e_knurren(d, seed, r.uniform(30, 38)), 0.0, 1.0)
    else:
        if wal:
            d = r.uniform(1.6, 2.1)
            v = ruf(e, d, seed, e.f0 * 0.9, [(0, 0.8), (0.3, 1.15), (0.6, 1.05), (1, 0.75)], [(0, "u"), (0.4, "o"), (1, "u")],
                    [(0, 0), (0.2, 1), (0.75, 0.8), (1, 0)], rau=0.2, knarren=0.0, hauch=0.4, vibrato=0.012, vibrato_hz=4.5)
        else:
            # nicht zu hoch (die Eisdrachen-Stimme um 285 Hz hörte die Hörprobe als Taube)
            d = r.uniform(0.8, 1.1)
            v = ruf(e, d, seed, min(e.f0 * 0.95, 240.0), [(0, 0.85), (0.25, 1.05), (0.7, 0.95), (1, 0.7)],
                    [(0, "o"), (0.3, "a"), (1, "ɔ")], [(0, 0), (0.12, 1), (0.7, 0.8), (1, 0)], rau=max(e.rau, 0.65), knarren=0.4)
        y = leer(d + 0.8)
        mix_at(y, v, 0.0, 0.85)
        if not beim_ruf:
            return y
    if textur is not None:
        mix_at(y, beiwerk(textur, len(y) / SR - 0.4, seed + 3), 0.0, 0.2)
    return y


def tier_schmerz(e: E, seed: int, textur=None) -> np.ndarray:
    """Ein kurzer, rauer Aufschrei: steil hinauf, dann fallend; dazu Atem und das Beiwerk."""
    r = rng(seed)
    d = r.uniform(0.45, 0.65)
    y = leer(d + 0.5)
    mix_at(y, ruf(e, d, seed, e.f0 * r.uniform(1.15, 1.25), [(0, 0.8), (0.15, 1.0), (0.5, 0.9), (1, 0.65)], [(0, "a"), (0.6, "a"), (1, "ə")],
                  [(0, 0), (0.05, 1), (0.4, 0.85), (1, 0)], rau=min(1.0, e.rau + 0.1), knarren=0.4, hauch=min(0.9, e.hauch + 0.1)), 0.0, 1.0)
    mix_at(y, 0.5 * e_atem(e, d * 0.8, seed + 1), 0.0, 0.4)
    if textur is not None:
        mix_at(y, beiwerk(textur, d, seed + 2, [(0, 0), (d * 0.05, 1), (d, 0)]), 0.0, 0.2)
    return y


def tier_tod(e: E, seed: int, textur=None, fall=None) -> np.ndarray:
    """Ein letztes, langes Brüllen, das bricht und in ein Röcheln sinkt, ein letzter Atem; dann fällt der Leib (fall(seed))."""
    r = rng(seed)
    d = r.uniform(2.2, 2.7)
    y = leer(d + 2.2)
    laut = [(0, 0), (0.07, 1), (0.45, 0.85), (0.8, 0.4), (1, 0)]
    mix_at(y, ruf(e, d, seed, e.f0, [(0, 0.8), (0.15, 1.0), (0.45, 0.9), (0.75, 0.65), (1, 0.45)],
                  [(0, "o"), (0.15, "a"), (0.45, "a"), (0.75, "o"), (1, "u")], laut, knarren=0.7), 0.0, 1.0)
    mix_at(y, brust(d, seed + 5, laut, puls=34.0), 0.0, 0.35)
    mix_at(y, 0.6 * e_atem(e, d, seed + 1), 0.0, 0.3)
    mix_at(y, 0.7 * e_atem(e, 1.2, seed + 2, vokal="ə"), d * 0.95, 0.6)
    if fall is not None:
        mix_at(y, fall(seed + 3), d + 0.6, 0.8)
    if textur is not None:
        mix_at(y, beiwerk(textur, d + 1.0, seed + 4, [(0, 0), (0.3, 0.8), (d, 0.6), (d + 1.0, 0)]), 0.0, 0.22)
    return y


def tier_gebruell(e: E, seed: int, textur=None, dauer=(2.0, 2.6)) -> np.ndarray:
    """Das Brüllen: Anlauf aus der Brust, der Rachen öffnet sich weit („a“), die Stimme steigt, bricht rau und fällt; darunter
    der große Atem und ein Grollen, darüber das Beiwerk."""
    r = rng(seed)
    d = r.uniform(*dauer)
    y = leer(d + 1.4)
    laut = [(0, 0), (0.08, 0.6), (0.2, 1), (0.75, 0.85), (0.9, 0.5), (1, 0)]
    mix_at(y, ruf(e, d, seed, e.f0 * r.uniform(0.95, 1.05), [(0, 0.7), (0.15, 0.95), (0.35, 1.0), (0.65, 0.95), (0.85, 0.8), (1, 0.6)],
                  [(0, "o"), (0.15, "a"), (0.7, "a"), (1, "ɔ")], laut, knarren=0.35), 0.0, 1.0)
    mix_at(y, brust(d, seed + 5, laut, puls=38.0), 0.0, 0.45)
    mix_at(y, e_atem(e, d, seed + 1), 0.0, 0.3)
    if textur is not None:
        mix_at(y, beiwerk(textur, d, seed + 3, [(0, 0), (d * 0.2, 1), (d * 0.8, 0.7), (d, 0)]), 0.0, 0.18)
    return y


def t_blasen(d: float, seed: int) -> np.ndarray:
    """Blasen steigen (nicht zu tief – tiefe Blasen hörte die Hörprobe als Magenknurren)."""
    return norm(bubbles(d, seed, 25, 220, 800, cycles=(4, 9)))


def t_kies(d: float, seed: int) -> np.ndarray:
    """Mahlender Kies wie beim Erddrachen."""
    return norm(crackle(d, seed, 260, lo=500, hi=3500))


def t_splitter(d: float, seed: int) -> np.ndarray:
    """Stein splittert."""
    return norm(crackle(d, seed, 300, lo=1200, hi=5000))


def t_riff(d: float, seed: int) -> np.ndarray:
    """Korallenstein knirscht, Scheren klicken, ein paar Blasen."""
    n = int(d * SR)
    y = norm(crackle(d, seed, 60, lo=600, hi=3000))[:n]
    y = y + 0.6 * norm(salve(d, seed + 1, 9, 1400, abkl=0.006))[:n]
    return norm(y + 0.6 * norm(bubbles(d, seed + 2, 12, 220, 800, cycles=(4, 9)))[:n])


# ====================================================================================================== Mottenkönigin

def motte_ruhe(seed: int) -> np.ndarray:
    """Zwei, drei langsame Flügelschläge, ihre Kiefer klicken leise, Schuppen rieseln."""
    r = rng(seed)
    d = r.uniform(1.2, 1.6)
    y = leer(d + 0.4)
    mix_at(y, flattern(d, seed, rate=(2.5, 3.5), lo=120, hi=1800, spitz=3.0), 0.0, 0.9)
    mix_at(y, salve(r.uniform(0.3, 0.5), seed + 1, r.uniform(14, 22), 3200), r.uniform(0.2, d * 0.6), 0.3)
    mix_at(y, sand(d, seed + 2, 120), 0.0, 0.12)
    return y


# Runde 45: schnelle Flügelschläge (14–18 je Sekunde) unter dem kurzen Schrei hörte die Hörprobe als Maschinengewehr; unter dem
# langen Schrei und im Tod klangen sie mit 6–12 Schlägen natürlicher als mit langsameren (Runde 46)
def motte_schmerz(seed: int) -> np.ndarray:
    """Ein schrilles, raues Aufkreischen, die Flügel zucken."""
    r = rng(seed)
    d = r.uniform(0.3, 0.4)
    y = leer(d + 0.5)
    mix_at(y, schrei(d, seed, r.uniform(620, 720), 0.55), 0.0, 1.0)
    mix_at(y, flattern(0.5, seed + 1, rate=(5, 7), lo=150, hi=2000, spitz=3.0), 0.0, 0.3)
    return y


def motte_tod(seed: int) -> np.ndarray:
    """Ein langes, fallendes Kreischen, die Flügel schlagen langsamer, Schuppen rieseln."""
    d = 1.4
    y = leer(d + 1.4)
    mix_at(y, schrei(d, seed, 640, 0.6, kurve=[(0, 1.0), (0.15, 1.15), (0.6, 0.8), (1, 0.45)], laut=[(0, 0), (0.03, 1), (0.6, 0.6), (1, 0)]),
           0.0, 1.0)
    mix_at(y, flattern(2.0, seed + 1, rate=(6, 8), lo=120, hi=1800, schwund=0.8), 0.0, 0.6)
    mix_at(y, sand(1.6, seed + 2, 260), d * 0.6, 0.35)
    return y


def motte_schrei(seed: int) -> np.ndarray:
    """Ein unheimlicher, gellender Schrei: zwei raue Stimmen eng beieinander (schwebend), steigend und fallend; die Flügel
    schlagen."""
    r = rng(seed)
    d = r.uniform(1.1, 1.4)
    kurve = [(0, 0.85), (0.25, 1.1), (0.6, 1.05), (1, 0.7)]
    y = leer(d + 0.6)
    mix_at(y, schrei(d, seed, 600, 0.6, kurve=kurve, laut=[(0, 0), (0.1, 1), (0.75, 0.8), (1, 0)]), 0.0, 0.8)
    mix_at(y, schrei(d, seed + 1, 612, 0.62, kurve=kurve, laut=[(0, 0), (0.12, 1), (0.75, 0.8), (1, 0)]), 0.01, 0.6)
    mix_at(y, flattern(d, seed + 2, rate=(9, 12), lo=150, hi=2500), 0.0, 0.5)
    return y


def motte_erwachen(seed: int) -> np.ndarray:
    """Seide reißt, sie atmet tief, die Flügel entfalten sich – dann ein Schrei."""
    y = leer(3.4)
    mix_at(y, crackle(0.7, seed, 300, lo=1500, hi=7000), 0.0, 0.5)
    mix_at(y, atem(0.6, seed + 1, 0.9, ein=True, vokal="a"), 0.5, 0.6)
    mix_at(y, flattern(1.4, seed + 2, rate=(4, 6), lo=120, hi=2000), 0.9, 0.7)
    mix_at(y, schrei(1.2, seed + 3, 600, 0.6, kurve=[(0, 0.85), (0.3, 1.1), (1, 0.75)]), 1.6, 0.9)
    return y


# ====================================================================================================== Quetzara

def schlange_zischen(d: float, seed: int) -> np.ndarray:
    """Eine große Schlange zischt: Atem, gepresst durch den Rachen (zischen aus 4.0.2, groß)."""
    return zischen(d, seed, 1.8, max(1, int(d / 0.4)))


def federn(d: float, seed: int) -> np.ndarray:
    return flattern(d, seed, rate=(10, 16), lo=800, hi=6000, spitz=2.0)


def quetzara_ruhe(seed: int) -> np.ndarray:
    """Sie lauert: ein leises Zischen, die Federn rascheln."""
    r = rng(seed)
    d = r.uniform(1.2, 1.6)
    y = leer(d + 0.4)
    mix_at(y, schlange_zischen(d, seed), 0.0, 0.8)
    mix_at(y, federn(r.uniform(0.4, 0.7), seed + 1), r.uniform(0.2, d * 0.6), 0.3)
    return y


def quetzara_zischen(seed: int) -> np.ndarray:
    """Ein lautes, drohendes Zischen."""
    r = rng(seed)
    return natur.folge([schlange_zischen(r.uniform(0.8, 1.1), seed), 0.3], SR)


def quetzara_schmerz(seed: int) -> np.ndarray:
    """Ein kurzer Schrei wie ein Raubvogel, dann zischt sie."""
    r = rng(seed)
    y = leer(1.0)
    mix_at(y, schrei(r.uniform(0.25, 0.32), seed, r.uniform(780, 880), 0.55, rau=0.6, hauch=0.7), 0.0, 1.0)
    mix_at(y, schlange_zischen(0.45, seed + 1), 0.2, 0.5)
    return y


def quetzara_tod(seed: int) -> np.ndarray:
    """Ein langer, fallender Schrei, das Zischen erstirbt, der schwere Leib schlägt auf."""
    d = 1.4
    y = leer(d + 1.6)
    mix_at(y, schrei(d, seed, 820, 0.6, rau=0.6, hauch=0.7, kurve=[(0, 1.0), (0.15, 1.1), (0.6, 0.8), (1, 0.5)],
                     laut=[(0, 0), (0.03, 1), (0.6, 0.6), (1, 0)]), 0.0, 1.0)
    z = schlange_zischen(1.2, seed + 1)
    mix_at(y, z * natur.kurve(len(z), SR, [(0, 1), (len(z) / SR, 0)]), d * 0.5, 0.5)
    mix_at(y, aufschlag(seed + 2, 2.5), d + 0.3, 0.7)
    return y


def quetzara_schrei(seed: int) -> np.ndarray:
    """Ein Raubvogelschrei: hell und rau, er gleitet und bricht; darunter zischt sie."""
    r = rng(seed)
    d = r.uniform(0.9, 1.2)
    y = leer(d + 0.6)
    mix_at(y, schrei(d, seed, r.uniform(760, 860), 0.55, rau=0.55, hauch=0.65, kurve=[(0, 0.9), (0.2, 1.15), (0.6, 1.05), (1, 0.7)],
                     laut=[(0, 0), (0.05, 1), (0.7, 0.85), (1, 0)]), 0.0, 1.0)
    mix_at(y, schlange_zischen(d, seed + 1), 0.1, 0.3)
    return y


def quetzara_erwachen(seed: int) -> np.ndarray:
    """Sie erwacht: ein tiefes Grollen, das Zischen schwillt an, die Federkrause raschelt auf – und ein Schrei."""
    y = leer(3.4)
    mix_at(y, natur.knurren(1.2, seed, puls=30, groesse=1.6, hauch=0.8, nase=0.4, sr=SR), 0.0, 0.6)
    mix_at(y, schlange_zischen(1.2, seed + 1), 0.6, 0.7)
    mix_at(y, federn(0.8, seed + 2), 1.4, 0.5)
    mix_at(y, schrei(1.0, seed + 3, 800, 0.55, rau=0.55, hauch=0.65, kurve=[(0, 0.9), (0.2, 1.15), (1, 0.75)]), 1.9, 1.0)
    return y


# ====================================================================================================== Steinhüter

def mahlen(d: float, seed: int) -> np.ndarray:
    """Fels mahlt auf Fels: dichtes, tiefes Knirschen."""
    return crackle(d, seed, 160, lo=300, hi=2500)


def hueter_ruhe(seed: int) -> np.ndarray:
    """Er atmet und knurrt wie ein großes Tier, Kies mahlt (Runde 46: natürlicher als ein tiefes, hohles Brummen aus dem
    Stein)."""
    return tier_ruhe(HUETER, seed, textur=t_kies)


def hueter_schmerz(seed: int) -> np.ndarray:
    """Stein splittert, ein kurzer, rauer Aufschrei (Runde 45: ein kurzes, tiefes Brummen hörte die Hörprobe als Furz)."""
    return tier_schmerz(HUETER, seed, textur=t_splitter)


def hueter_tod(seed: int) -> np.ndarray:
    """Ein letztes Brüllen, das in ein Grollen sinkt – dann bricht er zusammen, Staub rieselt (Runde 46: Kies unter dem ganzen
    Todesschrei hörte die Hörprobe als Rauschen)."""
    return tier_tod(HUETER, seed, fall=fall_schwer)


def hueter_gebruell(seed: int) -> np.ndarray:
    """Sein Brüllen: aus dem Stein ein rauer, hohler Schrei wie von einem großen Tier, darunter mahlt der Fels."""
    r = rng(seed)
    d = r.uniform(1.6, 2.0)
    y = leer(d + 0.8)
    mix_at(y, gebruell(d, seed, r.uniform(185, 205), groesse=1.7, rau=0.85, hauch=0.7), 0.0, 1.0)
    mix_at(y, mahlen(d, seed + 1), 0.0, 0.25)
    return y


def hueter_erwachen(seed: int) -> np.ndarray:
    """Fels knirscht und verschiebt sich, Steine rieseln, dann brüllt er auf."""
    y = leer(4.0)
    mix_at(y, mahlen(1.6, seed), 0.0, 0.5)
    mix_at(y, sand(1.4, seed + 1, 200), 0.2, 0.35)
    mix_at(y, tier_gebruell(HUETER, seed + 2, textur=t_kies, dauer=(1.3, 1.6)), 1.1, 0.9)
    return y


# ====================================================================================================== Yeti

def yeti_ruhe(seed: int) -> np.ndarray:
    """Schnaufen, Atem und leises Knurren, ein kurzer Ruf (Runde 45: ein „Hoh“ und ein Grunzen klangen weniger natürlich, eines
    wie eine Krähe)."""
    return tier_ruhe(YETI, seed)


# (sein Schmerzlaut bleibt der aus creature_sounds.py: kein neuer klang in Runde 45–47 natürlicher)


def yeti_tod(seed: int) -> np.ndarray:
    """Ein letztes, sinkendes Brüllen – dann fällt der schwere Leib in den Schnee, Pulver stäubt (Runde 45–47: das Knirschen
    eines Schritts im Schnee hörte die Hörprobe als Explosion)."""
    def fall(s: int) -> np.ndarray:
        y = leer(1.4)
        mix_at(y, natur.aufschlag("erde", s, kraft=1.0, groesse=2.4), 0.0, 1.0)
        mix_at(y, sand(1.0, s + 1, 120), 0.05, 0.25)
        return y
    return tier_tod(YETI, seed, fall=fall)


def yeti_gebruell(seed: int) -> np.ndarray:
    """Er brüllt – lang, rau, aus voller Kehle."""
    r = rng(seed)
    d = r.uniform(1.6, 2.0)
    return gebruell(d, seed, 190.0 * r.uniform(1.0, 1.08), groesse=1.55, rau=0.8, hauch=0.6, brust_anteil=0.35)


def yeti_wurf(seed: int) -> np.ndarray:
    """Ein gepresstes Grunzen beim Wurf."""
    r = rng(seed)
    d = r.uniform(0.38, 0.45)
    return natur.folge([stimme(d, seed, 150, [(0, 1.3), (0.3, 1.6), (1, 1.13)], [(0, "a"), (1, "ə")], 1.4, 0.55, 0.35,
                               laut=[(0, 0), (0.06, 1), (0.5, 0.8), (1, 0)], knarren=0.35), 0.3], SR)


# ====================================================================================================== Basilisk

def basilisk_zischen(d: float, seed: int) -> np.ndarray:
    return zischen(d, seed, 1.5, max(1, int(d / 0.4)))


def rasseln(d: float, seed: int) -> np.ndarray:
    """Es rasselt trocken in der Kehle (ein Knurren aus kleinem Rachen, sehr gehaucht)."""
    return natur.knurren(d, seed, puls=42, groesse=1.0, hauch=0.95, nase=0.2, sr=SR)


def basilisk_ruhe(seed: int) -> np.ndarray:
    """Er zischt lang, darunter rasselt es in der Kehle."""
    r = rng(seed)
    d = r.uniform(1.2, 1.6)
    y = leer(d + 0.4)
    mix_at(y, basilisk_zischen(d, seed), 0.0, 0.8)
    mix_at(y, rasseln(d * 0.6, seed + 1), r.uniform(0.1, d * 0.3), 0.35)
    return y


def basilisk_schmerz(seed: int) -> np.ndarray:
    """Ein rauer, schriller Aufschrei mit Zischen."""
    r = rng(seed)
    y = leer(0.9)
    mix_at(y, schrei(r.uniform(0.3, 0.4), seed, r.uniform(420, 480), 0.8, rau=0.8, hauch=0.75), 0.0, 1.0)
    mix_at(y, basilisk_zischen(0.4, seed + 1), 0.15, 0.4)
    return y


def basilisk_tod(seed: int) -> np.ndarray:
    """Ein langer, sinkender Schrei, der in ein ersterbendes Zischen übergeht; der schwere Leib schlägt auf."""
    d = 1.3
    y = leer(d + 1.6)
    mix_at(y, schrei(d, seed, 440, 0.85, rau=0.8, hauch=0.75, kurve=[(0, 1.0), (0.15, 1.1), (0.6, 0.8), (1, 0.5)],
                     laut=[(0, 0), (0.03, 1), (0.6, 0.6), (1, 0)]), 0.0, 1.0)
    z = basilisk_zischen(1.2, seed + 1)
    mix_at(y, z * natur.kurve(len(z), SR, [(0, 1), (len(z) / SR, 0)]), d * 0.6, 0.45)
    mix_at(y, aufschlag(seed + 2, 2.2), d + 0.3, 0.6)
    return y


def basilisk_aufrichten(seed: int) -> np.ndarray:
    """Er richtet sich auf: ein anschwellendes Zischen, das Rasseln wird lauter, ein rauer, steigender Schrei."""
    r = rng(seed)
    y = leer(2.4)
    mix_at(y, basilisk_zischen(0.9, seed), 0.0, 0.7)
    mix_at(y, rasseln(0.8, seed + 1), 0.3, 0.5)
    mix_at(y, schrei(r.uniform(0.7, 0.9), seed + 2, 420, 0.8, rau=0.8, hauch=0.7, kurve=[(0, 0.85), (0.5, 1.15), (1, 0.9)],
                     laut=[(0, 0), (0.1, 1), (0.7, 0.85), (1, 0)]), 0.9, 1.0)
    return y


# ====================================================================================================== Sternenweberin

# Größe wie bei den Spinnen aus 4.0.2 (Spinnenkönigin 1,8): in Ruhe 1,8 (mit 2,2 hörte die Hörprobe im Schnarren der Borsten
# einen Furz), Schmerz und Tod mit 2,2 (so klangen sie in Runde 45/46 natürlicher)
G_WEBERIN = 1.8
G_WEBERIN_SCHREI = 2.2


def weberin_ruhe(seed: int) -> np.ndarray:
    """Ihre Kiefer klappern, sie zischt leise, die Borsten schnarren (wie die Spinnen aus 4.0.2, nur riesig)."""
    from dungeon_voices import spinne_ruhe
    return spinne_ruhe(seed, G_WEBERIN)


def weberin_schmerz(seed: int) -> np.ndarray:
    from dungeon_voices import spinne_schmerz
    return spinne_schmerz(seed, G_WEBERIN_SCHREI)


def weberin_tod(seed: int) -> np.ndarray:
    from dungeon_voices import spinne_tod
    return spinne_tod(seed, G_WEBERIN_SCHREI)


def weberin_erwachen(seed: int) -> np.ndarray:
    """Das Netz erzittert, sie faucht und kreischt."""
    y = leer(3.0)
    mix_at(y, salve(0.9, seed, 30, 1800), 0.0, 0.5)
    mix_at(y, zischen(1.0, seed + 1, G_WEBERIN, 2), 0.5, 0.8)
    mix_at(y, schrei(0.8, seed + 2, 380, 0.9, rau=0.85, hauch=0.95, kurve=[(0, 0.9), (0.3, 1.1), (1, 0.75)]), 1.4, 0.8)
    return y


def weberin_zorn(seed: int) -> np.ndarray:
    """Ihr Zorn: ein schriller, gehauchter Schrei wie der einer Spinne, nur gewaltig; sie zischt, die Kiefer schlagen."""
    d = 1.2
    f0 = 560 / G_WEBERIN ** 0.35
    y = leer(d + 1.0)
    mix_at(y, zischen(0.6, seed, G_WEBERIN, 2), 0.0, 0.6)
    mix_at(y, natur.stimme(d, seed + 1, f0=[(0, f0 * 1.05), (d * 0.25, f0 * 1.25), (d * 0.6, f0 * 1.15), (d, f0 * 0.75)],
                           vokale=[(0, "ä"), (d * 0.5, "e"), (d, "ə")], groesse=0.5 * G_WEBERIN ** 0.4, rau=0.8, unter=0.2, hauch=0.95,
                           jitter=0.07, shimmer=0.35, neigung=0.2, lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.8), (d, 0)], sr=SR),
           0.1, 0.8)
    mix_at(y, salve(0.5, seed + 2, 30, 2400 / G_WEBERIN ** 0.5), 0.05, 0.4)
    return y


# ====================================================================================================== Weltenfresser

def fresser_ruhe(seed: int) -> np.ndarray:
    """Atem und ein leises Knurren aus gewaltigem Leib, ein Schnaufen, ein ferner Ruf."""
    return tier_ruhe(FRESSER, seed)


def fresser_schmerz(seed: int) -> np.ndarray:
    """Getroffen: ein kurzes, wütendes Brüllen, tiefer als bei den Drachen (natürlicher als ihr Aufschrei, Runde 46)."""
    r = rng(seed)
    d = r.uniform(0.55, 0.7)
    y = leer(d + 0.6)
    s = stimme(d, seed, 175.0 * r.uniform(1.15, 1.25), [(0, 0.8), (0.15, 1.0), (0.5, 0.9), (1, 0.65)], [(0, "a"), (0.6, "a"), (1, "ə")],
               1.7, 0.85, 0.7, laut=[(0, 0), (0.05, 1), (0.4, 0.85), (1, 0)], knarren=0.4)
    mix_at(y, filt(s, "high", 120, SR, 2), 0.0, 1.0)
    mix_at(y, atem(d * 0.8, seed + 1, 1.8), 0.0, 0.35)
    return y


def fall_schwer(seed: int) -> np.ndarray:
    """Ein schwerer Leib schlägt auf, Staub rieselt (Runde 46: Brocken aus Stein hörte die Hörprobe auch rasch verklingend noch
    als Musik)."""
    y = leer(2.0)
    mix_at(y, natur.aufschlag("erde", seed, kraft=1.0, groesse=3.0), 0.0, 1.0)
    mix_at(y, sand(1.4, seed + 1, 180), 0.15, 0.35)
    return y


def fresser_tod(seed: int) -> np.ndarray:
    """Sein Ende: ein letztes Brüllen, das bricht und in ein Röcheln sinkt, ein letztes, tiefes Ausatmen; der Leib schlägt auf."""
    return tier_tod(FRESSER, seed, fall=fall_schwer)


def fresser_gebruell(seed: int) -> np.ndarray:
    """Sein Brüllen: länger als das des Königs, darunter Knurren und Atem – etwas höher als seine übrige Stimme (näher am
    natürlichsten Gebrüll der Drachen, 260 Hz durch einen Rachen von 1,7; so klang es in Runde 47 natürlicher)."""
    return tier_gebruell(E(235, 1.75, 0.8, 0.18, 0.65), seed, dauer=(2.4, 3.0))


# ====================================================================================================== Riffkoloss und Kraken

def riff_ruhe(seed: int) -> np.ndarray:
    """Er atmet und knurrt, ein ferner Ruf; Korallenstein knirscht, Scheren klicken, Blasen steigen."""
    return tier_ruhe(RIFF, seed, textur=t_riff, wal=True)


def riff_schmerz(seed: int) -> np.ndarray:
    """Ein kurzer, rauer Aufschrei, die Schale knirscht (Runde 45: ein kurzes, tiefes Brummen hörte die Hörprobe als Furz)."""
    return tier_schmerz(RIFF, seed, textur=t_riff)


def riff_tod(seed: int) -> np.ndarray:
    """Ein letztes Brüllen, das sinkt; die Schale knirscht, Blasen steigen (ein dichtes Knistern war ein Feuerwerk)."""
    return tier_tod(RIFF, seed, textur=t_riff)


def riff_gebruell(seed: int) -> np.ndarray:
    """Ein gewaltiges, raues Brüllen aus dem Riff, Scheren klicken, Blasen."""
    return tier_gebruell(RIFF, seed, textur=t_riff, dauer=(1.8, 2.2))


def kraken_ruhe(seed: int) -> np.ndarray:
    """Ruhend: Atem und leises Knurren unter Wasser, Blasen, ein ferner Ruf wie ein Wal (Runde 46: Blasen unter dem Walruf
    hörte die Hörprobe als Magenknurren)."""
    return tier_ruhe(KRAKE, seed, textur=t_blasen, wal=True, beim_ruf=False)


def kraken_schmerz(seed: int) -> np.ndarray:
    """Ein gurgelnder Aufschrei aus riesiger Kehle, Blasen quellen hervor."""
    return tier_schmerz(KRAKE, seed, textur=t_blasen)


def kraken_tod(seed: int) -> np.ndarray:
    """Ein letztes Brüllen, das bricht und sinkt, ein letzter Atem; Blasen steigen."""
    return tier_tod(KRAKE, seed, textur=t_blasen)


def kraken_gebruell(seed: int) -> np.ndarray:
    """Ein gewaltiges, nasses Brüllen aus riesiger Kehle, darunter Knurren und Blasen."""
    return tier_gebruell(KRAKE, seed, textur=t_blasen, dauer=(2.0, 2.4))


# ====================================================================================================== Höhlentroll und Trollvater

def troll_tod(seed: int) -> np.ndarray:
    """Ein letztes, sinkendes Brüllen, ein letzter Atemzug – dann fällt der schwere Leib, Steinchen rieseln."""
    def fall(s: int) -> np.ndarray:
        y = leer(1.4)
        mix_at(y, natur.aufschlag("erde", s, kraft=1.0, groesse=2.4), 0.0, 1.0)
        mix_at(y, sand(1.0, s + 1, 160), 0.1, 0.3)
        return y
    return tier_tod(TROLL, seed, fall=fall)


def troll_schnarchen(seed: int) -> np.ndarray:
    """Er schläft: ein langes, flatterndes Einatmen durch den Rachen, dann ein schweres Ausatmen."""
    r = rng(seed)
    d = r.uniform(1.1, 1.4)
    ein = natur.knurren(d, seed, puls=r.uniform(24, 30), groesse=1.5, hauch=0.95, nase=0.7, dicht=1.0,
                        lautstaerke=[(0, 0), (d * 0.6, 1), (d * 0.9, 0.7), (d, 0)], sr=SR)
    aus = natur.atem(r.uniform(0.9, 1.2), seed + 1, groesse=1.5, vokal="ə", sr=SR)
    return natur.folge([0.8 * filt(ein, "low", 1800, SR, 2), r.uniform(0.2, 0.35), 0.45 * filt(aus, "high", 150, SR, 2), 0.3], SR)


def troll_gebruell(seed: int) -> np.ndarray:
    """Er brüllt: rau und tief aus großer Brust (Runde 45: ein Schnauben davor hörte die Hörprobe als Geräusch)."""
    return tier_gebruell(TROLL, seed, dauer=(1.4, 1.8))


# ====================================================================================================== Scherbenwächter und Irrlicht

def scherben_schmerz(seed: int) -> np.ndarray:
    """Kristall knackt (wie Eis, nicht zu dicht – sonst ein Feuerwerk), Stein schabt."""
    y = leer(0.7)
    mix_at(y, eis(0.3, seed, 120), 0.0, 0.6)
    mix_at(y, mahlen(0.25, seed + 1), 0.0, 0.45)
    return y


def scherben_tod(seed: int) -> np.ndarray:
    """Er zerspringt: ein Schauer aus Splittern, dann poltert Gestein."""
    r = rng(seed)
    y = leer(2.4)
    e = eis(0.7, seed, 500)
    mix_at(y, e * natur.kurve(len(e), SR, [(0, 1), (len(e) / SR, 0)]), 0.0, 0.8)
    for k in range(int(r.integers(3, 5))):
        mix_at(y, stein(seed + 5 + k, 1.1 * r.uniform(0.8, 1.2)), 0.3 + r.uniform(0, 0.8), r.uniform(0.3, 0.55))
    mix_at(y, sand(1.0, seed + 2, 220), 0.5, 0.3)
    return y


def scherben_schritt(seed: int) -> np.ndarray:
    """Ein schwerer Schritt aus Stein wie der des Steinhüters (sein Schritt klang in Runde 1 am natürlichsten): dumpfer
    Aufprall, Geröll knirscht, leise knistern die Kristalle. (Runde 45–47: Schritte mit lauter klirrenden Kristallen, auf Kies
    oder Erde hörte die Hörprobe als Knall, die der Steinwesen aus 4.0.2 als Klopfen an der Tür.)"""
    from ambience_dsp import audible_bass
    from keeper_sounds import step
    y = audible_bass(step(seed), SR)
    mix_at(y, eis(0.15, seed + 1, 60), 0.02, 0.1)
    return y


def scherben_schuss(seed: int) -> np.ndarray:
    """Er schleudert Splitter: Kristall zerspringt, die Splitter prasseln."""
    r = rng(seed)
    y = leer(0.9)
    mix_at(y, eis_bruch(seed, r.uniform(0.25, 0.35)), 0.0, 0.9)
    mix_at(y, crackle(0.15, seed + 1, 200, lo=800, hi=4000), 0.0, 0.35)
    return y


def scherben_stampfen(seed: int) -> np.ndarray:
    """Er stampft auf: ein dumpfer Schlag in den Boden, Kristall splittert, Staub rieselt (Runde 46: ein tieferer, lauterer
    Schlag mit Brocken war eine Explosion)."""
    y = leer(1.8)
    mix_at(y, thud(0.6, 90, 55, seed, noise_hi=400, grit=0.7), 0.0, 0.6)
    mix_at(y, natur.schritt(seed + 1, gewicht=6.0, boden="kies", fuss="fuss", klang=0.1, sr=SR), 0.0, 0.7)
    mix_at(y, eis_bruch(seed + 2, 0.4), 0.02, 0.5)
    mix_at(y, sand(0.8, seed + 3, 200), 0.1, 0.3)
    return y


def splitter_treffer(seed: int) -> np.ndarray:
    """Einer seiner Splitter trifft und zerspringt (kurz und hell)."""
    r = rng(seed)
    return eis_bruch(seed, r.uniform(0.15, 0.22))


def irrlicht_ruhe(seed: int) -> np.ndarray:
    """Es haucht und flüstert leise, wie Wind über dem Moor."""
    r = rng(seed)
    d = r.uniform(1.0, 1.5)
    y = leer(d + 0.4)
    mix_at(y, whisper(d, seed, [(0, 0), (0.3, 1), (0.8, 0.8), (1, 0)], rate=r.uniform(4.0, 6.0), shift=1.4), 0.0, 0.8)
    mix_at(y, atem(d * 0.6, seed + 1, 0.6, vokal="u", hp=800), r.uniform(0.0, d * 0.3), 0.4)
    return y


def irrlicht_schmerz(seed: int) -> np.ndarray:
    """Ein kurzes, helles Aufseufzen."""
    r = rng(seed)
    return natur.folge([atem(r.uniform(0.18, 0.25), seed, 0.55, ein=True, vokal="i", hp=900), 0.3], SR)


def irrlicht_tod(seed: int) -> np.ndarray:
    """Ein langes Seufzen, das verweht."""
    r = rng(seed)
    a = atem(r.uniform(0.8, 1.1), seed, 0.6, vokal="u", hp=700)
    w = whisper(1.2, seed + 1, [(0, 1), (1, 0)], rate=5.0, shift=1.4)
    y = leer(1.8)
    mix_at(y, a * natur.kurve(len(a), SR, [(0, 1), (len(a) / SR, 0)]), 0.0, 0.9)
    mix_at(y, w, 0.1, 0.4)
    return y


def irrlicht_verschwinden(seed: int) -> np.ndarray:
    """Es verlischt wie eine Kerze, die man ausbläst: ein weiches „fff“ (Runde 45: ein Luftstoß mit hartem Einsatz war eine
    Peitsche)."""
    r = rng(seed)
    d = r.uniform(0.35, 0.5)
    a = natur.atem(d, seed, groesse=0.5, vokal="u", sr=SR)
    a = filt(a, "high", 700, SR, 2) * natur.kurve(len(a), SR, [(0, 0), (0.06, 1), (d * 0.5, 0.6), (d, 0)])
    return natur.folge([norm(a), 0.3], SR)


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil) oder None, Pegel LUFS, Reichweite in Blöcken)
# (Runde 45: großer Hall machte aus dem Brüllen der großen Ungeheuer eine Explosion – sie bekommen den Raum der Drachen)
SYNTH = {
    "moth_queen_ambient": (motte_ruhe, 3, (1.4, 0.25), -20.0, 32),
    "moth_queen_hurt": (motte_schmerz, 3, (1.0, 0.18), -16.0, 40),
    "moth_queen_death": (motte_tod, 1, (2.0, 0.3), -14.0, 64),
    "moth_queen_screech": (motte_schrei, 2, (2.0, 0.3), -14.0, 64),
    "moth_queen_awaken": (motte_erwachen, 1, (2.0, 0.3), -14.0, 64),
    "quetzara_ambient": (quetzara_ruhe, 3, (1.2, 0.22), -21.0, 24),
    "quetzara_hiss": (quetzara_zischen, 3, (1.2, 0.22), -16.0, 40),
    "quetzara_hurt": (quetzara_schmerz, 3, (1.0, 0.18), -16.0, 32),
    "quetzara_death": (quetzara_tod, 1, (2.0, 0.3), -14.0, 64),
    "quetzara_screech": (quetzara_schrei, 2, (2.0, 0.3), -14.0, 64),
    "quetzara_awaken": (quetzara_erwachen, 1, (2.0, 0.3), -14.0, 64),
    "stone_keeper_ambient": (hueter_ruhe, 3, (1.4, 0.25), -20.0, 24),
    "stone_keeper_hurt": (hueter_schmerz, 3, (0.8, 0.12), -16.0, 32),
    "stone_keeper_death": (hueter_tod, 1, (1.6, 0.2), -14.0, 64),
    "stone_keeper_roar": (hueter_gebruell, 2, (2.0, 0.3), -14.0, 64),
    "stone_keeper_awaken": (hueter_erwachen, 1, (1.8, 0.2), -15.0, 48),
    "yeti_ambient": (yeti_ruhe, 4, (0.9, 0.12), -20.0, 20),
    "yeti_death": (yeti_tod, 2, (1.2, 0.18), -15.0, 24),
    "yeti_roar": (yeti_gebruell, 2, (1.6, 0.25), -14.0, 48),
    "yeti_throw": (yeti_wurf, 3, (0.8, 0.14), -16.0, 20),
    "basilisk_ambient": (basilisk_ruhe, 4, (0.8, 0.14), -20.0, 20),
    "basilisk_hurt": (basilisk_schmerz, 4, (0.8, 0.14), -16.0, 20),
    "basilisk_death": (basilisk_tod, 2, (1.2, 0.2), -15.0, 24),
    "basilisk_rear": (basilisk_aufrichten, 3, (1.2, 0.2), -15.0, 32),
    "star_weaver_ambient": (weberin_ruhe, 3, (1.4, 0.25), -20.0, 24),
    "star_weaver_hurt": (weberin_schmerz, 3, (1.0, 0.18), -16.0, 32),
    "star_weaver_death": (weberin_tod, 1, (2.0, 0.3), -14.0, 64),
    "star_weaver_awaken": (weberin_erwachen, 1, (2.0, 0.3), -15.0, 48),
    "star_weaver_fury": (weberin_zorn, 1, (2.0, 0.3), -13.0, 64),
    "world_eater_ambient": (fresser_ruhe, 3, (1.2, 0.16), -17.0, 96),
    "world_eater_hurt": (fresser_schmerz, 3, (0.9, 0.14), -14.0, 64),
    "world_eater_death": (fresser_tod, 1, (1.8, 0.22), -11.0, 160),
    "world_eater_roar": (fresser_gebruell, 3, (2.0, 0.22), -11.0, 160),
    "reef_colossus_ambient": (riff_ruhe, 3, (0.9, 0.12), -20.0, 32),
    "reef_colossus_hurt": (riff_schmerz, 4, (0.8, 0.12), -16.0, 32),
    "reef_colossus_death": (riff_tod, 1, (1.6, 0.2), -14.0, 64),
    "reef_colossus_roar": (riff_gebruell, 2, (1.8, 0.2), -14.0, 64),
    "kraken_ambient": (kraken_ruhe, 3, (1.2, 0.16), -19.0, 40),
    "kraken_hurt": (kraken_schmerz, 4, (0.9, 0.14), -15.0, 48),
    "kraken_death": (kraken_tod, 1, (1.8, 0.22), -14.0, 80),
    "kraken_roar": (kraken_gebruell, 2, (2.0, 0.22), -13.0, 80),
    "cave_troll_death": (troll_tod, 2, (1.0, 0.16), -15.0, 32),
    "cave_troll_snore": (troll_schnarchen, 3, (0.8, 0.16), -21.0, 16),
    "cave_troll_roar": (troll_gebruell, 2, (1.4, 0.2), -14.0, 48),
    "shard_warden_hurt": (scherben_schmerz, 3, (1.0, 0.18), -16.5, 20),
    "shard_warden_death": (scherben_tod, 1, (1.6, 0.25), -15.0, 32),
    "shard_warden_step": (scherben_schritt, 4, (0.6, 0.15), -21.0, 16),
    "shard_warden_shoot": (scherben_schuss, 4, (1.0, 0.18), -17.0, 24),
    "shard_warden_slam": (scherben_stampfen, 2, (1.4, 0.22), -14.0, 32),
    "warden_shard_hit": (splitter_treffer, 4, (0.6, 0.12), -17.5, 16),
    "will_o_wisp_ambient": (irrlicht_ruhe, 4, (1.2, 0.25), -24.0, 16),
    "will_o_wisp_hurt": (irrlicht_schmerz, 2, (0.8, 0.15), -19.0, 16),
    "will_o_wisp_death": (irrlicht_tod, 2, (1.2, 0.25), -18.0, 16),
    "will_o_wisp_vanish": (irrlicht_verschwinden, 3, (1.0, 0.2), -19.0, 16),
}
WESEN = ("moth_queen", "quetzara", "stone_keeper", "yeti", "basilisk", "star_weaver", "world_eater", "reef_colossus", "kraken",
         "cave_troll", "shard_warden", "warden_shard", "will_o_wisp")


def event_of(name: str) -> str:
    for w in WESEN:
        if name.startswith(w + "_"):
            return f"entity.{w}.{name[len(w) + 1:]}"
    raise KeyError(name)


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def erzeuge(name: str, i: int, fn=None) -> np.ndarray:
    fn0, _count, space, level, _reach = SYNTH[name]
    x = (fn or fn0)(9900 + i * 43 + zlib.crc32(name.encode()) % 983)
    if space is not None:
        x = apply_room(x, room(SR, space[0], 6300 + i, stereo=False, damping=5500), space[1])
    x = filt(x, "high", 40.0, SR, 2)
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
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie kraken_roar oder ein ganzes Wesen: yeti)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    wahl = set(args.only or [])
    rendered = {}
    for name in SYNTH:
        wesen = event_of(name).split(".")[1]
        if not wahl or name in wahl or wesen in wahl:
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
