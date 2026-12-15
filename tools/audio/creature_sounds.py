#!/usr/bin/env python3
"""
Eigene Klänge für Wesen, die sich bisher Klänge von Minecraft liehen, wo diese nicht recht passten.

Seit 1.1.3:
- Höhlentroll: ein großer, behäbiger Troll mit steinerner Haut – brummt und grummelt tief durch die Nase, grunzt bei Schmerz,
  stöhnt lange im Tod und fällt schwer; im Tageslicht knirscht und knackt er zu Stein; seine Keule saust und kracht, seine
  Schritte dröhnen auf Kies.
- Lindwurm: ein flügelloser Drache wie eine riesige Schlange – zischt und grollt, schnappt zu, kreischt rau, wenn er
  getroffen wird; seine Schuppen schaben über den Boden.

Seit 1.1.4 (bisher Fuchs, Rind, Esel, Papagei, Schildkröte, Fisch, Wächter …):
- Hirsch: leises, nasales Fiepen und Schnauben, ein gepresster Klagelaut, leichte Hufe auf Waldboden.
- Urelch: tiefe Grunzer, der Brunftruf (ein Grollen, das sich zu einem langen, hellen, rau unterlegten Pfeifen aufschwingt),
  Schnauben, Gebrüll, Kauen, das Krachen der Schaufeln, schwere Hufe.
- Gans: das nasale „a-honk“, ihr Zischen mit Rasseln aus der Kehle, Schreie und Flattern.
- Flamingo: Schmerz und Tod in derselben nasalen Stimme wie sein Schnattern (beast_sounds.py).
- Moorschnapper: kehliges Knarren mit Blasen, Fauchen, das harte Zuschnappen des Hornschnabels, Panzer und Schlamm.
- Kommandostab: ein kurzes Hornsignal (der Stab stimmt es je Befehl höher oder tiefer).
- Hai, Anglerfisch, Mantarochen, Riesenkrabbe (Schritte), Leuchtqualle (Schmerz, Tod): Bisse, Sog, Gischt, Blasen, Glas.
- Leerenschlund: Biss, Schmerz und Tod passend zu seinem Gurgeln und Ansaugen (void_creatures.py).

Alles entsteht aus Rauschen und Tönen (siehe ambience_dsp.py, monster_sounds.py, dragon_sounds.py); keine fremden Dateien.
Wo Klänge von Minecraft gut passen (Wildschwein, Schneeleopard, Banditen, Soldaten), bleiben die Verweise in
tools/sound_events.py.

Aufruf (aus dem Projektordner):
    python3 tools/audio/creature_sounds.py [--only name ...] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/<ordner>/<name><n>.ogg (entity/beast, entity/sea, entity/void, item)
    die Einträge in assets/kingdomsatwar/sounds.json (Untertitel bleiben)
"""
from __future__ import annotations

import argparse
import json
import sys
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

from ambience_dsp import apply_room, curve, fade_edges, filt, formant_filter, rng, room, saw, tone, trim_tail  # noqa: E402
from beast_sounds import _honk  # noqa: E402
from dragon_sounds import fit, fit_lufs, gust, morph_voice, saturate, snort, sparkle  # noqa: E402
from dsp import write_ogg  # noqa: E402
import natur  # noqa: E402  – natürlichere Bausteine (seit 4.0.1)
from monster_sounds import (SR, bubbles, clack, crackle, frames_len, mix_at, norm, pulse_voice, ring_mod, rumble,  # noqa: E402
                            squelch, swept, thud, tone_voice)
from sea_creatures import soft_bell  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
# Ordner der Klänge (unter sounds/)
FOLDERS = {"beast": "entity/beast", "sea": "entity/sea", "void": "entity/void", "item": "item"}


# =====================================================================================
# Höhlentroll
# =====================================================================================

def troll_grunz(seed: int, f0: float, d: float, knarren: float = 0.0, groesse: float = 1.4) -> np.ndarray:
    """
    Ein Grunzen aus großer Brust (seit 4.0.1): eine raue Stimme mit Unterharmonischen und Hauch, Vokal ʌ → ə, die zum Ende
    hin knarrend in einzelne Pulse zerfällt (natur.stimme) – die Hörprobe hört darin „Grunt“, bis 4.0.0 „Sound effect“.
    """
    return natur.stimme(d, seed, f0=[(0, f0 * 0.9), (d * 0.3, f0 * 1.1), (d, f0 * 0.75)], vokale=[(0, "ʌ"), (d, "ə")], groesse=groesse,
                        rau=0.35, unter=0.25, hauch=0.3, jitter=0.025, shimmer=0.1, neigung=0.35,
                        lautstaerke=[(0, 0), (0.02, 1), (d * 0.5, 0.8), (d, 0)], knarren=knarren, sr=SR)


def troll_ambient(seed: int) -> np.ndarray:
    """Zwei, drei tiefe, behäbige Grunzer (troll_grunz) – manchmal mit einem Schniefen davor."""
    r = rng(seed)
    teile = []
    if r.random() < 0.4:
        teile += [0.3 * snort(0.35, seed + 1, 0.8), 0.05]
    for k in range(int(r.integers(2, 4))):
        teile += [troll_grunz(seed * 5 + k, r.uniform(84.0, 98.0), r.uniform(0.3, 0.45), knarren=r.uniform(0.0, 0.35), groesse=1.5),
                  r.uniform(0.25, 0.45)]
    return natur.folge(teile, SR)


def troll_hurt(seed: int) -> np.ndarray:
    """Ein kurzes, kehliges Aufgrunzen vor Schmerz, manchmal ein zweites, leiseres hinterher (troll_grunz)."""
    r = rng(seed)
    teile = [troll_grunz(seed * 5, r.uniform(125.0, 140.0), r.uniform(0.3, 0.4), knarren=0.5)]
    if r.random() < 0.4:
        teile += [r.uniform(0.08, 0.14), 0.6 * troll_grunz(seed * 5 + 1, r.uniform(110.0, 120.0), 0.25, knarren=0.6)]
    return natur.folge(teile + [0.25], SR)


def troll_death(seed: int) -> np.ndarray:
    """
    Ein langes, sinkendes Stöhnen, ein letzter Atemzug – dann fällt der schwere Leib, und Steinchen rieseln. (Bleibt wie bis
    4.0.0: Eine Fassung aus natur.stimme klang in der Hörprobe von 4.0.1 künstlicher.)
    """
    r = rng(seed)
    dur = r.uniform(1.8, 2.1)
    n = frames_len(dur)
    f = curve(n, [(0.0, 120.0), (0.2, 132.0), (0.6, 96.0), (1.0, 62.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.55, 0.8), (0.85, 0.35), (1.0, 0.0)])
    voice = morph_voice(f, amp, seed, [(0.0, "a"), (0.4, "o"), (1.0, "u")], 0.62, jitter=0.08, shimmer=0.2, sub=0.4,
                        breath=0.6, bright=2400.0)
    y = np.zeros(n + int(1.4 * SR))
    mix_at(y, saturate(voice, 1.6), 0.0, 1.0)
    fall = dur * 0.86
    mix_at(y, thud(0.8, 58.0, 32.0, seed + 1, noise_hi=320.0, grit=0.8), fall, 0.9)
    mix_at(y, crackle(0.9, seed + 2, 600.0, lo=500.0, hi=3000.0, env=[(0.0, 1.0), (0.3, 0.5), (1.0, 0.0)]), fall + 0.02, 0.45)
    return y


def troll_petrify(seed: int) -> np.ndarray:
    """Er wird zu Stein: ein Knirschen zieht durch den Leib, es knackt und mahlt, zuletzt ein harter Schlag wie Fels."""
    r = rng(seed)
    dur = r.uniform(1.1, 1.3)
    y = np.zeros(int((dur + 0.5) * SR))
    grind = swept(dur, [(0.0, 300.0), (0.6, 520.0), (1.0, 380.0)], 1.4, [(0.0, 0.0), (0.2, 0.8), (0.85, 1.0), (1.0, 0.0)], seed,
                  flicker=0.6, flicker_rate=(18.0, 30.0))
    mix_at(y, grind, 0.0, 0.7)
    mix_at(y, crackle(dur, seed + 1, 500.0, lo=700.0, hi=3600.0, env=[(0.0, 0.2), (0.7, 1.0), (1.0, 0.6)]), 0.0, 0.6)
    for k in range(int(r.integers(3, 6))):
        modes = [(r.uniform(900.0, 1400.0), 1.0), (r.uniform(2200.0, 3000.0), 0.5)]
        mix_at(y, clack(modes, 0.02, seed + 10 + k, q=7.0), r.uniform(0.1, dur * 0.9), r.uniform(0.25, 0.5))
    mix_at(y, thud(0.4, 90.0, 55.0, seed + 2, noise_hi=700.0, grit=0.9), dur * 0.92, 0.7)
    mix_at(y, rumble(dur, seed + 3, 130.0, [(0.0, 0.0), (0.6, 1.0), (1.0, 0.0)]), 0.0, 0.35)
    return y


def troll_smash(seed: int) -> np.ndarray:
    """Die Keule saust herab und kracht auf: ein schwerer Luftzug, Holz auf Stein, der Boden bebt kurz."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    mix_at(y, gust(0.3, [(0.0, 260.0), (0.85, 900.0), (1.0, 600.0)], 1.4, [(0.0, 0.0), (0.85, 1.0), (1.0, 0.2)], seed, flicker=0.15),
           0.0, 0.5)
    hit = 0.27
    knock = swept(0.2, [(0.0, 520.0), (1.0, 230.0)], 1.2, [(0.0, 0.0), (0.04, 1.0), (0.35, 0.4), (1.0, 0.0)], seed + 1)
    mix_at(y, knock, hit, 1.0)
    wood = [(r.uniform(320.0, 380.0), 1.0), (r.uniform(780.0, 900.0), 0.5), (r.uniform(1500.0, 1700.0), 0.25)]
    mix_at(y, clack(wood, 0.035, seed + 2, q=5.0), hit, 0.7)
    mix_at(y, thud(0.5, 62.0, 36.0, seed + 3, noise_hi=380.0, grit=0.8), hit, 0.6)
    mix_at(y, crackle(0.4, seed + 4, 900.0, lo=500.0, hi=2800.0, env=[(0.0, 1.0), (1.0, 0.0)]), hit, 0.45)
    return saturate(y, 1.2)


def troll_step(seed: int) -> np.ndarray:
    """Ein schwerer, barfüßiger Schritt: dumpf, dazu knirschender Kies."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, thud(0.32, r.uniform(66.0, 76.0), 42.0, seed, noise_hi=280.0, grit=0.5), 0.0, 0.5)
    knock = swept(0.14, [(0.0, 330.0), (1.0, 170.0)], 1.2, [(0.0, 0.0), (0.06, 1.0), (0.4, 0.35), (1.0, 0.0)], seed + 1)
    mix_at(y, knock, 0.0, 0.9)
    mix_at(y, crackle(0.2, seed + 2, 700.0, lo=500.0, hi=2600.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.01, 0.5)
    return y


# =====================================================================================
# Lindwurm
# =====================================================================================

def hiss(dur: float, seed: int, amps, center: float = 4200.0) -> np.ndarray:
    """Ein Zischen durch die Zähne: hohes, enges Rauschen, das leicht flackert."""
    return swept(dur, [(0.0, center), (1.0, center * 0.85)], 0.9, amps, seed, flicker=0.25, flicker_rate=(12.0, 20.0))


def worm_ambient(seed: int) -> np.ndarray:
    """Ein langes Zischen, darunter ein rasselndes Grollen aus der Kehle."""
    r = rng(seed)
    dur = r.uniform(1.3, 1.7)
    n = frames_len(dur)
    y = np.zeros(n + int(0.5 * SR))
    mix_at(y, hiss(dur, seed, [(0.0, 0.0), (0.15, 1.0), (0.7, 0.8), (1.0, 0.0)], r.uniform(3600.0, 4600.0)), 0.0, 0.55)
    f = curve(n, [(0.0, 70.0), (0.4, 82.0), (1.0, 64.0)]) * r.uniform(0.92, 1.08)
    amp = curve(n, [(0.0, 0.0), (0.2, 1.0), (0.8, 0.7), (1.0, 0.0)])
    growl = pulse_voice(f, amp, seed + 1, "o", size=0.6, jitter=0.12, shimmer=0.3, sub=0.5, breath=0.4, bright=1800.0)
    mix_at(y, saturate(growl, 1.8), 0.05, 0.75)
    return y


def worm_bite(seed: int) -> np.ndarray:
    """Er schnellt vor und schnappt: ein scharfes Zischen, harte Zähne, ein kurzes Knurren."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, hiss(0.16, seed, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.3)], 3800.0), 0.0, 0.45)
    teeth = [(r.uniform(1400.0, 1700.0), 1.0), (r.uniform(2600.0, 3000.0), 0.7), (r.uniform(4000.0, 4600.0), 0.4)]
    mix_at(y, clack(teeth, 0.028, seed + 1, q=15.0), 0.14, 1.0)
    dur = 0.36
    n = frames_len(dur)
    f = curve(n, [(0.0, 115.0), (0.3, 128.0), (1.0, 88.0)])
    amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (1.0, 0.0)])
    growl = pulse_voice(f, amp, seed + 2, "a", size=0.7, jitter=0.1, shimmer=0.25, sub=0.35, breath=0.5, bright=3000.0)
    mix_at(y, filt(saturate(growl, 1.8), "high", 120.0, SR, 2), 0.12, 0.45)
    return y


def worm_hurt(seed: int) -> np.ndarray:
    """Ein rauer, zischender Aufschrei."""
    r = rng(seed)
    dur = r.uniform(0.45, 0.6)
    n = frames_len(dur)
    top = r.uniform(200.0, 240.0)
    f = curve(n, [(0.0, top * 0.75), (0.15, top), (1.0, top * 0.6)])
    amp = curve(n, [(0.0, 0.0), (0.05, 1.0), (0.4, 0.7), (1.0, 0.0)])
    voice = morph_voice(f, amp, seed, [(0.0, "a"), (1.0, "e")], 0.75, jitter=0.12, shimmer=0.3, sub=0.3, breath=0.7, bright=4200.0)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, saturate(voice, 2.2), 0.0, 0.9)
    mix_at(y, hiss(dur, seed + 1, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], 3400.0), 0.0, 0.4)
    return filt(y, "low", 7000.0, SR, 2)


def worm_death(seed: int) -> np.ndarray:
    """Ein langes Grollen, das in ein ersterbendes Zischen übergeht; der lange Leib schlägt auf."""
    r = rng(seed)
    dur = r.uniform(1.7, 2.0)
    n = frames_len(dur)
    f = curve(n, [(0.0, 150.0), (0.2, 170.0), (0.6, 110.0), (1.0, 60.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.6, 0.6), (1.0, 0.0)])
    voice = morph_voice(f, amp, seed, [(0.0, "a"), (0.5, "o"), (1.0, "u")], 0.68, jitter=0.1, shimmer=0.26, sub=0.4,
                        breath=0.6, bright=3000.0)
    y = np.zeros(n + int(1.2 * SR))
    mix_at(y, saturate(voice, 1.8), 0.0, 1.0)
    mix_at(y, hiss(dur * 0.9, seed + 1, [(0.0, 0.0), (0.4, 0.4), (0.8, 1.0), (1.0, 0.0)], 3600.0), dur * 0.3, 0.45)
    for k in range(3):
        mix_at(y, thud(0.4, 70.0 - 6 * k, 40.0, seed + 2 + k, noise_hi=300.0, grit=0.6), dur * 0.8 + 0.13 * k, 0.6 - 0.12 * k)
    return y


def worm_slither(seed: int) -> np.ndarray:
    """Schuppen schaben über den Boden: ein raues, wellenförmig an- und abschwellendes Schleifen, dazu etwas Kies."""
    r = rng(seed)
    dur = r.uniform(0.75, 0.95)
    n = frames_len(dur)
    t = np.arange(n) / SR
    rate = r.uniform(6.0, 9.0)
    ripple = 0.55 + 0.45 * np.abs(np.sin(np.pi * rate * t + r.uniform(0, 3)))
    scrape = swept(dur, [(0.0, 950.0), (0.5, 1250.0), (1.0, 850.0)], 1.3, [(0.0, 0.0), (0.2, 1.0), (0.8, 0.9), (1.0, 0.0)], seed,
                   flicker=0.5, flicker_rate=(30.0, 50.0))
    y = np.zeros(n + int(0.2 * SR))
    mix_at(y, filt(fit(scrape, n) * ripple, "low", 3800.0, SR, 4), 0.0, 0.8)
    mix_at(y, swept(dur, [(0.0, 380.0), (1.0, 300.0)], 1.6, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)], seed + 1), 0.0, 0.45)
    mix_at(y, crackle(dur, seed + 2, 220.0, lo=600.0, hi=3000.0, env=[(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    return y


# =====================================================================================
# Hilfen für Tiere
# =====================================================================================

def wing_flutter(dur: float, seed: int, rate: float = 11.0, center: float = 1100.0) -> np.ndarray:
    """Hastiges Flattern: Flügelschläge als an- und abschwellendes, flackerndes Rauschen."""
    r = rng(seed)
    n = frames_len(dur)
    t = np.arange(n) / SR
    beat = 0.25 + 0.75 * np.abs(np.sin(np.pi * rate * t + r.uniform(0.0, 3.0))) ** 3
    w = swept(dur, [(0.0, center * 0.8), (0.5, center), (1.0, center * 0.7)], 1.3,
              [(0.0, 0.0), (0.15, 1.0), (0.8, 0.8), (1.0, 0.0)], seed, flicker=0.3)
    return fit(w, n) * beat


def hoof(seed: int, body: float, click: float, size: float = 1.0) -> np.ndarray:
    """Ein Huf setzt auf: ein Pochen (body Hz), ein harter Klick des Horns (click Hz), etwas Erde oder Laub."""
    r = rng(seed)
    y = np.zeros(int(0.45 * SR))
    mix_at(y, thud(0.12 + 0.2 * size, body * r.uniform(0.92, 1.08), body * 0.6, seed, noise_hi=500.0, grit=0.5), 0.0, 0.55)
    horn = [(click * r.uniform(0.9, 1.1), 1.0), (click * r.uniform(2.1, 2.4), 0.45)]
    mix_at(y, clack(horn, 0.01 + 0.008 * size, seed + 1, q=6.0), 0.0, 0.5)
    mix_at(y, crackle(0.1 + 0.08 * size, seed + 2, 450.0, lo=1200.0, hi=6000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.005, 0.35)
    return y


# =====================================================================================
# Hirsch
# =====================================================================================

def deer_call(seed: int, f0: float, d: float) -> np.ndarray:
    """
    Der Ruf einer Hirschkuh (seit 4.0.1): ein nasales, leicht bebendes Blöken „mä-e“ aus einer echten Stimme (natur.stimme:
    Glottis-Pulse, Atem, Nase, Formanten ä → e → ə). Tiefer als bis 4.0.0 (um 240 statt 400 Hz) – höher hält es die Hörprobe
    für eine Krähe, so für ein Blöken („Bleat“, „Sheep“).
    """
    return natur.stimme(d, seed, f0=[(0, f0 * 0.9), (0.06, f0 * 1.08), (d * 0.6, f0), (d, f0 * 0.8)],
                        vokale=[(0, "ä"), (d * 0.5, "e"), (d, "ə")], groesse=1.2, nase=0.55, hauch=0.15, jitter=0.015, shimmer=0.09,
                        rau=0.25, neigung=0.3, lautstaerke=[(0, 0), (0.03, 1), (d * 0.6, 0.75), (d, 0)], vibrato=0.02, vibrato_hz=7,
                        sr=SR)


def deer_ambient(seed: int) -> np.ndarray:
    """Meist ein, zwei Rufe (seit 4.0.1 aus deer_call); manchmal schnaubt der Hirsch nur kurz durch die Nüstern."""
    r = rng(seed)
    y = np.zeros(int(1.9 * SR))
    if r.random() < 0.82:
        t = 0.0
        for i in range(1 if r.random() < 0.55 else 2):
            d = r.uniform(0.5, 0.65)
            mix_at(y, deer_call(seed * 3 + i, r.uniform(225.0, 250.0), d), t, 1.0 - 0.25 * i)
            t += d + r.uniform(0.2, 0.34)
    else:
        mix_at(y, snort(0.3, seed, 1.0), 0.0, 1.0)
        if r.random() < 0.5:
            mix_at(y, snort(0.22, seed + 1, 0.8), r.uniform(0.38, 0.5), 0.7)
    return y


def deer_bleat(seed: int, f0: float, dur: float, harsh: float = 0.0, fall: float = 0.82) -> np.ndarray:
    """Ein nasales Fiepen, wie es Hirschkühe und Kälber rufen: hoch, kurz, mit viel Luft; bei Schmerz rau und gepresst."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.9), (0.2, f0 * 1.08), (0.65, f0), (1.0, f0 * fall)])
    amp = curve(n, [(0.0, 0.0), (0.1, 1.0), (0.6, 0.8), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "e"), (0.45, "a"), (1.0, "e")], 1.2, jitter=0.03 + 0.05 * harsh,
                    shimmer=0.08 + 0.12 * harsh, sub=0.1 + 0.2 * harsh, breath=0.5, bright=5200.0)
    return saturate(v, 1.2 + 1.3 * harsh)


def deer_hurt(seed: int) -> np.ndarray:
    """
    Ein gepresster, hoher Klagelaut. (Bleibt wie bis 4.0.0: Ein Schmerzlaut aus der Stimme des neuen Rufs klang in der Hörprobe
    von 4.0.1 nicht natürlicher.)
    """
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, deer_bleat(seed, r.uniform(520.0, 600.0), r.uniform(0.24, 0.32), harsh=0.7, fall=0.75), 0.0, 1.0)
    return y


def deer_death(seed: int) -> np.ndarray:
    """Ein langer, sinkender, zuletzt knarrender Klagelaut und ein letzter Atemzug (seit 4.0.1); dann sinkt der Körper ins Laub."""
    r = rng(seed)
    dur = r.uniform(0.9, 1.0)
    f0 = r.uniform(228.0, 245.0)
    v = natur.stimme(dur, seed, f0=[(0, f0 * 0.95), (0.08, f0 * 1.08), (dur * 0.5, f0 * 0.9), (dur, f0 * 0.62)],
                     vokale=[(0, "ä"), (dur * 0.4, "e"), (dur, "ə")], groesse=1.2, nase=0.55, hauch=0.3, jitter=0.025, shimmer=0.12, rau=0.3,
                     neigung=0.35, lautstaerke=[(0, 0), (0.03, 1), (dur * 0.45, 0.75), (dur, 0)], vibrato=0.025, vibrato_hz=6, knarren=0.35,
                     sr=SR)
    v = natur.folge([v, 0.08, 0.3 * natur.atem(0.5, seed + 5, groesse=1.2, sr=SR)], SR)
    dur = len(v) / SR - 0.1
    y = np.zeros(int((dur + 0.9) * SR))
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, thud(0.35, 130.0, 75.0, seed + 1, noise_hi=500.0, grit=0.7), dur + 0.08, 0.5)
    mix_at(y, crackle(0.35, seed + 2, 500.0, lo=1500.0, hi=6000.0, env=[(0.0, 1.0), (1.0, 0.0)]), dur + 0.09, 0.3)
    return y


def deer_step(seed: int) -> np.ndarray:
    """Ein leichter Huf auf Waldboden."""
    r = rng(seed)
    return hoof(seed, r.uniform(150.0, 190.0), r.uniform(850.0, 1050.0), size=0.0)


# =====================================================================================
# Urelch
# =====================================================================================

def elk_grunt(seed: int, f0: float, dur: float, size: float = 0.72, rough: float = 0.2) -> np.ndarray:
    """Ein kurzes, kehliges Grunzen aus einer großen Brust."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.9), (0.25, f0), (1.0, f0 * 0.8)])
    amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (0.55, 0.7), (1.0, 0.0)])
    v = pulse_voice(f, amp, seed, "o", size=size, jitter=0.08, shimmer=rough, sub=0.3, breath=0.55, bright=2400.0)
    return saturate(v, 1.6)


def elk_ambient(seed: int) -> np.ndarray:
    """Zwei, drei tiefe Grunzer, dazwischen hörbares Atmen."""
    r = rng(seed)
    y = np.zeros(int(1.9 * SR))
    t = 0.0
    for i in range(int(r.integers(2, 4))):
        d = r.uniform(0.15, 0.24)
        mix_at(y, elk_grunt(seed + i, r.uniform(76.0, 94.0), d), t, 1.0 - 0.15 * i)
        mix_at(y, gust(0.25, [(0.0, 700.0), (1.0, 500.0)], 1.4, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)], seed + 20 + i), t + d, 0.15)
        t += d + r.uniform(0.25, 0.42)
    return y


def elk_bugle(seed: int) -> np.ndarray:
    """
    Der Brunftruf des Bullen: ein Grollen schwingt sich zu einem langen, hellen Pfeifen auf, rau unterlegt, das weit über das
    Land hallt; danach ein paar kehlige Grunzer. So lang wie die Rufbewegung (Kopf hoch nach 0,4 s, wieder unten nach 2,8 s).
    """
    r = rng(seed)
    y = np.zeros(int(3.8 * SR))
    # Anlauf: ein Grollen, das steigt
    d1 = r.uniform(0.38, 0.46)
    n1 = frames_len(d1)
    f1 = curve(n1, [(0.0, 110.0), (0.6, 170.0), (1.0, 300.0)])
    a1 = curve(n1, [(0.0, 0.0), (0.3, 0.7), (1.0, 1.0)])
    growl = pulse_voice(f1, a1, seed, "o", size=0.8, jitter=0.07, shimmer=0.2, sub=0.3, breath=0.5, bright=3000.0)
    mix_at(y, saturate(growl, 1.8), 0.0, 0.6)
    # der Pfiff, darunter eine Oktave tiefer die raue Stimme
    d2 = r.uniform(1.4, 1.65)
    n2 = frames_len(d2)
    top = r.uniform(640.0, 760.0)
    f2 = curve(n2, [(0.0, 300.0), (0.1, top), (0.55, top * r.uniform(1.02, 1.06)), (0.85, top * 0.96), (1.0, top * 0.55)])
    a2 = curve(n2, [(0.0, 0.0), (0.08, 1.0), (0.8, 0.9), (1.0, 0.0)])
    whistle = tone_voice(f2, a2, seed + 1, harmonics=((1, 1.0), (2, 0.45), (3, 0.18), (4, 0.07)), vib_depth=0.009, vib_rate=6.0,
                         breath=0.2)
    rasp = morph_voice(f2 * 0.5, a2 * 0.8, seed + 2, [(0.0, "o"), (0.3, "a"), (1.0, "a")], 0.85, jitter=0.05, shimmer=0.16,
                       sub=0.25, breath=0.45, bright=4200.0)
    mix_at(y, whistle, d1 - 0.04, 1.0)
    mix_at(y, saturate(rasp, 2.0), d1 - 0.04, 0.32)
    # Grunzer zum Schluss
    t = d1 + d2 + 0.08
    for i in range(int(r.integers(2, 5))):
        d = r.uniform(0.09, 0.13)
        mix_at(y, elk_grunt(seed + 10 + i, r.uniform(100.0, 125.0), d, size=0.8), t, 0.55)
        t += d + r.uniform(0.09, 0.15)
    return y


def elk_angry(seed: int) -> np.ndarray:
    """Ein scharfes Schnauben, dann ein tiefes, drohendes Gebrüll."""
    r = rng(seed)
    y = np.zeros(int(1.3 * SR))
    mix_at(y, snort(0.35, seed, 1.0), 0.0, 0.8)
    dur = r.uniform(0.55, 0.7)
    n = frames_len(dur)
    f = curve(n, [(0.0, 90.0), (0.3, 125.0), (1.0, 80.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.1, 1.0), (0.7, 0.8), (1.0, 0.0)])
    v = morph_voice(f, amp, seed + 1, [(0.0, "o"), (0.5, "a"), (1.0, "o")], 0.72, jitter=0.1, shimmer=0.28, sub=0.4, breath=0.6,
                    bright=2600.0)
    mix_at(y, saturate(v, 2.4), 0.3, 1.0)
    return y


def elk_hurt(seed: int) -> np.ndarray:
    """Ein kurzes, raues Brüllen."""
    r = rng(seed)
    dur = r.uniform(0.4, 0.5)
    n = frames_len(dur)
    top = r.uniform(190.0, 220.0)
    f = curve(n, [(0.0, top * 0.8), (0.2, top), (1.0, top * 0.62)])
    amp = curve(n, [(0.0, 0.0), (0.06, 1.0), (0.5, 0.75), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (1.0, "o")], 0.75, jitter=0.1, shimmer=0.25, sub=0.35, breath=0.5, bright=3000.0)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, saturate(v, 2.2), 0.0, 1.0)
    return y


def elk_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Brüllen; die Hufe schlagen, der schwere Leib stürzt."""
    r = rng(seed)
    dur = r.uniform(1.5, 1.7)
    n = frames_len(dur)
    f = curve(n, [(0.0, 170.0), (0.15, 190.0), (0.6, 120.0), (1.0, 66.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.06, 1.0), (0.55, 0.75), (0.85, 0.35), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (0.5, "o"), (1.0, "u")], 0.72, jitter=0.1, shimmer=0.25, sub=0.4, breath=0.6,
                    bright=2600.0)
    y = np.zeros(n + int(1.4 * SR))
    mix_at(y, saturate(v, 2.0), 0.0, 1.0)
    for k in range(3):
        mix_at(y, hoof(seed + 3 + k, 110.0, 700.0, size=0.6), dur * 0.55 + 0.17 * k, 0.45)
    fall = dur * 0.92
    mix_at(y, thud(0.8, 55.0, 32.0, seed + 9, noise_hi=320.0, grit=0.8), fall, 1.0)
    mix_at(y, crackle(0.6, seed + 10, 500.0, lo=700.0, hi=4000.0, env=[(0.0, 1.0), (1.0, 0.0)]), fall + 0.01, 0.4)
    return y


def elk_eat(seed: int) -> np.ndarray:
    """Er rupft Gras und kaut: ein Reißen, dann rhythmisches, dumpfes Mahlen."""
    r = rng(seed)
    y = np.zeros(int(1.3 * SR))
    mix_at(y, swept(0.18, [(0.0, 2500.0), (1.0, 3800.0)], 1.2, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], seed, flicker=0.5,
                    flicker_rate=(40.0, 60.0)), 0.0, 0.35)
    mix_at(y, crackle(0.18, seed + 1, 900.0, lo=1500.0, hi=6000.0, env=[(0.0, 0.5), (0.5, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    t = 0.3
    for i in range(int(r.integers(3, 5))):
        chew = crackle(0.12, seed + 2 + i, 600.0, lo=500.0, hi=2500.0, env=[(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)])
        mix_at(y, filt(chew, "low", 3000.0, SR, 2), t, 0.5)
        mix_at(y, thud(0.08, 160.0, 120.0, seed + 10 + i, noise_hi=500.0, grit=0.6), t, 0.25)
        t += r.uniform(0.17, 0.22)
    return y


def elk_impact(seed: int) -> np.ndarray:
    """Die Schaufeln krachen gegen etwas: zwei harte, hölzerne Schläge kurz nacheinander, dazu ein dumpfer Stoß."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    antler = [(r.uniform(380.0, 450.0), 1.0), (r.uniform(950.0, 1150.0), 0.6), (r.uniform(1900.0, 2300.0), 0.35),
              (r.uniform(3200.0, 3600.0), 0.15)]
    mix_at(y, clack(antler, 0.06, seed, q=8.0), 0.0, 1.0)
    mix_at(y, clack([(f * r.uniform(1.05, 1.15), g) for f, g in antler], 0.04, seed + 1, q=8.0), r.uniform(0.03, 0.05), 0.6)
    mix_at(y, thud(0.4, 85.0, 50.0, seed + 2, noise_hi=350.0, grit=0.7), 0.0, 0.8)
    mix_at(y, crackle(0.3, seed + 3, 500.0, lo=800.0, hi=4000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.01, 0.35)
    return y


def elk_step(seed: int) -> np.ndarray:
    """Ein schwerer Huf."""
    r = rng(seed)
    return hoof(seed, r.uniform(80.0, 95.0), r.uniform(600.0, 750.0), size=1.0)


# =====================================================================================
# Gans und Flamingo
# =====================================================================================

def goose_honk(seed: int, f0: float, dur: float, harsh: float = 0.0) -> np.ndarray:
    """Ein Gänseruf: hart einsetzend, nasal und voll Obertöne, am Ende kurz absinkend („a-honk“)."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.78), (0.12, f0 * 1.04), (0.7, f0), (1.0, f0 * 0.86)])
    amp = curve(n, [(0.0, 0.0), (0.06, 1.0), (0.65, 0.85), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (0.4, "e"), (1.0, "e")], 1.35, jitter=0.02 + 0.04 * harsh,
                    shimmer=0.06 + 0.1 * harsh, sub=0.12 + 0.2 * harsh, breath=0.12, bright=6500.0)
    nasal = filt(v, "band", [1600.0, 3200.0], SR, 2)
    return saturate(v + 1.4 * nasal, 2.4 + harsh)


def goose_ambient(seed: int) -> np.ndarray:
    """Ein bis drei Rufe hintereinander."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    t = 0.0
    base = r.uniform(320.0, 370.0)
    for i in range(int(r.integers(1, 4))):
        d = r.uniform(0.16, 0.24)
        mix_at(y, goose_honk(seed + i, base * r.uniform(0.96, 1.1), d), t, 1.0 - 0.1 * i)
        t += d + r.uniform(0.07, 0.14)
    return y


def goose_hiss(seed: int) -> np.ndarray:
    """Die Gans faucht mit offenem Schnabel: ein langes, flackerndes Zischen, darunter ein Rasseln aus der Kehle."""
    r = rng(seed)
    dur = r.uniform(0.8, 1.1)
    n = frames_len(dur)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, swept(dur, [(0.0, 3200.0), (0.5, 4200.0), (1.0, 3600.0)], 1.3, [(0.0, 0.0), (0.12, 1.0), (0.75, 0.8), (1.0, 0.0)],
                    seed, flicker=0.35, flicker_rate=(8.0, 14.0)), 0.0, 1.0)
    f = np.full(n, r.uniform(55.0, 70.0))
    amp = curve(n, [(0.0, 0.0), (0.2, 1.0), (0.8, 0.8), (1.0, 0.0)])
    mix_at(y, pulse_voice(f, amp, seed + 1, "e", size=1.3, jitter=0.15, shimmer=0.4, breath=1.0, bright=5000.0), 0.0, 0.35)
    return filt(y, "low", 8000.0, SR, 2)


def goose_hurt(seed: int) -> np.ndarray:
    """Ein schriller, rauer Schrei, manchmal ein zweiter hinterher."""
    r = rng(seed)
    y = np.zeros(int(0.8 * SR))
    d = r.uniform(0.17, 0.22)
    mix_at(y, goose_honk(seed, r.uniform(480.0, 540.0), d, harsh=0.9), 0.0, 1.0)
    if r.random() < 0.5:
        mix_at(y, goose_honk(seed + 1, r.uniform(440.0, 500.0), d * 0.8, harsh=0.9), d + 0.05, 0.7)
    return y


def goose_death(seed: int) -> np.ndarray:
    """Drei sinkende Schreie, die Flügel schlagen ein letztes Mal."""
    r = rng(seed)
    y = np.zeros(int(1.8 * SR))
    t = 0.0
    for i, (f0, d) in enumerate([(520.0, 0.2), (430.0, 0.22), (340.0, 0.32)]):
        mix_at(y, goose_honk(seed + i, f0 * r.uniform(0.95, 1.05), d, harsh=0.7 - 0.2 * i), t, 1.0 - 0.15 * i)
        t += d + r.uniform(0.08, 0.14)
    mix_at(y, wing_flutter(0.9, seed + 9, rate=r.uniform(9.0, 12.0)), 0.15, 0.4)
    return y


def flamingo_hurt(seed: int) -> np.ndarray:
    """Ein erschrockenes, nasales „gäg-gäg“ (dieselbe Stimme wie sein Schnattern)."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    base = r.uniform(380.0, 430.0)
    mix_at(y, saturate(_honk(seed, base, r.uniform(0.13, 0.17), [(0, 1.0), (0.3, 1.18), (1, 0.85)]), 2.0), 0.0, 1.0)
    mix_at(y, saturate(_honk(seed + 1, base * 1.05, 0.09, [(0, 1.0), (0.5, 1.1), (1, 0.9)]), 2.0), r.uniform(0.2, 0.26), 0.7)
    return y


def flamingo_death(seed: int) -> np.ndarray:
    """Drei sinkende Rufe, ein Flattern, dann fällt er ins flache Wasser."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    base = r.uniform(360.0, 400.0)
    t = 0.0
    for i, d in enumerate([0.16, 0.2, 0.3]):
        mix_at(y, saturate(_honk(seed + i, base * (1.1 - 0.15 * i), d, [(0, 1.0), (0.3, 1.1), (1, 0.75)]), 1.8), t, 1.0 - 0.2 * i)
        t += d + r.uniform(0.08, 0.12)
    mix_at(y, wing_flutter(0.7, seed + 9, rate=r.uniform(8.0, 10.0), center=900.0), 0.1, 0.35)
    mix_at(y, swept(0.25, [(0, 900), (0.4, 2400), (1, 1500)], 1.4, [(0, 0), (0.1, 1), (0.4, 0.5), (1, 0)], seed + 10, flicker=0.6,
                    flicker_rate=(30.0, 60.0)), t + 0.05, 0.4)
    return y


# =====================================================================================
# Moorschnapper
# =====================================================================================

def snapper_croak(seed: int, f0: float, dur: float, rough: float = 0.45) -> np.ndarray:
    """Ein kehliges Knarren: sehr langsame, unregelmäßige Pulse wie ein knarrendes Brett, durch einen engen Rachen."""
    n = frames_len(dur)
    f = f0 * curve(n, [(0.0, 0.9), (0.4, 1.05), (1.0, 0.85)])
    amp = curve(n, [(0.0, 0.0), (0.2, 1.0), (0.7, 0.7), (1.0, 0.0)])
    return pulse_voice(f, amp, seed, "u", size=0.8, jitter=0.2, shimmer=rough, sub=0.4, breath=0.6, bright=1800.0)


def snapper_ambient(seed: int) -> np.ndarray:
    """Ein Ausatmen, ein kehliges Knarren, manchmal blubbert es um ihn im Wasser."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    if r.random() < 0.5:
        mix_at(y, bubbles(0.8, seed, 14.0, 140.0, 520.0, cycles=(6.0, 12.0)), 0.0, 0.5)
    mix_at(y, swept(0.4, [(0.0, 1400.0), (1.0, 1100.0)], 1.4, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)], seed + 2), 0.0, 0.25)
    mix_at(y, snapper_croak(seed + 1, r.uniform(48.0, 58.0), r.uniform(0.5, 0.7)), r.uniform(0.1, 0.4), 0.9)
    return y


def snapper_hiss(seed: int) -> np.ndarray:
    """Weit aufgerissenes Maul: ein scharfes Fauchen, darunter rasselt die Kehle."""
    r = rng(seed)
    dur = r.uniform(0.6, 0.85)
    n = frames_len(dur)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, swept(dur, [(0.0, 2400.0), (0.3, 3200.0), (1.0, 2600.0)], 1.6, [(0.0, 0.0), (0.08, 1.0), (0.7, 0.75), (1.0, 0.0)],
                    seed, flicker=0.3), 0.0, 1.0)
    f = np.full(n, r.uniform(38.0, 46.0))
    amp = curve(n, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)])
    mix_at(y, pulse_voice(f, amp, seed + 1, "a", size=0.9, jitter=0.25, shimmer=0.5, breath=1.0, bright=3500.0), 0.0, 0.45)
    return filt(y, "low", 8000.0, SR, 2)


def snapper_snap(seed: int) -> np.ndarray:
    """Der Hornschnabel schlägt zu: ein Luftzug, dann ein harter, trockener Knall."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, swept(0.08, [(0.0, 1500.0), (1.0, 2600.0)], 1.0, [(0.0, 0.0), (1.0, 1.0)], seed), 0.0, 0.25)
    beak = [(r.uniform(1000.0, 1250.0), 1.0), (r.uniform(2200.0, 2600.0), 0.7), (r.uniform(3700.0, 4300.0), 0.4)]
    mix_at(y, clack(beak, 0.022, seed + 1, q=10.0), 0.07, 1.0)
    mix_at(y, thud(0.12, 160.0, 110.0, seed + 2, noise_hi=700.0, grit=0.4), 0.07, 0.35)
    return y


def snapper_hurt(seed: int) -> np.ndarray:
    """Ein kurzes Fauchen mit einem höheren, gepressten Knarren."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, swept(0.25, [(0.0, 2600.0), (1.0, 2200.0)], 1.5, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], seed, flicker=0.3), 0.0, 0.6)
    mix_at(y, saturate(snapper_croak(seed + 1, r.uniform(70.0, 85.0), r.uniform(0.25, 0.32), rough=0.55), 1.8), 0.02, 1.0)
    return y


def snapper_death(seed: int) -> np.ndarray:
    """Ein langes, ersterbendes Ausatmen und Knarren; der Panzer schlägt schwer auf, Blasen steigen."""
    r = rng(seed)
    y = np.zeros(int(2.4 * SR))
    mix_at(y, swept(1.2, [(0.0, 2400.0), (1.0, 1500.0)], 1.6, [(0.0, 0.0), (0.08, 1.0), (1.0, 0.0)], seed, flicker=0.25), 0.0, 0.6)
    mix_at(y, snapper_croak(seed + 1, r.uniform(60.0, 70.0), 0.9, rough=0.5), 0.05, 0.9)
    shell = [(r.uniform(330.0, 380.0), 1.0), (r.uniform(780.0, 880.0), 0.5)]
    mix_at(y, clack(shell, 0.05, seed + 2, q=4.0), 1.05, 0.6)
    mix_at(y, thud(0.5, 75.0, 45.0, seed + 3, noise_hi=350.0, grit=0.7), 1.05, 0.8)
    mix_at(y, bubbles(0.9, seed + 4, 16.0, 150.0, 600.0, cycles=(6.0, 12.0)), 1.1, 0.35)
    return y


def snapper_step(seed: int) -> np.ndarray:
    """Ein schwerer Fuß im Schlamm, der Panzer schabt."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, squelch(0.25, seed, hi=1100.0, lo=280.0), 0.0, 0.6)
    mix_at(y, thud(0.2, r.uniform(100.0, 120.0), 70.0, seed + 1, noise_hi=400.0, grit=0.5), 0.0, 0.5)
    mix_at(y, swept(0.25, [(0.0, 700.0), (1.0, 900.0)], 1.0, [(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)], seed + 2), 0.05, 0.25)
    return y


# =====================================================================================
# Kommandostab
# =====================================================================================

def horn(f: np.ndarray, amp: np.ndarray, seed: int) -> np.ndarray:
    """Ein Kriegshorn: ein obertonreicher Ton durch ein enges Rohr; je kräftiger geblasen, desto heller."""
    r = rng(seed)
    n = len(f)
    t = np.arange(n) / SR
    fv = f * (1.0 + 0.004 * np.sin(2 * np.pi * 4.8 * t + r.uniform(0.0, 6.0)))
    raw = saw(fv, amp, SR, partials=30, rolloff=1.1)
    body = formant_filter(raw, SR, [(520.0, 140.0, 1.0), (1150.0, 220.0, 0.55), (2500.0, 400.0, 0.2)])
    dark = filt(body, "low", 1100.0, SR, 2)
    bright = filt(body, "low", 3600.0, SR, 2)
    a = amp / (np.max(amp) + 1e-12)
    y = dark * (1.0 - a) + bright * a
    y = y + 0.06 * norm(filt(r.standard_normal(n), "band", [800, 3000], SR, 2), float(np.max(np.abs(y)))) * a
    return saturate(norm(y, float(np.max(amp))), 1.4)


def baton_command(seed: int) -> np.ndarray:
    """Ein kurzes Hornsignal: ein Anstoß auf dem Grundton, dann die Quarte, gehalten."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    base = float(r.choice([196.0, 207.7, 220.0]))
    t = 0.0
    for i, (ratio, d) in enumerate([(1.0, 0.16), (4.0 / 3.0, 0.42)]):
        n = frames_len(d)
        f = base * ratio * curve(n, [(0.0, 0.96), (0.12, 1.0), (1.0, 1.0)])
        amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (0.75, 0.85), (1.0, 0.0)])
        mix_at(y, horn(f, amp, seed + i), t, 0.85 if i == 0 else 1.0)
        t += d + 0.04
    return y


# =====================================================================================
# Meer: Hai, Anglerfisch, Mantarochen, Riesenkrabbe, Leuchtqualle
# =====================================================================================

def water_churn(dur: float, seed: int, center: float = 900.0, amps=None) -> np.ndarray:
    """Aufgewühltes Wasser: flackerndes Rauschen im mittleren Band."""
    return swept(dur, [(0.0, center * 0.7), (0.4, center * 1.4), (1.0, center)], 1.6, amps or [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)],
                 seed, flicker=0.5, flicker_rate=(18.0, 30.0))


def shark_bite(seed: int) -> np.ndarray:
    """Der Hai schießt heran und beißt: Wasser rauscht, die Kiefer schlagen schwer zu, es knirscht, Blasen steigen."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, swept(0.18, [(0.0, 300.0), (1.0, 900.0)], 1.6, [(0.0, 0.0), (1.0, 1.0)], seed), 0.0, 0.35)
    teeth = [(r.uniform(900.0, 1100.0), 1.0), (r.uniform(1800.0, 2200.0), 0.6), (r.uniform(3000.0, 3400.0), 0.3)]
    mix_at(y, clack(teeth, 0.03, seed + 1, q=6.0), 0.16, 0.8)
    mix_at(y, thud(0.35, 120.0, 60.0, seed + 2, noise_hi=500.0, grit=0.6), 0.16, 0.9)
    mix_at(y, crackle(0.25, seed + 3, 700.0, lo=600.0, hi=3000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.17, 0.4)
    mix_at(y, bubbles(0.5, seed + 4, 40.0, 200.0, 900.0, cycles=(6.0, 12.0)), 0.2, 0.35)
    return filt(y, "low", 3200.0, SR, 2)


def shark_hurt(seed: int) -> np.ndarray:
    """Er schlägt mit dem Schwanz um sich: zwei, drei Wasserstöße, ein dumpfer Ruck, Blasen."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    for k in range(int(r.integers(2, 4))):
        mix_at(y, water_churn(0.18, seed + k, r.uniform(800.0, 1200.0)), 0.12 * k + r.uniform(0.0, 0.03), 0.8 - 0.15 * k)
    mix_at(y, thud(0.25, 90.0, 55.0, seed + 9, noise_hi=400.0, grit=0.5), 0.0, 0.5)
    mix_at(y, bubbles(0.6, seed + 10, 50.0, 180.0, 800.0, cycles=(6.0, 12.0)), 0.05, 0.45)
    return filt(y, "low", 3500.0, SR, 2)


def shark_death(seed: int) -> np.ndarray:
    """Ein letztes, schwächer werdendes Schlagen, dann steigen nur noch Blasen auf."""
    r = rng(seed)
    y = np.zeros(int(2.6 * SR))
    for k in range(4):
        mix_at(y, water_churn(0.25, seed + k, r.uniform(700.0, 1100.0)), 0.16 * k + r.uniform(0.0, 0.04), 0.9 - 0.15 * k)
    mix_at(y, thud(0.3, 85.0, 50.0, seed + 8, noise_hi=350.0, grit=0.5), 0.0, 0.5)
    mix_at(y, bubbles(1.8, seed + 9, 22.0, 150.0, 700.0, cycles=(6.0, 14.0), env=[(0.0, 1.0), (1.0, 0.0)]), 0.3, 0.5)
    mix_at(y, rumble(1.6, seed + 10, 180.0, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)]), 0.1, 0.35)
    return filt(y, "low", 3000.0, SR, 2)


def angler_bite(seed: int) -> np.ndarray:
    """Das riesige Maul schlägt zu: ein Sog, dann schließen sich die Nadelzähne mit nassem Knacken."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, swept(0.14, [(0.0, 900.0), (1.0, 250.0)], 1.4, [(0.0, 0.0), (0.6, 1.0), (1.0, 0.3)], seed), 0.0, 0.6)
    teeth = [(r.uniform(1700.0, 2100.0), 1.0), (r.uniform(2900.0, 3400.0), 0.6), (r.uniform(4300.0, 4900.0), 0.3)]
    mix_at(y, clack(teeth, 0.02, seed + 1, q=9.0), 0.12, 0.8)
    mix_at(y, squelch(0.3, seed + 2, hi=1200.0, lo=300.0), 0.12, 0.6)
    mix_at(y, thud(0.25, 110.0, 70.0, seed + 3, noise_hi=450.0, grit=0.5), 0.12, 0.6)
    mix_at(y, bubbles(0.5, seed + 4, 30.0, 220.0, 900.0, cycles=(6.0, 12.0)), 0.16, 0.3)
    return filt(y, "low", 3800.0, SR, 2)


def angler_snap(seed: int) -> np.ndarray:
    """Blitzschnelles Zuschnappen: ein kurzes Schlucken und ein hartes Klacken."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, swept(0.06, [(0.0, 1400.0), (1.0, 400.0)], 1.2, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.0)], seed), 0.0, 0.5)
    teeth = [(r.uniform(2000.0, 2400.0), 1.0), (r.uniform(3500.0, 4000.0), 0.5)]
    mix_at(y, clack(teeth, 0.015, seed + 1, q=10.0), 0.05, 1.0)
    mix_at(y, bubbles(0.3, seed + 2, 25.0, 300.0, 1100.0, cycles=(5.0, 10.0)), 0.06, 0.25)
    return filt(y, "low", 4200.0, SR, 2)


def angler_groan(seed: int, dur: float, f0: float, f1: float) -> np.ndarray:
    """Ein tiefes, blubberndes Stöhnen aus dem großen Bauch."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0), (0.3, f0 * 1.08), (1.0, f1)])
    amp = curve(n, [(0.0, 0.0), (0.15, 1.0), (0.7, 0.7), (1.0, 0.0)])
    return pulse_voice(f, amp, seed, "u", size=0.75, jitter=0.12, shimmer=0.3, sub=0.4, breath=0.4, bright=1500.0)


def angler_hurt(seed: int) -> np.ndarray:
    """Ein kurzes Stöhnen im Schwall von Blasen."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, angler_groan(seed, r.uniform(0.35, 0.45), r.uniform(70.0, 85.0), 55.0), 0.0, 1.0)
    mix_at(y, bubbles(0.45, seed + 1, 60.0, 140.0, 600.0, cycles=(6.0, 12.0)), 0.0, 0.6)
    return filt(y, "low", 2600.0, SR, 2)


def angler_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen, ein Schwall Blasen – und der Köder erlischt mit einem letzten, fallenden Klingen."""
    r = rng(seed)
    y = np.zeros(int(2.6 * SR))
    mix_at(y, angler_groan(seed, 1.3, 80.0, 42.0), 0.0, 1.0)
    mix_at(y, bubbles(1.6, seed + 1, 30.0, 120.0, 500.0, cycles=(6.0, 14.0), env=[(0.0, 1.0), (1.0, 0.1)]), 0.1, 0.55)
    n = frames_len(0.9)
    f = curve(n, [(0.0, r.uniform(1900.0, 2400.0)), (1.0, 700.0)])
    lure = tone(f, curve(n, [(0.0, 0.0), (0.03, 1.0), (1.0, 0.0)]) ** 1.5, SR, harmonics=((1, 1.0), (2, 0.15)))
    mix_at(y, lure, 0.9, 0.12)
    return filt(y, "low", 3000.0, SR, 2)


def manta_leap(seed: int) -> np.ndarray:
    """Der Rochen schnellt aus dem Wasser: rauschende Gischt, die abreißt, Tropfen sprühen, ein Schlag der Flossen."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    mix_at(y, swept(0.45, [(0.0, 500.0), (0.6, 1800.0), (1.0, 2600.0)], 1.8, [(0.0, 0.0), (0.4, 1.0), (0.7, 0.8), (1.0, 0.0)], seed,
                    flicker=0.35), 0.0, 1.0)
    mix_at(y, crackle(0.6, seed + 1, 260.0, lo=2000.0, hi=7500.0, env=[(0.0, 0.2), (0.3, 1.0), (1.0, 0.0)]), 0.15, 0.4)
    mix_at(y, gust(0.3, [(0.0, 300.0), (1.0, 700.0)], 1.5, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.0)], seed + 2), r.uniform(0.18, 0.24), 0.35)
    return y


def manta_splash(seed: int) -> np.ndarray:
    """Der schwere Leib klatscht flach aufs Wasser: ein Schlag, ein breiter Schwall, Tropfen und Blasen."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    mix_at(y, thud(0.4, r.uniform(80.0, 95.0), 50.0, seed, noise_hi=500.0, grit=0.8), 0.0, 0.9)
    mix_at(y, swept(0.9, [(0.0, 1500.0), (0.15, 2600.0), (1.0, 900.0)], 2.4, [(0.0, 0.0), (0.03, 1.0), (0.3, 0.5), (1.0, 0.0)],
                    seed + 1, flicker=0.4), 0.0, 1.0)
    mix_at(y, crackle(1.0, seed + 2, 200.0, lo=1800.0, hi=7000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.1, 0.35)
    mix_at(y, bubbles(0.8, seed + 3, 30.0, 200.0, 900.0), 0.2, 0.3)
    return y


def manta_hurt(seed: int) -> np.ndarray:
    """Ein jäher Schlag der großen Flossen unter Wasser: ein dumpfer Wasserstoß, aufsteigende Blasen."""
    y = np.zeros(int(0.9 * SR))
    mix_at(y, gust(0.3, [(0.0, 250.0), (0.5, 520.0), (1.0, 300.0)], 1.6, [(0.0, 0.0), (0.35, 1.0), (1.0, 0.0)], seed), 0.0, 1.0)
    mix_at(y, water_churn(0.3, seed + 1, 800.0), 0.05, 0.5)
    mix_at(y, bubbles(0.5, seed + 2, 40.0, 180.0, 800.0, cycles=(6.0, 12.0)), 0.08, 0.5)
    return filt(y, "low", 3000.0, SR, 2)


def manta_death(seed: int) -> np.ndarray:
    """Drei matter werdende Flossenschläge, dann sinkt er, und Blasen steigen."""
    y = np.zeros(int(2.4 * SR))
    for k in range(3):
        mix_at(y, gust(0.4, [(0.0, 220.0), (0.5, 450.0), (1.0, 260.0)], 1.6, [(0.0, 0.0), (0.35, 1.0), (1.0, 0.0)], seed + k), 0.45 * k,
               0.9 - 0.25 * k)
    mix_at(y, bubbles(1.8, seed + 5, 18.0, 150.0, 700.0, cycles=(6.0, 14.0), env=[(0.0, 1.0), (1.0, 0.0)]), 0.2, 0.5)
    mix_at(y, rumble(1.5, seed + 6, 160.0, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    return filt(y, "low", 2800.0, SR, 2)


def crab_step(seed: int) -> np.ndarray:
    """Spitze Beine tippen nacheinander auf: zwei, drei harte Chitin-Klicks und etwas Sand."""
    r = rng(seed)
    y = np.zeros(int(0.3 * SR))
    for k in range(int(r.integers(2, 4))):
        tip = [(r.uniform(1800.0, 2400.0), 1.0), (r.uniform(3600.0, 4400.0), 0.5)]
        mix_at(y, clack(tip, 0.008, seed + k, q=11.0), 0.03 * k + r.uniform(0.0, 0.012), r.uniform(0.5, 1.0))
    mix_at(y, crackle(0.12, seed + 9, 500.0, lo=1500.0, hi=5000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    return y


def jelly_hurt(seed: int) -> np.ndarray:
    """Die Glocke zuckt zusammen: ein weiches Quatschen und ein kurzes, gläsernes Flackern ihres Leuchtens."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, squelch(0.22, seed, hi=1500.0, lo=500.0, width=0.5), 0.0, 0.8)
    for k in range(int(r.integers(2, 4))):
        mix_at(y, soft_bell(r.uniform(1800.0, 3200.0), 0.5, 0.18, seed + 1 + k), 0.03 + 0.06 * k, 0.14)
    return y


def jelly_death(seed: int) -> np.ndarray:
    """Sie fällt in sich zusammen: langes Quatschen, das Leuchten erlischt in sinkenden Glastönen."""
    r = rng(seed)
    y = np.zeros(int(2.0 * SR))
    mix_at(y, squelch(0.5, seed, hi=1300.0, lo=300.0, width=0.5), 0.0, 0.9)
    f0 = r.uniform(2600.0, 3000.0)
    for k in range(5):
        mix_at(y, soft_bell(f0 * (0.84 ** k), 0.9, 0.3, seed + 1 + k), 0.12 + 0.13 * k, 0.18 - 0.025 * k)
    mix_at(y, bubbles(0.8, seed + 9, 18.0, 300.0, 1000.0, cycles=(5.0, 10.0)), 0.1, 0.2)
    return y


# =====================================================================================
# Leerenschlund
# =====================================================================================

def maw_bite(seed: int) -> np.ndarray:
    """Der Schlund schnappt zu: ein Sog ins Nichts, ein schwerer, nasser Biss, dahinter hallt die Leere."""
    r = rng(seed)
    y = np.zeros(int(1.2 * SR))
    mix_at(y, swept(0.2, [(0.0, 2400.0), (1.0, 500.0)], 1.4, [(0.0, 0.0), (0.7, 1.0), (1.0, 0.2)], seed), 0.0, 0.5)
    jaw = [(r.uniform(420.0, 520.0), 1.0), (r.uniform(1100.0, 1300.0), 0.6), (r.uniform(2300.0, 2700.0), 0.3)]
    mix_at(y, clack(jaw, 0.04, seed + 1, q=7.0), 0.18, 0.9)
    mix_at(y, thud(0.35, 95.0, 50.0, seed + 2, noise_hi=400.0, grit=0.6), 0.18, 0.8)
    mix_at(y, squelch(0.3, seed + 3, hi=900.0, lo=200.0), 0.19, 0.4)
    n = frames_len(0.7)
    hum = tone(np.full(n, r.uniform(55.0, 65.0)), curve(n, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)]), SR,
               harmonics=((1, 1.0), (2, 0.5), (3, 0.25)))
    mix_at(y, ring_mod(hum, r.uniform(28.0, 36.0), 0.5), 0.2, 0.4)
    return y


def maw_hurt(seed: int) -> np.ndarray:
    """Ein gurgelndes, verzerrtes Aufheulen aus dem Schlund."""
    r = rng(seed)
    dur = r.uniform(0.45, 0.6)
    n = frames_len(dur)
    f = curve(n, [(0.0, 90.0), (0.2, 140.0), (1.0, 70.0)]) * r.uniform(0.9, 1.1)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.5, 0.7), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (0.5, "o"), (1.0, "u")], 0.8, jitter=0.12, shimmer=0.3, sub=0.4, breath=0.4,
                    bright=2800.0)
    y = np.zeros(n + int(0.4 * SR))
    mix_at(y, ring_mod(saturate(v, 2.2), r.uniform(30.0, 45.0), 0.45), 0.0, 1.0)
    mix_at(y, bubbles(0.4, seed + 1, 40.0, 200.0, 800.0, cycles=(5.0, 10.0)), 0.05, 0.3)
    return y


def maw_death(seed: int) -> np.ndarray:
    """
    Der Schlund fällt in sich zusammen: ein sinkendes Gurgeln, ein Sog, der jäh abreißt, ein tiefer Schlag – dann ein letztes
    Flirren der Leere.
    """
    r = rng(seed)
    y = np.zeros(int(3.0 * SR))
    dur = 1.2
    n = frames_len(dur)
    f = curve(n, [(0.0, 120.0), (0.3, 130.0), (1.0, 40.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.7, 0.6), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (0.6, "o"), (1.0, "u")], 0.75, jitter=0.12, shimmer=0.3, sub=0.45, breath=0.5,
                    bright=2400.0)
    mix_at(y, ring_mod(saturate(v, 2.0), 33.0, 0.4), 0.0, 1.0)
    mix_at(y, filt(swept(0.6, [(0.0, 300.0), (1.0, 2600.0)], 1.4, [(0.0, 0.0), (0.9, 1.0), (1.0, 0.0)], seed + 1), "low", 5000.0, SR, 2),
           0.8, 0.6)
    mix_at(y, thud(0.8, 60.0, 30.0, seed + 2, noise_hi=250.0, grit=0.6), 1.4, 0.9)
    mix_at(y, sparkle(1.2, seed + 3, 10.0, 900.0, 2400.0, decay=(0.2, 0.5), env=[(0.0, 1.0), (1.0, 0.0)]), 1.45, 0.2)
    return y


# =====================================================================================
# Basilisk (3.4.0)
# =====================================================================================

def rattle(dur: float, seed: int, rate: float, amps, center: float = 2400.0) -> np.ndarray:
    """Ein trockenes Rasseln aus der Kehle: schnelle, raue Stöße (wie Schuppen, die aneinanderschlagen)."""
    n = frames_len(dur)
    r = rng(seed)
    t = np.arange(n) / SR
    wobble = 1.0 + 0.08 * np.sin(2 * np.pi * r.uniform(1.5, 3.0) * t)
    pulses = np.clip((np.sin(2 * np.pi * rate * t * wobble + r.uniform(0.0, 6.0)) - 0.55) / 0.45, 0.0, 1.0) ** 2
    noise = filt(r.standard_normal(n), "band", [center * 0.5, center * 1.7], SR, 2)
    return norm(noise * pulses * curve(n, amps))


def basilisk_ambient(seed: int) -> np.ndarray:
    """Er zischt lang, darunter rasselt es trocken in der Kehle und grollt tief."""
    r = rng(seed)
    dur = r.uniform(1.2, 1.6)
    n = frames_len(dur)
    y = np.zeros(n + int(0.4 * SR))
    mix_at(y, hiss(dur, seed, [(0.0, 0.0), (0.2, 1.0), (0.75, 0.7), (1.0, 0.0)], r.uniform(3800.0, 4800.0)), 0.0, 0.5)
    mix_at(y, rattle(dur * 0.8, seed + 1, r.uniform(22.0, 30.0), [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)]), dur * 0.15, 0.35)
    f = curve(n, [(0.0, 62.0), (0.5, 70.0), (1.0, 55.0)]) * r.uniform(0.93, 1.07)
    amp = curve(n, [(0.0, 0.0), (0.25, 1.0), (0.8, 0.6), (1.0, 0.0)])
    growl = pulse_voice(f, amp, seed + 2, "o", size=0.7, jitter=0.15, shimmer=0.3, sub=0.5, breath=0.5, bright=1500.0)
    mix_at(y, saturate(growl, 1.6), 0.05, 0.6)
    return y


def basilisk_rear(seed: int) -> np.ndarray:
    """Er richtet sich auf: ein anschwellendes Zischen, das Rasseln wird lauter, ein rauer, steigender Schrei aus der Kehle."""
    r = rng(seed)
    dur = 1.1
    n = frames_len(dur)
    y = np.zeros(n + int(0.5 * SR))
    mix_at(y, swept(dur, [(0.0, 2600.0), (1.0, 5200.0)], 0.9, [(0.0, 0.0), (0.7, 1.0), (1.0, 0.2)], seed, flicker=0.3,
                    flicker_rate=(14.0, 22.0)), 0.0, 0.55)
    mix_at(y, rattle(dur, seed + 1, r.uniform(24.0, 28.0), [(0.0, 0.1), (0.8, 1.0), (1.0, 0.0)], 2000.0), 0.0, 0.45)
    f = curve(n, [(0.0, 180.0), (0.6, 330.0), (1.0, 300.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.4, 0.3), (0.85, 1.0), (1.0, 0.0)])
    v = morph_voice(f, amp, seed + 2, [(0.0, "o"), (1.0, "a")], 0.7, jitter=0.15, shimmer=0.35, sub=0.2, breath=0.8, bright=5000.0)
    mix_at(y, saturate(v, 2.4), 0.0, 0.6)
    return filt(y, "low", 9000.0, SR, 2)


def basilisk_gaze(seed: int) -> np.ndarray:
    """Der Blick: ein unheimlicher, gläserner Klang – reine Töne, die schweben und schwingen, ein heller Schimmer, leises Wispern."""
    r = rng(seed)
    dur = 3.0
    n = frames_len(dur)
    t = np.arange(n) / SR
    y = np.zeros(n + int(0.8 * SR))
    base = r.uniform(196.0, 220.0)
    amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (0.8, 0.85), (1.0, 0.0)])
    for k, (ratio, a) in enumerate(((1.0, 1.0), (1.5, 0.6), (2.0, 0.45), (2.997, 0.25))):
        f = np.full(n, base * ratio) * (1.0 + 0.004 * np.sin(2 * np.pi * (0.7 + 0.3 * k) * t))
        mix_at(y, tone(f, amp, SR, harmonics=((1, 1.0), (2, 0.15))) * a, 0.0, 0.35)
    shimmer = curve(n, [(0.0, 0.0), (0.3, 0.6), (1.0, 0.0)])
    f2 = np.full(n, base * 4.02)
    mix_at(y, tone(f2, shimmer, SR) + tone(f2 * 1.006, shimmer, SR), 0.0, 0.18)
    mix_at(y, swept(dur, [(0.0, 6000.0), (1.0, 5000.0)], 0.6, [(0.0, 0.0), (0.2, 0.6), (0.9, 0.4), (1.0, 0.0)], seed + 1, flicker=0.4),
           0.0, 0.15)
    mix_at(y, sparkle(dur, seed + 2, 6.0, 1800.0, 4200.0, env=[(0.0, 0.2), (0.5, 1.0), (1.0, 0.0)]), 0.0, 0.12)
    return y


def basilisk_bite(seed: int) -> np.ndarray:
    """Er schnappt zu: ein scharfes Zischen, harte Zähne, ein kurzes Knurren."""
    r = rng(seed)
    y = np.zeros(int(0.6 * SR))
    mix_at(y, hiss(0.12, seed, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.3)], 4200.0), 0.0, 0.45)
    teeth = [(r.uniform(1700.0, 2000.0), 1.0), (r.uniform(3000.0, 3400.0), 0.7), (r.uniform(4600.0, 5200.0), 0.4)]
    mix_at(y, clack(teeth, 0.025, seed + 1, q=16.0), 0.1, 1.0)
    dur = 0.3
    n = frames_len(dur)
    f = curve(n, [(0.0, 140.0), (0.3, 155.0), (1.0, 100.0)])
    amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (1.0, 0.0)])
    growl = pulse_voice(f, amp, seed + 2, "a", size=0.7, jitter=0.12, shimmer=0.25, sub=0.3, breath=0.6, bright=3400.0)
    mix_at(y, filt(saturate(growl, 1.8), "high", 140.0, SR, 2), 0.09, 0.4)
    return y


def basilisk_hurt(seed: int) -> np.ndarray:
    """Ein rauer, schriller Aufschrei mit Zischen und Rasseln."""
    r = rng(seed)
    dur = r.uniform(0.4, 0.55)
    n = frames_len(dur)
    top = r.uniform(270.0, 320.0)
    f = curve(n, [(0.0, top * 0.75), (0.15, top), (1.0, top * 0.6)])
    amp = curve(n, [(0.0, 0.0), (0.05, 1.0), (0.4, 0.7), (1.0, 0.0)])
    voice = morph_voice(f, amp, seed, [(0.0, "a"), (1.0, "e")], 0.7, jitter=0.14, shimmer=0.32, sub=0.25, breath=0.7, bright=4800.0)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, saturate(voice, 2.3), 0.0, 0.9)
    mix_at(y, hiss(dur, seed + 1, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], 3800.0), 0.0, 0.35)
    mix_at(y, rattle(dur * 0.8, seed + 2, 28.0, [(0.0, 1.0), (1.0, 0.0)]), 0.05, 0.25)
    return filt(y, "low", 8000.0, SR, 2)


def basilisk_death(seed: int) -> np.ndarray:
    """Ein langer, sinkender Schrei, der in ein ersterbendes Zischen und Rasseln übergeht; der schwere Leib schlägt auf."""
    r = rng(seed)
    dur = r.uniform(1.6, 1.9)
    n = frames_len(dur)
    f = curve(n, [(0.0, 230.0), (0.15, 260.0), (0.6, 150.0), (1.0, 70.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.6, 0.6), (1.0, 0.0)])
    voice = morph_voice(f, amp, seed, [(0.0, "a"), (0.5, "o"), (1.0, "u")], 0.7, jitter=0.12, shimmer=0.28, sub=0.35, breath=0.6,
                        bright=3600.0)
    y = np.zeros(n + int(1.2 * SR))
    mix_at(y, saturate(voice, 1.9), 0.0, 1.0)
    mix_at(y, hiss(dur * 0.9, seed + 1, [(0.0, 0.0), (0.4, 0.4), (0.8, 1.0), (1.0, 0.0)], 4000.0), dur * 0.3, 0.4)
    mix_at(y, rattle(dur * 0.7, seed + 2, 20.0, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)]), dur * 0.4, 0.3)
    for k in range(2):
        mix_at(y, thud(0.45, 68.0 - 6 * k, 40.0, seed + 3 + k, noise_hi=320.0, grit=0.6), dur * 0.85 + 0.15 * k, 0.6 - 0.15 * k)
    return y


def basilisk_step(seed: int) -> np.ndarray:
    """Ein schwerer Schritt mit Krallen: dumpf, dazu das Klicken der Krallen auf Stein."""
    r = rng(seed)
    y = np.zeros(int(0.45 * SR))
    mix_at(y, thud(0.3, r.uniform(72.0, 84.0), 46.0, seed, noise_hi=300.0, grit=0.5), 0.0, 0.45)
    for k in range(3):
        claws = [(r.uniform(2400.0, 3000.0), 1.0), (r.uniform(4200.0, 5200.0), 0.4)]
        mix_at(y, clack(claws, 0.012, seed + 1 + k, q=12.0), 0.01 + k * r.uniform(0.012, 0.02), 0.25)
    mix_at(y, crackle(0.15, seed + 5, 500.0, lo=700.0, hi=3000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    return y


def stone_petrify(seed: int) -> np.ndarray:
    """Stein schließt sich um ein Opfer: ein rasches Knirschen und Knacken, das in einem harten Klicken endet."""
    r = rng(seed)
    dur = r.uniform(0.7, 0.85)
    y = np.zeros(int((dur + 0.4) * SR))
    grind = swept(dur, [(0.0, 420.0), (0.7, 900.0), (1.0, 700.0)], 1.3, [(0.0, 0.0), (0.2, 0.8), (0.9, 1.0), (1.0, 0.0)], seed,
                  flicker=0.6, flicker_rate=(22.0, 36.0))
    mix_at(y, grind, 0.0, 0.6)
    mix_at(y, crackle(dur, seed + 1, 700.0, lo=900.0, hi=4200.0, env=[(0.0, 0.3), (0.8, 1.0), (1.0, 0.5)]), 0.0, 0.6)
    for k in range(int(r.integers(4, 7))):
        modes = [(r.uniform(1200.0, 1800.0), 1.0), (r.uniform(2600.0, 3400.0), 0.5)]
        mix_at(y, clack(modes, 0.018, seed + 10 + k, q=8.0), r.uniform(0.05, dur * 0.95), r.uniform(0.25, 0.5))
    mix_at(y, clack([(900.0, 1.0), (2100.0, 0.6), (3900.0, 0.3)], 0.03, seed + 2, q=9.0), dur * 0.95, 0.8)
    return y


def stone_crumble(seed: int) -> np.ndarray:
    """Der Stein springt auf: ein scharfer Knacks, dann rieselnder und polternder Schutt."""
    r = rng(seed)
    y = np.zeros(int(1.2 * SR))
    mix_at(y, clack([(r.uniform(700.0, 900.0), 1.0), (r.uniform(1800.0, 2200.0), 0.7), (r.uniform(3600.0, 4200.0), 0.4)], 0.04, seed,
                    q=6.0), 0.0, 1.0)
    mix_at(y, swept(0.12, [(0.0, 2400.0), (1.0, 800.0)], 1.6, [(0.0, 1.0), (1.0, 0.0)], seed + 1), 0.0, 0.6)
    mix_at(y, crackle(0.8, seed + 2, 900.0, lo=600.0, hi=3800.0, env=[(0.0, 1.0), (0.4, 0.6), (1.0, 0.0)]), 0.02, 0.55)
    for k in range(int(r.integers(4, 7))):
        mix_at(y, thud(0.18, r.uniform(110.0, 170.0), 70.0, seed + 3 + k, noise_hi=900.0, grit=0.9), r.uniform(0.05, 0.7),
               r.uniform(0.15, 0.4))
    return y


def basilisk_eye_glare(seed: int) -> np.ndarray:
    """Das Basiliskenauge blickt: ein gläserner Akkord schwillt jäh an und verklingt, darüber ein Hauch und kristallenes Funkeln."""
    r = rng(seed)
    dur = 1.0
    n = frames_len(dur)
    y = np.zeros(n + int(0.6 * SR))
    base = r.uniform(392.0, 440.0)
    amp = curve(n, [(0.0, 0.0), (0.05, 1.0), (0.4, 0.5), (1.0, 0.0)])
    for ratio, a in ((1.0, 1.0), (1.5, 0.55), (2.0, 0.4), (3.0, 0.2)):
        mix_at(y, tone(np.full(n, base * ratio), amp, SR, harmonics=((1, 1.0), (2, 0.12))) * a, 0.0, 0.3)
    mix_at(y, swept(0.5, [(0.0, 1500.0), (1.0, 5200.0)], 1.0, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)], seed + 1, flicker=0.2), 0.0, 0.25)
    mix_at(y, sparkle(dur, seed + 2, 12.0, 2200.0, 5200.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.0, 0.15)
    return y


# =====================================================================================
# Mimik (3.4.1)
# =====================================================================================

def creak(dur: float, seed: int, lo: float, hi: float, amps, rate=(26.0, 44.0)) -> np.ndarray:
    """Knarrendes Holz: ein enges Band, das langsam steigt, und das Haften und Rutschen der Fasern (schnelles Flackern)."""
    return swept(dur, [(0.0, lo), (0.6, hi), (1.0, hi * 0.92)], 0.35, amps, seed, flicker=0.85, flicker_rate=rate)


def wood_knock(seed: int, low: float = 1.0) -> np.ndarray:
    """Ein Deckel schlägt zu: dumpfes Holz mit ein paar Eigenklängen, darunter ein kurzer, tiefer Stoß."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    modes = [(r.uniform(190.0, 230.0) * low, 1.0), (r.uniform(410.0, 470.0) * low, 0.6), (r.uniform(780.0, 900.0), 0.35)]
    mix_at(y, clack(modes, 0.03, seed, q=5.0), 0.0, 1.0)
    mix_at(y, thud(0.2, 110.0 * low, 55.0, seed + 1, noise_hi=500.0, grit=0.5), 0.0, 0.5)
    return y


def mimic_ambient(seed: int) -> np.ndarray:
    """Sie gurgelt tief und nass in ihrem Kasten, das Holz knarrt ein wenig dazu."""
    r = rng(seed)
    dur = r.uniform(1.0, 1.4)
    n = frames_len(dur)
    y = np.zeros(n + int(0.4 * SR))
    f = curve(n, [(0.0, 64.0), (0.4, 78.0), (1.0, 58.0)]) * r.uniform(0.92, 1.08)
    amp = curve(n, [(0.0, 0.0), (0.2, 1.0), (0.75, 0.7), (1.0, 0.0)])
    v = pulse_voice(f, amp, seed, "u", size=0.65, jitter=0.2, shimmer=0.4, sub=0.5, breath=0.3, bright=1300.0)
    mix_at(y, saturate(v, 1.7), 0.0, 0.8)
    mix_at(y, bubbles(dur * 0.8, seed + 1, 14.0, 180.0, 520.0, env=[(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)]), 0.1, 0.35)
    mix_at(y, creak(0.35, seed + 2, 420.0, 560.0, [(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)]), dur * r.uniform(0.3, 0.6), 0.22)
    return y


def mimic_chomp(seed: int) -> np.ndarray:
    """Sie schnappt zu: der Deckel kracht herunter, die Zähne klacken, es schmatzt nass, ein kurzes Knurren."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, wood_knock(seed, r.uniform(0.95, 1.1)), 0.04, 0.9)
    teeth = [(r.uniform(1800.0, 2200.0), 1.0), (r.uniform(3200.0, 3600.0), 0.6), (r.uniform(5000.0, 5600.0), 0.3)]
    mix_at(y, clack(teeth, 0.02, seed + 1, q=14.0), 0.045, 0.7)
    mix_at(y, squelch(0.18, seed + 2, hi=1300.0, lo=380.0), 0.06, 0.5)
    dur = 0.32
    n = frames_len(dur)
    f = curve(n, [(0.0, 120.0), (0.3, 135.0), (1.0, 90.0)])
    amp = curve(n, [(0.0, 0.0), (0.15, 1.0), (1.0, 0.0)])
    growl = pulse_voice(f, amp, seed + 3, "a", size=0.7, jitter=0.15, shimmer=0.3, sub=0.4, breath=0.4, bright=2600.0)
    mix_at(y, saturate(growl, 2.0), 0.0, 0.45)
    return y


def mimic_roar(seed: int) -> np.ndarray:
    """Sie erwacht: der Deckel knarrt auf, dann ein gurgelndes Brüllen aus dem Kasten, die Beine schlagen auf das Holz."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    mix_at(y, creak(0.32, seed, 300.0, 700.0, [(0.0, 0.2), (0.6, 1.0), (1.0, 0.0)], rate=(18.0, 30.0)), 0.0, 0.55)
    dur = 0.9
    n = frames_len(dur)
    f = curve(n, [(0.0, 95.0), (0.25, 160.0), (0.7, 140.0), (1.0, 80.0)]) * r.uniform(0.93, 1.07)
    amp = curve(n, [(0.0, 0.0), (0.12, 1.0), (0.7, 0.75), (1.0, 0.0)])
    v = morph_voice(f, amp, seed + 1, [(0.0, "o"), (0.4, "a"), (1.0, "o")], 0.75, jitter=0.18, shimmer=0.35, sub=0.45, breath=0.5,
                    bright=3000.0)
    mix_at(y, saturate(v, 2.4), 0.22, 0.95)
    mix_at(y, bubbles(0.7, seed + 2, 20.0, 160.0, 480.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.3, 0.35)
    for k in range(4):
        mix_at(y, wood_knock(seed + 3 + k, 1.3), 0.25 + k * r.uniform(0.07, 0.1), 0.2)
    return filt(y, "low", 8000.0, SR, 2)


def mimic_hurt(seed: int) -> np.ndarray:
    """Holz splittert, dazu ein gequältes, nasses Quieken aus dem Kasten."""
    r = rng(seed)
    dur = r.uniform(0.35, 0.5)
    n = frames_len(dur)
    top = r.uniform(240.0, 300.0)
    f = curve(n, [(0.0, top * 0.8), (0.15, top), (1.0, top * 0.6)])
    amp = curve(n, [(0.0, 0.0), (0.06, 1.0), (0.5, 0.6), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (1.0, "e")], 0.7, jitter=0.16, shimmer=0.3, sub=0.3, breath=0.5, bright=4200.0)
    y = np.zeros(n + int(0.3 * SR))
    mix_at(y, saturate(v, 2.0), 0.02, 0.85)
    mix_at(y, clack([(r.uniform(500.0, 650.0), 1.0), (r.uniform(1300.0, 1600.0), 0.6)], 0.025, seed + 1, q=6.0), 0.0, 0.6)
    mix_at(y, crackle(0.2, seed + 2, 600.0, lo=800.0, hi=3500.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.0, 0.35)
    return y


def mimic_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen; der Kasten bricht knackend zusammen, und es klimpert ein letztes Mal Gold."""
    r = rng(seed)
    dur = r.uniform(1.3, 1.6)
    n = frames_len(dur)
    f = curve(n, [(0.0, 180.0), (0.2, 200.0), (0.7, 110.0), (1.0, 60.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.1, 1.0), (0.6, 0.6), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (0.5, "o"), (1.0, "u")], 0.72, jitter=0.15, shimmer=0.3, sub=0.4, breath=0.5,
                    bright=3000.0)
    y = np.zeros(n + int(1.0 * SR))
    mix_at(y, saturate(v, 1.9), 0.0, 0.9)
    mix_at(y, crackle(0.7, seed + 1, 500.0, lo=600.0, hi=3000.0, env=[(0.0, 1.0), (0.5, 0.6), (1.0, 0.0)]), dur * 0.7, 0.5)
    for k in range(3):
        mix_at(y, wood_knock(seed + 2 + k, 0.9), dur * 0.75 + k * 0.12, 0.45 - 0.1 * k)
    mix_at(y, sparkle(0.6, seed + 6, 14.0, 2600.0, 5200.0, env=[(0.0, 1.0), (1.0, 0.0)]), dur * 0.85, 0.18)
    return y


def mimic_step(seed: int) -> np.ndarray:
    """Ein trippelnder Schritt: ein leises Tappen, das Holz klappert darüber."""
    r = rng(seed)
    y = np.zeros(int(0.3 * SR))
    mix_at(y, thud(0.12, r.uniform(140.0, 170.0), 90.0, seed, noise_hi=700.0, grit=0.5), 0.0, 0.5)
    mix_at(y, clack([(r.uniform(700.0, 850.0), 1.0), (r.uniform(1500.0, 1800.0), 0.5)], 0.012, seed + 1, q=7.0), 0.01, 0.35)
    return y


def mimic_munch(seed: int) -> np.ndarray:
    """Sie kaut Gold: knirschende Bisse, das Metall klingt hell, zuletzt ein zufriedenes Schlucken."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    for k in range(4):
        at = k * r.uniform(0.17, 0.22)
        mix_at(y, wood_knock(seed + k, 1.2), at, 0.45)
        mix_at(y, crackle(0.08, seed + 10 + k, 900.0, lo=1200.0, hi=5000.0, env=[(0.0, 1.0), (1.0, 0.0)]), at, 0.35)
        mix_at(y, clack([(r.uniform(2600.0, 3000.0), 1.0), (r.uniform(4400.0, 5200.0), 0.7)], 0.05, seed + 20 + k, q=30.0), at + 0.01,
               0.18)
    dur = 0.35
    n = frames_len(dur)
    f = curve(n, [(0.0, 150.0), (1.0, 95.0)])
    amp = curve(n, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)])
    gulp = pulse_voice(f, amp, seed + 30, "u", size=0.7, jitter=0.1, shimmer=0.2, sub=0.5, breath=0.2, bright=1200.0)
    mix_at(y, gulp, 0.85, 0.6)
    return y


def mimic_creak(seed: int) -> np.ndarray:
    """Wie sie sich verrät: ein langes, leises Knarren, als hebe sich ein Truhendeckel einen Spalt – und ein Atemzug."""
    r = rng(seed)
    dur = r.uniform(0.7, 0.9)
    y = np.zeros(int((dur + 0.5) * SR))
    mix_at(y, creak(dur, seed, r.uniform(260.0, 300.0), r.uniform(420.0, 480.0), [(0.0, 0.0), (0.3, 1.0), (0.8, 0.7), (1.0, 0.0)],
                    rate=(14.0, 24.0)), 0.0, 0.8)
    breath = swept(dur * 0.8, [(0.0, 700.0), (1.0, 500.0)], 1.2, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.0)], seed + 2)
    mix_at(y, breath, 0.15, 0.2)
    return y


# =====================================================================================
# Kobold (3.4.2)
# =====================================================================================

def _kobold_syllable(f0: float, dur: float, seed: int, vowel: str, size: float = 0.5, breath: float = 0.45,
                     bright: float = 5200.0, up: float = 1.0) -> np.ndarray:
    """Eine kurze, helle, nasale Silbe einer kleinen Kehle."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * up), (0.5, f0 * 1.06), (1.0, f0 * 0.92)])
    amp = curve(n, [(0.0, 0.0), (0.15, 1.0), (0.6, 0.7), (1.0, 0.0)])
    return pulse_voice(f, amp, seed, str(vowel), size=size, jitter=0.05, shimmer=0.12, breath=breath, bright=bright)


def _kobold_bell(seed: int, strokes: int = 3) -> np.ndarray:
    """Das Messingglöckchen an seiner Mütze: ein paar helle, kurze Schläge."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    f0 = r.uniform(2900.0, 3300.0)
    for k in range(strokes):
        mix_at(y, soft_bell(f0 * r.uniform(0.98, 1.02), 0.5, 0.12, seed + k), k * r.uniform(0.06, 0.1), 0.6 - 0.12 * k)
    return y


def kobold_ambient(seed: int) -> np.ndarray:
    """Er tuschelt vor sich hin: ein paar schnelle, halb geflüsterte Silben, zuletzt ein unterdrücktes Kichern."""
    r = rng(seed)
    y = np.zeros(int(1.8 * SR))
    at = 0.0
    base = r.uniform(380.0, 460.0)
    for k in range(int(r.integers(3, 6))):
        d = r.uniform(0.07, 0.13)
        vowel = ("e", "a", "u", "e")[int(r.integers(0, 4))]
        mix_at(y, _kobold_syllable(base * r.uniform(0.9, 1.2), d, seed + k, vowel, breath=0.55), at, 0.6)
        at += d + r.uniform(0.02, 0.07)
    at += 0.05
    for k in range(3):
        mix_at(y, _kobold_syllable(base * 1.45 * (1.0 - 0.05 * k), 0.06, seed + 20 + k, "e", breath=0.7), at, 0.4)
        at += 0.085
    return y


def kobold_giggle(seed: int) -> np.ndarray:
    """Das Diebeskichern: ein schnelles, helles „hihihi“, erst steigend, dann fallend; dazu klingelt das Glöckchen."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    count = int(r.integers(5, 8))
    base = r.uniform(560.0, 640.0)
    at = 0.0
    for k in range(count):
        rise = 1.0 + 0.12 * float(np.sin(k / (count - 1) * np.pi))
        d = r.uniform(0.055, 0.075)
        mix_at(y, _kobold_syllable(base * rise, d, seed + k, "e", size=0.45, breath=0.6, bright=6000.0), at, 0.7 - 0.04 * k)
        at += d + r.uniform(0.025, 0.045)
    mix_at(y, _kobold_bell(seed + 40), 0.02, 0.22)
    return y


def kobold_snatch(seed: int) -> np.ndarray:
    """Er greift zu: ein schnelles Wischen, ein Klimpern im Sack und ein kleines, freches „hup!“."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, swept(0.18, [(0.0, 1800.0), (1.0, 3800.0)], 1.0, [(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)], seed), 0.0, 0.5)
    mix_at(y, clack([(r.uniform(2400.0, 2800.0), 1.0), (r.uniform(4200.0, 4800.0), 0.6)], 0.04, seed + 1, q=25.0), 0.14, 0.25)
    mix_at(y, crackle(0.12, seed + 2, 200.0, lo=900.0, hi=3500.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.15, 0.25)
    mix_at(y, _kobold_syllable(r.uniform(620.0, 700.0), 0.09, seed + 3, "u", size=0.45, breath=0.5, up=0.85), 0.05, 0.55)
    mix_at(y, _kobold_bell(seed + 4, 2), 0.12, 0.18)
    return y


def kobold_hurt(seed: int) -> np.ndarray:
    """Ein spitzes Quieken, das Glöckchen klirrt."""
    r = rng(seed)
    dur = r.uniform(0.18, 0.26)
    n = frames_len(dur)
    top = r.uniform(820.0, 960.0)
    f = curve(n, [(0.0, top * 0.8), (0.2, top), (1.0, top * 0.7)])
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.6, 0.6), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "a"), (1.0, "e")], 0.45, jitter=0.08, shimmer=0.2, breath=0.4, bright=6500.0)
    y = np.zeros(n + int(0.4 * SR))
    mix_at(y, saturate(v, 1.5), 0.0, 0.9)
    mix_at(y, _kobold_bell(seed + 1, 1), 0.0, 0.12)
    return y


def kobold_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Jammern; zuletzt fällt die Hacke klirrend, und das Glöckchen klingelt ein letztes Mal."""
    r = rng(seed)
    dur = r.uniform(0.8, 1.0)
    n = frames_len(dur)
    f = curve(n, [(0.0, 760.0), (0.2, 820.0), (0.7, 480.0), (1.0, 300.0)]) * r.uniform(0.95, 1.05)
    amp = curve(n, [(0.0, 0.0), (0.08, 1.0), (0.6, 0.6), (1.0, 0.0)])
    v = morph_voice(f, amp, seed, [(0.0, "e"), (0.5, "a"), (1.0, "u")], 0.48, jitter=0.1, shimmer=0.25, breath=0.45, bright=5500.0)
    y = np.zeros(n + int(1.0 * SR))
    mix_at(y, saturate(v, 1.5), 0.0, 0.85)
    mix_at(y, clack([(r.uniform(1900.0, 2200.0), 1.0), (r.uniform(3600.0, 4000.0), 0.7), (5600.0, 0.3)], 0.08, seed + 1, q=30.0),
           dur * 0.85, 0.3)
    mix_at(y, _kobold_bell(seed + 2, 3), dur * 0.9, 0.2)
    return y


def kobold_step(seed: int) -> np.ndarray:
    """Ein leichtes Tappen nackter Füße; manchmal klingelt dabei leise das Glöckchen."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, thud(0.08, r.uniform(260.0, 320.0), 160.0, seed, noise_hi=1600.0, grit=0.4), 0.0, 0.45)
    if r.random() < 0.5:
        mix_at(y, _kobold_bell(seed + 1, 1), 0.02, 0.1)
    return y


def kobold_dig(seed: int) -> np.ndarray:
    """Die kleine Hacke schlägt auf Stein: ein heller Eisenklang, das Gestein knirscht und bröckelt."""
    r = rng(seed)
    y = np.zeros(int(0.6 * SR))
    mix_at(y, clack([(r.uniform(2100.0, 2500.0), 1.0), (r.uniform(3900.0, 4400.0), 0.7), (r.uniform(6000.0, 6800.0), 0.4)], 0.06, seed,
                    q=28.0), 0.0, 0.6)
    mix_at(y, thud(0.08, 180.0, 90.0, seed + 1, noise_hi=2400.0, grit=0.8), 0.0, 0.4)
    mix_at(y, crackle(0.25, seed + 2, 120.0, lo=1500.0, hi=6000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.02, 0.35)
    return y


# =====================================================================================
# Yeti (3.4.3)
# =====================================================================================

def _yeti_voice(dur: float, seed: int, points, vowels, size: float = 0.7, breath: float = 0.5, drive: float = 1.8,
                amp=None) -> np.ndarray:
    """Die Stimme des Yetis: tief und rau aus einer gewaltigen Brust, viel Atem darin."""
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.1, 1.0), (0.7, 0.85), (1.0, 0.0)])
    voice = morph_voice(f, a, seed, vowels, size, jitter=0.09, shimmer=0.22, sub=0.45, breath=breath, bright=2300.0)
    return saturate(voice, drive)


def yeti_ambient(seed: int) -> np.ndarray:
    """Ein schweres Schnaufen durch die Nase, dann ein tiefes, brummendes „Hoh“ – mal kürzer, mal länger."""
    r = rng(seed)
    y = np.zeros(int(2.4 * SR))
    mix_at(y, snort(0.4, seed, 1.0), 0.0, 0.35)
    base = r.uniform(72.0, 84.0)
    dur = r.uniform(0.7, 1.1)
    mix_at(y, _yeti_voice(dur, seed + 1, [(0.0, base), (0.3, base * 1.12), (1.0, base * 0.85)], [(0.0, "o"), (0.6, "o"), (1.0, "u")],
                          breath=0.55, drive=1.5), 0.36, 0.9)
    if r.random() < 0.5:
        mix_at(y, snort(0.3, seed + 2, 0.7), 0.4 + dur, 0.25)
    return y


def yeti_roar(seed: int) -> np.ndarray:
    """Erst trommelt er sich auf die Brust (drei, vier dumpfe Schläge), dann brüllt er – lang, rau, aus voller Kehle, über die Gipfel."""
    r = rng(seed)
    y = np.zeros(int(3.0 * SR))
    for k, at in enumerate((0.12, 0.3, 0.48, 0.64)[: 3 + (r.random() < 0.5)]):
        mix_at(y, thud(0.22, r.uniform(90.0, 104.0), 58.0, seed + k, noise_hi=420.0, grit=0.35), at, 0.9 - 0.05 * k)
    top = r.uniform(118.0, 132.0)
    roar = _yeti_voice(1.6, seed + 10, [(0.0, top * 0.7), (0.15, top), (0.55, top * 1.06), (1.0, top * 0.62)],
                       [(0.0, "a"), (0.5, "a"), (0.8, "o"), (1.0, "u")], size=0.68, breath=0.7, drive=2.6,
                       amp=[(0.0, 0.0), (0.06, 1.0), (0.6, 0.9), (0.85, 0.5), (1.0, 0.0)])
    mix_at(y, roar, 0.72, 1.0)
    mix_at(y, gust(1.4, [(0.0, 700.0), (0.5, 1200.0), (1.0, 500.0)], 1.6, [(0.0, 0.0), (0.1, 1.0), (0.7, 0.6), (1.0, 0.0)], seed + 11),
           0.75, 0.22)
    return y


def yeti_hurt(seed: int) -> np.ndarray:
    """Ein kurzes, wütendes Aufknurren."""
    r = rng(seed)
    top = r.uniform(120.0, 140.0)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, _yeti_voice(r.uniform(0.42, 0.55), seed, [(0.0, top * 0.8), (0.2, top), (1.0, top * 0.6)],
                          [(0.0, "a"), (0.5, "o"), (1.0, "u")], breath=0.55, drive=2.4,
                          amp=[(0.0, 0.0), (0.06, 1.0), (0.4, 0.8), (1.0, 0.0)]), 0.0, 1.0)
    return y


def yeti_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen – dann fällt der schwere Leib in den Schnee, und es stäubt."""
    r = rng(seed)
    dur = r.uniform(1.7, 2.0)
    y = np.zeros(int((dur + 1.3) * SR))
    mix_at(y, _yeti_voice(dur, seed, [(0.0, 112.0), (0.2, 124.0), (0.6, 88.0), (1.0, 56.0)], [(0.0, "a"), (0.4, "o"), (1.0, "u")],
                          breath=0.65, drive=1.8, amp=[(0.0, 0.0), (0.08, 1.0), (0.55, 0.8), (0.85, 0.35), (1.0, 0.0)]), 0.0, 1.0)
    fall = dur * 0.88
    mix_at(y, thud(0.7, 56.0, 30.0, seed + 1, noise_hi=300.0, grit=0.5), fall, 0.9)
    mix_at(y, gust(0.9, [(0.0, 2400.0), (1.0, 1400.0)], 1.8, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], seed + 2), fall + 0.03, 0.3)
    return y


def yeti_step(seed: int) -> np.ndarray:
    """Ein schwerer, barfüßiger Schritt in den Schnee: dumpf, dazu ein weiches Knirschen."""
    r = rng(seed)
    y = np.zeros(int(0.5 * SR))
    mix_at(y, thud(0.3, r.uniform(64.0, 74.0), 40.0, seed, noise_hi=260.0, grit=0.35), 0.0, 0.6)
    mix_at(y, crackle(0.22, seed + 1, 500.0, lo=1200.0, hi=4200.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.01, 0.32)
    return y


def yeti_throw(seed: int) -> np.ndarray:
    """Ein gepresstes „Hrah!“ aus voller Kraft und das Sausen der Arme."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    top = r.uniform(130.0, 150.0)
    mix_at(y, _yeti_voice(0.38, seed, [(0.0, top * 0.85), (0.25, top), (1.0, top * 0.7)], [(0.0, "a"), (1.0, "o")], breath=0.75,
                          drive=2.6, amp=[(0.0, 0.0), (0.05, 1.0), (0.5, 0.7), (1.0, 0.0)]), 0.0, 0.9)
    mix_at(y, gust(0.35, [(0.0, 300.0), (0.7, 1100.0), (1.0, 700.0)], 1.4, [(0.0, 0.0), (0.7, 1.0), (1.0, 0.0)], seed + 1, flicker=0.15),
           0.05, 0.45)
    return y


def ice_chunk_shatter(seed: int) -> np.ndarray:
    """Ein Brocken Eis zerschellt: ein harter Schlag, splitterndes Klirren, Scherben rieseln und klingeln nach."""
    r = rng(seed)
    y = np.zeros(int(1.2 * SR))
    mix_at(y, thud(0.25, r.uniform(110.0, 130.0), 60.0, seed, noise_hi=900.0, grit=0.7), 0.0, 0.6)
    mix_at(y, clack([(r.uniform(2600.0, 3000.0), 1.0), (r.uniform(4300.0, 4800.0), 0.7), (r.uniform(6500.0, 7200.0), 0.5)], 0.05, seed + 1,
                    q=18.0), 0.0, 0.5)
    mix_at(y, crackle(0.5, seed + 2, 1800.0, lo=2500.0, hi=9000.0, env=[(0.0, 1.0), (0.3, 0.45), (1.0, 0.0)]), 0.0, 0.7)
    mix_at(y, sparkle(0.9, seed + 3, 18.0, 3500.0, 9000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.05, 0.35)
    return y


# =====================================================================================
# Mammut (3.4.4)
# =====================================================================================

def _mammoth_rumble(dur: float, seed: int, f0: float, size: float = 0.62) -> np.ndarray:
    """Das Grollen des Mammuts: so tief, dass man es mehr spürt als hört, ein langsames, schnurrendes Brummen aus dem Bauch."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.92), (0.3, f0), (0.75, f0 * 1.04), (1.0, f0 * 0.86)])
    a = curve(n, [(0.0, 0.0), (0.2, 1.0), (0.75, 0.85), (1.0, 0.0)])
    v = pulse_voice(f, a, seed, "u", size=size, jitter=0.06, shimmer=0.18, sub=0.6, breath=0.35, bright=900.0)
    return saturate(filt(v, "low", 1100.0, SR, 2), 1.4)


def _mammoth_trumpet(dur: float, seed: int, top: float, rasp: float = 0.4, fall: float = 0.7) -> np.ndarray:
    """Der Trompetenstoß durch den Rüssel: ein greller, schmetternder Ton, rau gebrochen, der anschwillt und am Ende abkippt."""
    n = frames_len(dur)
    f = curve(n, [(0.0, top * 0.62), (0.1, top * 0.96), (0.45, top), (0.8, top * 1.03), (1.0, top * fall)])
    a = curve(n, [(0.0, 0.0), (0.06, 0.8), (0.2, 1.0), (0.8, 0.9), (1.0, 0.0)])
    brass = horn(f, a, seed)
    growl = morph_voice(f * 0.5, a * 0.9, seed + 1, [(0.0, "a"), (0.6, "a"), (1.0, "o")], 1.05, jitter=0.06, shimmer=0.3, sub=0.2,
                        breath=0.55, bright=5200.0)
    y = brass + rasp * saturate(growl, 2.8)
    y = (1.0 - 0.5 * rasp) * y + 0.5 * rasp * ring_mod(y, top * 0.23, 0.6)
    hiss = gust(dur, [(0.0, 1800.0), (0.5, 3200.0), (1.0, 2200.0)], 1.2, [(0.0, 0.0), (0.1, 1.0), (0.85, 0.7), (1.0, 0.0)], seed + 2)
    return filt(saturate(y + 0.1 * hiss[:len(y)], 1.6), "low", 6000.0, SR, 2)


def mammoth_ambient(seed: int) -> np.ndarray:
    """Ein tiefes, langes Grollen, manchmal zwei; dazwischen bläst es Luft durch den Rüssel."""
    r = rng(seed)
    y = np.zeros(int(2.8 * SR))
    t = 0.0
    for i in range(1 + (r.random() < 0.5)):
        d = r.uniform(0.8, 1.2)
        mix_at(y, _mammoth_rumble(d, seed + i, r.uniform(56.0, 68.0)), t, 1.0 - 0.2 * i)
        t += d + r.uniform(0.1, 0.25)
    mix_at(y, gust(0.5, [(0.0, 600.0), (0.6, 1000.0), (1.0, 500.0)], 1.0, [(0.0, 0.0), (0.25, 1.0), (1.0, 0.0)], seed + 5, flicker=0.2),
           min(t, 2.2), 0.12)
    return y


def mammoth_trumpet(seed: int) -> np.ndarray:
    """Das Trompeten: ein kurzer Anstoß, dann der lange, gellende Ruf über die Ebene – darunter rollt das Grollen nach."""
    r = rng(seed)
    y = np.zeros(int(3.0 * SR))
    top = r.uniform(380.0, 450.0)
    mix_at(y, _mammoth_trumpet(0.18, seed, top * 0.85, rasp=0.5, fall=0.9), 0.0, 0.6)
    mix_at(y, _mammoth_trumpet(r.uniform(1.15, 1.4), seed + 3, top, rasp=0.45), 0.26, 1.0)
    mix_at(y, _mammoth_rumble(1.2, seed + 7, r.uniform(40.0, 46.0)), 1.3, 0.55)
    return y


def mammoth_hurt(seed: int) -> np.ndarray:
    """Ein kurzer, schriller, gequetschter Trompeter."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    mix_at(y, _mammoth_trumpet(r.uniform(0.32, 0.42), seed, r.uniform(470.0, 530.0), rasp=0.75, fall=0.6), 0.0, 1.0)
    mix_at(y, _mammoth_rumble(0.4, seed + 1, 46.0), 0.05, 0.35)
    return y


def mammoth_death(seed: int) -> np.ndarray:
    """Ein letzter, langer, sinkender Ruf – dann bricht der gewaltige Leib zusammen, dass der Boden bebt."""
    r = rng(seed)
    dur = r.uniform(1.5, 1.8)
    y = np.zeros(int((dur + 1.6) * SR))
    mix_at(y, _mammoth_trumpet(dur, seed, r.uniform(360.0, 400.0), rasp=0.55, fall=0.35), 0.0, 1.0)
    fall = dur * 0.9
    mix_at(y, thud(1.1, 42.0, 24.0, seed + 1, noise_hi=260.0, grit=0.6), fall, 1.0)
    mix_at(y, thud(0.5, 60.0, 34.0, seed + 2, noise_hi=320.0, grit=0.5), fall + 0.22, 0.5)
    mix_at(y, crackle(0.8, seed + 3, 400.0, lo=600.0, hi=3500.0, env=[(0.0, 1.0), (1.0, 0.0)]), fall + 0.02, 0.35)
    return y


def mammoth_step(seed: int) -> np.ndarray:
    """Ein Tritt wie ein Fass, das umfällt: sehr tief und dumpf, der Schnee knirscht unter dem breiten Fuß."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, thud(0.45, r.uniform(44.0, 52.0), 28.0, seed, noise_hi=200.0, grit=0.3), 0.0, 0.8)
    mix_at(y, crackle(0.25, seed + 1, 420.0, lo=900.0, hi=3600.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.015, 0.25)
    return y


def mammoth_stomp(seed: int) -> np.ndarray:
    """Das Mammut kracht mit den Vorderbeinen nieder: ein Schlag, der den Boden erschüttert, Erde und Eis spritzen."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    mix_at(y, thud(0.9, r.uniform(36.0, 42.0), 22.0, seed, noise_hi=420.0, grit=0.9), 0.0, 1.0)
    mix_at(y, thud(0.3, 90.0, 50.0, seed + 1, noise_hi=1200.0, grit=0.9), 0.0, 0.5)
    mix_at(y, filt(crackle(0.7, seed + 2, 900.0, lo=500.0, hi=5000.0, env=[(0.0, 1.0), (0.3, 0.5), (1.0, 0.0)]), "low", 4500.0, SR, 2),
           0.01, 0.3)
    mix_at(y, rumble(1.2, seed + 3, 70.0, [(0.0, 0.0), (0.05, 1.0), (1.0, 0.0)]), 0.03, 0.4)
    return y


def mammoth_eat(seed: int) -> np.ndarray:
    """Der Rüssel reißt ein Büschel Heu, dann mahlen die großen Backenzähne – langsam, schwer und knirschend."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    mix_at(y, swept(0.22, [(0.0, 1600.0), (1.0, 2600.0)], 1.0, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], seed, flicker=0.5,
                    flicker_rate=(30.0, 50.0)), 0.0, 0.18)
    mix_at(y, crackle(0.22, seed + 1, 800.0, lo=1200.0, hi=4000.0, env=[(0.0, 0.5), (0.5, 1.0), (1.0, 0.0)]), 0.0, 0.18)
    t = 0.38
    for i in range(int(r.integers(3, 5))):
        chew = crackle(0.16, seed + 2 + i, 500.0, lo=350.0, hi=1900.0, env=[(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)])
        mix_at(y, filt(chew, "low", 2200.0, SR, 2), t, 0.55)
        mix_at(y, thud(0.1, 110.0, 80.0, seed + 10 + i, noise_hi=400.0, grit=0.6), t, 0.3)
        t += r.uniform(0.24, 0.3)
    return y


# =====================================================================================
# Riesenschildkröte (3.4.5)
# =====================================================================================

def _turtle_breath(dur: float, seed: int, top: float = 1400.0, amps=None) -> np.ndarray:
    """Ein schwerer Atemzug durch die Nasenlöcher: rauschend, gedämpft, aus einer großen Brust."""
    breath = gust(dur, [(0.0, top * 0.6), (0.4, top), (1.0, top * 0.7)], 1.1, amps or [(0.0, 0.0), (0.25, 1.0), (1.0, 0.0)], seed,
                  flicker=0.15)
    return filt(breath, "low", 3200.0, SR, 2)


def _turtle_grunt(dur: float, seed: int, f0: float) -> np.ndarray:
    """Ein tiefes, kehliges Grummeln aus dem Panzer."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.9), (0.3, f0), (1.0, f0 * 0.82)])
    a = curve(n, [(0.0, 0.0), (0.15, 1.0), (0.7, 0.7), (1.0, 0.0)])
    v = pulse_voice(f, a, seed, "o", size=0.62, jitter=0.07, shimmer=0.2, sub=0.5, breath=0.5, bright=1600.0)
    return saturate(filt(v, "low", 1800.0, SR, 2), 1.4)


def giant_turtle_ambient(seed: int) -> np.ndarray:
    """Sie bläst die Luft aus – ein schwerer, rauschender Atemzug –, holt Luft und grummelt tief."""
    r = rng(seed)
    y = np.zeros(int(2.2 * SR))
    mix_at(y, _turtle_breath(r.uniform(0.5, 0.7), seed, r.uniform(1200.0, 1600.0)), 0.0, 0.7)
    mix_at(y, _turtle_breath(0.4, seed + 1, 900.0, [(0.0, 0.0), (0.6, 1.0), (1.0, 0.0)]), 0.75, 0.35)
    if r.random() < 0.6:
        mix_at(y, _turtle_grunt(r.uniform(0.35, 0.5), seed + 2, r.uniform(62.0, 74.0)), 1.2, 0.8)
    return y


def giant_turtle_hurt(seed: int) -> np.ndarray:
    """Ein scharfes Zischen und ein kurzes Grunzen."""
    r = rng(seed)
    y = np.zeros(int(0.8 * SR))
    mix_at(y, gust(0.3, [(0.0, 2400.0), (1.0, 1600.0)], 0.9, [(0.0, 0.0), (0.05, 1.0), (1.0, 0.0)], seed, flicker=0.3), 0.0, 0.5)
    mix_at(y, _turtle_grunt(0.25, seed + 1, r.uniform(84.0, 96.0)), 0.04, 0.9)
    return filt(y, "low", 4500.0, SR, 2)


def giant_turtle_death(seed: int) -> np.ndarray:
    """Ein langer, verebbender Atemzug – dann sinkt der schwere Panzer dumpf nieder."""
    r = rng(seed)
    y = np.zeros(int(2.4 * SR))
    mix_at(y, _turtle_breath(1.2, seed, 1100.0, [(0.0, 0.0), (0.1, 1.0), (0.6, 0.6), (1.0, 0.0)]), 0.0, 0.7)
    mix_at(y, _turtle_grunt(0.8, seed + 1, r.uniform(58.0, 66.0)), 0.1, 0.6)
    mix_at(y, thud(0.6, 70.0, 40.0, seed + 2, noise_hi=420.0, grit=0.5), 1.15, 0.9)
    mix_at(y, clack([(r.uniform(320.0, 380.0), 1.0), (r.uniform(780.0, 880.0), 0.5)], 0.08, seed + 3, q=9.0), 1.15, 0.4)
    return y


def giant_turtle_swim(seed: int) -> np.ndarray:
    """Ein großer Flossenschlag: das Wasser rauscht weich vorbei."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    mix_at(y, water_churn(0.7, seed, r.uniform(500.0, 700.0), [(0.0, 0.0), (0.35, 1.0), (1.0, 0.0)]), 0.0, 0.8)
    mix_at(y, bubbles(0.5, seed + 1, 20.0, 250.0, 900.0, cycles=(6.0, 12.0)), 0.2, 0.25)
    return filt(y, "low", 2600.0, SR, 2)


def giant_turtle_dash(seed: int) -> np.ndarray:
    """Ein kräftiger Schlag mit beiden Vorderflossen: ein Schwall Wasser, ein Strudel aus Blasen."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    mix_at(y, swept(0.35, [(0.0, 300.0), (0.5, 1200.0), (1.0, 600.0)], 1.8, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], seed, flicker=0.3),
           0.0, 1.0)
    mix_at(y, thud(0.3, 90.0, 55.0, seed + 1, noise_hi=600.0, grit=0.7), 0.05, 0.6)
    mix_at(y, bubbles(0.9, seed + 2, 70.0, 200.0, 1400.0, cycles=(6.0, 14.0)), 0.1, 0.5)
    return filt(y, "low", 3000.0, SR, 2)


def giant_turtle_dash_ready(seed: int) -> np.ndarray:
    """Bereit für den nächsten Schlag: ein leises Blubbern."""
    y = np.zeros(int(0.6 * SR))
    mix_at(y, bubbles(0.4, seed, 30.0, 500.0, 1600.0, cycles=(5.0, 9.0)), 0.0, 0.8)
    return y


def giant_turtle_eat(seed: int) -> np.ndarray:
    """Der Hornschnabel zerkaut Seegras: feuchtes Knacken und Schmatzen."""
    r = rng(seed)
    y = np.zeros(int(1.1 * SR))
    t = 0.0
    for i in range(int(r.integers(3, 5))):
        mix_at(y, crackle(0.12, seed + i, 700.0, lo=800.0, hi=3500.0, env=[(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)]), t, 0.5)
        mix_at(y, squelch(0.14, seed + 10 + i, hi=1200.0, lo=300.0), t + 0.02, 0.4)
        t += r.uniform(0.2, 0.26)
    return y


def giant_turtle_step(seed: int) -> np.ndarray:
    """Eine Flosse klatscht in den Sand, der schwere Panzer schiebt nach."""
    r = rng(seed)
    y = np.zeros(int(0.6 * SR))
    mix_at(y, thud(0.25, r.uniform(110.0, 130.0), 70.0, seed, noise_hi=900.0, grit=0.8), 0.0, 0.6)
    mix_at(y, crackle(0.3, seed + 1, 600.0, lo=1500.0, hi=5000.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.0, 0.3)
    mix_at(y, swept(0.25, [(0.0, 1800.0), (1.0, 1200.0)], 1.0, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)], seed + 2), 0.05, 0.15)
    return y


def giant_turtle_hide(seed: int) -> np.ndarray:
    """Kopf und Flossen fahren in den Panzer: ein hohler, dumpfer Schlag wie auf ein Fass, ein kurzes Schnauben."""
    r = rng(seed)
    y = np.zeros(int(0.9 * SR))
    shell = [(r.uniform(180.0, 220.0), 1.0), (r.uniform(460.0, 520.0), 0.6), (r.uniform(900.0, 1000.0), 0.3)]
    mix_at(y, clack(shell, 0.14, seed, q=7.0), 0.0, 0.8)
    mix_at(y, thud(0.35, 95.0, 60.0, seed + 1, noise_hi=500.0, grit=0.4), 0.0, 0.7)
    mix_at(y, _turtle_breath(0.25, seed + 2, 1300.0, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)]), 0.06, 0.15)
    return filt(y, "low", 3500.0, SR, 2)


# =====================================================================================
# Zentauren (3.4.6)
# =====================================================================================

def _centaur_voice(dur: float, seed: int, points, vowels, breath: float = 0.3, drive: float = 1.2, amp=None,
                   bright: float = 3800.0) -> np.ndarray:
    """Die Stimme des Zentauren: ein Mensch aus einer großen Brust – warm, etwas rau, mit Atem darin."""
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.12, 1.0), (0.7, 0.85), (1.0, 0.0)])
    voice = morph_voice(f, a, seed, vowels, 0.92, jitter=0.03, shimmer=0.1, sub=0.12, breath=breath, bright=bright)
    return saturate(voice, drive)


def centaur_ambient(seed: int) -> np.ndarray:
    """Er summt vor sich hin – drei, vier Töne mit geschlossenem Mund, wie ein altes Reiterlied –, manchmal schnaubt das Pferd dazu."""
    r = rng(seed)
    y = np.zeros(int(2.6 * SR))
    base = r.uniform(118.0, 132.0)
    steps = ((1.0, 1.125, 1.0), (1.0, 1.2, 1.125, 1.0), (1.125, 1.0, 0.89), (1.0, 1.0, 1.2, 1.0))[int(r.integers(0, 4))]
    at = 0.0
    for k, step in enumerate(steps):
        d = r.uniform(0.26, 0.38) if k < len(steps) - 1 else r.uniform(0.45, 0.6)
        hum = _centaur_voice(d, seed + k, [(0.0, base * step * 0.98), (0.3, base * step), (1.0, base * step * 0.99)],
                             [(0.0, "u"), (1.0, "u")], breath=0.15, drive=1.05, bright=1400.0,
                             amp=[(0.0, 0.0), (0.2, 1.0), (0.8, 0.85), (1.0, 0.0)])
        mix_at(y, hum, at, 0.8)
        at += d + r.uniform(0.0, 0.05)
    if r.random() < 0.5:
        mix_at(y, snort(0.35, seed + 9, 0.8), at + 0.15, 0.3)
    return y


def centaur_hurt(seed: int) -> np.ndarray:
    """Ein kurzes, gepresstes „Hah!“ durch die Zähne."""
    r = rng(seed)
    top = r.uniform(150.0, 170.0)
    y = np.zeros(int(0.7 * SR))
    mix_at(y, _centaur_voice(r.uniform(0.22, 0.3), seed, [(0.0, top * 0.85), (0.15, top), (1.0, top * 0.7)],
                             [(0.0, "a"), (0.6, "a"), (1.0, "o")], breath=0.45, drive=1.8,
                             amp=[(0.0, 0.0), (0.05, 1.0), (0.45, 0.75), (1.0, 0.0)]), 0.0, 1.0)
    mix_at(y, gust(0.12, [(0.0, 2200.0), (1.0, 1600.0)], 1.0, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], seed + 1), 0.0, 0.12)
    return y


def centaur_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen, das Pferd wiehert schwach – dann bricht der schwere Leib zusammen."""
    r = rng(seed)
    dur = r.uniform(1.1, 1.35)
    y = np.zeros(int((dur + 1.1) * SR))
    mix_at(y, _centaur_voice(dur, seed, [(0.0, 150.0), (0.2, 158.0), (0.7, 112.0), (1.0, 84.0)], [(0.0, "a"), (0.5, "o"), (1.0, "u")],
                             breath=0.5, drive=1.4, amp=[(0.0, 0.0), (0.08, 1.0), (0.6, 0.7), (0.9, 0.3), (1.0, 0.0)]), 0.0, 1.0)
    whinny = tone_voice(curve(frames_len(0.6), [(0.0, 900.0), (0.2, 1100.0), (1.0, 520.0)]),
                        curve(frames_len(0.6), [(0.0, 0.0), (0.1, 1.0), (0.6, 0.5), (1.0, 0.0)]), seed + 3, vib_depth=0.05,
                        vib_rate=22.0, vowel="e", breath=0.4)
    mix_at(y, whinny, dur * 0.45, 0.22)
    fall = dur * 0.9
    mix_at(y, thud(0.6, 70.0, 38.0, seed + 1, noise_hi=420.0, grit=0.55), fall, 0.85)
    mix_at(y, thud(0.4, 90.0, 50.0, seed + 2, noise_hi=500.0, grit=0.4), fall + 0.12, 0.5)
    return y


def centaur_horn(seed: int) -> np.ndarray:
    """Das Kriegshorn des Trupps: ein kurzer Stoß, dann ein langer, tiefer Ruf, der am Ende ansteigt und abbricht."""
    r = rng(seed)
    y = np.zeros(int(2.8 * SR))
    f0 = r.uniform(132.0, 148.0)
    short = frames_len(0.3)
    mix_at(y, horn(curve(short, [(0.0, f0 * 0.85), (0.2, f0), (1.0, f0 * 0.97)]),
                   curve(short, [(0.0, 0.0), (0.1, 0.8), (0.7, 0.7), (1.0, 0.0)]), seed), 0.0, 0.7)
    long_n = frames_len(r.uniform(1.4, 1.7))
    mix_at(y, horn(curve(long_n, [(0.0, f0 * 0.85), (0.08, f0), (0.75, f0 * 1.01), (0.9, f0 * 1.12), (1.0, f0 * 1.1)]),
                   curve(long_n, [(0.0, 0.0), (0.06, 0.9), (0.5, 1.0), (0.9, 1.0), (1.0, 0.0)]), seed + 1), 0.42, 1.0)
    return y


def centaur_gift(seed: int) -> np.ndarray:
    """Er lacht – ein warmes, kurzes „Ha-ha“ –, und das Pferd schnaubt zufrieden."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    base = r.uniform(150.0, 165.0)
    at = 0.0
    for k in range(2 + int(r.random() < 0.5)):
        d = r.uniform(0.12, 0.16)
        mix_at(y, _centaur_voice(d, seed + k, [(0.0, base * (1.06 - 0.06 * k)), (1.0, base * (0.96 - 0.06 * k))],
                                 [(0.0, "a"), (1.0, "a")], breath=0.6, drive=1.15,
                                 amp=[(0.0, 0.0), (0.12, 1.0), (0.6, 0.6), (1.0, 0.0)]), at, 0.85 - 0.1 * k)
        at += d + r.uniform(0.05, 0.08)
    mix_at(y, snort(0.35, seed + 7, 0.7), at + 0.1, 0.3)
    return y


# =====================================================================================
# Trüffelschwein (3.4.7)
# =====================================================================================

def _pig_grunt(dur: float, seed: int, f0: float, rasp: float = 0.35, amp=None) -> np.ndarray:
    """Ein Grunzen aus dem Rüssel: kurze, knarrende Pulse durch einen engen, nasalen Rachen."""
    n = frames_len(dur)
    f = curve(n, [(0.0, f0 * 0.92), (0.3, f0), (1.0, f0 * 0.85)])
    a = curve(n, amp or [(0.0, 0.0), (0.15, 1.0), (0.6, 0.8), (1.0, 0.0)])
    voice = pulse_voice(f, a, seed, "o", size=0.7, jitter=0.06, shimmer=0.22, sub=0.35, breath=0.25, bright=2600.0)
    return saturate(voice, 1.0 + rasp)


def _sniff(dur: float, seed: int, gain: float = 1.0) -> np.ndarray:
    """Ein kurzer Zug durch die Rüsselscheibe: helles, gehauchtes Rauschen, das ansteigt."""
    return swept(dur, [(0.0, 1700.0), (1.0, 2600.0)], 0.9, [(0.0, 0.0), (0.25, gain), (0.7, 0.6 * gain), (1.0, 0.0)],
                 seed, lo=700.0, hi=6000.0, flicker=0.3, flicker_rate=(40.0, 60.0))


def truffle_pig_sniff(seed: int) -> np.ndarray:
    """Es hebt den Rüssel und schnüffelt – drei, vier schnelle Züge, dann ein feuchtes Schnauben – und grunzt zufrieden."""
    r = rng(seed)
    y = np.zeros(int(1.3 * SR))
    at = 0.0
    for k in range(3 + int(r.random() < 0.6)):
        d = r.uniform(0.06, 0.09)
        mix_at(y, _sniff(d, seed + k, 1.0), at, 0.9 - 0.08 * k)
        at += d + r.uniform(0.04, 0.07)
    mix_at(y, snort(0.18, seed + 7, 0.7), at, 0.35)
    mix_at(y, _pig_grunt(r.uniform(0.14, 0.2), seed + 9, r.uniform(105.0, 125.0)), at + 0.2, 0.6)
    return y


def truffle_pig_dig(seed: int) -> np.ndarray:
    """Der Rüssel wühlt in der Erde: dumpfe Stöße, die Krume knirscht und rieselt, dazwischen ein gedämpftes Schnauben."""
    r = rng(seed)
    y = np.zeros(int(0.8 * SR))
    at = 0.0
    for k in range(2 + int(r.random() < 0.5)):
        mix_at(y, thud(0.12, r.uniform(120.0, 150.0), 70.0, seed + k, noise_hi=900.0, grit=0.9), at, 0.45)
        soil = crackle(0.22, seed + 10 + k, 260.0, lo=600.0, hi=3200.0, env=[(0.0, 1.0), (0.4, 0.6), (1.0, 0.0)])
        mix_at(y, filt(soil, "low", 2800.0, SR, 2), at + 0.01, 0.4)
        at += r.uniform(0.18, 0.24)
    mix_at(y, filt(snort(0.2, seed + 5, 0.8), "low", 1800.0, SR, 2), r.uniform(0.1, 0.3), 0.25)
    return y


def truffle_pig_find(seed: int) -> np.ndarray:
    """Gefunden! Ein helles, freudiges Quieken, dann zwei schnelle Grunzer und ein Schnauben."""
    r = rng(seed)
    y = np.zeros(int(1.4 * SR))
    top = r.uniform(520.0, 600.0)
    n = frames_len(r.uniform(0.26, 0.32))
    f = curve(n, [(0.0, top * 0.75), (0.3, top), (0.7, top * 1.05), (1.0, top * 0.8)])
    a = curve(n, [(0.0, 0.0), (0.1, 1.0), (0.7, 0.9), (1.0, 0.0)])
    squeal = pulse_voice(f, a, seed, "e", size=1.35, jitter=0.03, shimmer=0.12, sub=0.1, breath=0.2, bright=5200.0)
    mix_at(y, saturate(squeal, 1.3), 0.0, 1.0)
    at = n / SR + 0.08
    for k in range(2):
        d = r.uniform(0.1, 0.14)
        mix_at(y, _pig_grunt(d, seed + 3 + k, r.uniform(130.0, 150.0) * (1.0 - 0.08 * k), rasp=0.25), at, 0.7)
        at += d + r.uniform(0.05, 0.08)
    mix_at(y, snort(0.22, seed + 8, 0.8), at + 0.05, 0.35)
    return y


# =====================================================================================
# Bluthund (3.4.8)
# =====================================================================================

def _hound_voice(dur: float, seed: int, points, vowels, amp=None, breath: float = 0.25, drive: float = 1.3) -> np.ndarray:
    """Die Stimme eines großen Hundes: tief, voll, mit etwas Atem und Rauheit."""
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.08, 1.0), (0.75, 0.85), (1.0, 0.0)])
    voice = morph_voice(f, a, seed, vowels, 0.82, jitter=0.025, shimmer=0.1, sub=0.15, breath=breath, bright=3400.0)
    return saturate(voice, drive)


def bloodhound_bay(seed: int) -> np.ndarray:
    """Das Geläut: ein kurzer, tiefer Ruf, dann ein langes, klagendes „Ruuuh“, das ansteigt und langsam abfällt."""
    r = rng(seed)
    y = np.zeros(int(2.6 * SR))
    f0 = r.uniform(230.0, 260.0)
    short = r.uniform(0.28, 0.34)
    mix_at(y, _hound_voice(short, seed, [(0.0, f0 * 0.85), (0.25, f0 * 1.05), (1.0, f0 * 0.9)], [(0.0, "a"), (1.0, "o")],
                           amp=[(0.0, 0.0), (0.1, 1.0), (0.6, 0.8), (1.0, 0.0)]), 0.0, 0.8)
    long_d = r.uniform(1.35, 1.6)
    mix_at(y, _hound_voice(long_d, seed + 1, [(0.0, f0 * 0.9), (0.12, f0 * 1.18), (0.45, f0 * 1.22), (0.8, f0 * 1.05), (1.0, f0 * 0.78)],
                           [(0.0, "a"), (0.2, "o"), (0.7, "u"), (1.0, "u")],
                           amp=[(0.0, 0.0), (0.06, 1.0), (0.6, 0.9), (0.85, 0.6), (1.0, 0.0)], breath=0.3), short + 0.12, 1.0)
    return y


def _hound_sniff(dur: float, seed: int, gain: float = 1.0) -> np.ndarray:
    """Ein Zug durch die große, feuchte Hundenase: tiefer als beim Schwein, mit einem Hauch Flattern."""
    return swept(dur, [(0.0, 1200.0), (1.0, 1900.0)], 1.0, [(0.0, 0.0), (0.2, gain), (0.7, 0.55 * gain), (1.0, 0.0)],
                 seed, lo=500.0, hi=5200.0, flicker=0.35, flicker_rate=(35.0, 55.0))


def bloodhound_sniff(seed: int) -> np.ndarray:
    """Er schnüffelt: vier, fünf schnelle, feuchte Züge, dann ein kurzes Ausschnauben."""
    r = rng(seed)
    y = np.zeros(int(1.1 * SR))
    at = 0.0
    for k in range(4 + int(r.random() < 0.5)):
        d = r.uniform(0.05, 0.075)
        mix_at(y, _hound_sniff(d, seed + k, 1.0), at, 0.9 - 0.06 * k)
        at += d + r.uniform(0.035, 0.06)
    mix_at(y, filt(snort(0.2, seed + 9, 0.8), "low", 2400.0, SR, 2), at + 0.02, 0.45)
    return y


# =====================================================================================
# Brieftaube (3.4.9)
# =====================================================================================

def _coo(dur: float, seed: int, points, amp=None, burble: float = 0.5, rate: float = 26.0) -> np.ndarray:
    """Ein Taubenlaut: tief, weich und dumpf („u“), der geblähte Kropf lässt ihn blubbern (rasches Flattern der Lautstärke)."""
    r = rng(seed)
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.15, 1.0), (0.7, 0.85), (1.0, 0.0)])
    t = np.arange(n) / SR
    wobble = 1.0 - burble * 0.5 * (1.0 + np.sin(2.0 * np.pi * (rate + r.uniform(-3.0, 3.0)) * t + r.uniform(0.0, 3.0)))
    voice = morph_voice(f, a * wobble, seed, [(0.0, "u"), (0.5, "o"), (1.0, "u")], 0.95, jitter=0.015, shimmer=0.06, sub=0.08,
                        breath=0.12, bright=1700.0)
    return filt(voice, "low", 2400.0, SR, 2)


def pigeon_coo(seed: int) -> np.ndarray:
    """Das Gurren: „ru-cke-di-guuh“ – zwei, drei kurze Silben, dann ein langes, erst steigendes, dann sinkendes „guuh“."""
    r = rng(seed)
    y = np.zeros(int(1.8 * SR))
    f0 = r.uniform(330.0, 380.0)
    at = 0.0
    for k in range(2 + int(r.random() < 0.5)):
        d = r.uniform(0.09, 0.13)
        lift = 1.0 + 0.07 * k
        mix_at(y, _coo(d, seed + k, [(0.0, f0 * 0.95 * lift), (0.5, f0 * 1.04 * lift), (1.0, f0 * lift)],
                       amp=[(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], burble=0.3), at, 0.6)
        at += d + r.uniform(0.03, 0.06)
    long_d = r.uniform(0.5, 0.62)
    mix_at(y, _coo(long_d, seed + 5, [(0.0, f0 * 1.02), (0.3, f0 * 1.2), (0.6, f0 * 1.08), (1.0, f0 * 0.82)],
                   amp=[(0.0, 0.0), (0.1, 1.0), (0.65, 0.9), (1.0, 0.0)], burble=0.55), at + 0.04, 1.0)
    return y


def _clap(seed: int, gain: float = 1.0) -> np.ndarray:
    """Ein Flügelklatschen: die Schwingen schlagen über dem Rücken zusammen – ein trockener, heller Schlag."""
    return swept(0.045, [(0.0, 2600.0), (1.0, 1700.0)], 1.8, [(0.0, 0.0), (0.08, gain), (0.35, 0.4 * gain), (1.0, 0.0)], seed,
                 lo=500.0, hi=9000.0)


def pigeon_flap(seed: int) -> np.ndarray:
    """Auffliegen: zwei, drei harte Klatscher, dann das schnelle, pfeifende Schwirren der Flügel."""
    r = rng(seed)
    y = np.zeros(int(1.2 * SR))
    at = 0.0
    for k in range(2 + int(r.random() < 0.5)):
        mix_at(y, _clap(seed + k, 1.0 - 0.12 * k), at, 1.0)
        at += r.uniform(0.085, 0.11)
    mix_at(y, wing_flutter(r.uniform(0.6, 0.75), seed + 7, rate=r.uniform(8.5, 10.0), center=1500.0), at - 0.02, 0.7)
    whistle = swept(0.5, [(0.0, 3000.0), (1.0, 2600.0)], 0.4, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)], seed + 9, flicker=0.5,
                    flicker_rate=(16.0, 20.0))
    mix_at(y, whistle, at + 0.05, 0.12)
    return y


def pigeon_hurt(seed: int) -> np.ndarray:
    """Erschreckt: ein kurzes, gepresstes „hrr“, dazu ein hastiges Flattern."""
    r = rng(seed)
    y = np.zeros(int(0.8 * SR))
    f0 = r.uniform(420.0, 480.0)
    mix_at(y, _coo(0.18, seed, [(0.0, f0), (0.4, f0 * 1.15), (1.0, f0 * 0.9)], amp=[(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)],
                   burble=0.85, rate=38.0), 0.0, 1.0)
    mix_at(y, wing_flutter(0.35, seed + 3, rate=r.uniform(10.0, 12.0), center=1400.0), 0.05, 0.55)
    return y


def pigeon_death(seed: int) -> np.ndarray:
    """Ein letztes, sinkendes „ruuh“; die Flügel schlagen noch zweimal."""
    r = rng(seed)
    y = np.zeros(int(1.3 * SR))
    f0 = r.uniform(360.0, 400.0)
    mix_at(y, _coo(0.55, seed, [(0.0, f0 * 1.1), (0.25, f0 * 1.15), (1.0, f0 * 0.62)], burble=0.6, rate=22.0), 0.0, 1.0)
    mix_at(y, wing_flutter(0.4, seed + 4, rate=r.uniform(7.0, 9.0), center=1200.0), 0.2, 0.45)
    return y


# =====================================================================================
# Zyklop (3.5.1)
# =====================================================================================

def _cyclops_voice(dur: float, seed: int, points, vowels, size: float = 0.6, breath: float = 0.4, drive: float = 1.7, amp=None,
                   jitter: float = 0.07) -> np.ndarray:
    """Die Stimme des Zyklopen: ein riesiger Mann – tief, rau und voll, viel Atem darin."""
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.1, 1.0), (0.7, 0.85), (1.0, 0.0)])
    voice = morph_voice(f, a, seed, vowels, size, jitter=jitter, shimmer=0.18, sub=0.35, breath=breath, bright=2600.0)
    return saturate(voice, drive)


def cyclops_ambient(seed: int) -> np.ndarray:
    """Ein tiefes, brummendes Murmeln wie ein Selbstgespräch („hmm … hoh“) – manchmal schnüffelt er vorher (er wittert Menschen)."""
    r = rng(seed)
    y = np.zeros(int(2.8 * SR))
    at = 0.0
    if r.random() < 0.5:
        for k in range(2):
            mix_at(y, snort(0.22, seed + k, 0.8), at, 0.3)
            at += 0.26
        at += 0.1
    base = r.uniform(64.0, 74.0)
    d1 = r.uniform(0.5, 0.7)
    mix_at(y, _cyclops_voice(d1, seed + 3, [(0.0, base * 0.95), (0.4, base * 1.12), (1.0, base * 0.9)], [(0.0, "u"), (0.5, "o"), (1.0, "o")],
                             breath=0.3, drive=1.4), at, 0.9)
    at += d1 + r.uniform(0.08, 0.18)
    d2 = r.uniform(0.6, 0.9)
    mix_at(y, _cyclops_voice(d2, seed + 4, [(0.0, base * 1.05), (0.3, base * 1.18), (1.0, base * 0.82)], [(0.0, "a"), (0.4, "o"), (1.0, "u")],
                             breath=0.35, drive=1.5), at, 1.0)
    return y


def cyclops_snore(seed: int) -> np.ndarray:
    """Ein gewaltiges Schnarchen: beim Einatmen flattert das Gaumensegel (tief und rasselnd), dann pustet er die Luft wieder aus."""
    r = rng(seed)
    y = np.zeros(int(3.2 * SR))
    di = r.uniform(1.1, 1.4)
    n = frames_len(di)
    f = curve(n, [(0.0, 24.0), (0.5, 31.0), (1.0, 26.0)]) * r.uniform(0.9, 1.1)
    a = curve(n, [(0.0, 0.0), (0.25, 0.8), (0.7, 1.0), (1.0, 0.0)])
    rattle = pulse_voice(f, a, seed, "o", size=0.55, jitter=0.25, shimmer=0.4, sub=0.5, breath=0.9, bright=1500.0)
    mix_at(y, saturate(rattle, 1.8), 0.0, 1.0)
    de = r.uniform(0.9, 1.2)
    mix_at(y, gust(de, [(0.0, 500.0), (0.4, 800.0), (1.0, 400.0)], 1.2, [(0.0, 0.0), (0.2, 1.0), (0.6, 0.6), (1.0, 0.0)], seed + 1,
                   flicker=0.3), di + 0.25, 0.4)
    return y


def cyclops_roar(seed: int) -> np.ndarray:
    """Er holt tief Luft – dann brüllt er, lang und gewaltig, dass es über die ganze Insel hallt."""
    r = rng(seed)
    y = np.zeros(int(3.2 * SR))
    mix_at(y, snort(0.35, seed, 1.0), 0.0, 0.35)
    top = r.uniform(95.0, 108.0)
    roar = _cyclops_voice(1.9, seed + 10, [(0.0, top * 0.65), (0.12, top), (0.5, top * 1.08), (0.8, top * 0.9), (1.0, top * 0.6)],
                          [(0.0, "o"), (0.2, "a"), (0.6, "a"), (0.85, "o"), (1.0, "u")], size=0.58, breath=0.55, drive=2.6,
                          amp=[(0.0, 0.0), (0.05, 1.0), (0.6, 0.92), (0.85, 0.5), (1.0, 0.0)])
    mix_at(y, roar, 0.3, 1.0)
    mix_at(y, gust(1.6, [(0.0, 600.0), (0.5, 1000.0), (1.0, 450.0)], 1.5, [(0.0, 0.0), (0.1, 1.0), (0.7, 0.5), (1.0, 0.0)], seed + 11),
           0.32, 0.18)
    return y


def cyclops_hurt(seed: int) -> np.ndarray:
    """Ein kurzes, wütendes „Hruh!“."""
    r = rng(seed)
    top = r.uniform(110.0, 128.0)
    y = np.zeros(int(0.9 * SR))
    mix_at(y, _cyclops_voice(r.uniform(0.35, 0.5), seed, [(0.0, top * 0.8), (0.2, top), (1.0, top * 0.62)], [(0.0, "a"), (0.5, "o"), (1.0, "u")],
                             breath=0.5, drive=2.3, amp=[(0.0, 0.0), (0.06, 1.0), (0.4, 0.8), (1.0, 0.0)]), 0.0, 1.0)
    return y


def cyclops_blind(seed: int) -> np.ndarray:
    """Geblendet: ein langes, gequältes Heulen, das sich überschlägt und bricht – danach keuchendes Schnaufen."""
    r = rng(seed)
    y = np.zeros(int(3.6 * SR))
    top = r.uniform(150.0, 170.0)
    howl = _cyclops_voice(1.8, seed, [(0.0, top * 0.7), (0.1, top), (0.35, top * 1.25), (0.6, top * 1.1), (0.8, top * 0.8), (1.0, top * 0.5)],
                          [(0.0, "a"), (0.3, "a"), (0.6, "o"), (1.0, "u")], size=0.6, breath=0.7, drive=2.8, jitter=0.12,
                          amp=[(0.0, 0.0), (0.04, 1.0), (0.55, 0.95), (0.8, 0.6), (1.0, 0.0)])
    mix_at(y, howl, 0.0, 1.0)
    at = 1.95
    for k in range(2 + int(r.random() < 0.5)):
        mix_at(y, _cyclops_voice(0.3, seed + 5 + k, [(0.0, top * 0.55), (1.0, top * 0.45)], [(0.0, "o"), (1.0, "u")], breath=0.85, drive=1.6,
                                 amp=[(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)]), at, 0.5)
        at += 0.42
    return y


def cyclops_death(seed: int) -> np.ndarray:
    """Ein langes, sinkendes Stöhnen – dann schlägt der gewaltige Leib auf, und Staub wirbelt."""
    r = rng(seed)
    dur = r.uniform(1.8, 2.1)
    y = np.zeros(int((dur + 1.4) * SR))
    mix_at(y, _cyclops_voice(dur, seed, [(0.0, 104.0), (0.2, 116.0), (0.6, 80.0), (1.0, 50.0)], [(0.0, "a"), (0.4, "o"), (1.0, "u")],
                             breath=0.6, drive=1.8, amp=[(0.0, 0.0), (0.08, 1.0), (0.55, 0.8), (0.85, 0.35), (1.0, 0.0)]), 0.0, 1.0)
    fall = dur * 0.85
    mix_at(y, thud(0.8, 52.0, 28.0, seed + 1, noise_hi=320.0, grit=0.55), fall, 1.0)
    mix_at(y, gust(1.0, [(0.0, 2000.0), (1.0, 1200.0)], 1.8, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], seed + 2), fall + 0.04, 0.25)
    return y


def cyclops_step(seed: int) -> np.ndarray:
    """Ein schwerer, barfüßiger Schritt auf Fels: dumpf, dazu ein wenig knirschender Kies."""
    r = rng(seed)
    y = np.zeros(int(0.55 * SR))
    mix_at(y, thud(0.34, r.uniform(54.0, 64.0), 34.0, seed, noise_hi=300.0, grit=0.4), 0.0, 0.7)
    mix_at(y, crackle(0.2, seed + 1, 260.0, lo=900.0, hi=3800.0, env=[(0.0, 1.0), (1.0, 0.0)]), 0.01, 0.2)
    return y


def wild_hunt_horn(seed: int) -> np.ndarray:
    """Das Horn der Wilden Jagd: aus der Ferne, tief und hohl – ein Anstoß, ein langer Ruf, der aufsteigt, und ein fallender Nachruf."""
    r = rng(seed)
    y = np.zeros(int(4.2 * SR))
    f0 = r.uniform(98.0, 108.0)
    short = frames_len(0.34)
    mix_at(y, horn(curve(short, [(0.0, f0 * 0.82), (0.25, f0), (1.0, f0 * 0.98)]),
                   curve(short, [(0.0, 0.0), (0.12, 0.8), (0.7, 0.7), (1.0, 0.0)]), seed), 0.0, 0.7)
    long_n = frames_len(r.uniform(1.6, 1.9))
    mix_at(y, horn(curve(long_n, [(0.0, f0 * 0.84), (0.1, f0), (0.55, f0 * 1.02), (0.75, f0 * 1.33), (1.0, f0 * 1.34)]),
                   curve(long_n, [(0.0, 0.0), (0.06, 0.9), (0.5, 1.0), (0.92, 1.0), (1.0, 0.0)]), seed + 1), 0.46, 1.0)
    tail_n = frames_len(r.uniform(0.9, 1.1))
    mix_at(y, horn(curve(tail_n, [(0.0, f0 * 1.33), (0.3, f0 * 1.3), (1.0, f0 * 0.9)]),
                   curve(tail_n, [(0.0, 0.0), (0.1, 0.85), (0.6, 0.6), (1.0, 0.0)]), seed + 2), 2.35, 0.8)
    # der Sturm trägt ihn
    mix_at(y, gust(3.6, [(0.0, 300.0), (0.5, 520.0), (1.0, 260.0)], 1.6, [(0.0, 0.0), (0.2, 1.0), (0.8, 0.7), (1.0, 0.0)], seed + 3,
                   flicker=0.4), 0.1, 0.12)
    return filt(y, "low", 3000.0, SR, 2)


def wild_hunt_gallop(seed: int) -> np.ndarray:
    """Hufschlag in den Wolken: ein Galopp im Dreitakt, dumpf und hallend, darunter das Grollen des Sturms."""
    r = rng(seed)
    y = np.zeros(int(2.6 * SR))
    stride = r.uniform(0.36, 0.42)
    at = 0.05
    for k in range(5):
        for j, off in enumerate((0.0, 0.085, 0.16)):
            mix_at(y, hoof(seed + 10 * k + j, r.uniform(70.0, 90.0), r.uniform(900.0, 1300.0), 1.4), at + off,
                   (0.55 + 0.2 * (j == 2)) * (0.6 + 0.4 * np.sin(np.pi * (k + 0.5) / 5)))
        at += stride
    mix_at(y, rumble(2.4, seed + 99, 180.0, [(0.0, 0.0), (0.25, 1.0), (0.75, 0.9), (1.0, 0.0)]), 0.0, 0.35)
    return filt(y, "low", 2600.0, SR, 2)


def _ghost_voice(dur: float, seed: int, points, vowels, amp=None, breath: float = 0.85, size: float = 0.7) -> np.ndarray:
    """Eine Geisterstimme: fast nur Atem, ein hohles Heulen ohne Kehle."""
    n = frames_len(dur)
    f = curve(n, points)
    a = curve(n, amp or [(0.0, 0.0), (0.2, 1.0), (0.7, 0.8), (1.0, 0.0)])
    voice = morph_voice(f, a, seed, vowels, size, jitter=0.02, shimmer=0.08, sub=0.0, breath=breath, bright=2200.0)
    return filt(voice, "low", 2400.0, SR, 2)


def wild_hunt_wail(seed: int) -> np.ndarray:
    """Ein Klagen im Wind: eine hohle Stimme heult auf und sinkt, der Sturm pfeift mit."""
    r = rng(seed)
    y = np.zeros(int(3.0 * SR))
    f0 = r.uniform(170.0, 210.0)
    d = r.uniform(1.6, 2.1)
    mix_at(y, _ghost_voice(d, seed, [(0.0, f0 * 0.8), (0.25, f0 * 1.15), (0.6, f0 * 1.05), (1.0, f0 * 0.7)],
                           [(0.0, "u"), (0.4, "o"), (1.0, "u")]), 0.1, 0.8)
    mix_at(y, gust(2.6, [(0.0, 700.0), (0.4, 1400.0), (1.0, 600.0)], 0.8, [(0.0, 0.0), (0.3, 1.0), (0.8, 0.6), (1.0, 0.0)], seed + 1,
                   flicker=0.5), 0.0, 0.35)
    return y


def wild_hunt_hurt(seed: int) -> np.ndarray:
    """Getroffen: ein kalter, zischender Aufschrei, der sofort im Wind verweht."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    f0 = r.uniform(220.0, 260.0)
    mix_at(y, _ghost_voice(r.uniform(0.35, 0.45), seed, [(0.0, f0 * 1.2), (0.2, f0 * 1.35), (1.0, f0 * 0.8)], [(0.0, "a"), (1.0, "o")],
                           amp=[(0.0, 0.0), (0.05, 1.0), (0.5, 0.6), (1.0, 0.0)], breath=0.7), 0.0, 1.0)
    mix_at(y, gust(0.5, [(0.0, 2400.0), (1.0, 1200.0)], 1.0, [(0.0, 0.0), (0.1, 1.0), (1.0, 0.0)], seed + 1), 0.02, 0.3)
    return y


def wild_hunt_death(seed: int) -> np.ndarray:
    """Er vergeht: ein langer Schrei, der in die Höhe steigt und sich im Sturm auflöst, dann ein letzter Windstoß."""
    r = rng(seed)
    y = np.zeros(int(3.4 * SR))
    f0 = r.uniform(180.0, 200.0)
    mix_at(y, _ghost_voice(2.0, seed, [(0.0, f0), (0.3, f0 * 1.4), (0.7, f0 * 1.8), (1.0, f0 * 2.2)], [(0.0, "a"), (0.5, "o"), (1.0, "u")],
                           amp=[(0.0, 0.0), (0.05, 1.0), (0.6, 0.7), (1.0, 0.0)], breath=0.75), 0.0, 1.0)
    mix_at(y, gust(2.6, [(0.0, 600.0), (0.5, 2000.0), (1.0, 3000.0)], 1.4, [(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)], seed + 1, flicker=0.5),
           0.4, 0.4)
    return y


def wild_hunt_charge(seed: int) -> np.ndarray:
    """Der Sturmritt: ein anschwellendes Brausen, das vorbeifegt."""
    r = rng(seed)
    y = np.zeros(int(1.6 * SR))
    mix_at(y, gust(1.3, [(0.0, 300.0), (0.6, 1600.0), (1.0, 500.0)], 1.5, [(0.0, 0.0), (0.6, 1.0), (1.0, 0.0)], seed, flicker=0.2), 0.0, 1.0)
    mix_at(y, rumble(1.2, seed + 1, 160.0, [(0.0, 0.0), (0.5, 1.0), (1.0, 0.0)]), 0.05, 0.4)
    return y


def ghost_hound_bay(seed: int) -> np.ndarray:
    """Das Geläut der Geisterhunde: ein heller, hohler Ruf, lang gezogen, aus der Ferne hallend."""
    r = rng(seed)
    y = np.zeros(int(2.4 * SR))
    f0 = r.uniform(300.0, 340.0)
    short = r.uniform(0.22, 0.28)
    mix_at(y, _hound_voice(short, seed, [(0.0, f0 * 0.85), (0.3, f0 * 1.05), (1.0, f0 * 0.92)], [(0.0, "a"), (1.0, "o")],
                           amp=[(0.0, 0.0), (0.1, 1.0), (0.6, 0.8), (1.0, 0.0)], breath=0.5), 0.0, 0.7)
    long_d = r.uniform(1.2, 1.45)
    mix_at(y, _hound_voice(long_d, seed + 1, [(0.0, f0 * 0.9), (0.15, f0 * 1.25), (0.5, f0 * 1.3), (0.85, f0 * 1.1), (1.0, f0 * 0.8)],
                           [(0.0, "a"), (0.25, "o"), (0.7, "u"), (1.0, "u")],
                           amp=[(0.0, 0.0), (0.06, 1.0), (0.6, 0.9), (0.85, 0.55), (1.0, 0.0)], breath=0.55), short + 0.1, 1.0)
    return filt(y, "low", 2800.0, SR, 2)


def ghost_hound_hurt(seed: int) -> np.ndarray:
    """Ein kurzes Aufjaulen."""
    r = rng(seed)
    y = np.zeros(int(0.7 * SR))
    f0 = r.uniform(420.0, 480.0)
    mix_at(y, _hound_voice(r.uniform(0.18, 0.24), seed, [(0.0, f0 * 1.15), (0.3, f0 * 1.25), (1.0, f0 * 0.8)], [(0.0, "e"), (1.0, "a")],
                           amp=[(0.0, 0.0), (0.08, 1.0), (0.5, 0.7), (1.0, 0.0)], breath=0.5), 0.0, 1.0)
    return y


def ghost_hound_death(seed: int) -> np.ndarray:
    """Ein Winseln, das verweht."""
    r = rng(seed)
    y = np.zeros(int(1.8 * SR))
    f0 = r.uniform(380.0, 420.0)
    mix_at(y, _hound_voice(1.0, seed, [(0.0, f0 * 1.1), (0.4, f0), (1.0, f0 * 0.6)], [(0.0, "e"), (0.5, "u"), (1.0, "u")],
                           amp=[(0.0, 0.0), (0.1, 1.0), (0.7, 0.5), (1.0, 0.0)], breath=0.7), 0.0, 1.0)
    mix_at(y, gust(1.2, [(0.0, 800.0), (1.0, 2600.0)], 1.0, [(0.0, 0.0), (0.4, 1.0), (1.0, 0.0)], seed + 1), 0.3, 0.3)
    return y


def cyclops_throw(seed: int) -> np.ndarray:
    """Ein gepresstes „Hraah!“ aus voller Kraft und das Sausen des Arms."""
    r = rng(seed)
    y = np.zeros(int(1.0 * SR))
    top = r.uniform(112.0, 126.0)
    mix_at(y, _cyclops_voice(0.42, seed, [(0.0, top * 0.85), (0.25, top), (1.0, top * 0.7)], [(0.0, "a"), (1.0, "o")], breath=0.7, drive=2.6,
                             amp=[(0.0, 0.0), (0.05, 1.0), (0.5, 0.7), (1.0, 0.0)]), 0.0, 0.9)
    mix_at(y, gust(0.4, [(0.0, 280.0), (0.7, 1000.0), (1.0, 600.0)], 1.4, [(0.0, 0.0), (0.7, 1.0), (1.0, 0.0)], seed + 1, flicker=0.15),
           0.06, 0.45)
    return y


# =====================================================================================
# Tabelle
# =====================================================================================

# Name: (Erzeuger, Varianten, Raum (Nachhall s, Anteil) oder None, Lautheit in LUFS, Ordner – siehe FOLDERS)
SYNTH = {
    "cave_troll_ambient": (troll_ambient, 5, (0.6, 0.12), -20.0, "beast"),
    "cave_troll_hurt": (troll_hurt, 5, (0.5, 0.1), -16.5, "beast"),
    "cave_troll_death": (troll_death, 2, (0.8, 0.14), -16.0, "beast"),
    "cave_troll_petrify": (troll_petrify, 3, (0.7, 0.12), -17.5, "beast"),
    "cave_troll_smash": (troll_smash, 3, (0.6, 0.1), -15.5, "beast"),
    "cave_troll_step": (troll_step, 4, None, -21.0, "beast"),
    "lindworm_ambient": (worm_ambient, 4, (0.5, 0.1), -20.0, "beast"),
    "lindworm_bite": (worm_bite, 3, (0.4, 0.08), -17.0, "beast"),
    "lindworm_hurt": (worm_hurt, 4, (0.5, 0.1), -16.5, "beast"),
    "lindworm_death": (worm_death, 2, (0.8, 0.14), -16.0, "beast"),
    "lindworm_slither": (worm_slither, 4, None, -23.0, "beast"),
    # seit 1.1.4
    "deer_ambient": (deer_ambient, 5, (0.5, 0.1), -24.0, "beast"),
    "deer_hurt": (deer_hurt, 3, (0.4, 0.08), -19.0, "beast"),
    "deer_death": (deer_death, 2, (0.6, 0.1), -19.0, "beast"),
    "deer_step": (deer_step, 5, None, -27.0, "beast"),
    "primeval_elk_ambient": (elk_ambient, 4, (0.7, 0.12), -21.0, "beast"),
    "primeval_elk_bugle": (elk_bugle, 3, (2.2, 0.28), -15.0, "beast"),
    "primeval_elk_angry": (elk_angry, 3, (0.6, 0.1), -17.0, "beast"),
    "primeval_elk_hurt": (elk_hurt, 4, (0.6, 0.1), -17.0, "beast"),
    "primeval_elk_death": (elk_death, 2, (0.9, 0.14), -16.0, "beast"),
    "primeval_elk_eat": (elk_eat, 3, None, -25.0, "beast"),
    "primeval_elk_impact": (elk_impact, 3, (0.5, 0.1), -16.0, "beast"),
    "primeval_elk_step": (elk_step, 5, None, -23.0, "beast"),
    "goose_ambient": (goose_ambient, 4, (0.4, 0.08), -19.0, "beast"),
    "goose_hiss": (goose_hiss, 3, (0.4, 0.08), -20.0, "beast"),
    "goose_hurt": (goose_hurt, 3, (0.4, 0.08), -17.0, "beast"),
    "goose_death": (goose_death, 2, (0.5, 0.1), -17.0, "beast"),
    "flamingo_hurt": (flamingo_hurt, 3, (0.4, 0.08), -17.0, "beast"),
    "flamingo_death": (flamingo_death, 2, (0.5, 0.1), -17.0, "beast"),
    "mire_snapper_ambient": (snapper_ambient, 4, (0.5, 0.1), -23.0, "beast"),
    "mire_snapper_hiss": (snapper_hiss, 3, (0.4, 0.08), -18.0, "beast"),
    "mire_snapper_snap": (snapper_snap, 3, (0.3, 0.06), -16.0, "beast"),
    "mire_snapper_hurt": (snapper_hurt, 3, (0.4, 0.08), -18.0, "beast"),
    "mire_snapper_death": (snapper_death, 2, (0.6, 0.1), -17.0, "beast"),
    "mire_snapper_step": (snapper_step, 4, None, -24.0, "beast"),
    "command_baton": (baton_command, 3, (1.4, 0.2), -19.0, "item"),
    "shark_bite": (shark_bite, 3, (0.5, 0.12), -16.0, "sea"),
    "shark_hurt": (shark_hurt, 3, (0.5, 0.12), -18.0, "sea"),
    "shark_death": (shark_death, 2, (0.8, 0.15), -18.0, "sea"),
    "anglerfish_bite": (angler_bite, 3, (0.6, 0.15), -17.0, "sea"),
    "anglerfish_snap": (angler_snap, 3, (0.5, 0.12), -18.0, "sea"),
    "anglerfish_hurt": (angler_hurt, 3, (0.6, 0.15), -19.0, "sea"),
    "anglerfish_death": (angler_death, 2, (1.0, 0.2), -18.0, "sea"),
    "manta_ray_leap": (manta_leap, 3, (0.5, 0.1), -18.0, "sea"),
    "manta_ray_splash": (manta_splash, 3, (0.6, 0.12), -15.0, "sea"),
    "manta_ray_hurt": (manta_hurt, 3, (0.6, 0.15), -20.0, "sea"),
    "manta_ray_death": (manta_death, 2, (1.0, 0.2), -19.0, "sea"),
    "giant_crab_step": (crab_step, 4, None, -25.0, "sea"),
    "glow_jellyfish_hurt": (jelly_hurt, 3, (0.8, 0.2), -21.0, "sea"),
    "glow_jellyfish_death": (jelly_death, 2, (1.2, 0.25), -20.0, "sea"),
    "void_maw_bite": (maw_bite, 3, (1.4, 0.25), -16.0, "void"),
    "void_maw_hurt": (maw_hurt, 3, (1.2, 0.2), -17.0, "void"),
    "void_maw_death": (maw_death, 1, (2.0, 0.3), -16.0, "void"),
    # seit 3.4.0: der Basilisk
    "basilisk_ambient": (basilisk_ambient, 4, (0.6, 0.12), -21.0, "beast"),
    "basilisk_rear": (basilisk_rear, 3, (0.7, 0.14), -16.0, "beast"),
    "basilisk_gaze": (basilisk_gaze, 2, (1.6, 0.25), -19.0, "beast"),
    "basilisk_bite": (basilisk_bite, 3, (0.4, 0.08), -17.0, "beast"),
    "basilisk_hurt": (basilisk_hurt, 4, (0.5, 0.1), -16.5, "beast"),
    "basilisk_death": (basilisk_death, 2, (0.9, 0.15), -16.0, "beast"),
    "basilisk_step": (basilisk_step, 4, None, -24.0, "beast"),
    "stone_petrify": (stone_petrify, 3, (0.6, 0.12), -17.0, "beast"),
    "stone_crumble": (stone_crumble, 3, (0.6, 0.12), -16.5, "beast"),
    "basilisk_eye_glare": (basilisk_eye_glare, 2, (1.2, 0.2), -18.0, "item"),
    "mimic_ambient": (mimic_ambient, 3, (0.5, 0.1), -22.0, "beast"),
    "mimic_chomp": (mimic_chomp, 3, (0.4, 0.08), -16.5, "beast"),
    "mimic_roar": (mimic_roar, 2, (0.6, 0.12), -16.0, "beast"),
    "mimic_hurt": (mimic_hurt, 3, (0.4, 0.08), -17.0, "beast"),
    "mimic_death": (mimic_death, 2, (0.7, 0.12), -16.5, "beast"),
    "mimic_step": (mimic_step, 4, None, -25.0, "beast"),
    "mimic_munch": (mimic_munch, 2, (0.4, 0.08), -18.0, "beast"),
    "mimic_creak": (mimic_creak, 3, (0.5, 0.1), -24.0, "beast"),
    "kobold_ambient": (kobold_ambient, 4, (0.4, 0.08), -24.0, "beast"),
    "kobold_giggle": (kobold_giggle, 3, (0.4, 0.08), -21.0, "beast"),
    "kobold_snatch": (kobold_snatch, 3, (0.3, 0.06), -20.0, "beast"),
    "kobold_hurt": (kobold_hurt, 3, (0.3, 0.06), -18.0, "beast"),
    "kobold_death": (kobold_death, 2, (0.5, 0.1), -18.0, "beast"),
    "kobold_step": (kobold_step, 4, None, -28.0, "beast"),
    "kobold_dig": (kobold_dig, 3, (0.4, 0.1), -20.0, "beast"),
    "yeti_ambient": (yeti_ambient, 4, (0.7, 0.1), -21.0, "beast"),
    "yeti_roar": (yeti_roar, 2, (1.2, 0.18), -14.5, "beast"),
    "yeti_hurt": (yeti_hurt, 3, (0.6, 0.1), -16.5, "beast"),
    "yeti_death": (yeti_death, 2, (0.9, 0.14), -16.0, "beast"),
    "yeti_step": (yeti_step, 4, None, -22.0, "beast"),
    "yeti_throw": (yeti_throw, 3, (0.6, 0.1), -16.5, "beast"),
    "ice_chunk_shatter": (ice_chunk_shatter, 3, (0.6, 0.1), -16.0, "beast"),
    "mammoth_ambient": (mammoth_ambient, 4, (0.6, 0.1), -21.0, "beast"),
    "mammoth_trumpet": (mammoth_trumpet, 3, (1.4, 0.2), -14.5, "beast"),
    "mammoth_hurt": (mammoth_hurt, 3, (0.6, 0.1), -16.5, "beast"),
    "mammoth_death": (mammoth_death, 2, (1.0, 0.15), -15.5, "beast"),
    "mammoth_step": (mammoth_step, 4, None, -21.0, "beast"),
    "mammoth_stomp": (mammoth_stomp, 3, (0.8, 0.12), -14.5, "beast"),
    "mammoth_eat": (mammoth_eat, 3, (0.4, 0.08), -20.0, "beast"),
    "giant_turtle_ambient": (giant_turtle_ambient, 4, (0.6, 0.1), -22.0, "sea"),
    "giant_turtle_hurt": (giant_turtle_hurt, 3, (0.5, 0.1), -18.0, "sea"),
    "giant_turtle_death": (giant_turtle_death, 2, (0.8, 0.12), -17.0, "sea"),
    "giant_turtle_swim": (giant_turtle_swim, 4, (0.6, 0.12), -24.0, "sea"),
    "giant_turtle_dash": (giant_turtle_dash, 3, (0.7, 0.14), -17.0, "sea"),
    "giant_turtle_dash_ready": (giant_turtle_dash_ready, 2, (0.5, 0.1), -24.0, "sea"),
    "giant_turtle_eat": (giant_turtle_eat, 3, (0.4, 0.08), -20.0, "sea"),
    "giant_turtle_step": (giant_turtle_step, 4, None, -22.0, "sea"),
    "giant_turtle_hide": (giant_turtle_hide, 3, (0.5, 0.1), -17.0, "sea"),
    "centaur_ambient": (centaur_ambient, 4, (0.6, 0.1), -23.0, "beast"),
    "centaur_hurt": (centaur_hurt, 3, (0.5, 0.1), -17.0, "beast"),
    "centaur_death": (centaur_death, 2, (0.8, 0.12), -16.5, "beast"),
    "centaur_horn": (centaur_horn, 2, (1.6, 0.24), -15.0, "beast"),
    "centaur_gift": (centaur_gift, 3, (0.5, 0.1), -19.0, "beast"),
    "truffle_pig_sniff": (truffle_pig_sniff, 4, (0.4, 0.08), -22.0, "beast"),
    "truffle_pig_dig": (truffle_pig_dig, 4, (0.3, 0.06), -22.0, "beast"),
    "truffle_pig_find": (truffle_pig_find, 3, (0.5, 0.1), -18.5, "beast"),
    "bloodhound_bay": (bloodhound_bay, 3, (1.4, 0.22), -15.5, "beast"),
    "bloodhound_sniff": (bloodhound_sniff, 4, (0.4, 0.08), -22.0, "beast"),
    "pigeon_coo": (pigeon_coo, 4, (0.5, 0.1), -22.0, "beast"),
    "pigeon_flap": (pigeon_flap, 3, (0.3, 0.06), -20.0, "beast"),
    "pigeon_hurt": (pigeon_hurt, 3, (0.4, 0.08), -19.5, "beast"),
    "pigeon_death": (pigeon_death, 2, (0.5, 0.1), -19.5, "beast"),
    "cyclops_ambient": (cyclops_ambient, 4, (0.7, 0.12), -20.0, "beast"),
    "cyclops_snore": (cyclops_snore, 3, (0.8, 0.16), -21.0, "beast"),
    "cyclops_roar": (cyclops_roar, 2, (1.3, 0.2), -14.0, "beast"),
    "cyclops_hurt": (cyclops_hurt, 3, (0.6, 0.1), -16.0, "beast"),
    "cyclops_blind": (cyclops_blind, 2, (1.2, 0.18), -14.5, "beast"),
    "cyclops_death": (cyclops_death, 2, (1.0, 0.15), -15.0, "beast"),
    "cyclops_step": (cyclops_step, 4, None, -20.0, "beast"),
    "cyclops_throw": (cyclops_throw, 3, (0.6, 0.1), -16.0, "beast"),
    "wild_hunt_horn": (wild_hunt_horn, 2, (2.4, 0.34), -14.0, "beast"),
    "wild_hunt_gallop": (wild_hunt_gallop, 3, (1.8, 0.3), -17.0, "beast"),
    "wild_hunt_wail": (wild_hunt_wail, 4, (1.8, 0.3), -21.0, "beast"),
    "wild_hunt_hurt": (wild_hunt_hurt, 3, (1.0, 0.2), -17.0, "beast"),
    "wild_hunt_death": (wild_hunt_death, 2, (2.0, 0.3), -15.5, "beast"),
    "wild_hunt_charge": (wild_hunt_charge, 3, (1.0, 0.16), -16.0, "beast"),
    "ghost_hound_bay": (ghost_hound_bay, 3, (2.0, 0.32), -16.0, "beast"),
    "ghost_hound_hurt": (ghost_hound_hurt, 3, (0.8, 0.16), -18.0, "beast"),
    "ghost_hound_death": (ghost_hound_death, 2, (1.4, 0.24), -17.0, "beast"),
}

# Ereignis: (Klang, Reichweite in Blöcken)
EVENTS = {
    "entity.cave_troll.ambient": ("cave_troll_ambient", 24),
    "entity.cave_troll.hurt": ("cave_troll_hurt", 24),
    "entity.cave_troll.death": ("cave_troll_death", 32),
    "entity.cave_troll.petrify": ("cave_troll_petrify", 24),
    "entity.cave_troll.smash": ("cave_troll_smash", 24),
    "entity.cave_troll.step": ("cave_troll_step", 16),
    "entity.lindworm.ambient": ("lindworm_ambient", 20),
    "entity.lindworm.bite": ("lindworm_bite", 20),
    "entity.lindworm.hurt": ("lindworm_hurt", 20),
    "entity.lindworm.death": ("lindworm_death", 24),
    "entity.lindworm.slither": ("lindworm_slither", 12),
    "entity.deer.ambient": ("deer_ambient", 16),
    "entity.deer.hurt": ("deer_hurt", 16),
    "entity.deer.death": ("deer_death", 16),
    "entity.deer.step": ("deer_step", 12),
    "entity.primeval_elk.ambient": ("primeval_elk_ambient", 24),
    "entity.primeval_elk.bugle": ("primeval_elk_bugle", 64),
    "entity.primeval_elk.angry": ("primeval_elk_angry", 24),
    "entity.primeval_elk.hurt": ("primeval_elk_hurt", 24),
    "entity.primeval_elk.death": ("primeval_elk_death", 32),
    "entity.primeval_elk.eat": ("primeval_elk_eat", 12),
    "entity.primeval_elk.impact": ("primeval_elk_impact", 24),
    "entity.primeval_elk.step": ("primeval_elk_step", 16),
    "entity.goose.ambient": ("goose_ambient", 24),
    "entity.goose.hiss": ("goose_hiss", 16),
    "entity.goose.hurt": ("goose_hurt", 16),
    "entity.goose.death": ("goose_death", 16),
    "entity.flamingo.hurt": ("flamingo_hurt", 16),
    "entity.flamingo.death": ("flamingo_death", 16),
    "entity.mire_snapper.ambient": ("mire_snapper_ambient", 16),
    "entity.mire_snapper.hiss": ("mire_snapper_hiss", 16),
    "entity.mire_snapper.snap": ("mire_snapper_snap", 16),
    "entity.mire_snapper.hurt": ("mire_snapper_hurt", 16),
    "entity.mire_snapper.death": ("mire_snapper_death", 20),
    "entity.mire_snapper.step": ("mire_snapper_step", 12),
    "item.command_baton.command": ("command_baton", 24),
    "entity.shark.bite": ("shark_bite", 20),
    "entity.shark.hurt": ("shark_hurt", 20),
    "entity.shark.death": ("shark_death", 24),
    "entity.anglerfish.bite": ("anglerfish_bite", 20),
    "entity.anglerfish.snap": ("anglerfish_snap", 16),
    "entity.anglerfish.hurt": ("anglerfish_hurt", 16),
    "entity.anglerfish.death": ("anglerfish_death", 20),
    "entity.manta_ray.leap": ("manta_ray_leap", 32),
    "entity.manta_ray.splash": ("manta_ray_splash", 48),
    "entity.manta_ray.hurt": ("manta_ray_hurt", 20),
    "entity.manta_ray.death": ("manta_ray_death", 24),
    "entity.giant_crab.step": ("giant_crab_step", 12),
    "entity.glow_jellyfish.hurt": ("glow_jellyfish_hurt", 12),
    "entity.glow_jellyfish.death": ("glow_jellyfish_death", 16),
    "entity.void_maw.bite": ("void_maw_bite", 24),
    "entity.void_maw.hurt": ("void_maw_hurt", 24),
    "entity.void_maw.death": ("void_maw_death", 32),
    "entity.basilisk.ambient": ("basilisk_ambient", 20),
    "entity.basilisk.rear": ("basilisk_rear", 32),
    "entity.basilisk.gaze": ("basilisk_gaze", 32),
    "entity.basilisk.bite": ("basilisk_bite", 16),
    "entity.basilisk.hurt": ("basilisk_hurt", 20),
    "entity.basilisk.death": ("basilisk_death", 24),
    "entity.basilisk.step": ("basilisk_step", 12),
    "entity.basilisk.petrify": ("stone_petrify", 20),
    "entity.basilisk.crumble": ("stone_crumble", 20),
    "item.basilisk_eye.glare": ("basilisk_eye_glare", 16),
    "entity.mimic.ambient": ("mimic_ambient", 16),
    "entity.mimic.chomp": ("mimic_chomp", 16),
    "entity.mimic.roar": ("mimic_roar", 24),
    "entity.mimic.hurt": ("mimic_hurt", 16),
    "entity.mimic.death": ("mimic_death", 20),
    "entity.mimic.step": ("mimic_step", 10),
    "entity.mimic.munch": ("mimic_munch", 12),
    "entity.mimic.creak": ("mimic_creak", 10),
    "entity.kobold.ambient": ("kobold_ambient", 12),
    "entity.kobold.giggle": ("kobold_giggle", 16),
    "entity.kobold.snatch": ("kobold_snatch", 12),
    "entity.kobold.hurt": ("kobold_hurt", 16),
    "entity.kobold.death": ("kobold_death", 16),
    "entity.kobold.step": ("kobold_step", 8),
    "entity.kobold.dig": ("kobold_dig", 16),
    "entity.yeti.ambient": ("yeti_ambient", 20),
    "entity.yeti.roar": ("yeti_roar", 48),
    "entity.yeti.hurt": ("yeti_hurt", 20),
    "entity.yeti.death": ("yeti_death", 24),
    "entity.yeti.step": ("yeti_step", 14),
    "entity.yeti.throw": ("yeti_throw", 20),
    "entity.ice_chunk.shatter": ("ice_chunk_shatter", 20),
    "entity.mammoth.ambient": ("mammoth_ambient", 24),
    "entity.mammoth.trumpet": ("mammoth_trumpet", 64),
    "entity.mammoth.hurt": ("mammoth_hurt", 24),
    "entity.mammoth.death": ("mammoth_death", 32),
    "entity.mammoth.step": ("mammoth_step", 16),
    "entity.mammoth.stomp": ("mammoth_stomp", 32),
    "entity.mammoth.eat": ("mammoth_eat", 12),
    "entity.giant_turtle.ambient": ("giant_turtle_ambient", 16),
    "entity.giant_turtle.hurt": ("giant_turtle_hurt", 16),
    "entity.giant_turtle.death": ("giant_turtle_death", 20),
    "entity.giant_turtle.swim": ("giant_turtle_swim", 16),
    "entity.giant_turtle.dash": ("giant_turtle_dash", 20),
    "entity.giant_turtle.dash_ready": ("giant_turtle_dash_ready", 10),
    "entity.giant_turtle.eat": ("giant_turtle_eat", 12),
    "entity.giant_turtle.step": ("giant_turtle_step", 10),
    "entity.giant_turtle.hide": ("giant_turtle_hide", 16),
    "entity.centaur.ambient": ("centaur_ambient", 16),
    "entity.centaur.hurt": ("centaur_hurt", 16),
    "entity.centaur.death": ("centaur_death", 24),
    "entity.centaur.horn": ("centaur_horn", 64),
    "entity.centaur.gift": ("centaur_gift", 16),
    "entity.truffle_pig.sniff": ("truffle_pig_sniff", 12),
    "entity.truffle_pig.dig": ("truffle_pig_dig", 12),
    "entity.truffle_pig.find": ("truffle_pig_find", 16),
    "entity.bloodhound.bay": ("bloodhound_bay", 64),
    "entity.bloodhound.sniff": ("bloodhound_sniff", 12),
    "entity.carrier_pigeon.coo": ("pigeon_coo", 16),
    "entity.carrier_pigeon.flap": ("pigeon_flap", 16),
    "entity.carrier_pigeon.hurt": ("pigeon_hurt", 16),
    "entity.carrier_pigeon.death": ("pigeon_death", 16),
    "entity.cyclops.ambient": ("cyclops_ambient", 24),
    "entity.cyclops.snore": ("cyclops_snore", 16),
    "entity.cyclops.roar": ("cyclops_roar", 64),
    "entity.cyclops.hurt": ("cyclops_hurt", 24),
    "entity.cyclops.blind": ("cyclops_blind", 48),
    "entity.cyclops.death": ("cyclops_death", 32),
    "entity.cyclops.step": ("cyclops_step", 16),
    "entity.cyclops.throw": ("cyclops_throw", 24),
    "entity.wild_hunt.horn": ("wild_hunt_horn", 128),
    "entity.wild_hunt.gallop": ("wild_hunt_gallop", 64),
    "entity.wild_hunt.wail": ("wild_hunt_wail", 32),
    "entity.wild_hunt.hurt": ("wild_hunt_hurt", 24),
    "entity.wild_hunt.death": ("wild_hunt_death", 48),
    "entity.wild_hunt.charge": ("wild_hunt_charge", 32),
    "entity.ghost_hound.bay": ("ghost_hound_bay", 64),
    "entity.ghost_hound.hurt": ("ghost_hound_hurt", 16),
    "entity.ghost_hound.death": ("ghost_hound_death", 24),
}


def files_of(name: str) -> list[str]:
    folder = FOLDERS[SYNTH[name][4]]
    return [f"kingdomsatwar:{folder}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level, folder = SYNTH[name]
    out = SOUNDS / FOLDERS[folder]
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = fn(5300 + i * 43 + zlib.crc32(name.encode()) % 983)
        if space is not None:
            x = apply_room(x, room(SR, space[0], 2100 + i, stereo=False, damping=6000), space[1])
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
    print(f"  {name}: {count} Varianten")
    return files_of(name)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--preview", type=Path, help="Ordner für Spektrogramme")
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (die übrigen Dateien bleiben)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    rendered = {name: render(name, args.preview) if not args.only or name in args.only else files_of(name) for name in SYNTH}
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for key, (sound, reach) in EVENTS.items():
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": reach} for f in rendered[sound]],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(EVENTS)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
