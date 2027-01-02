#!/usr/bin/env python3
"""
Die Klänge der Hängenden Gärten (Java 2.0, Wunder der Siedlung): Wasser aus der Gießkanne und das Erblühen eines neuen Beets – ein paar helle Saiten, die nach oben laufen. Alles gerechnet.

    python3 tools/audio/garten_klang.py      schreibt sounds/gardens/*.ogg und die Einträge "gardens.*" in sounds.json
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
from dsp import write_ogg  # noqa: E402
from schlacht_klang import SR, WURZEL, band, dazu, fertig, hof  # noqa: E402


def kurve(n, punkte):
    u = np.linspace(0, 1, n)
    return np.interp(u, [p[0] for p in punkte], [p[1] for p in punkte])


def tropfen(r, tief=1.0):
    """Ein Tropfen, der in nasse Erde fällt: eine kleine Blase, deren Ton nach oben rutscht."""
    d = r.uniform(0.010, 0.045)
    n = int(d * SR)
    t = np.arange(n) / SR
    f = r.uniform(900, 3600) * tief
    return np.sin(2 * np.pi * (f * t + f * r.uniform(2, 9) * t * t)) * np.exp(-t / (d * 0.26)) * np.minimum(1, t / 0.0012)


def giessen(v: int) -> np.ndarray:
    """Ein feiner Regen aus der Brause, darunter plätschert es dichter."""
    r = np.random.default_rng(3600 + v)
    lang = 2.5
    n = int(lang * SR)
    y = np.zeros(n + SR // 2)
    dichte = kurve(n, [(0, 0), (0.10, 0.9), (0.55, 1.0), (0.82, 0.7), (1, 0)])
    for bei in np.sort(r.uniform(0.02, lang - 0.1, 620)):
        laut = dichte[int(bei * SR)]
        if r.random() < laut:
            dazu(y, tropfen(r, 1.0 if r.random() < 0.75 else 0.45), bei, laut * r.uniform(0.15, 1.0) ** 2)
    rausch = band(r.standard_normal(n), 2200, 9000) * 0.16 + band(r.standard_normal(n), 500, 1800) * 0.07
    y[:n] += rausch * dichte * (1 + 0.25 * band(r.standard_normal(n), 2, 9) * 6)
    return fertig(hof(y, r, 0.5, 0.12), 0.7, 0.35)


def saite(f, lang, r, hell=0.5):
    """Eine gezupfte Saite (Karplus und Strong), weich angeschlagen wie an einer Harfe."""
    n = int(lang * SR)
    p = SR / f
    k = int(p)
    puffer = r.uniform(-1, 1, k + 2)
    puffer = np.convolve(puffer, np.ones(3) / 3, "same") * (1 - hell) + puffer * hell
    y = np.zeros(n)
    y[: len(puffer)] = puffer
    bruch = p - k
    daempf = 0.5 ** (1.0 / (f * lang * 0.42))
    for i in range(k + 2, n):
        y[i] += daempf * (0.5 * (y[i - k] * (1 - bruch) + y[i - k - 1] * bruch) + 0.5 * (y[i - k - 1] * (1 - bruch) + y[i - k - 2] * bruch))
    t = np.arange(n) / SR
    return y * np.minimum(1, t / 0.002) * kurve(n, [(0, 1), (0.85, 0.6), (1, 0)])


def erbluehen(v: int) -> np.ndarray:
    r = np.random.default_rng(3640 + v)
    y = np.zeros(int(4.6 * SR))
    d = 293.66
    leiter = [d, d * 5 / 4, d * 3 / 2, d * 5 / 3, d * 2, d * 5 / 2, d * 3, d * 4]
    for i, f in enumerate(leiter):
        bei = 0.05 + 0.115 * i - 0.003 * i * i
        dazu(y, saite(f, 3.2, r, 0.35), bei, 0.62 + 0.05 * i)
        # dazu ein Hauch Glas
        n = int(2.2 * SR)
        t = np.arange(n) / SR
        dazu(y, (np.sin(2 * np.pi * 2 * f * t) + 0.4 * np.sin(2 * np.pi * 5.4 * f * t) * np.exp(-t / 0.12)) * np.exp(-t / 0.55) * np.minimum(1, t / 0.004), bei + 0.02, 0.07)
    for f in (d, d * 3 / 2, d * 2, d * 5 / 2):
        dazu(y, saite(f, 3.0, r, 0.25), 1.18, 0.5)
    # Blätter rascheln leise nach oben
    n = int(1.6 * SR)
    dazu(y, band(r.standard_normal(n), 2600, 8500) * kurve(n, [(0, 0), (0.5, 1), (1, 0)]) * (0.5 + 0.5 * np.abs(band(r.standard_normal(n), 6, 22) * 9).clip(0, 1)), 0.1, 0.05)
    return fertig(hof(y, r, 1.6, 0.45), 0.8, 1.2)


#: Ereignis → (Dateiname, Funktion, wie viele, Reichweite)
EREIGNISSE = {"gardens.pour": ("giessen", giessen, 3, 16), "gardens.bloomed": ("erbluehen", erbluehen, 1, 32)}


def main() -> None:
    ordner = WURZEL / "sounds/gardens"
    ordner.mkdir(parents=True, exist_ok=True)
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    for ereignis, (name, mache, wie_viele, weit) in EREIGNISSE.items():
        for v in range(1, wie_viele + 1):
            y = mache(v)
            write_ogg(y, SR, ordner / f"{name}{v}.ogg", 4.0)
            print(name, v, round(len(y) / SR, 2), "s", "Mittel", round(float(np.sqrt(np.mean(y ** 2))), 3), flush=True)
        daten[ereignis] = {"sounds": [{"name": f"kingdomsatwar:gardens/{name}{v}", "attenuation_distance": weit} for v in range(1, wie_viele + 1)],
                           "subtitle": f"subtitles.kingdomsatwar.{ereignis}"}
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
