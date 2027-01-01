#!/usr/bin/env python3
"""
Die Laute der beiden bösen Fische aus dem tiefen Urmeer (2.0 Vorschau 30): Tiefenschlinger (Stöhnen, das Anschwellen vor dem Sprung, das Maul, das Schütteln) und
Blitzaal (Summen, Aufladen, Schlag). Aus echten Aufnahmen wie die Umgebung (aufnahmen.py), langsamer und dumpf wie unter Wasser.

    python3 tools/audio/tiefsee_klang.py            schreibt sounds/entity/gulper und sounds/entity/storm_eel und die Einträge in sounds.json
    python3 tools/audio/tiefsee_klang.py --bogen X  dazu Bilder der Klangfarben
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True

import aufnahmen as au  # noqa: E402
from aufnahme_dsp import SR, band, fern, hoch, pegle, raender, raum, rng, stille_weg, tief, tonhoehe  # noqa: E402
from aufnahmen_tabelle import G, S, lege  # noqa: E402

WURZEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"


def q(s, nr: int = 0) -> np.ndarray:
    """Ein Stück aus einer Aufnahme, auf Spitze 1."""
    teile = au.schnitte(s)
    x = teile[nr % len(teile)]
    return x / (np.abs(x).max() + 1e-9)


def lang(x: np.ndarray, sek: float) -> np.ndarray:
    n = int(sek * SR)
    while len(x) < n:
        k = min(len(x) // 3, int(0.12 * SR))
        a, b = x[:-k] if k else x, x
        x = np.concatenate([a, x[-k:] * np.linspace(1, 0, k) + b[:k] * np.linspace(0, 1, k), b[k:]]) if k else np.concatenate([x, x])
    return x[:n]


def huelle(x: np.ndarray, *punkte) -> np.ndarray:
    t = np.arange(len(x)) / SR
    return x * np.interp(t, [p[0] for p in punkte], [p[1] for p in punkte])


def warm(x: np.ndarray, k: float = 2.2) -> np.ndarray:
    """Weich übersteuert: So hört man auch das ganz Tiefe auf kleinen Lautsprechern."""
    x = x / (np.abs(x).max() + 1e-9)
    return np.tanh(k * x) / np.tanh(k)


def gleit(x: np.ndarray, von: float, nach: float) -> np.ndarray:
    """Die Tonhöhe gleitet über die ganze Länge."""
    f = np.linspace(von, nach, int(len(x) / ((von + nach) / 2)))
    ort = np.cumsum(f)
    ort = ort[ort < len(x) - 1]
    return np.interp(ort, np.arange(len(x)), x)


def unter(x: np.ndarray, dumpf: float, rt: float, nass: float, saat: int) -> np.ndarray:
    """Unter Wasser: Höhen weg, ein dichter Nachhall."""
    return raum(tief(x, dumpf, 2), rt, nass, saat=saat, dumpf=dumpf)


# ------------------------------------------------------------------------------------------- der Tiefenschlinger

def gulper_ambient(v: int) -> np.ndarray:
    roh = [q(G("ms/lion_bellow", ton=0.30, ein=0.3, aus=0.8)), q(G("rd/creature_roar_03", ton=0.28, ein=0.3, aus=0.8)), q(S("li/humpback", 90, 1400, 3, laenge=(1.4, 4.0), pause=0.8, ueber=7, hoch=50, ton=0.34, ein=0.5, aus=1.0), 1),
           q(G("ms/leopard_saw_02", ton=0.22, teil=(0, 1.2), ein=0.3, aus=0.9))][v]
    return unter(fern(warm(roh), 18), 1500, 5.0, 0.5, 11 + v)


def gulper_warn(v: int) -> np.ndarray:
    """Sechsundzwanzig Ticks lang schwillt es an, dann reißt es ab: Jetzt springt er."""
    d = 1.34
    knurr = lang(q([G("ms/leopard_growl_01", ton=0.52), G("ms/leopard_growl_02", ton=0.5), G("ms/tiger_snarl_01", ton=0.46)][v]), d)
    bass = lang(q(G("rd/creature_roar_03", ton=0.34)), d)
    licht = lang(q(G("ts/paralyzer-discharge-02", ton=0.34)), d)
    y = huelle(warm(knurr, 3.0), (0, 0.06), (0.5, 0.34), (1.1, 0.9), (1.3, 1.0), (1.34, 0.0)) + 0.8 * huelle(warm(bass), (0, 0.0), (0.6, 0.4), (1.3, 1.0), (1.34, 0.0))
    y += 0.20 * huelle(licht, (0, 0), (0.16, 0.9), (0.24, 0.1), (0.5, 0.8), (0.62, 0.2), (0.85, 0.9), (1.34, 0.6))
    return unter(y, 2600, 1.6, 0.22, 21 + v)


def gulper_snap(v: int) -> np.ndarray:
    """Ein Schwall Wasser – und nach sieben Ticks schlagen die Zähne aufeinander."""
    zug = q(G(f"ms/woosh_0{(1, 2, 4)[v]}", ton=0.46, ein=0.05, aus=0.12))[:int(0.40 * SR)]
    zahn = q(G(f"ki/impactWood_heavy_00{v}", ton=0.72)) if f"ki/impactWood_heavy_00{v}" in au.QUELLEN else q(G(f"ki/impactPlank_medium_00{(0, 2, 0)[v]}", ton=0.5))
    knochen = raender(q(G("ms/skeleton_bones", ton=0.62, teil=(0, 0.5)))[:int(0.12 * SR)], 0.001, 0.05)
    dumpf = q(G(f"ki/impactSoft_heavy_00{v}", ton=0.5))
    y = lege([zug, zahn, knochen, dumpf, zahn], [0.0, 0.33, 0.332, 0.33, 0.385], [0.45, 1.0, 0.8, 1.2, 0.4], [1.0, 1.0, 1.0, 1.0, 0.8])
    return unter(warm(y, 1.6), 3600, 1.1, 0.18, 31 + v)


def gulper_hold(v: int) -> np.ndarray:
    grund = lang(q([G("ms/tiger_roar_01", ton=0.5), G("ms/leopard_snarl_01", ton=0.46), G("ms/gorilla_roar", ton=0.5)][v]), 1.7)
    blasen = lang(q(S("lu/scuba", 150, 3000, 4, laenge=(0.4, 2.4), pause=0.25, ueber=6, ton=0.9), v), 1.7)
    r = rng(41 + v)
    zittern = 0.72 + 0.28 * np.sin(2 * np.pi * (3.3 + 0.3 * v) * np.arange(len(grund)) / SR + r.uniform(0, 6))
    return unter(raender(warm(grund) * zittern + 0.5 * blasen, 0.05, 0.4), 2200, 1.4, 0.22, 41 + v)


def gulper_hurt(v: int) -> np.ndarray:
    x = q([G("ms/lion_bellow", ton=0.56, teil=(0.1, 0.8)), G("ms/leopard_roar_03", ton=0.5, teil=(0, 0.6)), G("ms/gorilla_grunt", ton=0.5, teil=(0, 0.7))][v])[:int(0.95 * SR)]
    return unter(raender(warm(x), 0.006, 0.3), 2400, 1.2, 0.2, 51 + v)


def gulper_death(v: int) -> np.ndarray:
    x = lang(q([G("ms/lion_bellow", ton=0.6), G("rd/creature_roar_03", ton=0.6)][v]), 2.6)
    x = gleit(x, 1.05, 0.42)
    return unter(raender(warm(x), 0.02, 1.6), 1900, 3.4, 0.4, 61 + v)


# ------------------------------------------------------------------------------------------- der Blitzaal

ZAP = ("ts/paralyzer-discharge-01", "ts/paralyzer-discharge-02")


def eel_ambient(v: int) -> np.ndarray:
    summen = lang(q(G("sp/ambi_soft_buzz", ton=0.8 + 0.1 * v, teil=(0.5, 2.5))), 1.5)
    zap = q(G(ZAP[v % 2], ton=0.5 + 0.06 * v, teil=(0, 0.5)))[:int(0.45 * SR)]
    y = lege([huelle(summen, (0, 0), (0.4, 0.7), (1.0, 0.6), (1.5, 0)), zap], [0.0, 0.5], [0.8, 0.45], [1.0, 1.0])
    return unter(y, 2600, 1.4, 0.25, 71 + v)


def eel_charge(v: int) -> np.ndarray:
    """Achtundzwanzig Ticks: Das Knistern wird immer dichter, der Ton steigt."""
    d, r = 1.42, rng(81 + v)
    zaps = [q(G(z, ton=0.62, teil=(0, 0.6)))[:int(0.11 * SR)] for z in ZAP]
    teile, zeiten, laut, ton = [], [], [], []
    t, schritt_ = 0.0, 0.24
    while t < d - 0.06:
        teile.append(raender(zaps[int(r.integers(2))], 0.003, 0.05))
        zeiten.append(t)
        laut.append(0.25 + 0.75 * t / d)
        ton.append(0.7 + 0.75 * t / d)
        schritt_ *= 0.88
        t += max(0.032, schritt_)
    y = lege(teile, zeiten, laut, ton)
    n = int(d * SR)
    y = np.pad(y, (0, max(0, n - len(y))))[:n]
    zeit = np.arange(n) / SR
    heulen = np.sin(2 * np.pi * np.cumsum(np.interp(zeit, [0, d], [70 + 8 * v, 290 + 25 * v])) / SR)
    y += 0.34 * warm(heulen, 3.0) * np.interp(zeit, [0, 0.3, d - 0.02, d], [0, 0.25, 1.0, 0])
    return unter(raender(y, 0.01, 0.02), 4200, 0.9, 0.14, 81 + v)


def eel_shock(v: int) -> np.ndarray:
    zap = q(G(ZAP[v % 2], ton=0.40 + 0.05 * v))[:int(0.9 * SR)]
    knall = q(G(f"ms/thunder_0{v + 1}", teil=(0, 2.2), ton=0.8))
    dumpf = q(G(f"ki/impactSoft_heavy_00{v}", ton=0.42))
    hell = q(G(ZAP[(v + 1) % 2], ton=0.9, teil=(0, 0.5)))
    y = lege([dumpf, zap, hell, raender(knall[:int(1.5 * SR)], 0.002, 0.9)], [0.0, 0.0, 0.05, 0.0], [1.0, 0.9, 0.4, 0.8], [1.0, 1.0, 1.0, 1.0])
    return unter(warm(y, 2.4), 5200, 2.2, 0.28, 91 + v)


def eel_bite(v: int) -> np.ndarray:
    a = q(G(f"ki/impactWood_light_00{v}", ton=0.95))
    b = q(G("ms/woosh_04", ton=0.8, ein=0.01, aus=0.08))[:int(0.2 * SR)]
    return unter(lege([b, a], [0.0, 0.06], [0.5, 1.0], [1.0, 1.0]), 3800, 0.7, 0.14, 101 + v)


def eel_hurt(v: int) -> np.ndarray:
    x = q([G("ms/sea_lion_01", ton=1.15, teil=(0, 0.6)), G("ms/raccoon_chatter", ton=0.74, teil=(0, 0.5)), G("ms/sea_lion_03", ton=1.05, teil=(0, 0.6))][v])[:int(0.45 * SR)]
    z = q(G(ZAP[v % 2], ton=0.8, teil=(0, 0.3)))[:int(0.22 * SR)]
    return unter(lege([raender(x, 0.005, 0.16), raender(z, 0.003, 0.1)], [0.0, 0.03], [1.0, 0.4], [1.0, 1.0]), 3600, 0.9, 0.18, 111 + v)


def eel_death(v: int) -> np.ndarray:
    x = gleit(lang(q(G(("ms/sea_lion_02", "ms/sea_lion_01")[v], ton=0.95)), 1.3), 1.1, 0.5)
    z = gleit(lang(q(G(ZAP[v], ton=0.7)), 1.4), 1.0, 0.35)
    y = lege([raender(x, 0.01, 0.9), huelle(z, (0, 0.9), (0.3, 0.4), (0.5, 0.8), (1.4, 0), (3, 0))], [0.0, 0.1], [1.0, 0.6], [1.0, 1.0])
    return unter(y, 3000, 1.8, 0.28, 121 + v)


#: Ereignis -> (Bau, Anzahl, Lautheit, Reichweite in Blöcken)
LAUTE = {
    "gulper.ambient": (gulper_ambient, 4, -19, 64), "gulper.warn": (gulper_warn, 3, -14, 40), "gulper.snap": (gulper_snap, 3, -12, 36), "gulper.hold": (gulper_hold, 3, -15, 36),
    "gulper.hurt": (gulper_hurt, 3, -15, 36), "gulper.death": (gulper_death, 2, -14, 56),
    "storm_eel.ambient": (eel_ambient, 3, -24, 20), "storm_eel.charge": (eel_charge, 2, -16, 28), "storm_eel.shock": (eel_shock, 3, -10, 56), "storm_eel.bite": (eel_bite, 3, -17, 16),
    "storm_eel.hurt": (eel_hurt, 3, -17, 20), "storm_eel.death": (eel_death, 2, -16, 28),
}


def main() -> None:
    eintraege, bilder = {}, []
    for name, (bau, zahl, laut, weit) in LAUTE.items():
        tier, was = name.split(".")
        liste = []
        for v in range(zahl):
            x = stille_weg(bau(v), -42.0)
            x = raender(pegle(hoch(x, 26, 2), laut, -1.5), 0.002, 0.06)
            ziel = WURZEL / "sounds/entity" / tier / f"{was}{v + 1}.ogg"
            ziel.parent.mkdir(parents=True, exist_ok=True)
            au.schreibe(x, ziel, 4.0, False)
            bilder.append((f"{name}{v + 1}", x))
            e = {"name": f"kingdomsatwar:entity/{tier}/{was}{v + 1}"}
            if weit != 16:
                e["attenuation_distance"] = weit
            liste.append(e)
        eintraege[f"entity.{name}"] = {"sounds": liste, "subtitle": f"subtitles.kingdomsatwar.entity.{name}"}
        print(f"  {name}: {zahl} × {len(x) / SR:.1f} s", flush=True)
    datei = WURZEL / "sounds.json"
    alles = json.loads(datei.read_text(encoding="utf-8"))
    alles.update(eintraege)
    datei.write_text(json.dumps(alles, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if "--bogen" in sys.argv:
        ordner = Path(sys.argv[sys.argv.index("--bogen") + 1])
        ordner.mkdir(parents=True, exist_ok=True)
        au.bogen(bilder, ordner, "_fische")


if __name__ == "__main__":
    main()
