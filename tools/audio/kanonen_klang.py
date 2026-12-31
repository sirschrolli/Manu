#!/usr/bin/env python3
"""
Klänge des großen Kriegs (2.0, Teil 10): die Drachenkanone (Lunte, Schuss, der ferne Donner, Wischer, Ansetzen der Kugel, Rückstoß), Einschlag der Kugel, Pulverfass (Tritt, Rollen, Knall)
und die einstürzende Mauer (Knirschen, Einsturz). Alles gerechnet wie in waffen_klang.py, keine fremden Aufnahmen.

    python3 tools/audio/kanonen_klang.py                 schreibt sounds/siege/*.ogg und die Einträge in sounds.json
    python3 tools/audio/kanonen_klang.py --bild AUS.png  zeichnet Wellen und Klangfarben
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
from waffen_klang import SR, dazu, fertig, holz, metall, n, rausch  # noqa: E402

ORDNER = "siege"


def lunte(v: int) -> np.ndarray:
    """Die Lunte faucht auf und zischt, die Funken knistern."""
    m, y, r = n(1.05), np.zeros(n(1.05)), rng(100 + v)
    huelle = curve(m, [(0, 0), (0.05, 1), (0.25, 0.6), (0.85, 0.75), (1, 0)])
    y += 0.6 * filt(rausch(m, 101 + v), "band", [2600, 9800], SR, 2) * huelle * (0.7 + 0.3 * np.abs(filt(rausch(m, 102 + v), "low", 40, SR, 2) * 9))
    for _ in range(26):
        k = n(r.uniform(0.004, 0.012))
        dazu(y, rausch(k, int(r.integers(1e6))) * env_ad(k, SR, 0.0003, 0.002), r.uniform(0.02, 0.95), r.uniform(0.3, 1.0))
    return fertig(y, -7.0, 0.1, 0.3, 103)


def schuss(v: int) -> np.ndarray:
    """Der Knall, der Schlag in die Brust, das Rohr dröhnt nach, und der Donner rollt übers Land."""
    m, y, r = n(4.2), np.zeros(n(4.2)), rng(110 + v)
    stoss = rausch(m, 111 + v) * env_ad(m, SR, 0.0006, 0.034 + 0.004 * v)
    stoss += 1.7 * filt(rausch(m, 121 + v), "low", 900, SR, 2) * env_ad(m, SR, 0.001, 0.13)
    dazu(y, np.tanh(3.0 * stoss), 0.0, 1.5)
    # zwei Bauchschläge dicht hintereinander, sie sacken weit hinunter
    for start, f, a in ((0.0, 92 - 5 * v, 1.25), (0.055, 61, 0.9)):
        dazu(y, tone(glide(m, f, 24, 0.7), env_ad(m, SR, 0.003, 0.42), SR, harmonics=((1, 1.0), (2, 0.5), (3, 0.22), (4, 0.1))), start, a)
    # Feuer und Rauch
    dazu(y, filt(rausch(m, 131 + v), "band", [90, 620], SR, 2) * env_ad(m, SR, 0.02, 0.5), 0.02, 1.0)
    # das bronzene Rohr singt kurz mit
    dazu(y, metall(((148, 1.0), (391, 0.6), (722, 0.4), (1180, 0.22), (1910, 0.12)), 1.8, 0.30, 140 + v), 0.012, 0.16)
    # der Donner rollt zurück
    rollen = filt(rausch(m, 151 + v), "low", 150, SR, 2) * curve(m, [(0, 0), (0.12, 0.2), (0.24, 1.0), (0.38, 0.45), (0.5, 0.75), (0.68, 0.3), (1, 0)])
    dazu(y, rollen, 0.0, 1.5)
    # die Lafette springt zurück und setzt auf
    dazu(y, holz(96, 160 + v, 0.09), 0.24 + 0.02 * v, 0.35)
    dazu(y, holz(74, 161 + v, 0.12), 0.40 + 0.02 * v, 0.28)
    y = np.tanh(1.3 * y)
    return audible_bass(fertig(y, -0.6, 0.6, 3.0, 170 + v, echo=0.42, unten=24.0), SR)


def fern(v: int) -> np.ndarray:
    """Dieselbe Kanone hinter dem Hügel: nur noch ein dumpfer Donner."""
    m, y = n(3.4), np.zeros(n(3.4))
    dazu(y, tone(glide(m, 58 - 4 * v, 26, 0.6), env_ad(m, SR, 0.02, 0.42), SR, harmonics=((1, 1.0), (2, 0.6), (3, 0.3))), 0.0, 1.0)
    dazu(y, filt(rausch(m, 181 + v), "low", 210, SR, 2) * curve(m, [(0, 0), (0.03, 1), (0.16, 0.5), (0.3, 0.8), (0.55, 0.3), (1, 0)]), 0.0, 1.6)
    return audible_bass(fertig(np.tanh(1.2 * y), -3.0, 0.5, 2.6, 190 + v, unten=24.0), SR)


def wischer(v: int) -> np.ndarray:
    """Der nasse Wischer fährt durchs heiße Rohr: schaben und ein Zischen."""
    m, y = n(1.0), np.zeros(n(1.0))
    hin = curve(m, [(0, 0), (0.12, 0.9), (0.40, 1), (0.46, 0.1), (0.54, 0.1), (0.62, 0.9), (0.92, 0.8), (1, 0)])
    y += 0.5 * filt(rausch(m, 200 + v), "band", [260, 1500], SR, 2) * hin
    y += 0.2 * filt(rausch(m, 201 + v), "band", [4200, 9000], SR, 2) * curve(m, [(0, 0), (0.3, 0.4), (0.5, 1), (1, 0)])
    dazu(y, metall(((210, 1.0), (560, 0.5), (1240, 0.3)), 0.5, 0.08, 203 + v), 0.44, 0.4)
    return fertig(y, -6.0, 0.2, 0.5, 205)


def ansetzen(v: int) -> np.ndarray:
    """Die Kugel rollt ins Rohr und schlägt hinten auf die Ladung."""
    y, r = np.zeros(n(1.3)), rng(210 + v)
    m = n(0.75)
    dazu(y, filt(rausch(m, 211 + v), "band", [120, 900], SR, 2) * curve(m, [(0, 0.1), (0.7, 0.8), (1, 0.3)]) * (0.6 + 0.4 * np.sin(np.arange(m) / SR * 2 * np.pi * 17)), 0.05, 0.6)
    for i in range(5):
        dazu(y, metall(((330, 1.0), (870, 0.6), (1660, 0.4), (2900, 0.2)), 0.3, 0.05, 212 + i), 0.06 + i * 0.14 + r.uniform(-0.02, 0.02), 0.22)
    dazu(y, metall(((180, 1.0), (430, 0.8), (980, 0.5), (1720, 0.3)), 0.6, 0.12, 220 + v), 0.82, 0.9)
    dazu(y, holz(120, 221 + v, 0.06), 0.82, 0.7)
    return fertig(y, -4.0, 0.2, 0.5, 222)


def einschlag(v: int) -> np.ndarray:
    """Eisen auf Mauerwerk: ein harter Schlag, der Stein birst, Brocken fallen."""
    m, y, r = n(2.4), np.zeros(n(2.4)), rng(230 + v)
    dazu(y, np.tanh(2.6 * (rausch(m, 231 + v) * env_ad(m, SR, 0.0005, 0.03) + 1.4 * filt(rausch(m, 232 + v), "low", 700, SR, 2) * env_ad(m, SR, 0.001, 0.12))), 0.0, 1.2)
    dazu(y, tone(glide(m, 104 - 8 * v, 34, 0.4), env_ad(m, SR, 0.002, 0.2), SR, harmonics=((1, 1.0), (2, 0.5), (3, 0.2))), 0.0, 0.9)
    dazu(y, metall(((520, 1.0), (1310, 0.6), (2350, 0.4)), 0.5, 0.05, 233 + v), 0.003, 0.25)
    broeckeln(y, r, 0.12, 1.9, 34, 0.55)
    return audible_bass(fertig(np.tanh(1.2 * y), -1.5, 0.35, 1.3, 240 + v, echo=0.22), SR)


def broeckeln(y: np.ndarray, r, von: float, bis: float, zahl: int, laut: float, gross: float = 1.0) -> None:
    """Brocken schlagen auf und kollern, erst dicht, dann einzeln."""
    for _ in range(zahl):
        t = von + (bis - von) * r.uniform(0, 1) ** 1.8
        f = r.uniform(130, 620) / gross
        a = laut * r.uniform(0.3, 1.0) * (1.0 - 0.6 * (t - von) / (bis - von))
        m = n(0.22)
        x = sum(b * np.sin(2 * np.pi * f * k * np.arange(m) / SR + r.uniform(0, 6)) * env_ad(m, SR, 0.0006, c) for k, b, c in ((1.0, 1.0, 0.022), (1.63, 0.7, 0.014), (2.71, 0.5, 0.009)))
        x += 0.8 * filt(rausch(m, int(r.integers(1e6))), "band", [f * 1.4, min(9000, f * 9)], SR, 2) * env_ad(m, SR, 0.0005, 0.012)
        dazu(y, x, t, a)


def knirschen(v: int) -> np.ndarray:
    """Die Mauer gibt nach: Stein reibt auf Stein, Risse knacken, Mörtel rieselt."""
    m, y, r = n(1.2), np.zeros(n(1.2)), rng(250 + v)
    reiben = filt(rausch(m, 251 + v), "band", [70, 420], SR, 2) * (0.35 + 0.65 * np.abs(filt(rausch(m, 252 + v), "low", 14, SR, 2) * 22).clip(0, 1))
    y += 1.4 * reiben * curve(m, [(0, 0), (0.15, 0.8), (0.7, 1), (1, 0)])
    for _ in range(7):
        dazu(y, np.tanh(2 * rausch(n(0.05), int(r.integers(1e6))) * env_ad(n(0.05), SR, 0.0004, 0.007)), r.uniform(0.05, 1.0), r.uniform(0.2, 0.7))
    y += 0.12 * filt(rausch(m, 253 + v), "band", [2400, 8000], SR, 2) * curve(m, [(0, 0), (0.4, 1), (1, 0.4)])
    return fertig(y, -4.5, 0.25, 0.8, 254)


def einsturz(v: int) -> np.ndarray:
    """Alles auf einmal: ein Grollen, das anschwillt, der Aufschlag, dann poltern noch lange die Brocken."""
    m, y, r = n(5.6), np.zeros(n(5.6)), rng(260 + v)
    dazu(y, filt(rausch(m, 261 + v), "low", 260, SR, 2) * curve(m, [(0, 0), (0.05, 0.6), (0.13, 1), (0.2, 1.3), (0.36, 0.7), (0.6, 0.3), (1, 0)]), 0.0, 2.2)
    dazu(y, filt(rausch(m, 262 + v), "band", [260, 2600], SR, 2) * curve(m, [(0, 0), (0.06, 0.4), (0.15, 1), (0.28, 0.55), (0.5, 0.2), (0.8, 0)]), 0.0, 0.8)
    for start, f, a in ((0.55, 70, 0.9), (0.78, 52, 1.2), (0.95, 60, 0.8), (1.3, 47, 0.6)):
        dazu(y, tone(glide(m, f, 22, 0.6), env_ad(m, SR, 0.004, 0.3), SR, harmonics=((1, 1.0), (2, 0.6), (3, 0.3))), start + 0.03 * v, a)
    broeckeln(y, r, 0.15, 1.5, 90, 0.8, 1.7)
    broeckeln(y, r, 1.0, 5.0, 85, 0.6, 1.1)
    return audible_bass(fertig(np.tanh(1.2 * y), -0.8, 0.45, 2.0, 270 + v, echo=0.30, unten=22.0), SR)


def tritt(v: int) -> np.ndarray:
    """Ein Tritt gegen das volle Fass: dumpf, die Reifen klirren."""
    y = np.zeros(n(0.7))
    dazu(y, holz(92 + 5 * v, 280 + v, 0.09), 0.0, 1.0)
    dazu(y, holz(148, 281 + v, 0.05), 0.015, 0.5)
    dazu(y, metall(((760, 1.0), (1920, 0.5), (3300, 0.3)), 0.3, 0.03, 282 + v), 0.01, 0.16)
    dazu(y, holz(70, 283 + v, 0.10), 0.26, 0.6)
    return fertig(y, -3.0, 0.15, 0.4, 284)


def rollen(v: int) -> np.ndarray:
    """Das Fass rollt: Die Reifen poltern über den Boden, das Pulver rutscht."""
    m, y, r = n(0.9), np.zeros(n(0.9)), rng(290 + v)
    y += 0.8 * filt(rausch(m, 291 + v), "band", [60, 320], SR, 2) * (0.6 + 0.4 * np.sin(np.arange(m) / SR * 2 * np.pi * 7.5)) * curve(m, [(0, 0), (0.12, 1), (0.85, 1), (1, 0)])
    for i in range(6):
        dazu(y, holz(r.uniform(85, 130), 292 + i + 10 * v, 0.045), 0.05 + i * 0.14 + r.uniform(-0.02, 0.02), r.uniform(0.25, 0.5))
    y += 0.08 * filt(rausch(m, 293 + v), "band", [2000, 6000], SR, 2) * curve(m, [(0, 0), (0.5, 1), (1, 0)])
    return fertig(y, -6.0, 0.08, 0.3, 294)


def fassknall(v: int) -> np.ndarray:
    """Zwanzig Pfund Pulver auf einmal: tiefer und breiter als die Kanone, dann regnet es Holz und Steine."""
    m, y, r = n(5.0), np.zeros(n(5.0)), rng(300 + v)
    stoss = rausch(m, 301 + v) * env_ad(m, SR, 0.0008, 0.06) + 2.2 * filt(rausch(m, 302 + v), "low", 600, SR, 2) * env_ad(m, SR, 0.002, 0.24)
    dazu(y, np.tanh(3.2 * stoss), 0.0, 1.6)
    for start, f, a in ((0.0, 78 - 4 * v, 1.4), (0.07, 50, 1.2), (0.16, 38, 0.8)):
        dazu(y, tone(glide(m, f, 20, 0.9), env_ad(m, SR, 0.004, 0.6), SR, harmonics=((1, 1.0), (2, 0.55), (3, 0.28), (4, 0.12))), start, a)
    dazu(y, filt(rausch(m, 303 + v), "band", [70, 700], SR, 2) * env_ad(m, SR, 0.03, 0.8), 0.03, 1.2)
    dazu(y, filt(rausch(m, 304 + v), "low", 130, SR, 2) * curve(m, [(0, 0), (0.15, 0.4), (0.3, 1), (0.5, 0.5), (0.65, 0.6), (1, 0)]), 0.0, 1.8)
    for _ in range(26):
        dazu(y, holz(r.uniform(160, 520), int(r.integers(1e6)), r.uniform(0.01, 0.03)), 0.7 + 2.6 * r.uniform(0, 1) ** 1.5, r.uniform(0.08, 0.3))
    broeckeln(y, r, 0.6, 3.6, 30, 0.35)
    y = np.tanh(1.3 * y)
    return audible_bass(fertig(y, -0.5, 0.6, 3.2, 310 + v, echo=0.45, unten=22.0), SR)


#: Ereignis: (Dateiname, Funktion, wie viele Fassungen, so weit zu hören)
KLAENGE = {
    "siege.cannon.fuse": ("lunte", lunte, 2, 24), "siege.cannon.fire": ("kanone", schuss, 3, 120), "siege.cannon.far": ("kanone_fern", fern, 2, 420),
    "siege.cannon.swab": ("wischer", wischer, 2, 20), "siege.cannon.ram": ("ansetzen", ansetzen, 2, 24), "siege.ball.impact": ("einschlag", einschlag, 3, 72),
    "siege.wall.creak": ("knirschen", knirschen, 3, 48), "siege.wall.collapse": ("einsturz", einsturz, 2, 140),
    "siege.keg.kick": ("fasstritt", tritt, 2, 20), "siege.keg.roll": ("fassrollen", rollen, 3, 20), "siege.keg.explode": ("fassknall", fassknall, 2, 160),
}


def alles() -> dict[str, np.ndarray]:
    return {f"{datei}{i + 1}": fn(i) for datei, fn, zahl, _ in KLAENGE.values() for i in range(zahl)}


def eintraege() -> dict[str, dict]:
    return {name: dict(sounds=[dict(name=f"kingdomsatwar:{ORDNER}/{datei}{i + 1}", attenuation_distance=weit) for i in range(zahl)], subtitle=f"subtitles.kingdomsatwar.{name}")
            for name, (datei, _, zahl, weit) in KLAENGE.items()}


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
