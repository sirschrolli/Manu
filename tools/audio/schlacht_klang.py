#!/usr/bin/env python3
"""
Ferner Schlachtlärm (2.0, Teil 10): Aus den Klängen der eigenen Truppen (Klingen, Schilde, Rufe, Trommeln, Hufe) wird ein Getümmel gemischt, wie man es über Hügel und Wälder hört – dumpf,
verwaschen, vom Wind an- und abgeschwollen. Keine fremden Aufnahmen.

    python3 tools/audio/schlacht_klang.py      schreibt sounds/war/schlacht_fern1..3.ogg und die Einträge in sounds.json
"""
from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
from dsp import write_ogg  # noqa: E402

WURZEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"
SR = 44100
LANG = 8.6


def lade(name: str) -> np.ndarray:
    roh = subprocess.run(["ffmpeg", "-v", "error", "-i", str(WURZEL / "sounds" / f"{name}.ogg"), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(roh, np.float32).astype(np.float64)


def dazu(y, x, bei, laut, hoch=1.0):
    if abs(hoch - 1) > 1e-3:
        t = np.arange(int(len(x) / hoch)) * hoch
        x = np.interp(t, np.arange(len(x)), x)
    i = int(bei * SR)
    m = min(len(x), len(y) - i)
    if m > 0:
        y[i:i + m] += x[:m] * laut


def getuemmel(v: int) -> np.ndarray:
    r = np.random.default_rng(700 + v)
    y = np.zeros(int(LANG * SR))
    klingen = [lade(f"entity/troop/clash{i}") for i in (1, 2, 3, 4)]
    schilde = [lade(f"entity/troop/shields{i}") for i in (1, 2)]
    rufe = [lade(f"entity/folk/soldier_{n}") for n in ("hurt1", "hurt2", "hurt3", "warcry1", "warcry2", "warcry3", "death1", "death2")]
    trommel = [lade(f"entity/troop/drum{i}") for i in (1, 2, 3, 4)]
    for _ in range(95):
        dazu(y, klingen[r.integers(4)], r.uniform(0.0, LANG - 1.0), r.uniform(0.10, 0.5), r.uniform(0.75, 1.15))
    for _ in range(9):
        dazu(y, schilde[r.integers(2)], r.uniform(0.0, LANG - 1.2), r.uniform(0.2, 0.5), r.uniform(0.8, 1.05))
    for _ in range(30):
        dazu(y, rufe[r.integers(len(rufe))], r.uniform(0.0, LANG - 1.5), r.uniform(0.15, 0.6), r.uniform(0.78, 1.08))
    takt = r.uniform(0.62, 0.72)
    for k in range(int(LANG / takt) - 1):
        dazu(y, trommel[k % 4], 0.1 + k * takt, 0.9 if k % 4 == 0 else 0.55, 0.92)
    # über Hügel und Wald hinweg: nur das Tiefe kommt an, verwaschen vom Widerhall
    b, a = signal.butter(2, 620 / (SR / 2))
    dumpf = signal.lfilter(b, a, y)
    b, a = signal.butter(2, 90 / (SR / 2), "high")
    dumpf = signal.lfilter(b, a, dumpf)
    hall = r.standard_normal(int(2.6 * SR)) * np.exp(-np.arange(int(2.6 * SR)) / (0.62 * SR))
    b, a = signal.butter(1, 700 / (SR / 2))
    hall = signal.lfilter(b, a, hall)
    hall /= np.sqrt(np.sum(hall ** 2))
    weit = signal.fftconvolve(dumpf, hall)[: len(y)]
    y = 0.35 * dumpf + 0.9 * weit
    # der Wind trägt es mal her, mal fort
    t = np.arange(len(y)) / SR
    wind = 0.72 + 0.28 * np.sin(2 * np.pi * (t / r.uniform(3.4, 4.6) + r.random()))
    rand = np.clip(t / 1.4, 0, 1) * np.clip((LANG - t) / 2.0, 0, 1)
    y *= wind * rand
    return y / np.max(np.abs(y)) * 0.8


def band(x, von, bis, ordnung=2):
    b, a = signal.butter(ordnung, [von / (SR / 2), bis / (SR / 2)], "band")
    return signal.lfilter(b, a, x)


def hof(y, r, lang=0.9, nass=0.3):
    """Etwas Widerhall wie auf freiem Feld vor einem Waldrand: hält vieles Einzelne zusammen."""
    hall = r.standard_normal(int(lang * SR)) * np.exp(-np.arange(int(lang * SR)) / (lang * 0.24 * SR))
    b, a = signal.butter(1, 3200 / (SR / 2))
    hall = signal.lfilter(b, a, hall)
    hall /= np.sqrt(np.sum(hall ** 2))
    return y + nass * signal.fftconvolve(y, hall)[: len(y)]


def tritt(r, schwer=1.0):
    """Ein Stiefel auf festem Boden: dumpf, mit etwas Kies."""
    n = int(0.17 * SR)
    t = np.arange(n) / SR
    bums = np.sin(2 * np.pi * np.cumsum(58 * schwer + 70 * np.exp(-t / 0.016)) / SR) * np.exp(-t / 0.036)
    kies = band(r.standard_normal(n), 700, 3600) * np.exp(-t / 0.026) * (0.5 + 0.5 * r.random(n))
    return bums + 0.5 * kies


def fertig(y, spitze=0.85, aus=0.25):
    n = int(aus * SR)
    y = y.copy()
    y[-n:] *= np.linspace(1, 0, n) ** 1.5
    y = np.tanh(y / (np.percentile(np.abs(y), 99.7) + 1e-9) * 0.9)
    return y / np.max(np.abs(y)) * spitze


def marsch(v: int) -> np.ndarray:
    """Drei Sekunden Gleichschritt: sechs Tritte von vielen, dazu Ketten und Leder."""
    r = np.random.default_rng(910 + v)
    y = np.zeros(int(3.35 * SR))
    klirr = [band(lade(f"entity/troop/clash{i}"), 2500, 9000) for i in (1, 2, 3, 4)]
    for k in range(6):
        for _ in range(46):
            dazu(y, tritt(r, r.uniform(0.85, 1.2)), max(0.0, 0.03 + k * 0.5 + r.normal(0, 0.02)), r.uniform(0.25, 0.8))
        for _ in range(5):
            dazu(y, klirr[r.integers(4)][: int(0.22 * SR)], 0.05 + k * 0.5 + r.uniform(0, 0.12), r.uniform(0.05, 0.14), r.uniform(1.2, 1.7))
    return fertig(hof(y, r, 0.7, 0.35), 0.75)


def sturm(v: int) -> np.ndarray:
    """Hunderte laufen los: ein Gebrüll, das anschwillt, und der Boden unter ihren Füßen."""
    r = np.random.default_rng(930 + v)
    lang = 4.2
    y = np.zeros(int((lang + 0.4) * SR))
    rufe = [lade(f"entity/folk/soldier_{n}") for n in ("warcry1", "warcry2", "warcry3")]
    klirr = [band(lade(f"entity/troop/clash{i}"), 1800, 8000) for i in (1, 2, 3, 4)]
    for i in range(54):
        wann = abs(r.normal(0.25, 0.3)) if i < 30 else r.uniform(0.9, lang - 1.6)
        dazu(y, rufe[r.integers(3)], wann, r.uniform(0.12, 0.42), r.uniform(0.72, 1.06))
    for _ in range(420):
        wann = lang * np.sqrt(r.random()) * 0.95
        dazu(y, tritt(r, r.uniform(0.8, 1.25)), wann, r.uniform(0.15, 0.55) * (0.4 + 0.6 * wann / lang))
    for _ in range(40):
        dazu(y, klirr[r.integers(4)][: int(0.2 * SR)], r.uniform(0.3, lang - 0.4), r.uniform(0.04, 0.12), r.uniform(1.1, 1.6))
    return fertig(hof(y, r, 1.1, 0.4), 0.9, 0.9)


def prall(v: int) -> np.ndarray:
    """Zwei Reihen treffen aufeinander: ein einziger Schlag aus Schilden, Stahl und Holz, der ausklirrt."""
    r = np.random.default_rng(950 + v)
    y = np.zeros(int(2.6 * SR))
    klingen = [lade(f"entity/troop/clash{i}") for i in (1, 2, 3, 4)]
    schilde = [lade(f"entity/troop/shields{i}") for i in (1, 2)]
    rufe = [lade(f"entity/folk/soldier_{n}") for n in ("hurt1", "hurt2", "hurt3", "death1", "warcry2")]
    n = int(0.5 * SR)
    t = np.arange(n) / SR
    dazu(y, np.sin(2 * np.pi * np.cumsum(44 + 60 * np.exp(-t / 0.03)) / SR) * np.exp(-t / 0.11), 0.05, 2.4)
    dazu(y, band(r.standard_normal(n), 160, 1100) * np.exp(-t / 0.06), 0.05, 1.6)
    for _ in range(9):
        dazu(y, schilde[r.integers(2)], 0.04 + abs(r.normal(0, 0.06)), r.uniform(0.35, 0.8), r.uniform(0.62, 0.95))
    for _ in range(30):
        dazu(y, klingen[r.integers(4)], 0.05 + abs(r.normal(0, 0.09)), r.uniform(0.2, 0.7), r.uniform(0.6, 1.05))
    for _ in range(24):
        dazu(y, klingen[r.integers(4)], 0.3 + r.exponential(0.5), r.uniform(0.1, 0.34), r.uniform(0.75, 1.2))
    for _ in range(10):
        dazu(y, rufe[r.integers(5)], r.uniform(0.08, 0.9), r.uniform(0.1, 0.32), r.uniform(0.75, 1.05))
    return fertig(hof(y, r, 1.0, 0.35), 0.95, 0.9)


def pfeilhagel(v: int) -> np.ndarray:
    """Pfeile rauschen über das Feld und schlagen ein."""
    r = np.random.default_rng(970 + v)
    y = np.zeros(int(3.0 * SR))
    for _ in range(64):
        n = int(r.uniform(0.28, 0.5) * SR)
        t = np.linspace(0, 1, n)
        mitte = 2900 - 1500 * t + r.uniform(-300, 300)
        rausch = r.standard_normal(n)
        # ein schmales Rauschen, das im Vorbeiflug tiefer wird
        phase = 2 * np.pi * np.cumsum(mitte) / SR
        b, a = signal.butter(2, 420 / (SR / 2))
        zug = signal.lfilter(b, a, rausch) * np.sin(phase) * np.sin(np.pi * t) ** 1.6
        dazu(y, zug, max(0.0, r.normal(0.75, 0.3)), r.uniform(0.5, 1.5))
    for _ in range(46):
        n = int(0.09 * SR)
        t = np.arange(n) / SR
        tock = band(r.standard_normal(n), 240, 1500) * np.exp(-t / 0.012) + 0.7 * np.sin(2 * np.pi * r.uniform(120, 210) * t) * np.exp(-t / 0.02)
        dazu(y, tock, r.normal(1.75, 0.28), r.uniform(0.15, 0.6))
    return fertig(hof(y, r, 0.6, 0.25), 0.8, 0.5)


EREIGNISSE = {"war.march": ("marschtritt", marsch, 3, 48), "war.charge": ("sturmlauf", sturm, 2, 64), "war.clash": ("zusammenprall", prall, 2, 64), "war.arrows": ("pfeilhagel", pfeilhagel, 2, 48)}


def main() -> None:
    ordner = WURZEL / "sounds/war"
    ordner.mkdir(parents=True, exist_ok=True)
    for v in (1, 2, 3):
        write_ogg(getuemmel(v), SR, ordner / f"schlacht_fern{v}.ogg", 3.0)
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    for ereignis, (name, mache, wie_viele, weit) in EREIGNISSE.items():
        for v in range(1, wie_viele + 1):
            write_ogg(mache(v), SR, ordner / f"{name}{v}.ogg", 4.0)
        daten[ereignis] = {"sounds": [{"name": f"kingdomsatwar:war/{name}{v}", "attenuation_distance": weit} for v in range(1, wie_viele + 1)],
                           "subtitle": f"subtitles.kingdomsatwar.{ereignis}"}
    daten["war.battle.far"] = {"sounds": [{"name": f"kingdomsatwar:war/schlacht_fern{v}", "attenuation_distance": 64} for v in (1, 2, 3)], "subtitle": "subtitles.kingdomsatwar.war.battle.far"}
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("fertig")


if __name__ == "__main__":
    main()
