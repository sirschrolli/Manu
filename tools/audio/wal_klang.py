#!/usr/bin/env python3
"""
Klänge der Wale (2.0, R4 „Meer: nur Wale“): der Blas mit dem Atemzug danach, der Sprung, der Aufschlag, der Schlag mit Fluke oder Flosse, die Klicks des Pottwals und zwei
Stoßzähne, die aneinanderreiben. Alles gerechnet wie in waffen_klang.py. Die Gesänge sind die echten Aufnahmen aus sounds/ambient/spot (whale_song, whale_far); Rufe von
Schwertwal und Narwal sind die Delfine von Minecraft, tiefer gespielt.

    python3 tools/audio/wal_klang.py                 schreibt sounds/entity/whale/*.ogg und die Einträge in sounds.json
    python3 tools/audio/wal_klang.py --bild AUS.png  zeichnet Wellen und Klangfarben
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True

import waffen_klang as wk  # noqa: E402
from ambience_dsp import audible_bass, curve, env_ad, filt, glide, rng, tone  # noqa: E402
from dsp import write_ogg  # noqa: E402
from waffen_klang import SR, dazu, fertig, holz, n, rausch  # noqa: E402

ORDNER = "entity/whale"


def tropfen(y: np.ndarray, r, von: float, bis: float, zahl: int, laut: float) -> None:
    """Wasser prasselt zurück: erst dicht, dann einzeln; manche Tropfen klingen (eine Blase, die aufsteigt)."""
    for _ in range(zahl):
        t = von + (bis - von) * r.uniform(0, 1) ** 1.9
        a = laut * r.uniform(0.25, 1.0) * (1.0 - 0.7 * (t - von) / (bis - von))
        m = n(0.05)
        x = 0.7 * filt(rausch(m, int(r.integers(1e6))), "band", [900, 8200], SR, 2) * env_ad(m, SR, 0.0006, r.uniform(0.003, 0.010))
        if r.uniform() < 0.4:
            f = r.uniform(420, 1500)
            x += 0.5 * tone(glide(m, f, f * r.uniform(1.3, 1.9), 0.8), env_ad(m, SR, 0.001, 0.010), SR, harmonics=((1, 1.0),))
        dazu(y, x, t, a)


def blas(v: int) -> np.ndarray:
    """Tonnenweise Luft auf einen Schlag durch ein Rohr, der Nebel zischt; dann zieht er tief Luft, und die Klappe schließt sich."""
    y, m = np.zeros(n(2.5)), n(1.05)
    stoss = curve(m, [(0, 0), (0.025, 1.0), (0.18, 0.82), (0.45, 0.42), (0.75, 0.13), (1, 0)])
    luft = rausch(m, 500 + v)
    hohl = sum(a * filt(luft, "band", [f * 0.82, f * 1.2], SR, 2) for f, a in ((215 + 12 * v, 1.0), (430 + 20 * v, 1.5), (870 + 30 * v, 1.0), (1650, 0.55)))
    dazu(y, hohl * stoss, 0.0, 1.9)
    dazu(y, filt(rausch(m, 510 + v), "band", [2400, 9000], SR, 2) * curve(m, [(0, 0), (0.03, 0.9), (0.25, 0.7), (0.6, 0.25), (1, 0)]), 0.0, 0.34)
    dazu(y, tone(glide(m, 96, 48, 0.5), env_ad(m, SR, 0.004, 0.10), SR, harmonics=((1, 1.0), (2, 0.4))), 0.0, 0.5)
    e = n(0.78)
    ein = rausch(e, 520 + v)
    zug = curve(e, [(0, 0), (0.15, 0.55), (0.6, 1.0), (0.9, 0.75), (1, 0)])
    dazu(y, (filt(ein, "band", [330, 620], SR, 2) * 1.3 + filt(ein, "band", [760, 1500], SR, 2) * np.linspace(0.3, 1.0, e)) * zug, 1.18 + 0.05 * v, 0.62)
    dazu(y, holz(150, 530 + v, 0.03), 1.95 + 0.05 * v, 0.20)
    tropfen(y, rng(540 + v), 0.25, 1.4, 26, 0.10)
    return fertig(np.tanh(1.1 * y), -1.5, 0.16, 1.1, 550 + v, unten=45.0)


def sprung(v: int) -> np.ndarray:
    """Er bricht durch die Oberfläche: Das Wasser reißt auf und rinnt an ihm herab."""
    m, y = n(2.2), np.zeros(n(2.4))
    dazu(y, filt(rausch(m, 560 + v), "band", [130, 1500], SR, 2) * curve(m, [(0, 0), (0.10, 0.6), (0.20, 1.0), (0.4, 0.45), (0.7, 0.18), (1, 0)]), 0.0, 1.5)
    dazu(y, filt(rausch(m, 563 + v), "band", [1800, 8500], SR, 2) * curve(m, [(0, 0), (0.14, 0.5), (0.24, 0.9), (0.5, 0.45), (1, 0)]), 0.0, 0.42)
    dazu(y, tone(glide(m, 52, 88, 1.0), env_ad(m, SR, 0.16, 0.22), SR, harmonics=((1, 1.0), (2, 0.5))), 0.0, 0.6)
    tropfen(y, rng(566 + v), 0.3, 2.2, 90, 0.26)
    return audible_bass(fertig(np.tanh(1.1 * y), -2.0, 0.2, 1.2, 569 + v), SR)


def aufschlag(v: int) -> np.ndarray:
    """Dreißig Tonnen schlagen flach aufs Meer: der Knall, der dumpfe Schlag, die Wand aus Wasser, dann regnet es."""
    m, y, r = n(4.4), np.zeros(n(4.6)), rng(570 + v)
    knall = rausch(m, 571 + v) * env_ad(m, SR, 0.0015, 0.045) + 1.6 * filt(rausch(m, 574 + v), "low", 800, SR, 2) * env_ad(m, SR, 0.002, 0.15)
    dazu(y, np.tanh(2.4 * knall), 0.0, 1.2)
    for start, f, a in ((0.0, 82 - 5 * v, 1.3), (0.10, 54, 1.0), (0.26, 41, 0.6)):
        dazu(y, tone(glide(m, f, 25, 0.7), env_ad(m, SR, 0.005, 0.36), SR, harmonics=((1, 1.0), (2, 0.55), (3, 0.25))), start, a)
    dazu(y, filt(rausch(m, 577 + v), "band", [110, 1700], SR, 2) * curve(m, [(0, 0), (0.03, 0.9), (0.09, 1.0), (0.22, 0.6), (0.45, 0.25), (1, 0)]), 0.02, 1.7)
    dazu(y, filt(rausch(m, 580 + v), "band", [1900, 9000], SR, 2) * curve(m, [(0, 0), (0.05, 0.6), (0.13, 1.0), (0.3, 0.6), (0.6, 0.22), (1, 0)]), 0.0, 0.50)
    tropfen(y, r, 0.5, 4.2, 210, 0.30)
    return audible_bass(fertig(np.tanh(1.2 * y), -0.7, 0.32, 2.0, 583 + v, echo=0.22, unten=24.0), SR)


def klatsch(v: int) -> np.ndarray:
    """Die Fluke (oder die lange Flosse) klatscht flach aufs Wasser."""
    m, y = n(1.9), np.zeros(n(2.0))
    dazu(y, np.tanh(3.0 * rausch(m, 590 + v) * env_ad(m, SR, 0.0006, 0.022)), 0.0, 1.0)
    dazu(y, filt(rausch(m, 593 + v), "low", 950, SR, 2) * env_ad(m, SR, 0.001, 0.07), 0.0, 2.0)
    dazu(y, tone(glide(m, 112 - 7 * v, 44, 0.5), env_ad(m, SR, 0.002, 0.14), SR, harmonics=((1, 1.0), (2, 0.5), (3, 0.2))), 0.0, 0.9)
    dazu(y, filt(rausch(m, 596 + v), "band", [500, 7000], SR, 2) * curve(m, [(0, 0), (0.05, 0.8), (0.16, 0.55), (0.45, 0.16), (1, 0)]), 0.01, 0.55)
    tropfen(y, rng(599 + v), 0.18, 1.8, 70, 0.24)
    return audible_bass(fertig(np.tanh(1.1 * y), -1.0, 0.24, 1.6, 602 + v, echo=0.18), SR)


def klicks(v: int) -> np.ndarray:
    """Der Pottwal tastet sich mit Klicks durch die Dunkelheit; jeder ist ein Hammerschlag, der im Kopf hin und her läuft."""
    r = rng(610 + v)
    takt = ((0.0, 0.46, 0.92, 1.37, 1.83, 2.28, 2.74), (0.0, 0.34, 0.68, 0.84, 1.0, 1.9, 2.24, 2.58, 2.74, 2.9), (0.0, 0.52, 1.02, 1.49, 1.92, 2.31, 2.66, 2.97, 3.24, 3.47))[v % 3]
    y = np.zeros(n(takt[-1] + 1.2))
    for i, t in enumerate(takt):
        a = r.uniform(0.8, 1.0)
        for k in range(4):                                                                       # das Echo im eigenen Kopf: ein paar Tausendstel später noch einmal, leiser
            m = n(0.03)
            x = filt(rausch(m, int(r.integers(1e6))), "band", [1300, 8500], SR, 2) * env_ad(m, SR, 0.0002, 0.0016)
            x += 0.7 * tone(np.full(m, 610.0), env_ad(m, SR, 0.0003, 0.006), SR, harmonics=((1, 1.0), (2.7, 0.6)))
            dazu(y, x, t + 0.0058 * k, a * 0.42 ** k)
    return fertig(y, -3.0, 0.42, 1.9, 620 + v, echo=0.30, unten=120.0)


def zahn(v: int) -> np.ndarray:
    """Elfenbein auf Elfenbein: ein Schlag, ein Schaben, ein zweiter Schlag."""
    m, y, r = n(0.8), np.zeros(n(1.5)), rng(630 + v)
    dazu(y, holz(640 + 40 * v, 631 + v, 0.03), 0.0, 1.0)
    dazu(y, holz(1180, 632 + v, 0.018), 0.004, 0.5)
    rau = filt(rausch(m, 633 + v), "band", [700, 4200], SR, 2) * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(np.linspace(22, 46, m)) / SR)).clip(0) ** 2
    dazu(y, rau * curve(m, [(0, 0), (0.2, 0.7), (0.7, 1.0), (1, 0)]), 0.14, 0.34)
    dazu(y, holz(560 + 30 * v, 634 + v, 0.035), 0.86 + r.uniform(0, 0.08), 0.8)
    return fertig(y, -4.0, 0.2, 0.9, 636 + v, unten=150.0)


#: Ereignis: (Dateiname, Funktion, wie viele Fassungen)
KLAENGE = {"entity.whale.blow": ("blow", blas, 3), "entity.whale.leap": ("leap", sprung, 2), "entity.whale.crash": ("crash", aufschlag, 3), "entity.whale.slap": ("slap", klatsch, 3),
           "entity.whale.clicks": ("clicks", klicks, 3), "entity.whale.tusk": ("tusk", zahn, 3)}


def _delfin(was: str, hoch: float, laut: float = 1.0) -> list[dict]:
    return [dict(name=f"minecraft:entity.dolphin.{was}", type="event", pitch=hoch, volume=laut)]


def alles() -> dict[str, np.ndarray]:
    return {f"{datei}{i + 1}": fn(i) for datei, fn, zahl in KLAENGE.values() for i in range(zahl)}


def eintraege() -> dict[str, dict]:
    aus = {name: [dict(name=f"kingdomsatwar:{ORDNER}/{datei}{i + 1}") for i in range(zahl)] for name, (datei, _, zahl) in KLAENGE.items()}
    aus["entity.whale.song"] = [dict(name=f"kingdomsatwar:ambient/spot/whale_song{i + 1}") for i in range(8)]
    aus["entity.whale.deep_song"] = [dict(name=f"kingdomsatwar:ambient/spot/whale_far{i + 1}", pitch=0.72) for i in range(7)]
    aus["entity.whale.hurt"] = _delfin("hurt", 0.50)
    aus["entity.whale.death"] = _delfin("death", 0.50)
    aus["entity.orca.call"] = _delfin("ambient_water", 0.60)
    aus["entity.orca.bite"] = _delfin("attack", 0.66)
    aus["entity.narwhal.call"] = _delfin("ambient_water", 0.82, 0.8)
    return {name: dict(sounds=s, subtitle=f"subtitles.kingdomsatwar.{name}") for name, s in aus.items()}


def main(argv: list[str]) -> None:
    klaenge = alles()
    if argv and argv[0] == "--bild":
        wk.bild(klaenge, argv[1])
        return
    (wk.WURZEL / "sounds" / ORDNER).mkdir(parents=True, exist_ok=True)
    for name, y in klaenge.items():
        write_ogg(y, SR, wk.WURZEL / "sounds" / ORDNER / f"{name}.ogg", 5.0)
    pfad = wk.WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    daten.update(eintraege())
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(len(klaenge), "Klänge,", len(eintraege()), "Einträge")


if __name__ == "__main__":
    main(sys.argv[1:])
