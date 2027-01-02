#!/usr/bin/env python3
"""
Eigene Stimmen für die Wesen der Dungeons und Kerker (4.0.2). Bis 4.0.1 liehen sie sich Klänge von Minecraft – Spinne,
Skelett, Wither-Skelett, Zombie, Eisen- und Kupfergolem, Piglin-Barbar, Magier, Knarz, Blöcke. Jetzt hat jedes Wesen seine
eigenen Laute für Ruhe, Schmerz, Tod und Schritt, gebaut aus den natürlicheren Bausteinen (natur.py) und den bewährten aus
monster_sounds.py; Größe und Art bestimmen Stimme, Tonhöhe und Gewicht.

- Spinnen (Spinnling, Weberin, Spinnenritter, Brutmutter, Spinnenkönigin): Zischen durch die Tracheen, Kieferklappern, bei den
  großen ein Schnarren; Beine, die nacheinander aufsetzen.
- Knochen (Morvan der Gruftkönig, Kettenfürst, Grabwächter, Knochenrufer): ein hohles, keuchendes Raunen, klappernde Knochen,
  Ketten, Stein; im Tod fallen die Knochen in sich zusammen.
- Gruftkriecher: ein nasses, gurgelndes Stöhnen und schleifende Glieder.
- Dornwicht: knarrendes Holz, raschelnde Dornen, brechende Äste.
- Pilze (Myzelmutter, Pilzkoloss, Schreitpilz, Sporenbovist): feuchtes Atmen, Sporenwolken, Quietschen und Schmatzen.
- Uhrwerk (Zahnradroller, Aufziehsoldat, Messingwächter): Ticken, Ratschen, Federn, Zahnräder, die stehen bleiben.
- Stein und Glut (Schlackengolem, Runenwächter): blubbernde Schlacke, Zischen, mahlender Stein, ein Summen der Runen.
- Rohe Kraft (Hammerknecht, Gorrak der Kerkermeister): Grunzen, Schnauben, Ketten und Schlüssel.
- Manuel der Dungeon Master: ein amüsiertes „hm-hm“, Lachen, rollende Würfel; ein Mensch.

Aufruf (aus dem Projektordner):
    python3 tools/audio/dungeon_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/dungeon/<wesen>_<art><n>.ogg
    Einträge "entity.<wesen>.<ambient|hurt|death|step>" in assets/kingdomsatwar/sounds.json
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
from dragon_sounds import fit_lufs, saturate  # noqa: E402
from dsp import write_ogg  # noqa: E402
from monster_sounds import (SR, bubbles, clack, crackle, creak, mix_at, norm, rumble, squelch, swept,  # noqa: E402
                            thud, whisper)
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/dungeon"


def leer(d: float) -> np.ndarray:
    return np.zeros(int(d * SR))


def hiss(d: float, seed: int, lo: float, hi: float, wellen: int = 2, flackern: float = 0.35) -> np.ndarray:
    """Zischen: Rauschen im Band, das in einigen Wellen an- und abschwillt und leicht flackert."""
    r = rng(seed)
    n = int(d * SR)
    y = filt(r.standard_normal(n), "band", [lo, min(hi, SR * 0.45)], SR, 2)
    t = np.arange(n) / SR
    welle = 0.35 + 0.65 * np.sin(np.pi * wellen * t / d + r.uniform(-0.3, 0.3)) ** 2
    fl = 1 - flackern * natur.drift(n, SR, seed + 5, 1.0, 18.0).clip(0, 2) / 2
    return norm(y * welle * fl * natur.huelle(n, SR, 0.04, 0.12))


def klick(seed: int, f: float, abkl: float = 0.004, q: float = 10.0) -> np.ndarray:
    """Ein kleiner, harter Klick (Chitin, Zahnrad): ein Anstoß durch zwei Eigenfrequenzen."""
    r = rng(seed)
    return clack([(f * r.uniform(0.9, 1.1), 1.0), (f * r.uniform(2.1, 2.6), 0.5)], abkl, seed, q=q)


def salve(d: float, seed: int, rate: float, f: float, abkl: float = 0.004, schwund: float = 0.0) -> np.ndarray:
    """Eine Salve von Klicks (Kieferklappern, Ratschen) mit etwa rate je Sekunde; schwund > 0: sie werden langsamer."""
    r = rng(seed)
    y = leer(d + 0.05)
    t = r.uniform(0, 0.02)
    k = 0
    while t < d:
        mix_at(y, klick(seed + 31 * k, f, abkl), t, r.uniform(0.5, 1.0))
        rate_jetzt = rate * (1 - schwund * t / d)
        t += r.uniform(0.7, 1.3) / max(1.5, rate_jetzt)
        k += 1
    return norm(y)


def knochenschlag(seed: int, groesse: float = 0.5) -> np.ndarray:
    """Knochen auf Knochen: ein trockenes, kurzes „tock“ – breite Eigenfrequenzen (niedrige Güte), dazu ein Rauschanstoß."""
    r = rng(seed)
    f = r.uniform(1100, 2000) / groesse ** 0.5
    y = clack([(f, 1.0), (f * r.uniform(2.5, 2.9), 0.5), (f * r.uniform(4.6, 5.3), 0.25)], 0.006 * groesse ** 0.3, seed, q=4.5)
    n = int(0.004 * SR)
    stoss = np.zeros(len(y))
    stoss[:n] = r.standard_normal(n) * np.exp(-np.arange(n) / (n / 4))
    return norm(y + 0.5 * norm(filt(stoss, "high", 1500, SR, 2)))


def knochen(d: float, seed: int, anzahl: int, groesse: float = 0.5, verteilung=(1.2, 2.0)) -> np.ndarray:
    """Klappernde Knochen: anzahl trockene Anschläge von Knochen auf Knochen, über d verteilt."""
    r = rng(seed)
    y = leer(d + 0.2)
    for k in range(anzahl):
        t = r.beta(*verteilung) * d
        mix_at(y, knochenschlag(seed + 17 * k, groesse * r.uniform(0.8, 1.25)), t, r.uniform(0.35, 1.0))
    return norm(y)


def klirr(seed: int, f: float, abkl: float = 0.02) -> np.ndarray:
    """Ein kleines Stück Metall an Metall (Kettenglied, Schlüssel): wenige unharmonische Teiltöne, die rasch verklingen –
    kein Glockenton –, dazu ein heller Anstoß."""
    r = rng(seed)
    n = int(abkl * 6 * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for v, g in ((1.0, 1.0), (1.59, 0.7), (2.27, 0.5), (3.13, 0.3)):
        y += g * r.uniform(0.6, 1.0) * np.sin(2 * np.pi * f * v * r.uniform(0.97, 1.03) * t + r.uniform(0, 6.3)) * \
            np.exp(-t / (abkl * r.uniform(0.6, 1.2) / v ** 0.3))
    k = int(0.002 * SR)
    stoss = np.zeros(n)
    stoss[:k] = r.standard_normal(k) * np.exp(-np.arange(k) / (k / 4))
    return norm(norm(y) + 0.6 * norm(filt(stoss, "high", 2500, SR, 2)))


def ketten(d: float, seed: int, anzahl: int, groesse: float = 0.35) -> np.ndarray:
    """Klirrende Kettenglieder oder Schlüssel – kleine, kurze Metallklänge, oft zwei, drei kurz hintereinander."""
    r = rng(seed)
    y = leer(d + 0.3)
    for k in range(anzahl):
        t = r.uniform(0, d)
        for j in range(int(r.integers(1, 4))):
            mix_at(y, klirr(seed + 23 * k + j, r.uniform(2200, 4200) / groesse ** 0.3, 0.012 + 0.02 * groesse),
                   t + j * r.uniform(0.015, 0.04), r.uniform(0.3, 0.9))
    return norm(y)


def blech(seed: int, groesse: float = 1.0) -> np.ndarray:
    """Ein Schlag auf Metall (Rüstung, Gehäuse, Zahnrad): ein dumpfes Scheppern, das rasch verklingt – kein Glockenton."""
    m = natur.aufschlag("metall", seed, groesse=groesse, sr=SR, dauer=0.5)
    m = m * np.exp(-np.arange(len(m)) / SR / (0.045 * groesse ** 0.5))
    r = rng(seed + 1)
    n = len(m)
    z = filt(r.standard_normal(n), "band", [600 / groesse ** 0.3, 6000], SR, 2) * np.exp(-np.arange(n) / SR / 0.03)
    return norm(filt(m, "low", 6500, SR, 2) + 0.5 * norm(z))


def raunen(d: float, seed: int, f0: float, groesse: float, vokale, rau: float = 0.6, knarren: float = 0.3, atem: float = 0.7) -> np.ndarray:
    """Ein hohles, keuchendes Raunen (Untote): wenig Stimme, viel Atem durch einen weiten Rachen."""
    s = natur.stimme(d, seed, f0=[(0, f0), (d * 0.4, f0 * 1.08), (d, f0 * 0.85)], vokale=vokale, groesse=groesse, hauch=0.95, rau=rau,
                     unter=0.3, offen=0.3, jitter=0.08, shimmer=0.3, neigung=0.5, knarren=knarren,
                     lautstaerke=[(0, 0), (d * 0.2, 1), (d * 0.7, 0.8), (d, 0)], sr=SR)
    a = natur.atem(d, seed + 1, groesse=groesse, vokal=vokale[0][1] if isinstance(vokale, list) else vokale, sr=SR)
    return norm(0.55 * s + atem * a)


def puff(seed: int, groesse: float = 1.0, d: float = 0.35) -> np.ndarray:
    """Eine Sporenwolke: ein weiches „pfff“ – Luft, die durch die Haut strömt und verweht (hell, weich einsetzend)."""
    r = rng(seed)
    n = int(d * SR)
    lo, hi = 900 / groesse ** 0.4, 7000 / groesse ** 0.2
    z = filt(r.standard_normal(n), "band", [lo, hi], SR, 2) * natur.kurve(n, SR, [(0, 0), (0.025, 1), (d * 0.35, 0.5), (d, 0)])
    z = z * (1 + 0.3 * natur.drift(n, SR, seed + 3, 1.0, 25.0).clip(0, 2) / 2)
    return norm(z)


def quietschen(d: float, seed: int, f: float, rate=(150, 260)) -> np.ndarray:
    """Quietschen einer weichen Faser (Pilzstiel, Leder): Ruckgleiten (einige hundert Rucke je Sekunde) durch helle, gedämpfte
    Eigenfrequenzen."""
    modes = ((f, 9, 1.0), (f * 2.2, 10, 0.5), (f * 3.7, 12, 0.25))
    return creak(d, [(0, rate[0]), (0.5, rate[1]), (1, rate[0])], seed, modes=modes)


def holzknarren(d: float, seed: int, rates, staerke=None, breit: bool = False) -> np.ndarray:
    """Holz knarrt: Ruckgleiten mit gleichmäßigem, langsam wanderndem Takt (rates: [(Anteil, Rucke je Sekunde)], kaum Zittern
    – ein unruhiger Takt klingt nach Rülpsen) durch die gedämpften Eigenfrequenzen eines Astes, dazu etwas Reibung.
    breit: ein dicker Stamm (Pilzkoloss) – jeder Ruck ein kurzer Rauschstoß, mal kräftig, mal schwach, durch breite, unharmonisch
    verteilte Eigenfrequenzen, und Reibung, die nur rauscht, während das Holz rutscht. (Beim Dornwicht klang das weniger nach Holz
    als die schmalen Eigenfrequenzen eines Astes.)"""
    r = rng(seed)
    n = int(d * SR)
    rate = np.interp(np.arange(n) / n, [p for p, _ in rates], [v for _, v in rates]) * natur.drift(n, SR, seed + 1, 0.06, 3.0)
    ph = np.cumsum(rate) / SR
    exc = np.zeros(n)
    idx = np.nonzero(np.diff(np.floor(ph)) > 0)[0]
    y = np.zeros(n)
    if not breit:
        exc[idx] = r.uniform(0.6, 1.0, len(idx))
        exc = filt(exc, "low", 3000, SR, 2)
        for f, q, g in ((310, 9, 1.0), (720, 10, 0.7), (1290, 11, 0.45), (2150, 12, 0.25)):
            y += g * natur._resonator_block(exc, SR, np.full(n, f * r.uniform(0.92, 1.08)), np.full(n, f / q))
        y = norm(y) + 0.12 * norm(filt(r.standard_normal(n), "band", [500, 3000], SR, 2))
    else:
        exc[idx] = r.uniform(0.25, 1.0, len(idx)) ** 1.5
        k = int(0.0015 * SR)
        stoss = r.standard_normal(k) * np.exp(-np.arange(k) / (k / 3))
        exc = filt(np.convolve(exc, stoss)[:n], "low", 4500, SR, 2)
        for f, q, g in ((240, 4, 0.8), (520, 4.5, 1.0), (930, 5, 0.7), (1480, 5.5, 0.5), (2300, 6, 0.3), (3400, 6, 0.15)):
            y += g * natur._resonator_block(exc, SR, np.full(n, f * r.uniform(0.9, 1.1)), np.full(n, f / q))
        gleiten = filt(np.abs(exc), "low", 25, SR, 2).clip(0, None)
        reibung = filt(r.standard_normal(n), "band", [400, 3500], SR, 2) * gleiten / (gleiten.max() + 1e-9)
        y = norm(y) + 0.25 * norm(reibung)
    amps = staerke or [(0, 0), (0.15, 1), (0.8, 0.8), (1, 0)]
    return norm(y * np.interp(np.arange(n) / n, [p for p, _ in amps], [v for _, v in amps]))


def schmatz(d: float, seed: int, hi: float, lo: float) -> np.ndarray:
    """Ein nasses Schmatzen, das weich einsetzt (ein harter Einsatz klingt wie ein Peitschenhieb)."""
    y = squelch(d, seed, hi=hi, lo=lo)
    k = min(len(y), int(0.035 * SR))
    y[:k] *= np.linspace(0, 1, k) ** 1.5
    return y


def stimme_grunz(d: float, seed: int, f0: float, groesse: float, rau: float = 0.45, knarren: float = 0.3, vokal: str = "ʌ") -> np.ndarray:
    """Ein Grunzen aus breiter Brust (Hammerknecht, Gorrak) – wie beim Höhlentroll, etwas rauer."""
    return natur.stimme(d, seed, f0=[(0, f0 * 0.9), (d * 0.3, f0 * 1.1), (d, f0 * 0.75)], vokale=[(0, vokal), (d, "ə")], groesse=groesse,
                        rau=rau, unter=0.28, hauch=0.32, jitter=0.03, shimmer=0.12, neigung=0.35,
                        lautstaerke=[(0, 0), (0.02, 1), (d * 0.5, 0.8), (d, 0)], knarren=knarren, sr=SR)


def stein(seed: int, groesse: float = 1.0, kraft: float = 1.0) -> np.ndarray:
    return natur.aufschlag("stein", seed, kraft=kraft, groesse=groesse, sr=SR, dauer=0.4)


def feder(seed: int, f: float = 220.0, d: float = 0.5) -> np.ndarray:
    """Eine Feder schnellt: ein kurzes, metallisches „dzoing“ – die unharmonischen Teiltöne einer Schraubenfeder, die oberen
    gleiten stärker und verklingen schneller (ein einzelner reiner Ton klingt nach Musik), mit kurzem Anschlag."""
    r = rng(seed)
    n = int(d * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for v, g in ((1.0, 1.0), (2.37, 0.6), (4.05, 0.4), (6.3, 0.25)):
        ff = f * v * r.uniform(0.97, 1.03) * (1 + 0.5 * v ** 0.5 * np.exp(-t / 0.03))
        y += g * np.sin(2 * np.pi * np.cumsum(ff) / SR + r.uniform(0, 6.3)) * np.exp(-t / (d / (5 * v ** 0.5)))
    y = norm(y) * (1 + 0.4 * natur.drift(n, SR, seed + 3, 1.0, 30.0).clip(0, 2) / 2)
    k = klirr(seed, 3000, 0.015)
    y[:len(k)] += 0.5 * k[:n]
    return norm(y)


def zischen(d: float, seed: int, groesse: float, stoesse: int = 2) -> np.ndarray:
    """Ein Tier zischt: Atem, der in kurzen Stößen durch einen engen Mund gepresst wird (Formanten von „i“/„ä“, klein)."""
    r = rng(seed)
    y = leer(d + 0.1)
    t = 0.0
    for k in range(stoesse):
        dd = r.uniform(0.25, 0.45) * groesse ** 0.3
        a = natur.atem(dd, seed + 7 * k, groesse=0.45 * groesse ** 0.5, vokal=str(r.choice(["i", "ä", "e"])), sr=SR)
        a = filt(a, "high", 1200 / groesse ** 0.4, SR, 2)
        mix_at(y, a, t, r.uniform(0.7, 1.0))
        t += dd + r.uniform(0.05, 0.2)
        if t > d:
            break
    return norm(y)


def schritt(seed: int, boden: str, fuss: str, gewicht: float) -> np.ndarray:
    return natur.schritt(seed, gewicht=gewicht, boden=boden, fuss=fuss, sr=SR)


# ====================================================================================================== Spinnen
# Größe: Spinnling 0,55, Weberin 0,8, Spinnenritter 1,2, Brutmutter 1,5, Spinnenkönigin 1,8

def spinne_ruhe(seed: int, g: float) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.5) * g ** 0.3
    y = leer(d + 0.5)
    mix_at(y, zischen(d, seed, g, int(r.integers(2, 4))), 0.0, 0.55)
    for k in range(int(r.integers(1, 4))):
        mix_at(y, salve(r.uniform(0.15, 0.35), seed + 10 + k, r.uniform(18, 30), 2600 / g ** 0.5), r.uniform(0.0, d * 0.8), 0.8)
    if g >= 1.2:   # große Spinnen schnarren: die Borsten an den Kiefertastern reiben aneinander
        sd = r.uniform(0.4, 0.7)
        mix_at(y, salve(sd, seed + 40, r.uniform(45, 60), 900 / g ** 0.5, abkl=0.006), r.uniform(0.1, d * 0.5), 0.45)
    return y


def spinne_schmerz(seed: int, g: float) -> np.ndarray:
    r = rng(seed)
    y = leer(0.8)
    mix_at(y, zischen(0.3, seed, g, 1), 0.0, 0.7)
    mix_at(y, salve(0.18, seed + 1, 34, 3000 / g ** 0.5), 0.02, 0.6)
    d = r.uniform(0.22, 0.32)
    # ein rauer, hauchiger Schrei – je reiner und höher, desto mehr klingt er nach einer Pfeife; tief und mit Unterharmonischen
    # nach Rülpsen
    f0 = 560 / g ** 0.35
    kreisch = natur.stimme(d, seed + 2, f0=[(0, f0 * 1.15), (d * 0.3, f0 * 1.25), (d, f0 * 0.8)], vokale=[(0, "ä"), (d, "e")],
                           groesse=0.5 * g ** 0.4, rau=0.8, unter=0.2, hauch=0.95, jitter=0.07, shimmer=0.35, neigung=0.2,
                           lautstaerke=[(0, 0), (0.01, 1), (d * 0.5, 0.7), (d, 0)], sr=SR)
    mix_at(y, kreisch, 0.01, 0.55 if g < 1 else 0.75)
    return y


def spinne_tod(seed: int, g: float) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.1, 1.4) * g ** 0.25
    y = leer(d + 0.8)
    h = zischen(d, seed, g, 3)
    mix_at(y, h * natur.kurve(len(h), SR, [(0, 1.0), (d, 0.2)]), 0.0, 0.7)
    mix_at(y, salve(d * 0.9, seed + 1, 26, 2400 / g ** 0.5, schwund=0.8), 0.05, 0.6)     # die Kiefer werden langsamer
    mix_at(y, crackle(0.5, seed + 2, 60, lo=1500, hi=6000), d * 0.7, 0.35)             # die Beine krümmen sich
    if g >= 1.0:
        mix_at(y, thud(0.5, 95 / g ** 0.5, 55 / g ** 0.5, seed + 3, noise_hi=350, grit=0.7), d * 0.85, 0.6 * min(1.0, g / 1.5))
    return y


def spinne_schritt(seed: int, g: float) -> np.ndarray:
    r = rng(seed)
    y = leer(0.35)
    for k in range(int(r.integers(2, 5))):
        mix_at(y, klick(seed + 7 * k, 1900 / g ** 0.5, abkl=0.003 * g ** 0.3), r.uniform(0.0, 0.12) * g ** 0.3, r.uniform(0.4, 1.0))
    mix_at(y, thud(0.12 + 0.08 * g, 160 / g ** 0.5, 100 / g ** 0.5, seed + 1, noise_hi=500, grit=0.6), 0.0, 0.25 * g)
    return y


# ====================================================================================================== Knochen

def gruftkoenig_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.4, 1.9)
    y = leer(d + 0.6)
    mix_at(y, raunen(d, seed, r.uniform(62, 72), 1.35, [(0, "ɔ"), (d * 0.5, "a"), (d, "ə")]), 0.0, 1.0)
    mix_at(y, knochen(d * 0.8, seed + 1, int(r.integers(3, 6)), 0.55), r.uniform(0.1, 0.4), 0.45)
    if r.random() < 0.5:                       # seine Krone klirrt leise
        mix_at(y, ketten(0.2, seed + 2, 1, 0.25), r.uniform(0.2, d * 0.8), 0.25)
    return y


def gruftkoenig_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.9)
    mix_at(y, knochen(0.2, seed, int(r.integers(4, 7)), 0.55, (1, 3)), 0.0, 0.9)
    mix_at(y, raunen(0.45, seed + 1, 95, 1.3, [(0, "a"), (0.45, "ə")], rau=0.8, knarren=0.5, atem=0.5), 0.02, 0.8)
    return y


def knochen_tod(seed: int, f0: float, groesse: float, krone: bool = False, kette: bool = False, steinern: bool = False) -> np.ndarray:
    """Ein langes, sinkendes Keuchen – dann fallen die Knochen in sich zusammen (dichter, dann vereinzelt)."""
    r = rng(seed)
    d = r.uniform(1.0, 1.3)
    y = leer(d + 1.6)
    mix_at(y, raunen(d, seed, f0, groesse, [(0, "a"), (d * 0.5, "o"), (d, "u")], rau=0.7, knarren=0.7), 0.0, 1.0)
    mix_at(y, knochen(0.9, seed + 1, int(r.integers(10, 15)), 0.55, (1.0, 2.6)), d * 0.8, 0.8)
    if krone:
        mix_at(y, blech(seed + 2, 0.5), d * 0.8 + 0.5, 0.35)
    if kette:
        mix_at(y, ketten(0.7, seed + 3, 6, 0.4), d * 0.75, 0.55)
    if steinern:
        for k in range(3):
            mix_at(y, stein(seed + 5 + k, 1.2), d * 0.8 + 0.15 * k + r.uniform(0, 0.05), 0.6 - 0.12 * k)
    return y


def knochen_schritt(seed: int, groesse: float, ruestung: str | None = None) -> np.ndarray:
    r = rng(seed)
    y = leer(0.5)
    mix_at(y, schritt(seed, "stein", "fuss", 1.0 if ruestung is None else 2.5), 0.0, 0.7)
    mix_at(y, knochen(0.08, seed + 1, int(r.integers(1, 3)), groesse, (1, 3)), 0.005, 0.5)
    if ruestung == "kette":
        mix_at(y, ketten(0.12, seed + 2, 2, 0.4), 0.01, 0.45)
    if ruestung == "stein":
        mix_at(y, stein(seed + 3, 1.3, 0.8) * np.exp(-np.arange(int(0.4 * SR)) / SR / 0.05), 0.0, 0.6)
    return y


def kettenfuerst_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.3, 1.8)
    y = leer(d + 0.6)
    mix_at(y, ketten(d, seed, int(r.integers(5, 9)), 0.4), 0.0, 0.7)
    mix_at(y, raunen(d * 0.8, seed + 1, r.uniform(52, 60), 1.5, [(0, "o"), (d * 0.8, "u")], rau=0.7), r.uniform(0.0, 0.3), 0.9)
    return y


def kettenfuerst_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.9)
    mix_at(y, ketten(0.25, seed, int(r.integers(4, 7)), 0.4), 0.0, 0.8)
    mix_at(y, raunen(0.45, seed + 1, 80, 1.45, [(0, "a"), (0.45, "ə")], rau=0.85, knarren=0.5, atem=0.5), 0.02, 0.9)
    return y


def grabwaechter_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.4, 1.9)
    y = leer(d + 0.6)
    mix_at(y, raunen(d, seed, r.uniform(62, 70), 1.5, [(0, "u"), (d * 0.5, "o"), (d, "u")], rau=0.5), 0.0, 1.0)
    mix_at(y, crackle(d, seed + 1, 18, lo=500, hi=2500), 0.0, 0.15)       # Stein mahlt auf Stein
    return y


def grabwaechter_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.9)
    mix_at(y, stein(seed, 1.1), 0.0, 0.8)
    mix_at(y, knochen(0.15, seed + 1, 3, 0.6, (1, 3)), 0.01, 0.5)
    mix_at(y, raunen(0.4, seed + 2, 70, 1.6, [(0, "a"), (0.4, "ə")], rau=0.8, knarren=0.4, atem=0.4), 0.03, 0.8)
    return y


def knochenrufer_ruhe(seed: int) -> np.ndarray:
    """Er raunt einen Ruf an die Toten – gehauchte, unverständliche Silben –, und seine Knochen klappern dazu."""
    r = rng(seed)
    d = r.uniform(1.2, 1.7)
    y = leer(d + 0.5)
    mix_at(y, whisper(d, seed, [(0, 0), (0.15, 1), (0.85, 0.8), (1, 0)], rate=r.uniform(4.0, 5.5), shift=1.05), 0.0, 0.9)
    mix_at(y, knochen(d, seed + 1, int(r.integers(3, 6)), 0.4), 0.0, 0.4)
    return y


def knochenrufer_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.8)
    mix_at(y, knochen(0.18, seed, int(r.integers(4, 7)), 0.4, (1, 3)), 0.0, 0.8)
    mix_at(y, raunen(0.35, seed + 1, 120, 1.0, [(0, "a"), (0.35, "i")], rau=0.8, knarren=0.3, atem=0.6), 0.02, 0.7)
    return y


# ====================================================================================================== Gruftkriecher

def gurgeln(d: float, seed: int, f0: float, knarren: float = 0.5) -> np.ndarray:
    s = natur.stimme(d, seed, f0=[(0, f0), (d * 0.4, f0 * 1.12), (d, f0 * 0.8)], vokale=[(0, "ɔ"), (d * 0.5, "ʌ"), (d, "ɔ")], groesse=1.15,
                     rau=0.8, unter=0.35, hauch=0.6, jitter=0.06, shimmer=0.25, neigung=0.4, knarren=knarren,
                     lautstaerke=[(0, 0), (d * 0.15, 1), (d * 0.75, 0.8), (d, 0)], sr=SR)
    b = bubbles(d, seed + 1, 22, 180, 650, cycles=(4, 9))
    return norm(s + 0.25 * b[:len(s)])


def kriecher_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.5)
    y = leer(d + 0.8)
    mix_at(y, gurgeln(d, seed, r.uniform(78, 92)), 0.0, 1.0)
    if r.random() < 0.6:
        mix_at(y, kriecher_schritt(seed + 3), d + r.uniform(0.05, 0.2), 0.5)
    return y


def kriecher_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    return gurgeln(r.uniform(0.32, 0.42), seed, r.uniform(120, 140), knarren=0.4)


def kriecher_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.3, 1.6)
    y = leer(d + 1.0)
    mix_at(y, gurgeln(d, seed, 110, knarren=0.8), 0.0, 1.0)
    mix_at(y, bubbles(0.8, seed + 1, 10, 150, 500, cycles=(4, 8)), d * 0.6, 0.15)
    mix_at(y, thud(0.5, 85, 50, seed + 2, noise_hi=300, grit=0.8), d * 0.9, 0.55)
    return y


def kriecher_schritt(seed: int) -> np.ndarray:
    """Er zieht sich voran: ein Glied schleift über den Stein, dann setzt der Körper dumpf nach."""
    r = rng(seed)
    y = leer(0.6)
    d = r.uniform(0.25, 0.35)
    mix_at(y, swept(d, [(0, 600), (0.5, 1300), (1, 800)], 1.4, [(0, 0), (0.3, 1), (1, 0)], seed, flicker=0.5, flicker_rate=(30, 50)), 0.0, 0.6)
    mix_at(y, thud(0.25, 110, 70, seed + 1, noise_hi=400, grit=0.7), d * 0.8, 0.6)
    return y


# ====================================================================================================== Dornwicht

def rascheln(d: float, seed: int, staerke: float = 1.0) -> np.ndarray:
    return swept(d, [(0, 3500), (0.5, 5000), (1, 3000)], 1.5, [(0, 0), (0.2, staerke), (0.8, staerke * 0.7), (1, 0)], seed, flicker=0.6,
                 flicker_rate=(25, 45))


def dorn_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.5)
    y = leer(d + 0.5)
    # Holz knarrt: ruckweises Gleiten mit einigen hundert Rucken je Sekunde (darunter wäre es ein Rattern)
    mix_at(y, holzknarren(d, seed, [(0, r.uniform(35, 45)), (0.5, r.uniform(90, 120)), (1, r.uniform(45, 60))]), 0.0, 0.9)
    for k in range(int(r.integers(1, 3))):     # die Dornen rascheln nur ab und zu
        mix_at(y, rascheln(r.uniform(0.25, 0.45), seed + 1 + k), r.uniform(0.0, d * 0.7), 0.2)
    return y


def dorn_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.8)
    mix_at(y, natur.aufschlag("holz", seed, groesse=0.7, sr=SR, dauer=0.3), 0.0, 0.8)
    mix_at(y, crackle(0.25, seed + 1, 160, lo=1200, hi=6000), 0.0, 0.5)
    mix_at(y, holzknarren(0.4, seed + 2, [(0, 130), (1, 70)]), 0.04, 0.6)
    mix_at(y, rascheln(0.4, seed + 3), 0.0, 0.3)
    return y


def dorn_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(2.4)
    mix_at(y, holzknarren(1.0, seed, [(0, 110), (0.6, 70), (1, 30)]), 0.0, 0.9)
    for k in range(int(r.integers(3, 5))):
        t = 0.2 + k * r.uniform(0.18, 0.3)
        mix_at(y, natur.aufschlag("holz", seed + 10 + k, groesse=0.8, sr=SR, dauer=0.35), t, 0.7)
        mix_at(y, crackle(0.2, seed + 20 + k, 200, lo=1200, hi=6000), t, 0.45)
    mix_at(y, thud(0.5, 120, 70, seed + 30, noise_hi=500, grit=0.6), 1.35, 0.6)
    mix_at(y, rascheln(0.9, seed + 31, 0.8), 1.3, 0.4)
    return y


def dorn_schritt(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.5)
    mix_at(y, natur.aufschlag("holz", seed, groesse=0.9, sr=SR, dauer=0.25) * np.exp(-np.arange(int(0.25 * SR)) / SR / 0.03), 0.0, 0.7)
    mix_at(y, rascheln(0.2, seed + 1, 0.7), 0.0, 0.35)
    mix_at(y, thud(0.2, 120, 80, seed + 2, noise_hi=400, grit=0.5), 0.0, 0.3)
    return y


# ====================================================================================================== Pilze

def pilz_atem(d: float, seed: int, groesse: float, ein: bool = False) -> np.ndarray:
    a = natur.atem(d, seed, ein=ein, groesse=groesse, vokal="o", sr=SR)
    a = filt(a, "low", 1800 / groesse ** 0.5, SR, 2)
    b = bubbles(d, seed + 1, 10, 160 / groesse ** 0.5, 520 / groesse ** 0.5, cycles=(4, 9))
    return norm(a + 0.2 * b[:len(a)])


def myzel_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(2.6)
    mix_at(y, pilz_atem(0.9, seed, 2.0, ein=True), 0.0, 0.7)
    mix_at(y, pilz_atem(1.1, seed + 1, 2.0), 1.0, 0.9)
    for k in range(int(r.integers(1, 3))):
        mix_at(y, puff(seed + 5 + k, 1.6), r.uniform(0.6, 1.8), 0.6)
    mix_at(y, quietschen(0.5, seed + 9, 420, (90, 150)), r.uniform(0.2, 1.6), 0.3)
    return y


def matsch(d: float, seed: int, groesse: float) -> np.ndarray:
    """Weiches, nasses Fleisch gibt nach: ein dumpfer, weich einsetzender Stoß aus tiefem Rauschen mit ein paar Blasen."""
    r = rng(seed)
    n = int(d * SR)
    z = filt(r.standard_normal(n), "low", 900 / groesse ** 0.3, SR, 2) * natur.kurve(n, SR, [(0, 0), (d * 0.15, 1), (d * 0.5, 0.5), (d, 0)])
    b = bubbles(d, seed + 1, 14, 220 / groesse ** 0.3, 700 / groesse ** 0.3, cycles=(4, 8))
    return norm(norm(z) + 0.25 * b[:n])


def pilz_schmerz(seed: int, groesse: float) -> np.ndarray:
    """Der Pilz wird verletzt: Fasern reißen (ein knisternder Riss, der anschwillt), das Fleisch gibt nach, Sporen stieben."""
    r = rng(seed)
    y = leer(0.9)
    riss = crackle(0.3, seed + 1, 220, lo=400, hi=3000) * natur.kurve(int(0.3 * SR), SR, [(0, 0.2), (0.08, 1), (0.3, 0)])
    mix_at(y, riss, 0.0, 0.55)
    mix_at(y, matsch(0.35, seed, groesse), 0.03, 0.9)
    mix_at(y, puff(seed + 2, groesse), 0.06, 0.45)
    return y


def pilz_tod(seed: int, groesse: float, schwer: float) -> np.ndarray:
    r = rng(seed)
    y = leer(2.6)
    mix_at(y, quietschen(0.8, seed, 500 / groesse ** 0.3, (160, 70)), 0.0, 0.6)
    for k in range(int(r.integers(2, 4))):
        mix_at(y, schmatz(r.uniform(0.3, 0.45), seed + 10 + k, hi=1200 / groesse ** 0.3, lo=250 / groesse ** 0.3), 0.1 + 0.25 * k, 0.7)
    mix_at(y, puff(seed + 20, groesse * 1.4, d=0.9), 0.7, 0.8)               # die Sporen gehen als Wolke auf
    mix_at(y, thud(0.6, 90 / groesse ** 0.4, 55 / groesse ** 0.4, seed + 21, noise_hi=300, grit=0.7), 0.9, 0.7 * schwer)
    mix_at(y, pilz_atem(0.9, seed + 22, groesse), 1.2, 0.5)
    return y


def pilz_schritt(seed: int, gewicht: float) -> np.ndarray:
    r = rng(seed)
    y = leer(0.6)
    mix_at(y, schmatz(0.18 + 0.05 * gewicht ** 0.5, seed, hi=1100 / gewicht ** 0.3, lo=280 / gewicht ** 0.3), 0.0, 0.6)
    mix_at(y, thud(0.2 + 0.05 * gewicht, 120 / gewicht ** 0.4, 75 / gewicht ** 0.4, seed + 1, noise_hi=350, grit=0.6), 0.0,
           0.5 * min(1.0, gewicht / 2))
    return y


def koloss_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.8, 2.3)
    y = leer(d + 0.8)
    g = natur.stimme(d, seed, f0=[(0, 44), (d * 0.5, 50), (d, 40)], vokale=[(0, "u"), (d * 0.5, "o"), (d, "u")], groesse=2.2, hauch=0.8,
                     rau=0.5, unter=0.3, offen=0.3, jitter=0.08, shimmer=0.3, neigung=0.5,
                     lautstaerke=[(0, 0), (d * 0.25, 1), (d * 0.8, 0.8), (d, 0)], sr=SR)
    mix_at(y, g, 0.0, 0.9)
    mix_at(y, holzknarren(d, seed + 1, [(0, 50), (0.5, 85), (1, 60)], breit=True), 0.0, 0.45)
    for k in range(int(r.integers(1, 3))):
        mix_at(y, puff(seed + 5 + k, 2.2, d=0.6), r.uniform(0.4, d), 0.6)
    return y


def schreitpilz_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(1.6)
    mix_at(y, quietschen(r.uniform(0.4, 0.7), seed, r.uniform(700, 900), (60, 110)), 0.0, 0.8)
    if r.random() < 0.7:
        mix_at(y, puff(seed + 1, 0.9), r.uniform(0.3, 0.8), 0.6)
    mix_at(y, pilz_atem(0.6, seed + 2, 0.9), r.uniform(0.6, 0.9), 0.4)
    return y


def bovist_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(1.6)
    t = 0.0
    for k in range(int(r.integers(1, 4))):
        mix_at(y, puff(seed + k, 0.6, d=0.25), t, r.uniform(0.6, 1.0))
        t += r.uniform(0.2, 0.4)
    mix_at(y, matsch(0.2, seed + 9, 0.6), t, 0.35)                # er setzt weich auf
    return y


def bovist_schmerz(seed: int) -> np.ndarray:
    """Ihm entweicht Luft: ein quietschendes, sinkendes Pfeifen durch die Haut, dazu Sporen."""
    r = rng(seed)
    y = leer(0.8)
    d = r.uniform(0.3, 0.4)
    p = natur.pfiff(d, seed, f=[(0, 1400), (d, 700)], amp=[(0, 0), (0.01, 1), (d * 0.6, 0.6), (d, 0)], oberton=0.4, hauch=0.8, zittern=0.02,
                    flattern=0.4, flattern_hz=35, sr=SR)
    mix_at(y, p, 0.0, 0.6)
    mix_at(y, puff(seed + 1, 0.7), 0.0, 0.7)
    return y


def bovist_tod(seed: int) -> np.ndarray:
    """Er platzt: ein dumpfer Knall, eine große Sporenwolke, die Hülle flattert zu Boden."""
    r = rng(seed)
    y = leer(1.8)
    n = int(0.04 * SR)
    knall = filt(r.standard_normal(n), "band", [200, 4000], SR, 2) * np.exp(-np.arange(n) / SR / 0.006)
    mix_at(y, norm(knall), 0.0, 1.0)
    mix_at(y, thud(0.3, 140, 80, seed + 1, noise_hi=600, grit=0.8), 0.0, 0.6)
    mix_at(y, puff(seed + 2, 1.3, d=1.0), 0.01, 0.8)
    mix_at(y, swept(0.5, [(0, 1500), (1, 900)], 1.2, [(0, 0), (0.3, 0.5), (1, 0)], seed + 3, flicker=0.7, flicker_rate=(20, 35)), 0.5, 0.35)
    return y


# ====================================================================================================== Uhrwerk

def ticken(d: float, seed: int, rate: float, f: float, schwund: float = 0.0) -> np.ndarray:
    """Ein Uhrwerk tickt: gleichmäßig (nicht wie Regen), abwechselnd heller und dunkler (tick – tack), mit hölzern-metallischem
    Körper; schwund > 0: es läuft langsamer und langsamer aus."""
    r = rng(seed)
    y = leer(d + 0.05)
    t = 0.01
    k = 0
    while t < d:
        f_k = f * (1.0 if k % 2 == 0 else 0.78)
        mix_at(y, klick(seed + 31 * k, f_k, 0.0035, q=16), t, 0.6 if k % 2 == 0 else 0.45)
        mix_at(y, klirr(seed + 31 * k + 7, f_k * 1.4, 0.008), t, 0.35)          # das Metall des Rades klingt kurz mit
        rate_jetzt = rate * (1 - schwund * t / d)
        t += (1.0 / max(1.5, rate_jetzt)) * r.uniform(0.985, 1.015)
        k += 1
    return norm(y)


def schnurren(d: float, seed: int, zahn: float, amps) -> np.ndarray:
    """Zahnräder schnurren: Reibung (Rauschen), die im Takt der Zähne pocht – kein Ton (Töne klingen nach Musik), kein
    helles Rauschen (das klingt nach Regen)."""
    r = rng(seed)
    n = int(d * SR)
    t = np.arange(n) / SR
    z = filt(r.standard_normal(n), "band", [300, 2500], SR, 2) * (0.55 + 0.45 * np.sin(2 * np.pi * zahn * t) ** 2)
    return norm(z * natur.kurve(n, SR, [(p * d, a) for p, a in amps]))


def roller_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.1, 1.5)
    y = leer(d + 0.4)
    mix_at(y, ticken(d, seed, r.uniform(9, 13), 3800), 0.0, 0.8)
    mix_at(y, schnurren(d, seed + 1, r.uniform(55, 75), [(0, 0), (0.2, 1), (0.8, 0.8), (1, 0)]), 0.0, 0.22)
    return y


def uhrwerk_schmerz(seed: int, groesse: float) -> np.ndarray:
    r = rng(seed)
    y = leer(1.0)
    mix_at(y, blech(seed, groesse), 0.0, 0.8)
    mix_at(y, feder(seed + 1, 260 / groesse ** 0.5, 0.3), 0.03, 0.35)
    mix_at(y, ticken(0.2, seed + 2, 30, 4200 / groesse ** 0.3), 0.0, 0.4)
    return y


def uhrwerk_tod(seed: int, groesse: float) -> np.ndarray:
    """Das Werk läuft aus: die Zähne ticken langsamer und langsamer, dann fällt alles scheppernd um."""
    r = rng(seed)
    d = r.uniform(1.1, 1.4)
    y = leer(d + 1.4)
    mix_at(y, ticken(d, seed, 16, 3600 / groesse ** 0.3, schwund=0.9), 0.0, 0.7)
    mix_at(y, schnurren(d, seed + 1, 60 / groesse ** 0.3, [(0, 1), (1, 0)]), 0.0, 0.4)
    for k in range(int(r.integers(3, 6))):
        mix_at(y, blech(seed + 10 + k, groesse * r.uniform(0.6, 1.1)), d + 0.05 + 0.09 * k + r.uniform(0, 0.04), 0.7 - 0.1 * k)
    mix_at(y, thud(0.4, 110 / groesse ** 0.4, 65 / groesse ** 0.4, seed + 20, noise_hi=500, grit=0.6), d + 0.05, 0.5)
    return y


def roller_schritt(seed: int) -> np.ndarray:
    r = rng(seed)
    y = leer(0.4)
    mix_at(y, ticken(0.25, seed, 22, 3200), 0.0, 0.5)
    mix_at(y, rumble(0.3, seed + 1, 250, [(0, 0), (0.2, 1), (1, 0)]), 0.0, 0.5)
    return y


def soldat_ruhe(seed: int) -> np.ndarray:
    """Er zieht sich auf (ein, zwei Ratschen), dann tickt sein Werk."""
    r = rng(seed)
    y = leer(2.0)
    t = 0.0
    for k in range(int(r.integers(1, 3))):
        mix_at(y, ticken(0.3, seed + k, 28, 2600), t, 0.7)
        t += r.uniform(0.38, 0.5)
    for k in range(int(r.integers(2, 5))):     # tick – tack
        mix_at(y, klick(seed + 20 + k, 3000 if k % 2 else 2400, 0.004), t + 0.12 + k * 0.25, 0.6)
    return y


def metall_schritt(seed: int, groesse: float) -> np.ndarray:
    r = rng(seed)
    y = leer(0.7)
    b = blech(seed, groesse * 1.3)
    mix_at(y, b * np.exp(-np.arange(len(b)) / SR / 0.02), 0.0, 0.35)
    mix_at(y, thud(0.25 + 0.1 * groesse, 120 / groesse ** 0.5, 75 / groesse ** 0.5, seed + 1, noise_hi=400, grit=0.5), 0.0, 0.8)
    if groesse >= 1.3:
        mix_at(y, ticken(0.2, seed + 2, 18, 2000), 0.05, 0.3)
    return y


def messing_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.5, 2.0)
    y = leer(d + 0.6)
    mix_at(y, schnurren(d, seed, r.uniform(35, 45), [(0, 0), (0.25, 1), (0.8, 0.9), (1, 0)]), 0.0, 0.5)
    for k in range(int(d / 0.45)):             # ein großes, langsames Tick – Tack
        mix_at(y, klick(seed + 10 + k, 1500 if k % 2 else 1200, 0.008, q=14), 0.1 + k * 0.45, 0.7)
    if r.random() < 0.5:                       # Dampf entweicht
        mix_at(y, hiss(0.5, seed + 30, 2500, 9000, wellen=1), r.uniform(0.3, d - 0.3), 0.3)
    return y


# ====================================================================================================== Stein und Glut

def blubbern(d: float, seed: int, rate: float) -> np.ndarray:
    """Zähe Schlacke blubbert: dumpfe, kurze Stöße aus tiefem Rauschen (keine Töne), dazu kleine Spritzer, wenn eine Blase platzt."""
    r = rng(seed)
    y = leer(d + 0.2)
    for k in range(r.poisson(rate * d)):
        dd = r.uniform(0.07, 0.15)
        n = int(dd * SR)
        b = filt(r.standard_normal(n), "low", r.uniform(200, 320), SR, 2) * natur.kurve(n, SR, [(0, 0), (dd * 0.45, 1), (dd, 0)])
        t = r.uniform(0, d)
        mix_at(y, norm(b), t, r.uniform(0.4, 1.0))
        mix_at(y, crackle(0.05, seed + 100 + k, 300, lo=1500, hi=5000), t + dd * 0.8, r.uniform(0.1, 0.3))
    return norm(y)


def schlacke_ruhe(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.4, 1.9)
    y = leer(d + 0.5)
    mix_at(y, blubbern(d, seed, 7), 0.0, 0.8)
    mix_at(y, hiss(d, seed + 1, 2500, 8000, wellen=2), 0.0, 0.3)       # es zischt, wo die Glut an die Luft kommt
    mix_at(y, crackle(d, seed + 2, 40, lo=700, hi=4000), 0.0, 0.3)
    return y


def stein_schmerz(seed: int, groesse: float, zischen: bool) -> np.ndarray:
    y = leer(1.0)
    mix_at(y, stein(seed, groesse), 0.0, 0.9)
    mix_at(y, crackle(0.3, seed + 1, 150, lo=800, hi=5000), 0.0, 0.5)
    if zischen:
        mix_at(y, hiss(0.6, seed + 2, 2500, 9000, wellen=1), 0.02, 0.5)
    return y


def stein_tod(seed: int, groesse: float, zischen: bool) -> np.ndarray:
    """Er zerbricht: Risse, dann stürzen die Brocken, einer nach dem anderen."""
    r = rng(seed)
    y = leer(2.6)
    mix_at(y, crackle(0.7, seed, 120, lo=600, hi=5000), 0.0, 0.6)
    for k in range(int(r.integers(4, 7))):
        # Brocken poltern dumpf (klingen sie nach, hört man eine Tonfolge wie auf einem Xylophon)
        s = stein(seed + 10 + k, groesse * r.uniform(0.8, 1.3))
        s = s * np.exp(-np.arange(len(s)) / SR / 0.045)
        t = 0.3 + 0.15 * k + r.uniform(0, 0.08)
        mix_at(y, s, t, 0.8 - 0.08 * k)
        mix_at(y, crackle(0.12, seed + 40 + k, 200, lo=500, hi=4000), t, 0.3)
    mix_at(y, thud(0.8, 70 / groesse ** 0.3, 40 / groesse ** 0.3, seed + 30, noise_hi=300, grit=0.8), 0.35, 0.7)
    if zischen:
        mix_at(y, hiss(1.6, seed + 31, 2000, 8000, wellen=1), 0.2, 0.4)
    return y


def stein_schritt(seed: int, groesse: float, zischen: bool) -> np.ndarray:
    y = leer(0.8)
    mix_at(y, thud(0.4 + 0.1 * groesse, 85 / groesse ** 0.4, 50 / groesse ** 0.4, seed, noise_hi=350, grit=0.7), 0.0, 0.9)
    s = stein(seed + 1, groesse * 1.2, 0.7)
    mix_at(y, s * np.exp(-np.arange(len(s)) / SR / 0.03), 0.0, 0.4)
    mix_at(y, crackle(0.15, seed + 2, 150, lo=600, hi=3000), 0.005, 0.3)
    if zischen:
        mix_at(y, hiss(0.25, seed + 3, 3000, 9000, wellen=1), 0.02, 0.2)
    return y


def runen_ruhe(seed: int) -> np.ndarray:
    """Stein mahlt, und tief darin summen die Runen – zwei Töne, die gegeneinander schweben."""
    r = rng(seed)
    d = r.uniform(1.6, 2.1)
    n = int(d * SR)
    t = np.arange(n) / SR
    f = r.uniform(100, 115) * natur.drift(n, SR, seed + 3, 0.01, 1.5)
    ph = 2 * np.pi * np.cumsum(f) / SR
    hum = (np.sin(ph) + 0.5 * np.sin(1.5 * ph + 1) + 0.35 * np.sin(1.5 * ph + 2 * np.pi * 1.3 * t) + 0.2 * np.sin(2 * ph + 2)) \
        * natur.kurve(n, SR, [(0, 0), (d * 0.3, 1), (d * 0.8, 0.8), (d, 0)])
    y = leer(d + 0.5)
    mix_at(y, filt(norm(hum), "low", 900, SR, 2), 0.0, 0.5)
    mix_at(y, crackle(d, seed + 1, 15, lo=500, hi=2500), 0.0, 0.2)
    mix_at(y, raunen(d * 0.8, seed + 2, 50, 1.9, [(0, "u"), (d * 0.8, "o")], rau=0.4, knarren=0.0, atem=0.9), d * 0.1, 0.35)
    return y


# ====================================================================================================== Rohe Kraft

def knecht_ruhe(seed: int, f0: float, groesse: float, schluessel: bool) -> np.ndarray:
    r = rng(seed)
    teile = []
    if r.random() < 0.4:
        teile += [0.35 * natur.atem(0.3, seed + 1, schnauben=True, groesse=groesse, sr=SR), 0.05]
    for k in range(int(r.integers(2, 4))):
        teile += [stimme_grunz(r.uniform(0.25, 0.4), seed * 5 + k, f0 * r.uniform(0.92, 1.08), groesse, knarren=r.uniform(0.1, 0.4)),
                  r.uniform(0.2, 0.4)]
    y = natur.folge(teile, SR)
    y = np.concatenate([y, np.zeros(int(0.4 * SR))])
    if schluessel:                             # sein Schlüsselbund klirrt am Gürtel
        mix_at(y, ketten(0.4, seed + 9, 3, 0.22), r.uniform(0.1, 0.6), 0.35)
    else:                                      # die Kette an seinem Fuß
        mix_at(y, ketten(0.3, seed + 9, 2, 0.4), r.uniform(0.1, 0.6), 0.3)
    return y


def knecht_schmerz(seed: int, f0: float, groesse: float) -> np.ndarray:
    r = rng(seed)
    return natur.folge([stimme_grunz(r.uniform(0.28, 0.38), seed, f0 * 1.35, groesse, rau=0.6, knarren=0.5), 0.25], SR)


def knecht_tod(seed: int, f0: float, groesse: float, schluessel: bool) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.3)
    # rau und hauchig (eine glatte, lange Stimme klingt wie Gesang), am Ende entweicht der letzte Atem
    v = natur.stimme(d, seed, f0=[(0, f0 * 1.3), (d * 0.2, f0 * 1.4), (d * 0.6, f0 * 1.0), (d, f0 * 0.6)], vokale=[(0, "ʌ"), (d * 0.4, "o"), (d, "u")],
                     groesse=groesse, rau=0.7, unter=0.45, hauch=0.55, jitter=0.045, shimmer=0.18, neigung=0.4,
                     lautstaerke=[(0, 0), (d * 0.08, 1), (d * 0.55, 0.8), (d * 0.85, 0.35), (d, 0)], knarren=0.8, sr=SR)
    y = leer(d + 1.2)
    mix_at(y, v, 0.0, 1.0)
    # luftig, ohne Tiefen (ein tiefes Ausatmen klingt nach etwas anderem)
    mix_at(y, filt(natur.atem(0.5, seed + 3, groesse=groesse, vokal="o", sr=SR), "high", 500, SR, 2), d * 0.9, 0.35)
    mix_at(y, thud(0.7, 70, 40, seed + 1, noise_hi=320, grit=0.8), d * 0.85, 0.8)
    mix_at(y, ketten(0.5, seed + 2, 4, 0.25 if schluessel else 0.4), d * 0.85, 0.4)
    return y


def knecht_schritt(seed: int, gewicht: float) -> np.ndarray:
    y = leer(0.6)
    mix_at(y, schritt(seed, "stein", "fuss", gewicht), 0.0, 0.9)
    mix_at(y, ketten(0.1, seed + 1, 1, 0.35), 0.01, 0.25)
    return y


# ====================================================================================================== Manuel

def manuel_ruhe(seed: int) -> np.ndarray:
    """Manuel ist amüsiert: ein „hm-hm“ durch die Nase, ein kurzes Lachen – oder er lässt die Würfel rollen."""
    r = rng(seed)
    art = seed % 3
    if art == 0:
        teile = []
        for k in range(2):
            d = r.uniform(0.18, 0.24)
            teile += [natur.stimme(d, seed * 3 + k, f0=[(0, 125), (d * 0.4, 132 - 8 * k), (d, 118 - 8 * k)], vokale="u", groesse=1.0, nase=0.95,
                                   hauch=0.12, jitter=0.01, shimmer=0.05, neigung=0.45, lautstaerke=[(0, 0), (0.03, 1), (d * 0.7, 0.8), (d, 0)],
                                   sr=SR), 0.08]
        return natur.folge(teile + [0.3], SR)
    if art == 1:
        teile = []
        for k in range(int(r.integers(3, 5))):
            d = r.uniform(0.11, 0.15)
            f = 150 - 7 * k
            teile += [natur.stimme(d, seed * 3 + k, f0=[(0, f * 1.05), (d, f * 0.92)], vokale=[(0, "a"), (d, "ʌ")], groesse=1.0, hauch=0.5,
                                   jitter=0.015, shimmer=0.08, neigung=0.35, lautstaerke=[(0, 0), (0.015, 1), (d * 0.6, 0.6), (d, 0)], sr=SR),
                      r.uniform(0.06, 0.09)]
        return natur.folge(teile + [0.3], SR)
    # die Würfel rollen über den Tisch (Bein auf Holz), langsamer werdend
    y = leer(1.4)
    t = 0.0
    for k in range(int(r.integers(7, 11))):
        mix_at(y, knochenschlag(seed + k, 0.35), t, max(0.25, 1.0 - 0.08 * k))
        t += 0.04 + 0.015 * k * r.uniform(0.8, 1.2)
    return y


def manuel_lachen(seed: int) -> np.ndarray:
    """Sein dreckiges Lachen: ein tiefes, heiseres „hä-hä-hä-hä“, das zum Ende hin ausläuft."""
    r = rng(seed)
    teile = []
    anzahl = int(r.integers(5, 8))
    for k in range(anzahl):
        d = r.uniform(0.1, 0.14)
        f = r.uniform(128, 138) - 5 * k
        teile += [natur.stimme(d, seed * 3 + k, f0=[(0, f * 1.06), (d, f * 0.9)], vokale=[(0, "ä"), (d, "ʌ")], groesse=1.05, hauch=0.55,
                               rau=0.35, unter=0.15, jitter=0.02, shimmer=0.1, neigung=0.35,
                               lautstaerke=[(0, 0), (0.012, 1), (d * 0.6, 0.6), (d, 0)], sr=SR) * (1.0 - 0.07 * k),
                  r.uniform(0.05, 0.08)]
    teile += [0.4 * natur.atem(0.35, seed + 99, ein=True, sr=SR), 0.2]
    return natur.folge(teile, SR)


def manuel_schmerz(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(0.2, 0.28)
    f = r.uniform(155, 170)
    return natur.folge([natur.stimme(d, seed, f0=[(0, f), (d * 0.3, f * 1.1), (d, f * 0.8)], vokale=[(0, "ʌ"), (d, "ə")], groesse=1.0,
                                     rau=0.3, hauch=0.35, jitter=0.02, shimmer=0.1, neigung=0.35, lautstaerke=[(0, 0), (0.01, 1), (d * 0.5, 0.8), (d, 0)],
                                     sr=SR), 0.25], SR)


def manuel_tod(seed: int) -> np.ndarray:
    r = rng(seed)
    d = r.uniform(1.0, 1.2)
    v = natur.stimme(d, seed, f0=[(0, 165), (d * 0.15, 178), (d * 0.6, 125), (d, 85)], vokale=[(0, "a"), (d * 0.5, "ʌ"), (d, "ə")], groesse=1.0,
                     rau=0.3, hauch=0.4, jitter=0.02, shimmer=0.1, neigung=0.4, knarren=0.5,
                     lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.7), (d, 0)], sr=SR)
    y = leer(d + 1.0)
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, thud(0.5, 95, 60, seed + 1, noise_hi=400, grit=0.7), d * 0.95, 0.6)
    for k in range(3):                         # seine Würfel fallen
        mix_at(y, knochenschlag(seed + 5 + k, 0.35), d + 0.05 + 0.07 * k, 0.5)
    return y


# ====================================================================================================== Tabelle

# Wesen: (Schritt-Gewicht für den Klang, Reichweite Ruhe/Schmerz/Tod/Schritt, Funktionen)
G_SP = {"spiderling": 0.55, "web_weaver": 0.8, "spider_knight": 1.2, "brood_mother": 1.5, "spider_queen": 1.8}
SYNTH: dict[str, tuple] = {}
for _name, _g in G_SP.items():
    SYNTH[f"{_name}_ambient"] = (lambda s, g=_g: spinne_ruhe(s, g), 4, (0.6, 0.12), -21.0)
    SYNTH[f"{_name}_hurt"] = (lambda s, g=_g: spinne_schmerz(s, g), 3, (0.5, 0.1), -16.5)
    SYNTH[f"{_name}_death"] = (lambda s, g=_g: spinne_tod(s, g), 2, (0.7, 0.12), -16.0)
    SYNTH[f"{_name}_step"] = (lambda s, g=_g: spinne_schritt(s, g), 4, None, -22.0)
SYNTH.update({
    "crypt_king_ambient": (gruftkoenig_ruhe, 4, (1.2, 0.2), -20.0),
    "crypt_king_hurt": (gruftkoenig_schmerz, 3, (1.0, 0.18), -16.0),
    "crypt_king_death": (lambda s: knochen_tod(s, 80, 1.35, krone=True), 2, (1.2, 0.2), -15.5),
    "crypt_king_step": (lambda s: knochen_schritt(s, 0.55), 4, None, -22.0),
    "chain_lord_ambient": (kettenfuerst_ruhe, 4, (1.2, 0.2), -20.0),
    "chain_lord_hurt": (kettenfuerst_schmerz, 3, (1.0, 0.18), -16.0),
    "chain_lord_death": (lambda s: knochen_tod(s, 68, 1.5, kette=True), 2, (1.2, 0.2), -15.5),
    "chain_lord_step": (lambda s: knochen_schritt(s, 0.6, "kette"), 4, None, -21.0),
    "grave_warden_ambient": (grabwaechter_ruhe, 4, (1.0, 0.18), -20.5),
    "grave_warden_hurt": (grabwaechter_schmerz, 3, (0.8, 0.15), -16.5),
    "grave_warden_death": (lambda s: knochen_tod(s, 60, 1.7, steinern=True), 2, (1.0, 0.18), -16.0),
    "grave_warden_step": (lambda s: knochen_schritt(s, 0.7, "stein"), 4, None, -21.0),
    "bone_caller_ambient": (knochenrufer_ruhe, 4, (1.0, 0.2), -21.0),
    "bone_caller_hurt": (knochenrufer_schmerz, 3, (0.8, 0.15), -16.5),
    "bone_caller_death": (lambda s: knochen_tod(s, 105, 1.05), 2, (1.0, 0.18), -16.0),
    "bone_caller_step": (lambda s: knochen_schritt(s, 0.4), 4, None, -23.0),
    "crypt_crawler_ambient": (kriecher_ruhe, 4, (0.9, 0.16), -20.5),
    "crypt_crawler_hurt": (kriecher_schmerz, 3, (0.7, 0.12), -16.5),
    "crypt_crawler_death": (kriecher_tod, 2, (0.9, 0.16), -16.0),
    "crypt_crawler_step": (kriecher_schritt, 4, None, -22.0),
    "thorn_wight_ambient": (dorn_ruhe, 4, (0.6, 0.12), -20.5),
    "thorn_wight_hurt": (dorn_schmerz, 3, (0.5, 0.1), -16.5),
    "thorn_wight_death": (dorn_tod, 2, (0.6, 0.12), -16.0),
    "thorn_wight_step": (dorn_schritt, 4, None, -22.0),
    "mycelium_mother_ambient": (myzel_ruhe, 4, (0.9, 0.16), -21.0),
    "mycelium_mother_hurt": (lambda s: pilz_schmerz(s, 1.8), 3, (0.8, 0.15), -16.0),
    "mycelium_mother_death": (lambda s: pilz_tod(s, 1.8, 1.0), 2, (0.9, 0.16), -15.5),
    "mycelium_mother_step": (lambda s: pilz_schritt(s, 2.5), 4, None, -22.0),
    "fungal_colossus_ambient": (koloss_ruhe, 4, (1.0, 0.18), -20.0),
    "fungal_colossus_hurt": (lambda s: pilz_schmerz(s, 2.4), 3, (0.9, 0.16), -15.5),
    "fungal_colossus_death": (lambda s: pilz_tod(s, 2.4, 1.3), 2, (1.0, 0.18), -15.0),
    "fungal_colossus_step": (lambda s: pilz_schritt(s, 6.0), 4, None, -20.5),
    "shroom_walker_ambient": (schreitpilz_ruhe, 4, (0.6, 0.12), -21.5),
    "shroom_walker_hurt": (lambda s: pilz_schmerz(s, 0.9), 3, (0.5, 0.1), -17.0),
    "shroom_walker_death": (lambda s: pilz_tod(s, 0.9, 0.5), 2, (0.6, 0.12), -16.5),
    "shroom_walker_step": (lambda s: pilz_schritt(s, 1.0), 4, None, -23.0),
    "spore_puffer_ambient": (bovist_ruhe, 4, (0.5, 0.1), -22.0),
    "spore_puffer_hurt": (bovist_schmerz, 3, (0.4, 0.08), -17.0),
    "spore_puffer_death": (bovist_tod, 2, (0.6, 0.12), -16.0),
    "spore_puffer_step": (lambda s: pilz_schritt(s, 0.4), 4, None, -24.0),
    "gear_roller_ambient": (roller_ruhe, 4, (0.6, 0.12), -21.0),
    "gear_roller_hurt": (lambda s: uhrwerk_schmerz(s, 0.7), 3, (0.5, 0.1), -16.5),
    "gear_roller_death": (lambda s: uhrwerk_tod(s, 0.7), 2, (0.6, 0.12), -16.0),
    "gear_roller_step": (roller_schritt, 4, None, -23.0),
    "clockwork_soldier_ambient": (soldat_ruhe, 4, (0.6, 0.12), -21.0),
    "clockwork_soldier_hurt": (lambda s: uhrwerk_schmerz(s, 0.9), 3, (0.5, 0.1), -16.5),
    "clockwork_soldier_death": (lambda s: uhrwerk_tod(s, 0.9), 2, (0.6, 0.12), -16.0),
    "clockwork_soldier_step": (lambda s: metall_schritt(s, 0.9), 4, None, -22.0),
    "brass_sentinel_ambient": (messing_ruhe, 4, (1.0, 0.18), -20.0),
    "brass_sentinel_hurt": (lambda s: uhrwerk_schmerz(s, 1.6), 3, (0.9, 0.16), -15.5),
    "brass_sentinel_death": (lambda s: uhrwerk_tod(s, 1.6), 2, (1.0, 0.18), -15.0),
    "brass_sentinel_step": (lambda s: metall_schritt(s, 1.6), 4, None, -20.5),
    "slag_golem_ambient": (schlacke_ruhe, 4, (0.8, 0.15), -20.5),
    "slag_golem_hurt": (lambda s: stein_schmerz(s, 1.2, True), 3, (0.7, 0.12), -16.0),
    "slag_golem_death": (lambda s: stein_tod(s, 1.2, True), 2, (0.8, 0.15), -15.5),
    "slag_golem_step": (lambda s: stein_schritt(s, 1.3, True), 4, None, -21.0),
    "rune_warden_ambient": (runen_ruhe, 4, (1.2, 0.2), -20.0),
    "rune_warden_hurt": (lambda s: stein_schmerz(s, 1.6, False), 3, (1.0, 0.18), -15.5),
    "rune_warden_death": (lambda s: stein_tod(s, 1.7, False), 2, (1.2, 0.2), -15.0),
    "rune_warden_step": (lambda s: stein_schritt(s, 1.8, False), 4, None, -20.5),
    "hammer_thrall_ambient": (lambda s: knecht_ruhe(s, 108, 1.3, False), 4, (0.8, 0.15), -20.0),
    "hammer_thrall_hurt": (lambda s: knecht_schmerz(s, 108, 1.3), 3, (0.7, 0.12), -16.0),
    "hammer_thrall_death": (lambda s: knecht_tod(s, 108, 1.3, False), 2, (0.8, 0.15), -15.5),
    "hammer_thrall_step": (lambda s: knecht_schritt(s, 2.5), 4, None, -21.5),
    "gorrak_ambient": (lambda s: knecht_ruhe(s, 88, 1.55, True), 4, (1.0, 0.18), -19.5),
    "gorrak_hurt": (lambda s: knecht_schmerz(s, 88, 1.55), 3, (0.9, 0.16), -15.5),
    "gorrak_death": (lambda s: knecht_tod(s, 88, 1.55, True), 2, (1.0, 0.18), -15.0),
    "gorrak_step": (lambda s: knecht_schritt(s, 4.0), 4, None, -21.0),
    "dungeon_master_ambient": (manuel_ruhe, 6, (0.9, 0.16), -19.5),
    "dungeon_master_hurt": (manuel_schmerz, 3, (0.8, 0.15), -16.0),
    "dungeon_master_death": (manuel_tod, 2, (0.9, 0.16), -15.5),
    # Manuel ist ein Mensch: seine Schritte klingen nach dem Boden, auf dem er geht (Minecraft); dafür lacht er
    "dungeon_master_laugh": (manuel_lachen, 3, (0.9, 0.16), -17.0),
})
WESEN = sorted({k.rsplit("_", 1)[0] for k in SYNTH})
OHNE_SCHRITT = {"dungeon_master"}
# Reichweite (Blöcke): Mini-Bosse und große Wesen weiter
GROSS = {"spider_queen", "brood_mother", "spider_knight", "crypt_king", "chain_lord", "mycelium_mother", "fungal_colossus",
         "brass_sentinel", "rune_warden", "gorrak", "dungeon_master"}
EVENTS = {}
for _w in WESEN:
    _gross = _w in GROSS
    for _art, (_klein, _grossw) in (("ambient", (16, 24)), ("hurt", (16, 24)), ("death", (24, 32)), ("step", (12, 16)),
                                    ("laugh", (24, 32))):
        if f"{_w}_{_art}" in SYNTH:
            EVENTS[f"entity.{_w}.{_art}"] = (f"{_w}_{_art}", _grossw if _gross else _klein)


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level = SYNTH[name]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = fn(6100 + i * 47 + zlib.crc32(name.encode()) % 991)
        if space is not None:
            x = apply_room(x, room(SR, space[0], 2300 + i, stereo=False, damping=5000), space[1])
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
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie spider_queen_ambient oder ein ganzes Wesen: spider_queen)")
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
    for w in OHNE_SCHRITT:
        data.pop(f"entity.{w}.step", None)
    for key, (sound, reach) in EVENTS.items():
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": reach} for f in rendered[sound]],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(EVENTS)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
