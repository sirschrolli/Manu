#!/usr/bin/env python3
"""
Erzeugt die Klänge Schrollis des Schöpfers, seiner Seraphlinge, des Altars und des Zepters: Chöre (schwebende, verstimmte
Stimmen durch Vokalformanten), Glocken, kristallene Funken, Lichtsäulen, Strahlen, der Sog der Weltkugel, das Anhalten und
Weiterlaufen der Zeit, „Es werde Licht!“, die Supernova, die Welten und ihre Einschläge. Alles entsteht aus Rauschen und
Tönen (siehe ambience_dsp.py); es werden keine Minecraft-Dateien kopiert.

Aufruf (aus dem Projektordner):
    python3 tools/audio/creator_sounds.py [--only name ...]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/creator/<name><n>.ogg
    Einträge "entity.schrolli.*", "entity.seraphling.*", "block.creator_altar.*", "item.creator_scepter.cast" in sounds.json
"""
from __future__ import annotations

import argparse
import json
import sys
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

from ambience_dsp import (apply_room, bell, env_ad, env_asr, fade_edges, filt, fit_level, glide, rng, room, saw,  # noqa: E402
                          soft_clip, tone, trim_tail)
from ambience_dsp import audible_bass  # noqa: E402
from dsp import write_ogg  # noqa: E402
from star_sounds import choir, horn, mix_at, noise, shimmer, thud, whoosh  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/sounds/creator"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
SR = 44100

# Akkorde (Hz): C-Dur, a-Moll, F-Dur, G-Dur, D-Dur (je in der mittleren Lage)
CHORDS = [
    [261.6, 329.6, 392.0, 523.3],
    [220.0, 261.6, 329.6, 440.0],
    [174.6, 220.0, 261.6, 349.2],
    [196.0, 246.9, 293.7, 392.0],
    [293.7, 370.0, 440.0, 587.3],
]


def n_of(seconds: float) -> int:
    return int(seconds * SR)


def env_swell(n: int, attack: float, release: float, peak: float = 0.5) -> np.ndarray:
    t = np.linspace(0.0, 1.0, n)
    up = np.clip(t / max(1e-3, peak), 0, 1) ** attack
    down = np.clip((1.0 - t) / max(1e-3, 1.0 - peak), 0, 1) ** release
    return np.minimum(up, down)


def tape(n: int, f0: float, f1: float, seed: int) -> np.ndarray:
    """Ein Bandstopp/-start: ein Akkord, dessen Tonhöhe abwärts (oder aufwärts) gleitet."""
    y = np.zeros(n)
    for f in (f0, f0 * 1.26, f0 * 1.5):
        y += saw(glide(n, f, f * f1 / f0, 2.0 if f1 < f0 else 0.5), np.ones(n), SR, partials=14, rolloff=1.4)
    return filt(y, "low", 3000, SR, 2) * 0.4 + filt(noise(n, seed), "band", [300, 2000], SR, 2) * 0.05


# =====================================================================================
# Warme Bausteine (seit 0.76): tiefe Glocken, dunkler Chor, weiches Glas, Luft statt Zischen – nichts Grelles
# =====================================================================================

def lp(y: np.ndarray, f: float = 3000.0, order: int = 2) -> np.ndarray:
    return filt(y, "low", f, SR, order)


def dark_choir(n: int, freqs: list[float], seed: int, vowel: str = "o") -> np.ndarray:
    """Ein dunkler, weicher Chor: die Stimmen tief gefiltert, darunter ein runder Grundton."""
    c = choir(n, freqs, seed, vowel)
    body = np.zeros(n)
    for f in freqs:
        body += tone(np.full(n, f), np.ones(n), SR, harmonics=((1, 1.0), (2, 0.18)))
    return lp(c, 1700.0) * 0.9 + body / max(1, len(freqs)) * 0.12


def warm_bell(f0: float, dur: float, seed: int, decay: float = 1.0) -> np.ndarray:
    """Eine tiefe, runde Glocke (fast harmonisch, die hohen Teiltöne leise)."""
    return lp(bell(f0, dur, SR, ratios=(1.0, 2.0, 3.0, 4.2), amps=(1.0, 0.3, 0.1, 0.04), decay=decay, seed=seed), 2400.0)


def soft_glass(f0: float, dur: float, seed: int, decay: float = 1.8) -> np.ndarray:
    """Weiches Glas in der Mittellage (statt splitternder Kristalle)."""
    return lp(bell(f0, dur, SR, ratios=(1.0, 2.0, 2.97), amps=(1.0, 0.16, 0.04), decay=decay, seed=seed), 2000.0)


def air(n: int, seed: int, f0: float, f1: float, q: float = 0.9) -> np.ndarray:
    """Ein Luftzug in tiefer und mittlerer Lage."""
    return lp(whoosh(n, seed, f0, f1, q), 1700.0)


def glow(n: int, seed: int, density: float = 16.0) -> np.ndarray:
    """Ein leises, warmes Funkeln (nicht über 3,5 kHz)."""
    return lp(shimmer(n, seed, density, 1200.0, 3400.0), 3000.0) * 0.35


def low_metal(f0: float, dur: float, seed: int, decay: float = 0.3) -> np.ndarray:
    """Gedämpftes Metall: eine Klinge, die auf etwas trifft (unharmonisch, aber rasch und tief gefiltert)."""
    return lp(bell(f0, dur, SR, ratios=(1.0, 2.41, 3.87, 5.2), amps=(1.0, 0.45, 0.2, 0.08), decay=decay, seed=seed), 1900.0)


def tape(n: int, f0: float, f1: float, seed: int) -> np.ndarray:
    """Ein Bandstopp/-start: ein Akkord, dessen Tonhöhe gleitet (weich gefiltert)."""
    y = np.zeros(n)
    for f in (f0, f0 * 1.26, f0 * 1.5):
        y += saw(glide(n, f, f * f1 / f0, 2.0 if f1 < f0 else 0.5), np.ones(n), SR, partials=10, rolloff=1.6)
    return lp(y, 1300.0) * 0.4 + lp(filt(noise(n, seed), "band", [150, 900], SR, 2), 1000.0) * 0.04


# Akkorde eine Oktave tiefer als früher (C, a, F, G, D)
LOW_CHORDS = [[f * 0.5 for f in chord] for chord in CHORDS]


# =====================================================================================
# Schrolli
# =====================================================================================

def ambient(seed: int) -> np.ndarray:
    n = n_of(2.8)
    chord = LOW_CHORDS[seed % 3][:3]
    return dark_choir(n, chord, seed, "o") * env_swell(n, 1.6, 1.3, 0.45) * 0.8 + glow(n, seed + 1, 6.0)


def hurt(seed: int) -> np.ndarray:
    n = n_of(0.9)
    f = 196.0 * (1.0 + (seed % 3) * 0.06)
    y = thud(n, 95, 55, 0.25) * 0.7
    mix_at(y, low_metal(f, 0.9, seed, 0.35) * 0.55, 0.0)
    y += dark_choir(n, [f * 0.75, f * 0.9], seed + 1, "o") * env_ad(n, SR, 0.01, 0.35) * 0.35
    return y


def death(seed: int) -> np.ndarray:
    n = n_of(6.5)
    t = np.linspace(0, 1, n)
    y = dark_choir(n, [65.4, 98.0, 130.8, 196.0], seed, "o") * (1.0 - t) ** 1.1 * 0.8
    y += glow(n, seed + 3, 12.0) * (1.0 - t)
    mix_at(y, warm_bell(65.4, 5.0, seed + 5, 0.6) * 0.9, 0.0)
    mix_at(y, air(n_of(2.2), seed + 7, 900, 160) * env_ad(n_of(2.2), SR, 1.6, 0.5) * 0.4, 3.6)
    return y


def awaken(seed: int) -> np.ndarray:
    n = n_of(5.2)
    t = np.linspace(0, 1, n)
    y = np.zeros(n)
    for k, f in enumerate([65.4, 98.0, 130.8, 164.8, 196.0, 261.6]):
        y += dark_choir(n, [f], seed + k, "o") * np.clip((t - k * 0.06) * 2.2, 0, 1) ** 1.5 * 0.24
    y += glow(n, seed + 9, 14.0) * t
    mix_at(y, lp(horn(n_of(1.6), 261.6, 261.6, seed), 1400.0) * 0.3, 3.4)
    mix_at(y, warm_bell(130.8, 2.0, seed + 11, 1.0) * 0.9, 3.4)
    mix_at(y, thud(n_of(1.6), 70, 38, 1.2) * 0.9, 3.4)
    return y


def ascend(seed: int) -> np.ndarray:
    n = n_of(6.4)
    t = np.linspace(0, 1, n)
    y = np.zeros(n)
    for k, f in enumerate([55.0, 82.4, 110.0, 138.6, 164.8, 220.0]):
        gl = glide(n, f, f * 2.0, 1.6)
        y += lp(saw(gl, np.ones(n), SR, partials=10, rolloff=1.6), 1200.0) * 0.07 * np.clip(t * 1.4, 0, 1)
        y += dark_choir(n, [f * 2], seed + k, "o") * 0.12 * t ** 1.5
    y += filt(noise(n, seed + 4), "low", 110, SR, 2) * t ** 2 * 1.6
    y += glow(n, seed + 6, 18.0) * t
    y = filt(y, "high", 35, SR, 2)
    boom = thud(n_of(2.6), 85, 28, 2.0) * 1.4 + lp(noise(n_of(2.6), seed + 8), 600.0) * env_ad(n_of(2.6), SR, 0.008, 1.4)
    mix_at(y, boom, 5.0)
    mix_at(y, warm_bell(261.6, 2.4, seed + 10, 0.9) * 0.7, 5.0)
    return y


def voice(seed: int) -> np.ndarray:
    n = n_of(1.6)
    chord = LOW_CHORDS[seed % 5]
    return dark_choir(n, chord, seed, "o") * env_swell(n, 1.0, 1.6, 0.3)


def spear(seed: int) -> np.ndarray:
    n = n_of(0.6)
    f = (494.0, 523.3, 587.3)[seed % 3]
    return soft_glass(f, 0.6, seed, 2.2) * 0.5 + thud(n, 150, 110, 0.12) * 0.25


def spear_fly(seed: int) -> np.ndarray:
    n = n_of(0.6)
    return air(n, seed, 240, 900, 0.7) * env_ad(n, SR, 0.03, 0.5)


def pillar(seed: int) -> np.ndarray:
    n = n_of(1.8)
    y = lp(noise(n, seed), 800.0) * env_ad(n, SR, 0.006, 0.7) * 1.0
    y += thud(n, 95, 45, 0.7) * 0.9
    mix_at(y, warm_bell(261.6 * (1.0 + 0.05 * (seed % 3)), 1.8, seed + 1, 1.4) * 0.45, 0.0)
    y += dark_choir(n, [261.6, 329.6, 392.0], seed + 2, "o") * env_ad(n, SR, 0.02, 0.9) * 0.3
    return y


def charge(seed: int) -> np.ndarray:
    n = n_of(1.9)
    t = np.linspace(0, 1, n)
    y = lp(tone(glide(n, 110.0, 330.0, 1.5), t ** 1.4, SR, harmonics=((1, 1.0), (2, 0.3), (3, 0.08))), 1500.0) * 0.35
    y += dark_choir(n, [164.8, 196.0, 261.6], seed, "o") * t ** 1.8 * 0.6
    y += glow(n, seed + 1, 14.0) * t
    return y * env_asr(n, SR, 0.06, 0.1)


def beam(seed: int) -> np.ndarray:
    n = n_of(1.9)
    t = np.arange(n) / SR
    f = 110.0 * (1.0 + 0.004 * np.sin(2 * np.pi * 5.0 * t))
    y = lp(saw(f, np.ones(n), SR, partials=14, rolloff=1.4), 1100.0) * 0.4
    y += dark_choir(n, [220.0, 277.2, 329.6], seed, "o") * 0.4
    y += lp(filt(noise(n, seed + 2), "band", [200, 900], SR, 2), 1000.0) * 0.08
    return y * env_asr(n, SR, 0.1, 0.35)


def smite(seed: int) -> np.ndarray:
    n = n_of(1.4)
    y = thud(n, 75, 33, 0.9) * 1.4
    y += lp(noise(n, seed), 1100.0) * env_ad(n, SR, 0.004, 0.35) * 0.9
    mix_at(y, low_metal(220.0, 1.0, seed + 1, 0.5) * 0.35, 0.0)
    mix_at(y, warm_bell(130.8, 1.4, seed + 2, 1.2) * 0.5, 0.0)
    return y


def halo(seed: int) -> np.ndarray:
    n = n_of(1.3)
    t = np.arange(n) / SR
    am = 0.55 + 0.45 * np.sin(2 * np.pi * (12.0 + 4.0 * t) * t)
    y = lp(tone(np.full(n, 330.0), am, SR, harmonics=((1, 1.0), (2, 0.3), (3, 0.1))), 1400.0) * 0.35
    y += air(n, seed, 300, 900, 0.8) * am * 0.6
    return y * env_asr(n, SR, 0.06, 0.35)


def orb(seed: int) -> np.ndarray:
    n = n_of(2.4)
    t = np.arange(n) / SR
    lfo = 0.6 + 0.4 * np.sin(2 * np.pi * 2.5 * t)
    y = lp(saw(glide(n, 110.0, 55.0, 1.0), lfo, SR, partials=14, rolloff=1.4), 700.0) * 0.5
    y += filt(noise(n, seed), "low", 260, SR, 2) * lfo * 0.6
    y += air(n, seed + 1, 1200, 250, 0.6) * 0.3
    return y * env_asr(n, SR, 0.2, 0.6)


def blast(seed: int) -> np.ndarray:
    n = n_of(1.5)
    y = lp(noise(n, seed), 1400.0) * env_ad(n, SR, 0.005, 0.45) * 1.1
    y += thud(n, 110, 45, 0.6) * 0.8
    mix_at(y, soft_glass(392.0, 1.5, seed + 1, 1.4) * 0.3, 0.0)
    y += glow(n, seed + 2, 16.0)
    return y


def wings(seed: int) -> np.ndarray:
    n = n_of(1.0)
    y = np.zeros(n)
    for k in range(2):
        m = n_of(0.5)
        w = air(m, seed + k, 110, 520, 1.0) * env_ad(m, SR, 0.07, 0.35)
        mix_at(y, w * 1.4, 0.25 * k)
    return y


def feathers(seed: int) -> np.ndarray:
    n = n_of(1.0)
    y = np.zeros(n)
    r = rng(seed)
    for k in range(6):
        m = n_of(0.3)
        w = air(m, seed + k, r.uniform(350, 600), r.uniform(800, 1300), 0.6) * env_ad(m, SR, 0.03, 0.2)
        mix_at(y, w * 0.6, r.uniform(0.0, 0.6))
    return y


def blink(seed: int) -> np.ndarray:
    n = n_of(0.8)
    t = np.linspace(0, 1, n)
    y = air(n, seed, 300, 1200, 0.8) * t ** 2.5 * 0.7
    mix_at(y, soft_glass(659.3, 0.5, seed + 1, 2.4) * 0.35, 0.55)
    return y


def choir_ring(seed: int) -> np.ndarray:
    n = n_of(1.7)
    return dark_choir(n, LOW_CHORDS[(seed + 3) % 5], seed, "o") * env_swell(n, 0.8, 1.4, 0.25) * 0.9


def judgment(seed: int) -> np.ndarray:
    n = n_of(3.4)
    y = lp(bell(65.4, 3.4, SR, ratios=(1.0, 2.0, 2.4, 3.0, 4.2), amps=(1.0, 0.5, 0.35, 0.2, 0.08), decay=0.5, seed=seed), 1800.0) * 1.2
    y += dark_choir(n, [130.8, 196.0, 261.6], seed + 1, "o") * env_ad(n, SR, 0.3, 2.4) * 0.3
    y += thud(n, 60, 40, 1.5) * 0.4
    return y


def timestop(seed: int) -> np.ndarray:
    n = n_of(2.2)
    t = np.linspace(0, 1, n)
    y = tape(n, 220.0, 55.0, seed + 1) * (1.0 - t) ** 0.5 * 0.8
    mix_at(y, warm_bell(98.0, 1.6, seed + 2, 0.8) * 0.8, 0.4)
    y += dark_choir(n, [110.0, 116.5], seed + 3, "o") * t * 0.25
    y += lp(noise(n, seed), 500.0) * t ** 3 * 0.2
    return y


def time_resume(seed: int) -> np.ndarray:
    n = n_of(1.5)
    t = np.linspace(0, 1, n)
    y = tape(n, 55.0, 220.0, seed) * np.clip(t * 3, 0, 1) * 0.7
    y += air(n, seed + 1, 200, 900, 0.6) * t * 0.5
    mix_at(y, soft_glass(523.3, 0.6, seed + 2, 2.2) * 0.35, 0.9)
    return y


def tick(seed: int) -> np.ndarray:
    n = n_of(0.3)
    tock = tone(np.full(n, 480.0 if seed % 2 else 540.0), env_ad(n, SR, 0.002, 0.07), SR, harmonics=((1, 1.0), (2.4, 0.25)))
    knock = lp(noise(n, seed), 1200.0) * env_ad(n, SR, 0.001, 0.02) * 0.4
    return lp(tock * 0.6 + knock, 1800.0)


def word(seed: int) -> np.ndarray:
    n = n_of(3.0)
    y = np.zeros(n)
    for k, f in enumerate([130.8, 164.8, 196.0, 261.6, 329.6, 392.0, 523.3]):
        y += dark_choir(n, [f], seed + k, "a" if k > 3 else "o") * 0.22
    y *= env_ad(n, SR, 0.03, 2.4)
    y += glow(n, seed + 10, 30.0) * env_ad(n, SR, 0.02, 2.0) * 1.5
    mix_at(y, warm_bell(261.6, 2.5, seed + 12, 1.0) * 0.6, 0.0)
    return y


def supernova(seed: int) -> np.ndarray:
    n = n_of(5.5)
    y = thud(n, 68, 22, 3.0) * 1.8
    y += lp(noise(n, seed), 1300.0) * env_ad(n, SR, 0.006, 2.2) * 1.4
    y += dark_choir(n, [130.8, 196.0, 261.6, 392.0], seed + 2, "o") * env_ad(n, SR, 0.06, 3.5) * 0.45
    y += glow(n, seed + 3, 30.0) * env_ad(n, SR, 0.2, 4.5) * 1.5
    return y


def planet(seed: int) -> np.ndarray:
    n = n_of(1.9)
    t = np.linspace(0, 1, n)
    y = filt(noise(n, seed), "low", 180, SR, 2) * (0.5 + t) * 0.8
    y += lp(tone(glide(n, 82.4, 196.0, 0.8), np.clip(t * 2, 0, 1), SR, harmonics=((1, 1.0), (1.5, 0.35), (2, 0.25))), 1000.0) * 0.3
    mix_at(y, soft_glass(392.0 + 30 * (seed % 3), 1.0, seed + 1, 2.0) * 0.4, 1.2)
    return y * env_asr(n, SR, 0.1, 0.4)


def impact_heavy(seed: int) -> np.ndarray:
    n = n_of(1.8)
    y = thud(n, 62, 26, 1.2) * 1.8
    y += lp(noise(n, seed), 900.0) * env_ad(n, SR, 0.004, 0.7) * 1.3
    r = rng(seed)
    for _ in range(8):
        m = n_of(0.06)
        crack = lp(filt(noise(m, int(r.integers(1, 1 << 30))), "band", [300, 2000], SR, 2), 1800.0) * env_ad(m, SR, 0.002, 0.04)
        mix_at(y, crack * r.uniform(0.15, 0.4), r.uniform(0.05, 1.0))
    return y


def star(seed: int) -> np.ndarray:
    n = n_of(1.0)
    m = n_of(0.5)
    y = lp(tone(glide(m, 880.0, 260.0, 1.0), env_asr(m, SR, 0.05, 0.1), SR, harmonics=((1, 1.0), (2, 0.15))), 1500.0) * 0.18
    y = np.concatenate([y, np.zeros(n - len(y))])
    mix_at(y, soft_glass(523.3 + 40 * (seed % 3), 0.6, seed, 2.0) * 0.4, 0.45)
    mix_at(y, thud(n_of(0.4), 120, 70, 0.15) * 0.4, 0.45)
    return y


def stun(seed: int) -> np.ndarray:
    n = n_of(1.7)
    y = dark_choir(n, [196.0, 233.1], seed, "o") * env_ad(n, SR, 0.02, 1.0) * 0.4
    y += tape(n, 165.0, 55.0, seed + 1) * 0.4 * env_ad(n, SR, 0.02, 1.2)
    mix_at(y, thud(n_of(1.0), 85, 38, 0.6) * 1.2, 0.8)
    return y


def heal(seed: int) -> np.ndarray:
    n = n_of(1.7)
    y = np.zeros(n)
    for k, f in enumerate([261.6, 329.6, 392.0, 523.3]):
        mix_at(y, soft_glass(f, 1.2, seed + k, 2.2) * 0.3, k * 0.14)
    y += dark_choir(n, [130.8, 164.8, 196.0], seed + 9, "o") * env_swell(n, 1.0, 1.4, 0.4) * 0.4
    return y


# ---------------------------------------------------------------- Nahkampf (seit 0.76)

def blade(seed: int) -> np.ndarray:
    """Die Klinge der Schöpfung erscheint: ein Chor schwillt an, ein tiefes Klingen, ein Luftzug."""
    n = n_of(1.8)
    t = np.linspace(0, 1, n)
    y = dark_choir(n, [98.0, 146.8, 196.0], seed, "o") * env_swell(n, 1.2, 1.4, 0.35) * 0.55
    y += air(n, seed + 1, 250, 1100, 0.8) * np.clip(t * 4.0, 0, 1) * (1.0 - t) * 0.5
    mix_at(y, low_metal(196.0, 1.5, seed + 2, 1.4) * 0.4, 0.35)
    mix_at(y, warm_bell(98.0, 1.4, seed + 3, 0.9) * 0.6, 0.35)
    return y


def swing(seed: int) -> np.ndarray:
    """Ein Hieb mit der Klinge: ein schneller, tiefer Luftzug."""
    n = n_of(0.45)
    r = rng(seed)
    f0 = r.uniform(160, 220)
    return air(n, seed, f0, f0 * 4.0, 0.7) * env_ad(n, SR, 0.01, 0.3) * 1.3


def slash(seed: int) -> np.ndarray:
    """Die Klinge trifft: ein dumpfer Schlag, gedämpftes Metall."""
    n = n_of(0.9)
    y = thud(n, 115, 60, 0.3) * 1.2
    mix_at(y, low_metal(165.0 * (1.0 + 0.07 * (seed % 3)), 0.9, seed, 0.28) * 0.55, 0.0)
    y += lp(noise(n, seed + 1), 1200.0) * env_ad(n, SR, 0.003, 0.12) * 0.6
    return y


def dash(seed: int) -> np.ndarray:
    """Ansturm: ein Sturm aus Luft, darunter ein steigender, tiefer Ton."""
    n = n_of(1.0)
    t = np.linspace(0, 1, n)
    y = air(n, seed, 130, 650, 0.8) * env_asr(n, SR, 0.04, 0.4) * 1.2
    y += lp(tone(glide(n, 70.0, 140.0, 0.7), env_asr(n, SR, 0.05, 0.4), SR, harmonics=((1, 1.0), (2, 0.3))), 600.0) * 0.4
    y += glow(n, seed + 2, 8.0) * t
    return y


def whirl(seed: int) -> np.ndarray:
    """Wirbelklinge: kreisendes Rauschen, das an- und abschwillt."""
    n = n_of(1.6)
    t = np.arange(n) / SR
    am = 0.45 + 0.55 * np.abs(np.sin(np.pi * 3.2 * t))
    return air(n, seed, 180, 700, 0.9) * am * env_asr(n, SR, 0.08, 0.3) * 1.2


def guard(seed: int) -> np.ndarray:
    """Schwingenwacht: die Schwingen schließen sich, ein tiefes Glas klingt lange nach."""
    n = n_of(1.8)
    y = air(n_of(0.6), seed, 120, 480, 1.0) * env_ad(n_of(0.6), SR, 0.05, 0.4) * 1.1
    y = np.concatenate([y, np.zeros(n - len(y))])
    mix_at(y, soft_glass(293.7, 1.6, seed + 1, 1.2) * 0.45, 0.2)
    y += dark_choir(n, [146.8, 220.0], seed + 2, "o") * env_swell(n, 1.0, 1.4, 0.3) * 0.3
    return y


def parry(seed: int) -> np.ndarray:
    """Abgewehrt: ein tiefer Gong, ein kurzer Stoß."""
    n = n_of(1.4)
    y = lp(bell(130.8 * (1.0 + 0.04 * (seed % 3)), 1.4, SR, ratios=(1.0, 2.1, 3.3, 4.6), amps=(1.0, 0.4, 0.15, 0.05), decay=0.7,
                seed=seed), 1600.0) * 0.8
    y += thud(n, 100, 55, 0.2) * 0.8
    mix_at(y, soft_glass(392.0, 1.0, seed + 1, 1.8) * 0.25, 0.0)
    return y


def land(seed: int) -> np.ndarray:
    """Er landet: ein schwerer Aufprall, Staub und Geröll."""
    n = n_of(1.6)
    y = thud(n, 62, 30, 1.0) * 1.7
    y += lp(noise(n, seed), 550.0) * env_ad(n, SR, 0.005, 0.8) * 1.2
    r = rng(seed)
    for _ in range(6):
        m = n_of(0.07)
        mix_at(y, lp(filt(noise(m, int(r.integers(1, 1 << 30))), "band", [250, 1500], SR, 2), 1500.0)
               * env_ad(m, SR, 0.002, 0.05) * r.uniform(0.15, 0.35), r.uniform(0.05, 0.7))
    return y


# =====================================================================================
# Seraphlinge, Altar, Zepter
# =====================================================================================

# ------------------------------------------------------------------ die großen Künste (seit 2.0, siehe SchrolliWonders)

def hands(seed: int) -> np.ndarray:
    """Gewaltige Hände aus Licht öffnen sich: ein tiefer Atemzug, darunter Erz, das sich spannt, und ein Chor, der anschwillt."""
    n = n_of(2.0)
    t = np.linspace(0, 1, n)
    y = air(n, seed, 140, 620, 0.7) * env_swell(n, 1.2, 1.0, 0.45) * 1.1
    y += lp(saw(glide(n, 58.0, 82.0, 0.8), env_swell(n, 1.0, 1.4, 0.35), SR, partials=12, rolloff=1.5), 420.0) * 0.45
    y += dark_choir(n, [98.0, 146.8, 196.0], seed + 2, "o") * env_swell(n, 1.6, 1.0, 0.5) * 0.45
    mix_at(y, low_metal(73.4, 1.6, seed + 3, 0.9) * 0.5, 0.05)
    mix_at(y, low_metal(110.0, 1.0, seed + 4, 0.5) * 0.25, 0.55)
    return y + glow(n, seed + 5, 22.0) * np.sin(np.pi * t) * 0.8


def clap(seed: int) -> np.ndarray:
    """Zwei Hände, groß wie Häuser, schlagen zusammen: ein Knall, ein Donner, und danach singt das Erz."""
    n = n_of(3.2)
    y = lp(noise(n, seed), 2600.0) * env_ad(n, SR, 0.0015, 0.09) * 2.0
    y += thud(n, 92, 27, 1.5) * 1.9
    y += lp(noise(n, seed + 1), 700.0) * env_ad(n, SR, 0.01, 1.1) * 1.0
    mix_at(y, low_metal(98.0, 2.6, seed + 2, 1.5) * 0.6, 0.0)
    mix_at(y, warm_bell(65.4, 3.0, seed + 3, 1.6) * 0.7, 0.01)
    r = rng(seed + 4)
    for k in range(5):                                                                              # der Widerhall von den Rändern des Hofs
        m = n_of(0.35)
        mix_at(y, lp(noise(m, int(r.integers(1, 1 << 30))), 900.0) * env_ad(m, SR, 0.02, 0.22) * 0.34 * 0.72 ** k, 0.28 + 0.24 * k + r.uniform(0.0, 0.05))
    return y


def roll(seed: int) -> np.ndarray:
    """Eine Welt rollt vorbei: tiefes Mahlen von Stein, das auf und ab schwillt, darin das Knacken ihrer Rinde."""
    n = n_of(1.5)
    t = np.arange(n) / SR
    r = rng(seed)
    am = 0.62 + 0.38 * np.sin(2 * np.pi * (3.1 + 0.4 * (seed % 3)) * t + r.uniform(0, 6))
    y = filt(noise(n, seed), "low", 150, SR, 2) * am * 2.0
    y += lp(filt(noise(n, seed + 1), "band", [180, 760], SR, 2), 800.0) * am ** 2 * 0.55
    y += thud(n, 46, 30, 1.0) * 0.7
    for _ in range(14):
        m = n_of(0.05)
        mix_at(y, lp(filt(noise(m, int(r.integers(1, 1 << 30))), "band", [260, 1700], SR, 2), 1700.0) * env_ad(m, SR, 0.001, 0.03) * r.uniform(0.1, 0.42), r.uniform(0.0, 1.35))
    return y * env_asr(n, SR, 0.16, 0.5)


def flood(seed: int) -> np.ndarray:
    """Die Flut bricht herein: erst der Sog, dann rauscht eine Wand aus Wasser heran und fällt in Gischt."""
    n = n_of(3.4)
    t = np.linspace(0, 1, n)
    swell = np.clip(t / 0.34, 0, 1) ** 1.7 * np.clip((1 - t) / 0.60, 0, 1) ** 1.3
    wob = 0.78 + 0.22 * lp(noise(n, seed + 5), 7.0) / 0.05
    y = lp(noise(n, seed), 420.0) * swell * np.clip(wob, 0.4, 1.3) * 1.5
    y += lp(filt(noise(n, seed + 1), "band", [300, 2600], SR, 2), 2800.0) * swell ** 1.5 * 0.75
    y += lp(filt(noise(n, seed + 2), "band", [900, 4000], SR, 2), 3800.0) * np.clip((t - 0.3) * 4, 0, 1) * np.clip((1 - t) / 0.7, 0, 1) ** 2 * 0.34
    mix_at(y, thud(n_of(1.6), 54, 28, 1.3) * 1.1, 0.95)
    return y


def frost(seed: int) -> np.ndarray:
    """Eis bricht aus dem Boden: ein trockenes Splittern, dann klirrt es nach."""
    n = n_of(1.3)
    r = rng(seed)
    y = lp(noise(n, seed), 2600.0) * env_ad(n, SR, 0.001, 0.05) * 0.9
    y += thud(n, 130, 60, 0.3) * 0.6
    for k in range(16):
        m = n_of(0.16)
        f = r.uniform(900.0, 2300.0)
        mix_at(y, bell(f, 0.16, SR, ratios=(1.0, 1.52, 2.31), amps=(1.0, 0.5, 0.25), decay=0.05 + 0.04 * r.random(), seed=int(r.integers(1, 1 << 30)))[:m] * r.uniform(0.05, 0.2), 0.01 + 0.5 * r.random() ** 2)
    y += lp(filt(noise(n, seed + 1), "band", [1200, 3800], SR, 2), 3600.0) * env_ad(n, SR, 0.004, 0.16) * 0.5
    return y


def bolt(seed: int) -> np.ndarray:
    """Ein Blitz schlägt neben dir ein: ein Peitschenknall, Knistern, und der Donner rollt davon."""
    n = n_of(2.4)
    r = rng(seed)
    y = lp(noise(n, seed), 4000.0) * env_ad(n, SR, 0.0008, 0.035) * 2.0
    for k in range(9):
        m = n_of(0.03)
        mix_at(y, lp(noise(m, int(r.integers(1, 1 << 30))), 3800.0) * env_ad(m, SR, 0.0006, 0.012) * r.uniform(0.3, 1.0), 0.02 + 0.14 * r.random())
    rumble = np.clip(0.7 + 0.6 * lp(noise(n, seed + 3), 5.0) / 0.03, 0.2, 1.5)
    y += lp(noise(n, seed + 2), 260.0) * env_ad(n, SR, 0.03, 1.0) * rumble * 1.7
    y += thud(n, 80, 30, 0.9) * 1.0
    return y


def rewind(seed: int) -> np.ndarray:
    """Die Zeit läuft zurück: Glocken, die anschwellen statt zu verklingen, ein Uhrwerk, das rückwärts tickt, und ein Sog."""
    n = n_of(3.1)
    t = np.linspace(0, 1, n)
    y = np.zeros(n)
    for k, (f, at) in enumerate(((196.0, 0.95), (246.9, 1.55), (329.6, 2.05), (440.0, 2.45))):
        b = warm_bell(f, 0.95, seed + k, 0.5)[::-1] * (0.45 + 0.1 * k)
        mix_at(y, b, max(0.0, at - 0.95))
    step = 0.30
    at = 0.1
    while at < 2.6:                                                                                 # das Uhrwerk: jeder Schlag rückwärts, immer schneller
        m = n_of(0.16)
        mix_at(y, (tone(np.full(m, 520.0), env_ad(m, SR, 0.002, 0.06), SR, harmonics=((1, 1.0), (2.4, 0.2))) * 0.35)[::-1], at)
        at += step
        step = max(0.07, step * 0.86)
    y += tape(n, 70.0, 260.0, seed + 9) * t ** 1.6 * 0.5
    y += air(n, seed + 10, 180, 1500, 0.6) * t ** 2 * 0.9
    m = n_of(0.5)
    mix_at(y, lp(noise(m, seed + 11), 1400.0) * env_ad(m, SR, 0.002, 0.2) * 0.9, 2.62)
    return y


def echoes(seed: int) -> np.ndarray:
    """Alte Bosse treten aus dem Licht: viele Stimmen, die aus der Ferne näher kommen, und eine tiefe Glocke ruft sie."""
    n = n_of(3.4)
    t = np.linspace(0, 1, n)
    y = np.zeros(n)
    mix_at(y, warm_bell(73.4, 3.2, seed, 1.8) * 1.0, 0.0)
    mix_at(y, warm_bell(110.0, 2.6, seed + 1, 1.3) * 0.5, 0.35)
    y += dark_choir(n, [73.4, 110.0, 130.8], seed + 2, "o") * env_swell(n, 1.3, 1.1, 0.4) * 0.7
    growl = 0.55 + 0.45 * np.sin(2 * np.pi * (23.0 + 7.0 * t) * np.arange(n) / SR)
    y += lp(saw(glide(n, 62.0, 44.0, 1.0), growl, SR, partials=16, rolloff=1.2), 620.0) * env_swell(n, 1.5, 1.3, 0.35) * 0.5
    return y + glow(n, seed + 4, 26.0) * env_swell(n, 1.0, 1.0, 0.3)


def echo_roar(seed: int) -> np.ndarray:
    """Ein Drache brüllt, aber aus Licht: das Brüllen hohl und fern, darin ein Chor."""
    n = n_of(2.8)
    t = np.linspace(0, 1, n)
    k = np.arange(n) / SR
    rough = 0.5 + 0.5 * np.sin(2 * np.pi * (31.0 + 9.0 * np.sin(2 * np.pi * 1.3 * k)) * k)
    env = np.clip(t / 0.12, 0, 1) ** 0.8 * np.clip((1 - t) / 0.6, 0, 1) ** 1.2
    y = lp(saw(glide(n, 128.0, 62.0, 0.7) * (1 + 0.02 * np.sin(2 * np.pi * 5.2 * k)), rough, SR, partials=22, rolloff=1.05), 1300.0) * env * 0.9
    y += lp(filt(noise(n, seed), "band", [140, 1100], SR, 2), 1200.0) * rough * env * 0.9
    y += filt(noise(n, seed + 1), "low", 110, SR, 2) * env * 1.0
    y += dark_choir(n, [123.5, 185.0, 246.9], seed + 2, "a") * env * 0.35
    return y


def dark(seed: int) -> np.ndarray:
    """Er verschlingt die Sonne: Alles wird hineingesogen, dann ein Schlag ins Nichts, und nur ein Herz schlägt noch."""
    n = n_of(5.0)
    y = np.zeros(n)
    m = n_of(1.0)
    u = np.linspace(0, 1, m)
    mix_at(y, (tape(m, 200.0, 45.0, seed) * 0.8 + air(m, seed + 1, 1400, 160, 0.6)) * u ** 1.4 * 1.1, 0.0)
    mix_at(y, thud(n_of(2.4), 52, 20, 2.2) * 2.0, 0.98)
    mix_at(y, lp(noise(n_of(1.4), seed + 2), 300.0) * env_ad(n_of(1.4), SR, 0.01, 0.8) * 1.0, 0.98)
    for at, strong in ((2.5, 1.0), (2.78, 0.6), (3.7, 0.9), (3.98, 0.55)):
        mix_at(y, thud(n_of(0.5), 58, 36, 0.28) * strong * 1.5, at)
    y += filt(noise(n, seed + 3), "low", 90, SR, 2) * np.clip(np.linspace(-0.3, 1, n), 0, 1) * 0.5
    return y


def hunt(seed: int) -> np.ndarray:
    """Aus dem Dunkeln, ganz nah: ein heiserer Atem, eine Klinge, die über Stein streicht, ein leises Aufglimmen."""
    n = n_of(1.3)
    t = np.linspace(0, 1, n)
    y = lp(filt(noise(n, seed), "band", [260, 1500], SR, 2), 1700.0) * env_swell(n, 1.0, 1.6, 0.38) * 0.8
    y += lp(saw(glide(n, 84.0, 66.0, 1.0), 0.5 + 0.5 * np.sin(2 * np.pi * 27.0 * np.arange(n) / SR), SR, partials=12, rolloff=1.3), 620.0) * env_swell(n, 1.0, 1.2, 0.4) * 0.45
    scrape = lp(filt(noise(n, seed + 1), "band", [1700, 3900], SR, 2), 3800.0) * np.clip((t - 0.25) * 4, 0, 1) * np.clip((0.95 - t) * 3, 0, 1)
    y += scrape * (0.6 + 0.4 * np.sin(2 * np.pi * 46.0 * np.arange(n) / SR)) * 0.28
    mix_at(y, soft_glass(311.1, 0.9, seed + 2, 1.6) * 0.3, 0.42)
    return y


# ------------------------------------------------------------------ sein Hof lebt (seit 2.0, siehe CourtLife)

def _stein(y: np.ndarray, r, n: int, von: float, bis: float, tief=(160, 900), laut=(0.15, 0.6), lang=0.07) -> None:
    """Viele Brocken, die knacken und aufschlagen."""
    for _ in range(n):
        m = n_of(lang * r.uniform(0.5, 1.8))
        mix_at(y, lp(filt(noise(m, int(r.integers(1, 1 << 30))), "band", [tief[0] * r.uniform(0.8, 1.6), tief[1] * r.uniform(0.8, 1.6)], SR, 2), 1800.0) * env_ad(m, SR, 0.001, 0.03 * r.uniform(0.6, 2.0))
               * r.uniform(*laut), r.uniform(von, bis))


def colossus(seed: int) -> np.ndarray:
    """Ein Koloss erwacht: Stein mahlt auf Stein, Fugen reißen auf, und aus der Tiefe steigt ein Ton, als atme ein Berg."""
    n = n_of(4.2)
    t = np.linspace(0, 1, n)
    k = np.arange(n) / SR
    r = rng(seed)
    grind = 0.5 + 0.5 * np.clip(lp(noise(n, seed + 7), 14.0) / 0.05, -1, 1)
    y = lp(filt(noise(n, seed), "band", [70, 420], SR, 2), 460.0) * grind * env_swell(n, 0.8, 1.3, 0.35) * 2.0
    y += lp(filt(noise(n, seed + 1), "band", [300, 1300], SR, 2), 1300.0) * grind ** 2 * env_swell(n, 1.0, 1.6, 0.3) * 0.6
    y += lp(saw(glide(n, 36.0, 58.0, 0.7), 0.7 + 0.3 * np.sin(2 * np.pi * 7.0 * k), SR, partials=20, rolloff=1.25), 420.0) * env_swell(n, 1.3, 1.1, 0.55) * 0.9
    y += dark_choir(n, [73.4, 87.3, 110.0], seed + 2, "o") * env_swell(n, 1.6, 1.0, 0.6) * 0.5
    _stein(y, r, 46, 0.1, 2.9)
    return y + 0.0 * t


def colossus_hit(seed: int) -> np.ndarray:
    """Ein Schwert, lang wie ein Turm, schlägt in den Hof: ein Schlag in den Bauch, berstender Stein, und die Klinge singt nach."""
    n = n_of(4.4)
    r = rng(seed)
    y = lp(noise(n, seed), 3000.0) * env_ad(n, SR, 0.001, 0.07) * 1.9
    y += thud(n, 78, 21, 2.2) * 2.3
    y += lp(noise(n, seed + 1), 520.0) * env_ad(n, SR, 0.008, 1.5) * 1.5
    mix_at(y, low_metal(61.7, 4.2, seed + 2, 2.4) * 0.8, 0.0)
    mix_at(y, low_metal(92.5, 3.0, seed + 3, 1.5) * 0.35, 0.02)
    _stein(y, r, 70, 0.02, 2.2, tief=(200, 1500), laut=(0.2, 0.9))
    return y


def crumble(seed: int) -> np.ndarray:
    """Der Boden knackt: ein Riss läuft, Steinchen springen, darunter ein Grollen."""
    n = n_of(1.9)
    r = rng(seed)
    y = filt(noise(n, seed), "low", 120, SR, 2) * env_swell(n, 0.9, 1.3, 0.4) * 1.6
    at = 0.02
    while at < 1.2:                                                                                 # der Riss: Schlag um Schlag, unregelmäßig
        m = n_of(0.09)
        mix_at(y, lp(filt(noise(m, int(r.integers(1, 1 << 30))), "band", [240, 2400], SR, 2), 2400.0) * env_ad(m, SR, 0.0008, 0.022) * r.uniform(0.35, 1.0), at)
        at += r.uniform(0.015, 0.16)
    _stein(y, r, 20, 0.2, 1.7, laut=(0.08, 0.3), lang=0.04)
    return y


def collapse(seed: int) -> np.ndarray:
    """Ein ganzes Stück Boden reißt ab und stürzt in die Tiefe: der Abriss, das Poltern, das sich entfernt und verhallt."""
    n = n_of(5.0)
    t = np.linspace(0, 1, n)
    r = rng(seed)
    y = lp(noise(n, seed), 2200.0) * env_ad(n, SR, 0.002, 0.2) * 1.3
    y += thud(n, 70, 24, 1.8) * 1.8
    far = np.clip(1.0 - t * 1.15, 0, 1)
    y += lp(noise(n, seed + 1), 460.0) * (0.6 + 0.4 * np.clip(lp(noise(n, seed + 5), 9.0) / 0.04, -1, 1)) * far ** 1.4 * np.clip(t * 12, 0, 1) * 1.7
    _stein(y, r, 90, 0.05, 2.0, laut=(0.2, 0.8))
    _stein(y, r, 60, 1.6, 4.2, tief=(120, 500), laut=(0.05, 0.25))
    y += lp(tone(glide(n, 120.0, 42.0, 0.8), np.ones(n), SR, harmonics=((1, 1.0), (2, 0.3))), 400.0) * far ** 2 * 0.25
    return y


def serpent(seed: int) -> np.ndarray:
    """Die Weltenschlange ruft: ein Laut wie von einem Wal, aber so groß, dass er die Luft bewegt; ein Zischen folgt ihm nach."""
    n = n_of(6.4)
    t = np.linspace(0, 1, n)
    k = np.arange(n) / SR
    r = rng(seed)
    bend = np.interp(t, [0, 0.18, 0.42, 0.62, 1.0], [46, 92 + 14 * (seed % 3), 70, 108, 38])
    vib = 1 + 0.025 * np.sin(2 * np.pi * (4.2 + 0.5 * (seed % 2)) * k)
    env = env_swell(n, 1.1, 1.2, 0.38)
    y = lp(saw(bend * vib, 0.62 + 0.38 * np.sin(2 * np.pi * 19.0 * k + 3 * np.sin(2 * np.pi * 0.7 * k)), SR, partials=24, rolloff=1.2), 900.0) * env * 0.9
    y += lp(tone(bend * 2.01 * vib, env, SR, harmonics=((1, 1.0), (2, 0.4), (3, 0.15))), 800.0) * 0.35
    y += lp(filt(noise(n, seed), "band", [90, 520], SR, 2), 560.0) * env * 0.8
    hiss = np.clip((t - 0.55) * 5, 0, 1) * np.clip((1 - t) * 2.6, 0, 1)
    y += lp(filt(noise(n, seed + 1), "band", [1200, 3900], SR, 2), 3800.0) * hiss * (0.7 + 0.3 * np.sin(2 * np.pi * 11.0 * k)) * 0.22
    return y + 0.0 * r.random()


def gaze(seed: int) -> np.ndarray:
    """Ein riesiges Auge öffnet sich am Himmel: ein feuchtes Gleiten, ein Herzschlag, ein schiefer Chor, der flüstert."""
    n = n_of(3.8)
    t = np.linspace(0, 1, n)
    y = lp(filt(noise(n, seed), "band", [160, 900], SR, 2), 900.0) * env_swell(n, 1.0, 2.2, 0.22) * (0.5 + 0.5 * np.sin(2 * np.pi * 9.0 * t * t)) * 0.7
    y += dark_choir(n, [155.6, 164.8, 220.0, 233.1], seed + 1, "o") * env_swell(n, 1.7, 1.0, 0.5) * 0.75
    for at, strong in ((0.9, 1.0), (1.18, 0.6), (2.3, 0.8), (2.58, 0.5)):
        mix_at(y, thud(n_of(0.5), 60, 34, 0.26) * strong * 1.1, at)
    y += lp(filt(noise(n, seed + 2), "band", [700, 2600], SR, 2), 2600.0) * env_swell(n, 1.4, 1.4, 0.55) * (0.4 + 0.6 * np.clip(lp(noise(n, seed + 3), 7.0) / 0.03, 0, 1)) * 0.16
    return y


def seraph_ambient(seed: int) -> np.ndarray:
    n = n_of(1.0)
    f = 392.0 * (1.0 + 0.06 * (seed % 3))
    return lp(dark_choir(n, [f, f * 1.25], seed, "o"), 1500.0) * env_swell(n, 1.0, 1.5, 0.3) * 0.7


def seraph_hurt(seed: int) -> np.ndarray:
    return soft_glass(587.3 * (1.0 + 0.05 * (seed % 3)), 0.5, seed, 3.0) * 0.6


def seraph_death(seed: int) -> np.ndarray:
    n = n_of(1.0)
    t = np.linspace(0, 1, n)
    return glow(n, seed, 20.0) * (1.0 - t) + lp(tone(glide(n, 523.3, 261.6, 1.0), (1.0 - t) ** 2, SR), 1200.0) * 0.25


def seraph_shoot(seed: int) -> np.ndarray:
    n = n_of(0.35)
    return soft_glass(659.3 * (1.0 + 0.04 * (seed % 3)), 0.35, seed, 4.0) * 0.35 \
        + air(n, seed + 1, 350, 1200, 0.6) * env_ad(n, SR, 0.01, 0.2) * 0.5


def altar_awaken(seed: int) -> np.ndarray:
    n = n_of(4.4)
    t = np.linspace(0, 1, n)
    y = dark_choir(n, [98.0, 146.8, 196.0, 293.7], seed, "o") * t ** 1.3 * 0.7
    for k in range(5):
        mix_at(y, soft_glass(261.6 * (1.0 + k * 0.125), 1.2, seed + k, 2.0) * 0.22, 0.5 + k * 0.6)
    y += glow(n, seed + 20, 12.0) * t
    return y


def altar_hum(seed: int) -> np.ndarray:
    n = n_of(2.0)
    t = np.arange(n) / SR
    f = 130.8 * (1.0 + 0.004 * np.sin(2 * np.pi * 0.7 * t))
    return lp(tone(f, env_swell(n, 1.0, 1.0, 0.5), SR, harmonics=((1, 1.0), (2, 0.45), (3, 0.2), (4, 0.08))), 1200.0) * 0.6


def scepter_cast(seed: int) -> np.ndarray:
    n = n_of(0.6)
    return soft_glass(523.3, 0.6, seed, 2.4) * 0.35 + air(n, seed + 1, 260, 1000, 0.7) * env_ad(n, SR, 0.02, 0.35) * 0.8


# name: (Erzeuger, Varianten, Raum (Nachhall, Anteil) oder None, Lautstärke (RMS dB))
# seit 0.76 deutlich leiser: häufige Klänge um -28 dB, mittlere um -24 dB, die großen Augenblicke um -20 dB
SYNTH = {
    "ambient": (ambient, 3, (2.4, 0.4), -31.0),
    "hurt": (hurt, 3, (1.4, 0.25), -27.0),
    "death": (death, 1, (3.6, 0.5), -21.0),
    "awaken": (awaken, 1, (3.4, 0.45), -20.0),
    "ascend": (ascend, 1, (3.6, 0.45), -20.0),
    "voice": (voice, 3, (2.8, 0.45), -25.0),
    "spear": (spear, 3, (1.4, 0.25), -29.0),
    "spear_fly": (spear_fly, 3, (1.0, 0.2), -29.0),
    "pillar": (pillar, 3, (2.0, 0.35), -23.0),
    "charge": (charge, 2, (1.8, 0.3), -26.0),
    "beam": (beam, 2, (1.6, 0.3), -25.0),
    "smite": (smite, 2, (2.0, 0.35), -21.0),
    "halo": (halo, 2, (1.4, 0.25), -26.0),
    "orb": (orb, 2, (2.0, 0.35), -24.0),
    "blast": (blast, 3, (2.0, 0.35), -23.0),
    "wings": (wings, 3, (1.2, 0.25), -24.0),
    "feathers": (feathers, 2, (1.2, 0.25), -28.0),
    "blink": (blink, 2, (1.4, 0.3), -26.0),
    "choir": (choir_ring, 3, (2.6, 0.45), -24.0),
    "judgment": (judgment, 2, (3.4, 0.45), -21.0),
    "timestop": (timestop, 1, (2.8, 0.45), -21.0),
    "time_resume": (time_resume, 1, (2.0, 0.35), -22.0),
    "tick": (tick, 2, (1.2, 0.3), -31.0),
    "word": (word, 1, (3.4, 0.5), -20.0),
    "supernova": (supernova, 1, (3.8, 0.5), -19.0),
    "planet": (planet, 2, (2.2, 0.35), -24.0),
    "impact": (impact_heavy, 3, (2.4, 0.35), -20.0),
    "star": (star, 3, (1.6, 0.3), -27.0),
    "stun": (stun, 1, (2.4, 0.4), -22.0),
    "heal": (heal, 2, (2.4, 0.4), -25.0),
    "blade": (blade, 2, (2.2, 0.4), -22.0),
    "swing": (swing, 4, (1.0, 0.2), -25.0),
    "slash": (slash, 3, (1.2, 0.25), -22.0),
    "dash": (dash, 2, (1.4, 0.25), -22.0),
    "whirl": (whirl, 2, (1.4, 0.25), -24.0),
    "guard": (guard, 2, (2.0, 0.35), -24.0),
    "parry": (parry, 3, (1.8, 0.3), -21.0),
    "land": (land, 2, (2.0, 0.3), -20.0),
    # seit 2.0: die großen Künste
    "hands": (hands, 3, (2.6, 0.35), -19.0),
    "clap": (clap, 2, (3.6, 0.4), -15.0),
    "roll": (roll, 4, (1.4, 0.2), -18.0),
    "flood": (flood, 2, (2.0, 0.25), -17.0),
    "frost": (frost, 3, (1.4, 0.25), -21.0),
    "bolt": (bolt, 3, (2.4, 0.3), -16.0),
    "rewind": (rewind, 1, (2.4, 0.35), -18.0),
    "echoes": (echoes, 1, (3.4, 0.45), -17.0),
    "echo_roar": (echo_roar, 3, (3.2, 0.45), -17.0),
    "dark": (dark, 1, (3.4, 0.35), -15.0),
    "hunt": (hunt, 4, (1.2, 0.2), -20.0),
    "colossus": (colossus, 3, (3.4, 0.35), -15.0),
    "colossus_hit": (colossus_hit, 3, (3.6, 0.35), -13.0),
    "crumble": (crumble, 4, (1.6, 0.25), -19.0),
    "collapse": (collapse, 2, (3.2, 0.35), -14.0),
    "serpent": (serpent, 3, (4.0, 0.45), -16.0),
    "gaze": (gaze, 2, (3.0, 0.4), -19.0),
    "seraph_ambient": (seraph_ambient, 3, (1.6, 0.35), -33.0),
    "seraph_hurt": (seraph_hurt, 3, (1.2, 0.3), -29.0),
    "seraph_death": (seraph_death, 1, (1.6, 0.35), -27.0),
    "seraph_shoot": (seraph_shoot, 3, (1.0, 0.25), -30.0),
    "altar_awaken": (altar_awaken, 1, (3.0, 0.45), -22.0),
    "altar_hum": (altar_hum, 2, (2.0, 0.35), -27.0),
    "scepter_cast": (scepter_cast, 3, (1.2, 0.25), -26.0),
}

# Ereignis: (Klang, Reichweite)
EVENTS = {f"entity.schrolli.{name}": (name, reach) for name, reach in (
    ("ambient", 48), ("hurt", 48), ("death", 160), ("awaken", 160), ("ascend", 160), ("voice", 160), ("spear", 48),
    ("spear_fly", 48), ("pillar", 64), ("charge", 96), ("beam", 96), ("smite", 80), ("halo", 64), ("orb", 80), ("blast", 80),
    ("wings", 64), ("feathers", 64), ("blink", 64), ("choir", 96), ("judgment", 128), ("timestop", 160), ("time_resume", 160),
    ("tick", 96), ("word", 160), ("supernova", 200), ("planet", 96), ("impact", 96), ("star", 64), ("stun", 96), ("heal", 96),
    ("blade", 96), ("swing", 48), ("slash", 48), ("dash", 64), ("whirl", 48), ("guard", 64), ("parry", 64), ("land", 96),
    ("hands", 128), ("clap", 160), ("roll", 80), ("flood", 128), ("frost", 64), ("bolt", 96), ("rewind", 160), ("echoes", 160), ("echo_roar", 128), ("dark", 200), ("hunt", 64),
    ("colossus", 200), ("colossus_hit", 200), ("crumble", 96), ("collapse", 160), ("serpent", 300), ("gaze", 300))}
EVENTS.update({
    "entity.seraphling.ambient": ("seraph_ambient", 24), "entity.seraphling.hurt": ("seraph_hurt", 24),
    "entity.seraphling.death": ("seraph_death", 32), "entity.seraphling.shoot": ("seraph_shoot", 32),
    "block.creator_altar.awaken": ("altar_awaken", 64), "block.creator_altar.hum": ("altar_hum", 24),
    "item.creator_scepter.cast": ("scepter_cast", 24),
})


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:creator/{name}{i + 1}" for i in range(SYNTH[name][1])]


# Seit 1.1.4: diese sehr tiefen Klänge bekommen Obertöne ihres Basses, damit sie auch auf kleinen Lautsprechern
# (Laptop, Fernseher, Kopfhörer ohne Bass) zu hören sind – siehe ambience_dsp.audible_bass.
AUDIBLE = {"judgment", "land", "impact", "stun", "smite", "clap", "roll", "dark", "hands", "colossus", "colossus_hit", "crumble", "collapse", "serpent"}


def render(name: str) -> list[str]:
    fn, count, space, level = SYNTH[name]
    files = []
    for i in range(count):
        x = fn(7000 + i * 41 + zlib.crc32(name.encode()) % 991)
        x = lp(x, 4200.0)
        if space is not None:
            x = apply_room(x, room(SR, space[0], 2300 + i, stereo=False, damping=7500), space[1])
        x = trim_tail(x, SR, -55.0)
        x = fade_edges(x, SR, 0.002, 0.06)
        if name in AUDIBLE:
            x = audible_bass(x, SR)
        x = soft_clip(fit_level(x, level, -6.0))
        path = OUT / f"{name}{i + 1}.ogg"
        write_ogg(x.astype(np.float32), SR, path, quality=5.0)
        files.append(f"kingdomsatwar:creator/{name}{i + 1}")
    print(f"  {name}: {count} Varianten")
    return files


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (die übrigen Dateien bleiben)")
    args = ap.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    rendered = {name: render(name) if not args.only or name in args.only else files_of(name) for name in SYNTH}
    events = {}
    for key, (sound, reach) in EVENTS.items():
        events[key] = {"sounds": [{"name": f, "attenuation_distance": reach} for f in rendered[sound]],
                       "subtitle": f"subtitles.kingdomsatwar.{key}"}
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8")) if SOUNDS_JSON.exists() else {}
    data.update(events)
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(events)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
