#!/usr/bin/env python3
"""
Die Klänge der Diebesgilde (Java 2.0, Vorschau 34): der leise Pfiff, die Rauchkugel, Tand, der im Wind klirrt, die Warnglöckchen, eine geschnippte Münze, die Feder, die den Weg zeigt, und der
Schwarm der Elster. Alles gerechnet; im Schwarm rufen dazu die Elstern aus den Aufnahmen der Umgebung (ambient/spot/bird_magpie, gemeinfrei, siehe aufnahmen_quellen.tsv).

    python3 tools/audio/diebe_klang.py      schreibt sounds/magpie/*.ogg und die Einträge "magpie.*" in sounds.json
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
from dsp import write_ogg  # noqa: E402
from schlacht_klang import SR, WURZEL, band, dazu, fertig, hof, lade  # noqa: E402


def ton(f: np.ndarray, r, vibrato: float = 0.0) -> np.ndarray:
    """Ein Ton, dessen Höhe (Hz je Abtastwert) sich ändert."""
    t = np.arange(len(f)) / SR
    return np.sin(2 * np.pi * np.cumsum(f * (1 + vibrato * np.sin(2 * np.pi * 5.6 * t + r.uniform(0, 6)))) / SR)


def pfiff(v: int) -> np.ndarray:
    """Zwei Töne durch die Zähne: einer kurz, einer, der fällt. Leise, mit viel Luft."""
    r = np.random.default_rng(1100 + v)
    y = np.zeros(int(1.25 * SR))
    hoch = (1.0, 0.93, 1.09)[v - 1]
    for bei, lang, von, ueber, bis, laut in ((0.02, 0.17, 1380, 1720, 1760, 0.8), (0.26, 0.36, 2240, 2120, 1590, 1.0)):
        n = int(lang * SR)
        u = np.linspace(0, 1, n)
        f = hoch * np.interp(u, (0, 0.35, 1), (von, ueber, bis))
        huelle = np.clip(u / 0.12, 0, 1) * np.clip((1 - u) / 0.3, 0, 1) ** 0.8
        klang = ton(f, r, 0.006) + 0.10 * ton(2 * f, r, 0.006)
        luft = band(r.standard_normal(n), 1200, 5200) * 0.14
        dazu(y, (klang + luft) * huelle, bei, laut)
    return fertig(hof(y, r, 0.7, 0.22), 0.6, 0.3)


def rauch(v: int) -> np.ndarray:
    """Ein dumpfer Knall, und dann zischt es aus."""
    r = np.random.default_rng(1120 + v)
    n = int(1.5 * SR)
    t = np.arange(n) / SR
    knall = np.sin(2 * np.pi * np.cumsum(58 + 90 * np.exp(-t / 0.03)) / SR) * np.exp(-t / 0.09) + 0.9 * band(r.standard_normal(n), 90, 900) * np.exp(-t / 0.035)
    y = 1.1 * knall
    for k in range(24):                                                                          # das Zischen wird tiefer, während es ausgeht
        a, e = int(k * n / 24), int((k + 2) * n / 24)
        m = min(n, e) - a
        u = k / 24
        stueck = band(r.standard_normal(m), 500 + 1400 * (1 - u), 2400 + 5200 * (1 - u))
        y[a:a + m] += stueck * np.hanning(m) * 0.55 * (1 - u) ** 1.7
    for _ in range(16):
        dazu(y, band(r.standard_normal(300), 1800, 7000) * np.exp(-np.arange(300) / 40), r.uniform(0.03, 0.8), r.uniform(0.1, 0.4))
    return fertig(hof(y, r, 0.6, 0.18), 0.85, 0.4)


def blech(r, f0: float, lang: float, verhaeltnisse, hell: float = 1.0) -> np.ndarray:
    n = int(lang * 5 * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for i, q in enumerate(verhaeltnisse):
        y += np.sin(2 * np.pi * f0 * q * t + r.uniform(0, 6)) * np.exp(-t / (lang / (1 + 0.55 * i))) * (hell ** i) / (1 + 0.5 * i)
    return y * np.clip(t / 0.0008, 0, 1)


def klirren(v: int) -> np.ndarray:
    """Tand, der sich im Wind dreht und aneinanderschlägt."""
    r = np.random.default_rng(1140 + v)
    y = np.zeros(int(1.6 * SR))
    zeit = 0.02
    for _ in range(r.integers(3, 7)):
        dazu(y, blech(r, r.uniform(2100, 4600), r.uniform(0.05, 0.16), (1, 1.47, 2.09, 2.56, 3.4), 0.8), zeit, r.uniform(0.25, 1.0))
        zeit += r.uniform(0.05, 0.24)
    return fertig(hof(y, r, 0.9, 0.24), 0.5, 0.5)


def gloeckchen(v: int) -> np.ndarray:
    """Jemand hat die Schnur berührt: Alle drei schlagen durcheinander."""
    r = np.random.default_rng(1160 + v)
    y = np.zeros(int(2.4 * SR))
    for f0 in (1760 * r.uniform(0.98, 1.02), 2217 * r.uniform(0.98, 1.02), 2637 * r.uniform(0.98, 1.02)):
        zeit = r.uniform(0.0, 0.06)
        for k in range(7):
            dazu(y, blech(r, f0, 0.34, (1, 2.01, 2.63, 3.87, 5.1), 0.62), zeit, 0.9 * 0.74 ** k)
            zeit += r.uniform(0.07, 0.15) * (1 + 0.12 * k)
    return fertig(hof(y, r, 1.1, 0.26), 0.85, 0.7)


def muenze(v: int) -> np.ndarray:
    """Vom Daumen geschnippt: ein Ping, das sich dreht."""
    r = np.random.default_rng(1180 + v)
    n = int(1.0 * SR)
    t = np.arange(n) / SR
    y = blech(r, 3150 + 260 * v, 0.20, (1, 1.64, 2.31, 3.02), 0.7)
    y = np.pad(y, (0, max(0, n - len(y))))[:n] * (0.62 + 0.38 * np.sin(2 * np.pi * 27 * t))
    y[:220] += band(r.standard_normal(220), 1500, 6000) * np.exp(-np.arange(220) / 30) * 0.8
    return fertig(hof(y, r, 0.5, 0.15), 0.5, 0.3)


def federflug(v: int) -> np.ndarray:
    """Die Feder steigt auf und weist den Weg: ein Hauch, darin ein Schimmern."""
    r = np.random.default_rng(1200 + v)
    n = int(1.7 * SR)
    u = np.linspace(0, 1, n)
    y = np.zeros(n)
    for k in range(20):
        a, m = int(k * n / 22), int(2 * n / 22)
        w = k / 20
        mitte = 700 + 2300 * np.sin(np.pi * w)
        y[a:a + m] += band(r.standard_normal(m), mitte * 0.7, mitte * 1.6) * np.hanning(m) * np.sin(np.pi * min(1, w + 0.08)) ** 1.2 * 0.7
    for i, f in enumerate((1318.5, 1760.0, 1975.5, 2637.0, 3520.0)):
        dazu(y, blech(r, f, 0.5, (1, 2.0, 3.01), 0.35) * 0.10, 0.12 + i * 0.13, 1.0 - 0.1 * i)
    return fertig(hof(y * np.clip((1 - u) / 0.1, 0, 1), r, 1.1, 0.25), 0.5, 0.5)


def schwarm(v: int) -> np.ndarray:
    """Zwei Dutzend Elstern fliegen auf: Flügelschläge, dicht und dann auseinander, dazwischen schackert es."""
    r = np.random.default_rng(1220 + v)
    y = np.zeros(int(2.5 * SR))
    for _ in range(22):
        zeit, takt = r.uniform(0.0, 0.22), 1 / r.uniform(8.5, 12.5)
        ende, laut, tief = r.uniform(1.0, 2.0), r.uniform(0.25, 0.7), r.uniform(160, 300)
        while zeit < ende:
            n = int(takt * 0.62 * SR)
            schlag = band(r.standard_normal(n), tief, tief * 5) * np.hanning(n) ** 1.3
            dazu(y, schlag, zeit, laut * (1 - zeit / (ende + 0.4)))
            zeit += takt * r.uniform(0.92, 1.08)
    ruf = [lade(f"ambient/spot/bird_magpie{i}") for i in (1, 2, 3, 4, 5)]
    for i in range(4):
        x = ruf[(i + v) % 5]
        x = x / max(1e-6, np.abs(x).max())
        dazu(y, x[: int(0.9 * SR)] * np.linspace(1, 0.2, min(len(x), int(0.9 * SR))), 0.05 + 0.24 * i, 0.55 - 0.08 * i, r.uniform(0.92, 1.12))
    return fertig(hof(y, r, 0.9, 0.2), 0.9, 0.6)


EREIGNISSE = {"magpie.whistle": ("pfiff", pfiff, 3, 20), "magpie.smoke": ("rauch", rauch, 2, 24), "magpie.jingle": ("klirren", klirren, 4, 12), "magpie.bells": ("gloeckchen", gloeckchen, 3, 32),
              "magpie.coin": ("muenze", muenze, 2, 12), "magpie.feather": ("feder", federflug, 2, 16), "magpie.swarm": ("schwarm", schwarm, 2, 32)}


def main() -> None:
    ordner = WURZEL / "sounds/magpie"
    ordner.mkdir(parents=True, exist_ok=True)
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    for ereignis, (name, mache, wie_viele, weit) in EREIGNISSE.items():
        for v in range(1, wie_viele + 1):
            write_ogg(mache(v), SR, ordner / f"{name}{v}.ogg", 4.0)
        daten[ereignis] = {"sounds": [{"name": f"kingdomsatwar:magpie/{name}{v}", "attenuation_distance": weit} for v in range(1, wie_viele + 1)],
                           "subtitle": f"subtitles.kingdomsatwar.{ereignis}"}
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("fertig")


if __name__ == "__main__":
    main()
