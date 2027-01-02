#!/usr/bin/env python3
"""
Die Klänge der Großen Arena (Java 2.0, Wunder der Siedlung): das Gemurmel der Ränge (Schleife), Jubel, Klatschen, Buhrufe, ein erschrockenes „Oh“, das Stampfen auf den Bänken, der Gong
und das Fallgitter. Alles gerechnet; niemand sagt ein Wort.

    python3 tools/audio/arena_klang.py [name …]      schreibt sounds/games/*.ogg und die Einträge "games.*" in sounds.json
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
from dsp import write_ogg  # noqa: E402
from monster_sounds import SR as SR_STIMME, pulse_voice  # noqa: E402
from schlacht_klang import SR, WURZEL, band, dazu, fertig, hof  # noqa: E402

assert SR == SR_STIMME


def kurve(n, punkte):
    u = np.linspace(0, 1, n)
    return np.interp(u, [p[0] for p in punkte], [p[1] for p in punkte])


def stimme(r, lang, f0, hoehe, laut, vokal, rau=0.03, atem=0.3):
    n = int(lang * SR)
    return pulse_voice(f0 * kurve(n, hoehe), kurve(n, laut), int(r.integers(1 << 30)), vokal, size=1.0, jitter=rau, shimmer=0.1, sub=0.04, breath=atem, bright=3000.0)


def grund(r):
    """Die Stimmlage eines Zuschauers: Männer, Frauen, ein paar Kinder."""
    return float(r.choice([r.uniform(105, 165), r.uniform(190, 265), r.uniform(280, 340)], p=[0.5, 0.4, 0.1]))


def gemurmel(v: int) -> np.ndarray:
    """Viele reden durcheinander, nahe und ferne; eine Schleife ohne Naht."""
    r = np.random.default_rng(3100 + v)
    lang, ueber = 9.6, 1.6
    y = np.zeros(int(lang * SR) + int(ueber * SR))
    for _ in range(64):
        f0 = grund(r)
        bei = r.uniform(0, lang)
        for _satz in range(int(r.integers(1, 4))):
            silben = int(r.integers(3, 9))
            for s in range(silben):
                d = r.uniform(0.11, 0.21)
                if bei + d > lang + ueber - 0.1:
                    break
                ton = f0 * (1.12 - 0.22 * s / silben) * r.uniform(0.94, 1.07)
                dazu(y, stimme(r, d, ton, [(0, 0.97), (0.4, 1.03), (1, 0.95)], [(0, 0), (0.2, 1), (0.7, 0.7), (1, 0)], str(r.choice(["a", "o", "e", "u"])), 0.02, 0.25), bei, r.uniform(0.12, 0.5))
                bei += d * r.uniform(0.9, 1.25)
            bei += r.uniform(0.3, 1.4)
    y = band(y, 180, 2600) + 0.02 * band(r.standard_normal(len(y)), 250, 1500)
    y = hof(y, r, 1.1, 0.5)
    n, k = int(lang * SR), int(ueber * SR)                                                       # das Ende in den Anfang blenden
    w = np.sin(np.linspace(0, np.pi / 2, k)) ** 2
    y[:k] = y[:k] * w + y[n:n + k] * (1 - w)
    y = y[:n]
    return np.tanh(y / (np.percentile(np.abs(y), 99.8) + 1e-9) * 0.8) * 0.62


def haende(r, lang, leute, von=2.9, bis=4.4, schwung=None):
    """Klatschen: jeder in seinem eigenen Takt."""
    y = np.zeros(int(lang * SR))
    for _ in range(leute):
        takt = 1 / r.uniform(von, bis)
        t = r.uniform(0, takt)
        hell = r.uniform(900, 1900)
        laut = r.uniform(0.15, 0.6)
        while t < lang - 0.1:
            n = int(0.035 * SR)
            schlag = band(r.standard_normal(n), hell, hell * 2.6) * np.exp(-np.arange(n) / SR / 0.006)
            dazu(y, schlag, t, laut * r.uniform(0.6, 1.0))
            t += takt * r.uniform(0.9, 1.1)
    return y * (kurve(len(y), schwung) if schwung else 1)


def jubel(v: int) -> np.ndarray:
    """Alle springen auf: Rufe, die hochziehen, darunter Hände und ein Rauschen wie Brandung."""
    r = np.random.default_rng(3120 + v)
    lang = 4.6
    y = np.zeros(int(lang * SR))
    for _ in range(62):
        f0 = grund(r) * r.uniform(1.35, 1.75)
        d = r.uniform(0.7, 2.6)
        bei = abs(r.normal(0.12, 0.35)) if r.random() < 0.7 else r.uniform(0.6, 2.0)
        hoch = [(0, 0.82), (0.18, r.uniform(1.02, 1.16)), (0.6, 1.0), (1, r.uniform(0.8, 0.95))]
        dazu(y, stimme(r, d, f0, hoch, [(0, 0), (0.07, 1), (0.6, 0.85), (1, 0)], str(r.choice(["a", "e", "o"])), 0.035, 0.35), min(bei, lang - d - 0.1), r.uniform(0.25, 0.7))
    for _ in range(3):                                                                            # ein paar pfeifen auf den Fingern
        n = int(r.uniform(0.35, 0.7) * SR)
        f = r.uniform(1700, 2300) * kurve(n, [(0, 0.8), (0.3, 1.15), (1, 0.95)])
        dazu(y, np.sin(2 * np.pi * np.cumsum(f) / SR) * kurve(n, [(0, 0), (0.1, 1), (0.8, 0.8), (1, 0)]), r.uniform(0.4, 2.8), 0.05)
    y += 0.9 * haende(r, lang, 40, schwung=[(0, 0.1), (0.2, 1), (0.7, 0.9), (1, 0.1)])
    y += 0.20 * band(r.standard_normal(len(y)), 350, 3000) * kurve(len(y), [(0, 0), (0.12, 1), (0.5, 0.7), (1, 0)])
    return fertig(hof(band(y, 150, 5200), r, 1.2, 0.5), 0.9, 1.2)


def klatschen(v: int) -> np.ndarray:
    r = np.random.default_rng(3140 + v)
    y = haende(r, 4.8, 85, schwung=[(0, 0.15), (0.12, 1), (0.65, 0.85), (1, 0.05)])
    for _ in range(8):
        d = r.uniform(0.4, 0.9)
        dazu(y, stimme(r, d, grund(r) * 1.4, [(0, 0.9), (0.3, 1.1), (1, 0.95)], [(0, 0), (0.1, 1), (1, 0)], "e"), r.uniform(0.2, 3.2), 0.12)
    return fertig(hof(y, r, 1.0, 0.45), 0.8, 1.2)


def buh(v: int) -> np.ndarray:
    """Tiefe, lange, missmutige Rufe; einige stampfen dazu."""
    r = np.random.default_rng(3160 + v)
    lang = 3.9
    y = np.zeros(int(lang * SR))
    for _ in range(44):
        d = r.uniform(1.0, 2.2)
        f0 = grund(r) * r.uniform(0.85, 1.05)
        dazu(y, stimme(r, d, f0, [(0, 1.06), (0.25, 1.0), (1, 0.78)], [(0, 0), (0.12, 1), (0.7, 0.9), (1, 0)], str(r.choice(["u", "u", "o"])), 0.03, 0.22), r.uniform(0, lang - d - 0.05), r.uniform(0.25, 0.7))
    for _ in range(3):                                                                            # gellende Pfiffe
        n = int(r.uniform(0.3, 0.6) * SR)
        f = r.uniform(1900, 2500) * kurve(n, [(0, 1.0), (1, 0.86)]) * (1 + 0.02 * np.sin(np.arange(n) / SR * 2 * np.pi * 24))
        dazu(y, np.sin(2 * np.pi * np.cumsum(f) / SR) * kurve(n, [(0, 0), (0.1, 1), (0.8, 0.8), (1, 0)]), r.uniform(0.2, 2.8), 0.05)
    return fertig(hof(band(y, 120, 3000), r, 1.1, 0.45), 0.82, 0.9)


def staunen(v: int) -> np.ndarray:
    """Ein erschrockenes Luftholen, dann ein langes „Oh“."""
    r = np.random.default_rng(3180 + v)
    lang = 2.6
    y = np.zeros(int(lang * SR))
    n = int(0.34 * SR)
    dazu(y, band(r.standard_normal(n), 900, 5200) * kurve(n, [(0, 0), (0.7, 1), (1, 0)]), 0.0, 0.5)
    for _ in range(48):
        d = r.uniform(0.7, 1.4)
        dazu(y, stimme(r, d, grund(r) * r.uniform(1.05, 1.35), [(0, 0.95), (0.18, 1.12), (1, 0.74)], [(0, 0), (0.1, 1), (0.4, 0.75), (1, 0)], "o", 0.025, 0.3), 0.20 + abs(r.normal(0, 0.09)), r.uniform(0.25, 0.7))
    return fertig(hof(band(y, 140, 3600), r, 1.1, 0.45), 0.82, 0.8)


def stampfen(v: int) -> np.ndarray:
    """Alle stampfen im Takt auf die Bänke (alle vierzehn Ticks), erst wenige, dann das ganze Rund."""
    r = np.random.default_rng(3200 + v)
    takt, schlaege = 0.7, 15
    y = np.zeros(int((takt * schlaege + 1.2) * SR))
    for k in range(schlaege):
        voll = min(1.0, 0.25 + k / 6)
        for _ in range(int(46 * voll)):
            n = int(0.22 * SR)
            t = np.arange(n) / SR
            holz = np.sin(2 * np.pi * np.cumsum(r.uniform(70, 120) + 90 * np.exp(-t / 0.012)) / SR) * np.exp(-t / 0.05) + 0.5 * band(r.standard_normal(n), 250, 1700) * np.exp(-t / 0.02)
            dazu(y, holz, max(0.0, k * takt + 0.16 + r.normal(0, 0.022)), r.uniform(0.2, 0.6) * voll)
        for _ in range(int(16 * voll)):                                                          # ein kurzes „Hu“ dazu
            dazu(y, stimme(r, 0.2, grund(r) * 1.05, [(0, 1.05), (1, 0.85)], [(0, 0), (0.15, 1), (1, 0)], "u", 0.03, 0.3), k * takt + 0.17 + abs(r.normal(0, 0.02)), r.uniform(0.1, 0.3) * voll)
    return fertig(hof(band(y, 45, 4200), r, 1.0, 0.4), 0.88, 1.0)


def gong(v: int) -> np.ndarray:
    """Der große Gong neben dem Tor: ein weicher Schlag, der aufblüht und lange steht."""
    r = np.random.default_rng(3220 + v)
    n = int(6.0 * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for f, a, aus, an in ((92, 1.0, 2.6, 0.0), (139, 0.7, 2.1, 0.02), (187, 0.55, 1.9, 0.05), (233, 0.5, 1.6, 0.10), (311, 0.42, 1.3, 0.16), (402, 0.34, 1.1, 0.22), (523, 0.26, 0.9, 0.26), (688, 0.18, 0.7, 0.3),
                          (871, 0.13, 0.55, 0.32), (1130, 0.09, 0.45, 0.34)):
        for schweb in (1.0, 1.0045):
            y += a * np.sin(2 * np.pi * f * schweb * t + r.uniform(0, 6)) * np.exp(-t / aus) * (1 - np.exp(-t / (0.004 + an)))
    y += 0.5 * band(r.standard_normal(n), 60, 500) * np.exp(-t / 0.05) + 0.10 * band(r.standard_normal(n), 900, 4200) * np.exp(-t / 0.9) * (1 - np.exp(-t / 0.2))
    return fertig(hof(y, r, 1.2, 0.25), 0.88, 1.6)


def gitter(v: int) -> np.ndarray:
    """Das Fallgitter geht hoch (1) oder kracht herunter (2): Kette, Sperrhaken, Eisen auf Stein."""
    r = np.random.default_rng(3240 + v)
    lang = 2.0 if v == 1 else 1.5
    y = np.zeros(int(lang * SR))

    def klink(bei, laut, tief=1.0):
        n = int(0.3 * SR)
        t = np.arange(n) / SR
        x = sum(a * np.sin(2 * np.pi * f * tief * t + r.uniform(0, 6)) * np.exp(-t / aus) for f, a, aus in ((740, 1, 0.05), (1230, 0.8, 0.04), (1970, 0.6, 0.03), (2890, 0.4, 0.02)))
        dazu(y, x + 0.9 * band(r.standard_normal(n), 800, 5000) * np.exp(-t / 0.008), bei, laut)
    if v == 1:
        for k in range(15):
            klink(0.05 + k * 0.105 + r.uniform(-0.01, 0.01), r.uniform(0.35, 0.6), r.uniform(0.9, 1.1))
        y += 0.10 * band(r.standard_normal(len(y)), 300, 2400) * kurve(len(y), [(0, 0), (0.1, 1), (0.8, 1), (0.9, 0), (1, 0)])
        klink(1.66, 0.9, 0.6)
    else:
        for k in range(6):
            klink(0.02 + k * 0.045, 0.35, 1.1)
        n = int(0.5 * SR)
        t = np.arange(n) / SR
        dazu(y, np.sin(2 * np.pi * np.cumsum(62 + 110 * np.exp(-t / 0.02)) / SR) * np.exp(-t / 0.10) * 1.6 + 1.1 * band(r.standard_normal(n), 120, 1800) * np.exp(-t / 0.05), 0.30, 1.0)
        for k in range(5):
            klink(0.31 + k * 0.03 * (1 + k), 0.9 - 0.14 * k, 0.55)
    return fertig(hof(y, r, 0.9, 0.3), 0.88, 0.3)


#: Ereignis → (Dateiname, Funktion, wie viele, Reichweite)
EREIGNISSE = {"games.crowd.murmur": ("gemurmel", gemurmel, 1, 48), "games.crowd.cheer": ("jubel", jubel, 3, 64), "games.crowd.clap": ("klatschen", klatschen, 2, 48),
              "games.crowd.boo": ("buh", buh, 2, 56), "games.crowd.gasp": ("staunen", staunen, 2, 56), "games.crowd.stomp": ("stampfen", stampfen, 1, 64), "games.gong": ("gong", gong, 1, 72),
              "games.gate_up": ("gitter", lambda v: gitter(1), 1, 40), "games.gate_down": ("gitter_zu", lambda v: gitter(2), 1, 40)}


def main() -> None:
    nur = sys.argv[1:]
    ordner = WURZEL / "sounds/games"
    ordner.mkdir(parents=True, exist_ok=True)
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    for ereignis, (name, mache, wie_viele, weit) in EREIGNISSE.items():
        for v in range(1, wie_viele + 1):
            if not nur or name in nur:
                write_ogg(mache(v), SR, ordner / f"{name}{v}.ogg", 4.0)
                print(name, v, flush=True)
        daten[ereignis] = {"sounds": [{"name": f"kingdomsatwar:games/{name}{v}", "attenuation_distance": weit} for v in range(1, wie_viele + 1)],
                           "subtitle": f"subtitles.kingdomsatwar.{ereignis}"}
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("fertig")


if __name__ == "__main__":
    main()
