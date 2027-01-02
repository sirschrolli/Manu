#!/usr/bin/env python3
"""
Die Laute der Iridia (2.0): Raupe (zischen, klicken, knarren), Puppe (Herzschlag in Glas), Falter (Flügel, Glas, Chor) und alles, was dabei fliegt und zerspringt. Aus echten Aufnahmen
(aufnahmen.py: Kobra, Klapperschlange, Zikade, Hummel, Fledermaus, Laub, Glas …) und gerechnetem Glas (Eigentöne, die verschieden schnell verklingen).

    python3 tools/audio/iridia_klang.py                 schreibt sounds/entity/iridia/*.ogg und die Einträge "entity.iridia.*" in sounds.json
    python3 tools/audio/iridia_klang.py --nur flap,call nur diese
    python3 tools/audio/iridia_klang.py --bogen ORDNER  dazu Bilder der Klangfarben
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
from tiefsee_klang import WURZEL, gleit, huelle, lang, q, warm  # noqa: E402

TAU = 2 * np.pi


# ------------------------------------------------------------------------------------------- Bausteine

def leer(sek: float) -> np.ndarray:
    return np.zeros(int(sek * SR))


def dazu(y: np.ndarray, x: np.ndarray, bei: float, laut: float = 1.0) -> np.ndarray:
    a = int(bei * SR)
    if a < 0:
        x, a = x[-a:], 0
    n = min(len(x), len(y) - a)
    if n > 0:
        y[a:a + n] += laut * x[:n]
    return y


def zeit(sek: float) -> np.ndarray:
    return np.arange(int(sek * SR)) / SR


def glas(f: float, sek: float, saat: int, hart: float = 0.5, lebt: float = 1.0) -> np.ndarray:
    """Angeschlagenes dünnes Glas: die Eigentöne eines Kelchs, leicht verstimmt (es schwebt), die hohen verklingen zuerst."""
    r, t = rng(saat), zeit(sek)
    y = np.zeros(len(t))
    for v, a, d in ((1.0, 1.0, 1.0), (2.32, 0.55, 0.62), (4.25, 0.36, 0.38), (6.63, 0.24, 0.24), (9.38, 0.14, 0.15), (12.6, 0.08, 0.10)):
        g = f * v * r.uniform(0.992, 1.008)
        if g > 17000:
            break
        st = a * (hart ** (0.6 * (v - 1) / 3) if hart < 1 else 1.0)
        for s in (-1, 1):
            y += st * 0.5 * np.sin(TAU * g * (1 + s * 0.0011) * t + r.uniform(0, TAU)) * np.exp(-t / (d * lebt * 0.42))
    return y * np.minimum(1, t / 0.0012)


def splitter(sek: float, zahl: int, saat: int, von: float = 1900, bis: float = 9500, ballung: float = 2.2, lebt: float = 0.24) -> np.ndarray:
    """Viele kleine Scherben, am Anfang dicht, dann einzelne."""
    r = rng(saat)
    y = leer(sek + 0.5)
    for _ in range(zahl):
        bei = sek * r.random() ** ballung
        f = von * (bis / von) ** r.random()
        dazu(y, glas(f, 0.10 + 0.4 * r.random(), int(r.integers(1 << 30)), 0.9, lebt * r.uniform(0.5, 1.6)), bei, r.uniform(0.15, 1.0) ** 1.6 * (1.0 - 0.6 * bei / sek))
    return y


def spieluhr(noten, schritt: float, saat: int, lebt: float = 1.4) -> np.ndarray:
    """Zungen einer Spieluhr: (Ton in MIDI, Länge in Schritten)."""
    r = rng(saat)
    y = leer(sum(d for _, d in noten) * schritt + 2.0)
    bei = 0.0
    for p, d in noten:
        if p:
            f = 440.0 * 2 ** ((p - 69) / 12)
            t = zeit(1.8)
            x = np.sin(TAU * f * t) * np.exp(-t / (0.42 * lebt)) + 0.30 * np.sin(TAU * f * 3.01 * t) * np.exp(-t / (0.16 * lebt)) + 0.16 * np.sin(TAU * f * 6.27 * t) * np.exp(-t / 0.05)
            klick = band(r.standard_normal(len(t)), 2500, 7000) * np.exp(-t / 0.004) * 0.25
            dazu(y, (x + klick) * np.minimum(1, t / 0.001), bei + r.uniform(0, 0.012), r.uniform(0.8, 1.0))
        bei += d * schritt
    return y


def rauschen(sek: float, von: float, bis: float, saat: int) -> np.ndarray:
    x = band(rng(saat).standard_normal(int(sek * SR)), von, bis)
    return x / (np.abs(x).max() + 1e-9)


def flattern(sek: float, saat: int, takt=(18.0, 24.0), papier: float = 1.0, dumpf: float = 6500.0) -> np.ndarray:
    """Dünne Flügel, die schnell schlagen: lauter kurze Papierstöße, unregelmäßig."""
    r = rng(saat)
    blatt = [q(S("ms/leaves_02", 400, 9000, 6, laenge=(0.05, 0.5), pause=0.05, ueber=5), i) for i in range(4)]
    y = leer(sek + 0.2)
    f = r.uniform(*takt)
    t = r.uniform(0, 0.05)
    while t < sek:
        x = blatt[int(r.integers(4))]
        a = int(r.integers(max(1, len(x) - int(0.05 * SR))))
        stoss = raender(x[a:a + int(0.045 * SR)], 0.004, 0.03)
        dazu(y, stoss / (np.abs(stoss).max() + 1e-9), t, papier * r.uniform(0.5, 1.0))
        dazu(y, raender(rauschen(0.05, 120, 420, int(r.integers(1 << 30))), 0.01, 0.035), t, 0.35)
        t += 1 / f * r.uniform(0.85, 1.18)
    return tief(y, dumpf, 2)


def viele(sek: float, zahl: int, saat: int, schwelle=None) -> np.ndarray:
    """Ein ganzer Schwarm: viele Flatternde übereinander, jeder kommt und geht."""
    r = rng(saat)
    y = leer(sek)
    teile = [flattern(1.6, saat * 31 + k, (13 + 2.0 * k, 17 + 2.4 * k), 1.0, 5200 + 700 * k) for k in range(6)]
    for _ in range(max(6, int(zahl * 0.3))):                                                       # (mehr, und man hört nur noch Rauschen statt Flügel)
        x = teile[int(r.integers(6))]
        d = r.uniform(0.5, 1.5)
        n = int(d * SR)
        a = int(r.integers(max(1, len(x) - n)))
        st = x[a:a + n] * np.hanning(len(x[a:a + n]))
        dazu(y, tonhoehe(st, r.uniform(0.8, 1.3)), r.uniform(-0.4, sek - 0.2), r.uniform(0.3, 1.0))
    return y if schwelle is None else huelle(y, *schwelle)


def schwung(nr: int, ton: float, sek: float | None = None) -> np.ndarray:
    x = q(G(f"ms/woosh_0{1 + nr % 4}", ton=ton, ein=0.02, aus=0.1))
    return x if sek is None else x[:int(sek * SR)]


def wumm(sek: float, von: float, nach: float, saat: int = 1) -> np.ndarray:
    t = zeit(sek)
    f = nach + (von - nach) * np.exp(-t / 0.05)
    return np.sin(TAU * np.cumsum(f) / SR) * np.exp(-t / (sek * 0.26)) * np.minimum(1, t / 0.003)


def chor(sek: float, ton: float, ab: float = 0.5) -> np.ndarray:
    return lang(q(G("sp/ambi_choir", ton=ton, teil=(ab, ab + 3.5), ein=0.1, aus=0.2)), sek)


def reiben(sek: float, ton: float, nr: int = 0) -> np.ndarray:
    """Ein nasser Finger auf dem Rand eines Glases."""
    return lang(q(G(("sp/ambi_glass_rub", "sp/ambi_glass_hum")[nr % 2], ton=ton, teil=(0.4, 4.4), ein=0.1, aus=0.2)), sek)


def zusammen(sek: float, *teile) -> np.ndarray:
    """(Klang, Beginn, Lautstärke) …"""
    y = leer(sek)
    for x, bei, laut in teile:
        dazu(y, x / (np.abs(x).max() + 1e-9), bei, laut)
    return y


def wiese(x: np.ndarray, saat: int, weit: float = 0.9, nass: float = 0.14) -> np.ndarray:
    """Draußen zwischen hohen Halmen: ein kurzer, weicher Hall."""
    return raum(x, weit, nass, saat=saat, dumpf=4200)


# ------------------------------------------------------------------------------------------- sie ruft

THEMA = [(76, 1), (77, .5), (76, .5), (75, .5), (76, .5), (81, 2), (76, 1)]


def call(v: int) -> np.ndarray:
    """Knapp fünf Sekunden: Flügel, erst wenige, dann hunderte; von fern nähert sich eine Spieluhr, die immer langsamer wird; zuletzt zieht es alles an, und zwei gläserne Flügel schlagen zu."""
    d = 4.9
    uhr = spieluhr(THEMA + [(80, 1), (83, 1), (86, 1), (89, .5), (88, 2.5)], 0.30, 5)
    uhr = gleit(np.pad(uhr, (0, SR)), 1.12, 0.74)
    uhr = raum(uhr, 2.2, 0.30, saat=3, dumpf=6000)
    sog = raender(chor(2.2, 0.7)[::-1], 0.6, 0.02)
    y = zusammen(d + 0.9, (viele(d, 90, 7, ((0, 0.05), (1.2, 0.35), (3.6, 1.0), (4.6, 1.0), (4.8, 0.1))), 0.0, 0.85), (huelle(uhr, (0, 0.25), (2.5, 0.7), (4.6, 1.0), (5.2, 0.0), (20, 0)), 0.15, 0.75),
                 (huelle(reiben(4.7, 0.7), (0, 0), (2.0, 0.3), (4.5, 1.0), (4.7, 0.0)), 0.1, 0.34), (sog, 2.55, 0.5), (schwung(1, 0.42), 4.25, 0.6),
                 (lege([glas(620, 0.9, 3, 0.9), glas(934, 0.9, 4, 0.9), q(G("ki/impactGlass_light_000", ton=0.5)), wumm(0.5, 120, 48)], [0, 0.004, 0.0, 0.0], [0.5, 0.4, 0.7, 0.9], [1, 1, 1, 1]), 4.74, 0.9))
    return y


# ------------------------------------------------------------------------------------------- die Raupe

def zischen(ton: float, sek: float, nr: int = 0) -> np.ndarray:
    return lang(q(G(f"ms/cobra_0{1 + nr % 2}", ton=ton, teil=(0.0, 2.4))), sek)


def klicken(sek: float, takt: float, saat: int, ton: float = 0.8) -> np.ndarray:
    """Die Zangen schlagen leise aufeinander."""
    r = rng(saat)
    k = [raender(q(G(f"ki/impactWood_light_00{i}", ton=ton))[:int(0.07 * SR)], 0.001, 0.04) for i in range(4)]
    y, t = leer(sek), r.uniform(0, 0.04)
    while t < sek - 0.05:
        dazu(y, k[int(r.integers(4))], t, r.uniform(0.5, 1.0))
        t += r.uniform(0.7, 1.35) / takt
    return y


def caterpillar_ambient(v: int) -> np.ndarray:
    grund = [lang(q(G("ms/cicada_05", ton=0.34, teil=(0, 1.2))), 1.9), zischen(0.55, 1.7, 1), lang(q(G("ms/leopard_saw_02", ton=0.42, teil=(0, 1.0))), 1.9), lang(q(G("ms/grasshopper", ton=0.36, teil=(0, 1.0))), 1.8)][v]
    y = zusammen(2.0, (huelle(warm(grund, 1.6), (0, 0), (0.25, 0.8), (1.1, 0.6), (1.8, 0)), 0.0, 0.8), (klicken(1.2, 9 + 2 * v, 40 + v, 0.62), 0.35, 0.5))
    return wiese(tief(y, 5200, 2), 40 + v)


def caterpillar_hurt(v: int) -> np.ndarray:
    schrei = q([G("ms/parrot_01", ton=0.52, teil=(0, 0.5)), G("ms/raccoon_chatter", ton=0.5, teil=(0, 0.6)), G("ms/leopard_snarl_01", ton=0.9, teil=(0, 0.5))][v])[:int(0.6 * SR)]
    y = zusammen(0.8, (raender(warm(schrei), 0.004, 0.2), 0.0, 0.9), (zischen(0.9, 0.5, v), 0.02, 0.4), (q(G(f"ki/impactSoft_heavy_00{v}", ton=0.8)), 0.0, 0.7))
    return wiese(y, 50 + v)


def hiss(v: int) -> np.ndarray:
    """Sie bäumt sich auf: ein Zischen, das anschwillt, darunter ein Grollen; die Gabel im Nacken glüht mit einem gläsernen Ton."""
    y = zusammen(2.9, (huelle(zischen(0.62, 2.6, v), (0, 0.1), (0.7, 0.6), (1.3, 1.0), (2.1, 0.8), (2.6, 0)), 0.0, 1.0), (huelle(warm(lang(q(G("rd/creature_roar_03", ton=0.62)), 2.4), 2.5), (0, 0), (0.8, 0.5), (1.3, 1.0), (2.4, 0)), 0.1, 0.75),
                 (huelle(lang(q(G("ms/cicada_07", ton=0.5, teil=(0, 1.5))), 2.0), (0, 0), (0.9, 0.8), (2.0, 0)), 0.5, 0.32), (klicken(1.1, 16, 61, 0.55), 1.2, 0.6), (huelle(reiben(1.8, 0.9), (0, 0), (0.7, 1), (1.8, 0)), 0.5, 0.22))
    return wiese(y, 60 + v, 1.6, 0.2)


def crawl(v: int) -> np.ndarray:
    r = rng(70 + v)
    laub = q(S("ms/leaves_01", 300, 8000, 6, laenge=(0.1, 0.8), pause=0.05, ueber=5), v)[:int(0.30 * SR)]
    y = zusammen(0.5, (raender(q(G(f"ki/impactSoft_heavy_00{v % 5}", ton=0.72)), 0.002, 0.15), 0.0, 1.0), (raender(laub, 0.02, 0.14), 0.02, 0.55), (klicken(0.12, 30, 71 + v, 0.9), r.uniform(0.0, 0.05), 0.35))
    return tief(y, 6500, 2)


def bite_warn(v: int) -> np.ndarray:
    """Knapp eine Sekunde: Die Zangen öffnen sich knarrend, sie holt Luft."""
    knarren = lang(q(G("ms/tree_creak", ton=(0.95, 1.1)[v], teil=(0, 0.9))), 0.8)
    y = zusammen(0.98, (huelle(knarren, (0, 0.3), (0.6, 1.0), (0.8, 0.2)), 0.0, 0.8), (huelle(zischen(0.8, 0.9, v)[::-1], (0, 0.05), (0.8, 1.0), (0.9, 0)), 0.02, 0.8), (klicken(0.5, 22, 81 + v, 0.7), 0.4, 0.45))
    return wiese(y, 80 + v, 0.7, 0.1)


def bite(v: int) -> np.ndarray:
    zahn = q(G(f"ki/impactWood_light_00{v}", ton=0.52))
    plank = q(G(f"ki/impactPlank_medium_00{(0, 2, 0)[v]}", ton=0.62))
    y = zusammen(0.9, (schwung(v, 0.8, 0.22), 0.0, 0.5), (zahn, 0.10, 1.0), (plank, 0.102, 0.9), (wumm(0.35, 150, 60), 0.10, 0.9), (raender(q(G("ms/skeleton_bones", ton=0.7, teil=(0, 0.4)))[:int(0.16 * SR)], 0.001, 0.08), 0.105, 0.5),
                 (glas(1700 + 200 * v, 0.3, 90 + v, 0.9, 0.5), 0.11, 0.16))
    return wiese(warm(y, 1.6), 90 + v, 0.9, 0.16)


def spit_warn(v: int) -> np.ndarray:
    """Es gurgelt in ihr hoch."""
    gur = lang(q(S("lu/scuba", 150, 2200, 4, laenge=(0.4, 2.4), pause=0.25, ueber=6, ton=0.72), v), 0.85)
    y = zusammen(0.95, (huelle(gleit(gur, 0.8, 1.35), (0, 0.2), (0.7, 1.0), (0.85, 0.1)), 0.0, 1.0), (huelle(warm(lang(q(G("ms/leopard_growl_01", ton=0.9)), 0.8)), (0, 0), (0.7, 1), (0.8, 0)), 0.02, 0.45))
    return wiese(y, 100 + v, 0.7, 0.1)


def spit(v: int) -> np.ndarray:
    zug = q(G(("ts/compressed-air-spray-01", "ts/compressed-air-spray-02")[v % 2], ton=0.72 + 0.08 * v))[:int(0.32 * SR)]
    faden = gleit(raender(rauschen(0.35, 900, 5200, 110 + v), 0.01, 0.2), 1.5, 0.7)
    y = zusammen(0.7, (raender(zug, 0.003, 0.2), 0.0, 0.8), (faden, 0.03, 0.5), (wumm(0.25, 300, 110), 0.0, 0.9), (q(G(f"ki/impactSoft_heavy_00{v}", ton=1.1)), 0.0, 0.7))
    return wiese(y, 110 + v, 0.7, 0.12)


def bristles_warn(v: int) -> np.ndarray:
    """Gut eine Sekunde: Die Dornen stellen sich auf und rasseln immer schneller."""
    rassel = lang(q(G("ms/snake_rattle", ton=0.86, teil=(0, 1.4))), 1.1)
    y = zusammen(1.15, (huelle(gleit(rassel, 0.75, 1.3), (0, 0.1), (1.0, 1.0), (1.1, 0.0)), 0.0, 1.0), (huelle(zischen(0.7, 1.05, 1), (0, 0), (1.0, 1), (1.05, 0)), 0.0, 0.35), (huelle(splitter(1.0, 26, 121, 2500, 7000, 0.6, 0.1)[:int(1.05 * SR)], (0, 0.1), (1, 1), (1.05, 0)), 0.0, 0.4))
    return wiese(y, 120 + v, 0.7, 0.1)


def bristles(v: int) -> np.ndarray:
    """Alle Dornen auf einmal: ein Schnalzen wie von hundert Bogensehnen."""
    r = rng(130 + v)
    y = leer(1.1)
    for k in range(26):
        f = r.uniform(170, 520)
        t = zeit(0.22)
        sehne = np.sin(TAU * f * t + 3.0 * np.sin(TAU * f * 0.5 * t) * np.exp(-t / 0.02)) * np.exp(-t / 0.045)
        dazu(y, sehne, abs(r.normal(0, 0.035)), 0.16)
    y = zusammen(1.1, (y, 0.0, 0.8), (schwung(v + 2, 1.1, 0.4), 0.0, 0.8), (splitter(0.4, 24, 131 + v, 2400, 8000, 1.6, 0.14), 0.02, 0.5), (wumm(0.3, 200, 80), 0.0, 0.7))
    return wiese(y, 130 + v, 1.0, 0.18)


def bristle_hit(v: int) -> np.ndarray:
    y = zusammen(0.35, (glas(1500 + 320 * v, 0.28, 140 + v, 0.9, 0.14), 0.0, 0.5), (splitter(0.12, 5, 145 + v, 2600, 9000, 1.0, 0.06), 0.0, 0.3), (raender(q(G(f"ki/impactWood_light_00{v}", ton=1.5))[:int(0.08 * SR)], 0.001, 0.05), 0.0, 1.0))
    return y


def roll(v: int) -> np.ndarray:
    """Das Rad rumpelt vorbei (alle paar Ticks neu)."""
    stein = lang(q(G(f"rd/stones_0{v + 1}", ton=0.42)), 0.7)
    y = zusammen(0.85, (raender(warm(tief(stein, 900, 2), 2.4), 0.06, 0.3), 0.0, 1.0), (raender(rauschen(0.75, 45, 160, 150 + v), 0.08, 0.35), 0.0, 0.8), (raender(lang(q(S("ms/leaves_01", 300, 8000, 6, laenge=(0.1, 0.8), pause=0.05, ueber=5), v), 0.7), 0.08, 0.3), 0.0, 0.35))
    return y


def crash(v: int) -> np.ndarray:
    plank = q(G("ki/impactPlank_medium_000", ton=0.36))
    stein = q(G(f"ki/impactMining_00{v}", ton=0.42))
    y = zusammen(2.4, (wumm(1.0, 130, 34), 0.0, 1.0), (plank, 0.0, 0.9), (stein, 0.01, 0.8), (splitter(1.3, 60, 161 + v, 1700, 7500, 2.0, 0.22), 0.03, 0.45), (raender(warm(q(G("ms/leopard_roar_03", ton=0.8, teil=(0, 0.7)))[:int(0.8 * SR)]), 0.01, 0.4), 0.08, 0.5),
                 (raender(lang(q(S("ms/leaves_02", 300, 8000, 6, laenge=(0.2, 1.2), pause=0.05, ueber=5)), 1.2), 0.1, 0.8), 0.15, 0.35))
    return wiese(warm(y, 1.5), 160 + v, 1.8, 0.24)


def dazed(v: int) -> np.ndarray:
    """Sie liegt auf dem Rücken: ein langes, schwankendes Stöhnen, in der Luft ein schiefes Klingeln."""
    x = lang(q(G("ms/undead_moan_02", ton=0.72)), 2.4)
    t = np.arange(len(x)) / SR
    ort = np.clip(np.arange(len(x)) + 420 * np.sin(TAU * 0.9 * t), 0, len(x) - 1)
    x = np.interp(ort, np.arange(len(x)), x)
    y = zusammen(2.9, (huelle(warm(x), (0, 0), (0.3, 0.9), (1.6, 0.6), (2.4, 0)), 0.0, 0.8), (spieluhr([(88, 1), (87, 1), (84, 1), (85, 1), (80, 1), (81, 2)], 0.24, 171), 0.25, 0.32), (klicken(1.6, 5, 172, 0.6), 0.5, 0.4))
    return wiese(y, 170 + v, 1.2, 0.18)


def spin(v: int) -> np.ndarray:
    """Fünf Sekunden: Die Seide surrt um sie herum, immer schneller und höher, dann spannt sich der Faden, und es wird still im Glas."""
    d = 5.0
    t = zeit(d)
    takt = np.cumsum(np.interp(t, [0, 3.6, 4.6, d], [3.0, 11.0, 15.0, 8.0])) / SR
    puls = 0.35 + 0.65 * np.clip(np.sin(TAU * takt), 0, 1) ** 1.5
    faden = gleit(rauschen(d * 1.3, 1100, 6000, 181), 0.7, 1.6)
    faden = np.pad(faden, (0, max(0, len(t) - len(faden))))[:len(t)] * puls
    surren = lang(q(G("ms/bumble_bee_02", ton=0.8)), d * 1.1)
    surren = np.pad(gleit(surren, 0.8, 1.35), (0, len(t)))[:len(t)] * (0.6 + 0.4 * puls)
    y = zusammen(d + 0.8, (huelle(faden, (0, 0), (0.5, 0.6), (4.2, 1.0), (4.9, 0.0)), 0.0, 0.8), (huelle(surren, (0, 0), (0.8, 0.5), (4.2, 0.9), (4.8, 0)), 0.0, 0.4), (huelle(reiben(d, 0.85), (0, 0), (2.5, 0.4), (4.6, 1.0), (5.0, 0.5)), 0.0, 0.4),
                 (huelle(lang(q(G("ms/tree_creak", ton=0.7)), 1.6), (0, 0), (0.5, 1), (1.6, 0)), 3.4, 0.35), (glas(523, 1.4, 183, 0.7, 1.4), 4.6, 0.6), (glas(784, 1.4, 184, 0.7, 1.4), 4.68, 0.45))
    return wiese(y, 180 + v, 1.5, 0.2)


# ------------------------------------------------------------------------------------------- die Puppe

def chrysalis_hurt(v: int) -> np.ndarray:
    """Dickes Glas, auf das man schlägt."""
    f = (410, 468, 372, 436)[v]
    y = zusammen(1.1, (glas(f, 1.0, 190 + v, 0.8, 1.1), 0.0, 0.8), (q(G("ki/impactGlass_light_000", ton=0.62 + 0.06 * v)), 0.0, 0.8), (wumm(0.25, 220, 110), 0.0, 0.5))
    return wiese(y, 190 + v, 1.0, 0.16)


def heartbeat(v: int) -> np.ndarray:
    """Ihr Herz schlägt im Glas: bu-bumm, und die Scheiben klirren leise mit."""
    y = zusammen(1.0, (wumm(0.36, 96, 46), 0.0, 1.0), (wumm(0.44, 84, 40), 0.24, 0.85), (tief(glas(880, 0.5, 201, 0.5, 0.5), 3000), 0.01, 0.10), (tief(glas(740, 0.5, 202, 0.5, 0.5), 3000), 0.25, 0.08), (q(G("ki/impactSoft_heavy_000", ton=0.5)), 0.0, 0.45),
                 (q(G("ki/impactSoft_heavy_001", ton=0.46)), 0.24, 0.35))
    return raum(warm(y, 2.0), 1.0, 0.16, saat=200, dumpf=1800)


def pulse_warn(v: int) -> np.ndarray:
    """Anderthalb Sekunden: Das Glas beginnt zu singen, immer höher."""
    d = 1.6
    t = zeit(d)
    f = np.interp(t, [0, d], [220, 660])
    heul = sum(np.sin(TAU * np.cumsum(f * k * (1 + s * 0.003)) / SR) / k for k in (1, 2, 3) for s in (-1, 1))
    y = zusammen(d + 0.05, (huelle(tief(heul, 3800, 2), (0, 0), (1.4, 1.0), (1.58, 0.9), (1.6, 0)), 0.0, 0.42), (huelle(gleit(reiben(2.2, 0.8), 0.7, 1.6), (0, 0.1), (1.3, 1.0), (1.6, 0.0), (9, 0)), 0.0, 0.8), (huelle(chor(1.6, 1.1), (0, 0), (1.5, 1), (1.6, 0)), 0.0, 0.5))
    return wiese(y, 210 + v, 1.2, 0.16)


def pulse(v: int) -> np.ndarray:
    """Der Lichtschlag."""
    akkord = lege([glas(f, 1.8, 220 + k, 0.8, 1.5) for k, f in enumerate((392, 466, 587, 784))], [0, 0.004, 0.008, 0.012], [0.5, 0.4, 0.4, 0.3], [1, 1, 1, 1])
    y = zusammen(2.3, (wumm(1.1, 190, 36), 0.0, 1.0), (akkord, 0.0, 0.6), (schwung(v, 0.5), 0.0, 0.7), (raender(chor(1.5, 1.3), 0.005, 1.2), 0.0, 0.35), (q(G("ki/impactSoft_heavy_002", ton=0.4)), 0.0, 0.8))
    return wiese(warm(y, 1.5), 220 + v, 2.0, 0.24)


def crack(v: int) -> np.ndarray:
    eis = q(G(f"ms/node_dig_ice.{1 + v % 2}", ton=0.8 - 0.06 * v)) if v < 2 else q(G("lu/icecrack", ton=0.9, teil=(0, 0.6)))
    y = zusammen(0.9, (eis[:int(0.6 * SR)], 0.0, 1.0), (splitter(0.5, 12 + 5 * v, 231 + v, 2200, 8500, 2.0, 0.2), 0.02, 0.5), (glas(300 + 40 * v, 0.6, 235 + v, 0.9, 0.5), 0.0, 0.4))
    return wiese(y, 230 + v, 1.0, 0.16)


def burst(v: int) -> np.ndarray:
    """Die Hülle zerspringt: ein Knall, ein Regen aus buntem Glas."""
    y = zusammen(3.6, (wumm(1.0, 160, 38), 0.0, 1.0), (q(G("ki/impactGlass_light_000", ton=0.42)), 0.0, 1.0), (q(G("ms/node_dug_ice", ton=0.5)), 0.0, 0.9), (splitter(2.9, 260, 241, 1300, 10500, 1.7, 0.30), 0.0, 0.9), (splitter(0.5, 90, 242, 900, 5200, 1.2, 0.34), 0.0, 0.8),
                 (raender(chor(2.6, 1.25), 0.02, 1.8), 0.02, 0.35))
    return wiese(warm(y, 1.3), 240 + v, 2.2, 0.26)


def flitter_cut(v: int) -> np.ndarray:
    """Ein gläserner Flügel streift die Haut."""
    y = zusammen(0.4, (schwung(v, 2.0 + 0.2 * v, 0.14), 0.0, 0.5), (raender(q(G(("ts/metal-knife-scrape-02", "ts/metal-fork-scrape-01")[v % 2], ton=1.5 + 0.1 * v, teil=(0, 0.2)))[:int(0.12 * SR)], 0.002, 0.08), 0.02, 0.6), (splitter(0.14, 7, 250 + v, 2600, 8800, 1.2, 0.08), 0.03, 0.5))
    return y


def flitter_break(v: int) -> np.ndarray:
    y = zusammen(0.8, (q(G("ki/impactGlass_light_000", ton=1.0 + 0.12 * v)), 0.0, 0.9), (splitter(0.5, 26, 261 + v, 2600, 10500, 1.8, 0.2), 0.0, 0.8))
    return wiese(y, 260 + v, 0.6, 0.1)


# ------------------------------------------------------------------------------------------- der Falter

def schrei(sek: float, von: float, nach: float, saat: int, rau: float = 0.5) -> np.ndarray:
    """Ihre Stimme: ein Pfau, tief und lang gezogen, darüber singendes Glas und ein Hauch Chor – schön und böse zugleich."""
    pfau = lang(q(G(("ms/peacock_01", "ms/peacock_02")[saat % 2], ton=0.62)), sek * 1.25)
    pfau = np.pad(gleit(pfau, von, nach), (0, int(sek * SR)))[:int(sek * SR)]
    glasig = np.pad(gleit(reiben(sek * 1.4, 1.1), von, nach), (0, int(sek * SR)))[:int(sek * SR)]
    raspel = lang(q(G("ms/cicada_06", ton=0.42, teil=(0, 1.2))), sek)
    return zusammen(sek, (warm(pfau, 2.6), 0.0, 0.8), (glasig, 0.0, 0.5), (raspel, 0.0, 0.32 * rau), (chor(sek, 1.3 * (von + nach) / 2), 0.0, 0.35))


def unfold(v: int) -> np.ndarray:
    """Die Flügel gehen auf: ein Knattern wie von einem großen Segel, dann ein Akkord aus Glas, in dem die Sonne steht."""
    segel = lege([schwung(0, 0.42), schwung(2, 0.36), schwung(1, 0.5)], [0.0, 0.16, 0.34], [0.8, 1.0, 0.6], [1, 1, 1])
    akkord = lege([glas(f, 3.0, 270 + k, 0.7, 2.4) for k, f in enumerate((262, 392, 523, 622, 784, 932))], [0.30, 0.38, 0.46, 0.54, 0.62, 0.70], [0.6, 0.5, 0.5, 0.45, 0.4, 0.35], [1] * 6)
    y = zusammen(4.2, (segel, 0.0, 1.0), (viele(1.0, 26, 271, ((0, 1), (0.6, 0.7), (1.0, 0))), 0.0, 0.5), (akkord, 0.0, 0.8), (raender(chor(3.2, 1.5), 0.3, 1.8), 0.3, 0.55), (splitter(2.2, 60, 273, 2600, 9500, 1.0, 0.3), 0.4, 0.35), (wumm(0.9, 110, 40), 0.18, 0.7))
    return wiese(y, 270 + v, 2.4, 0.28)


def flap(v: int) -> np.ndarray:
    """Ein großer, langsamer Flügelschlag; die Scheiben klirren leise."""
    luft = lege([schwung(v, 0.34 + 0.03 * v), raender(rauschen(0.5, 60, 320, 280 + v), 0.12, 0.3)], [0.0, 0.05], [1.0, 0.8], [1, 1])
    y = zusammen(1.0, (raender(luft[:int(0.9 * SR)], 0.04, 0.4), 0.0, 1.0), (splitter(0.3, 7, 281 + v, 2800, 7800, 1.0, 0.16), 0.16, 0.14), (raender(lang(q(S("ms/leaves_02", 300, 7000, 6, laenge=(0.1, 0.8), pause=0.05, ueber=5), v), 0.5), 0.1, 0.3), 0.1, 0.2))
    return wiese(y, 280 + v, 0.9, 0.14)


def butterfly_ambient(v: int) -> np.ndarray:
    toene = [[(81, 1), (80, 1), (76, 2)], [(76, 1), (77, .5), (76, .5), (75, 2)], [(89, .5), (88, 1.5), (86, 2)], [(84, 1), (83, .5), (84, .5), (81, 2)]][v]
    y = zusammen(2.8, (huelle(reiben(2.2, 0.72 + 0.1 * v, v), (0, 0), (0.7, 0.8), (2.2, 0)), 0.0, 0.6), (spieluhr(toene, 0.26, 290 + v), 0.3, 0.35), (huelle(schrei(1.5, 0.55, 0.45, 290 + v, 1.0), (0, 0), (0.5, 0.6), (1.5, 0)), 0.5, 0.55))
    return wiese(y, 290 + v, 1.8, 0.26)


def butterfly_hurt(v: int) -> np.ndarray:
    y = zusammen(0.95, (raender(schrei(0.55, 1.35 - 0.1 * v, 1.0, 300 + v), 0.005, 0.25), 0.0, 0.9), (glas(700 + 120 * v, 0.7, 301 + v, 0.9, 0.7), 0.0, 0.5), (splitter(0.3, 14, 303 + v, 2400, 8500, 1.8, 0.16), 0.0, 0.5), (wumm(0.2, 200, 90), 0.0, 0.5))
    return wiese(y, 300 + v, 1.1, 0.2)


def butterfly_rage(v: int) -> np.ndarray:
    """Der Schrei, wenn sie rasend wird."""
    y = zusammen(3.0, (huelle(schrei(2.4, 0.8, 1.7, 311, 1.3), (0, 0.3), (0.8, 1.0), (1.8, 1.0), (2.4, 0)), 0.0, 1.0), (huelle(warm(lang(q(G("rd/creature_roar_03", ton=0.7)), 2.2)), (0, 0), (0.6, 1), (2.2, 0)), 0.1, 0.55), (splitter(1.8, 90, 312, 1900, 9800, 0.8, 0.24), 0.5, 0.45),
                 (wumm(1.0, 120, 36), 0.0, 0.6))
    return wiese(warm(y, 1.4), 310 + v, 2.2, 0.26)


def eyes_warn(v: int) -> np.ndarray:
    """Anderthalb Sekunden rückwärts: Etwas öffnet die Augen."""
    rueck = raum(glas(440, 1.5, 321, 0.7, 2.0) + glas(466, 1.5, 322, 0.7, 2.0), 1.6, 0.4, saat=32)[::-1]
    rueck = rueck[-int(1.5 * SR):]
    y = zusammen(1.55, (rueck, 0.0, 0.9), (huelle(chor(1.5, 0.8)[::-1], (0, 0), (1.4, 1), (1.5, 0)), 0.0, 0.7), (huelle(gleit(reiben(1.8, 0.8), 0.8, 1.2), (0, 0), (1.3, 1.0), (1.5, 0), (9, 0)), 0.0, 0.5))
    return wiese(y, 320 + v, 1.2, 0.18)


def eyes(v: int) -> np.ndarray:
    """Der Bann: zwei gläserne Töne, die gegeneinander schweben, sodass einem schwindlig wird; darunter ein Herzschlag."""
    d = 2.4
    t = zeit(d)
    beben = sum(np.sin(TAU * f * t + 1.6 * np.sin(TAU * 2.6 * t + p)) * a for f, a, p in ((233, 1.0, 0), (237.5, 1.0, 1), (349, 0.6, 2), (466, 0.5, 0.5), (494, 0.35, 1.5)))
    y = zusammen(d + 0.9, (huelle(tief(beben, 2600, 2), (0, 0), (0.06, 1), (2.0, 0.9), (2.4, 0)), 0.0, 0.55), (huelle(reiben(d, 0.9), (0, 0.4), (0.1, 1), (2.0, 0.8), (2.4, 0)), 0.0, 0.6), (huelle(chor(d, 0.94), (0, 0.2), (0.3, 1), (2.4, 0)), 0.0, 0.5), (glas(932, 1.6, 331, 0.8, 1.6), 0.0, 0.5),
                 (wumm(0.5, 100, 42), 0.0, 0.8), (wumm(0.4, 90, 42), 0.75, 0.5), (wumm(0.4, 90, 42), 1.5, 0.5))
    return raum(y, 2.4, 0.3, saat=33, dumpf=5000)


def storm_warn(v: int) -> np.ndarray:
    """Gut eine Sekunde: Die Luft zieht sich zu ihr hin."""
    y = zusammen(1.4, (huelle(gleit(rauschen(1.9, 180, 2400, 341), 0.6, 1.7), (0, 0.05), (1.2, 1.0), (1.3, 0), (9, 0)), 0.0, 1.0), (raender(schwung(1, 0.4)[::-1], 0.3, 0.03), 0.25, 0.7), (viele(1.3, 24, 342, ((0, 0.1), (1.1, 1.0), (1.3, 0))), 0.0, 0.4))
    return wiese(y, 340 + v, 1.0, 0.16)


def storm(v: int) -> np.ndarray:
    y = zusammen(3.0, (huelle(lang(q(G("lu/wind", ton=0.9, teil=(1, 5))), 2.8), (0, 0.4), (0.3, 1.0), (1.8, 0.8), (2.8, 0)), 0.0, 0.9), (schwung(0, 0.32), 0.0, 1.0), (schwung(2, 0.38), 0.45, 0.8), (wumm(1.0, 110, 34), 0.0, 0.9), (raender(schrei(1.4, 1.1, 1.35, 351), 0.05, 0.6), 0.1, 0.5),
                 (splitter(1.8, 50, 352, 2600, 9000, 1.0, 0.2), 0.2, 0.25))
    return wiese(warm(y, 1.3), 350 + v, 1.8, 0.22)


def gust(v: int) -> np.ndarray:
    y = zusammen(1.3, (schwung(v, 0.36 + 0.05 * v), 0.0, 1.0), (raender(rauschen(1.0, 120, 1400, 360 + v), 0.15, 0.7), 0.0, 0.55), (viele(0.8, 12, 361 + v, ((0, 0.4), (0.3, 1), (0.8, 0))), 0.1, 0.25))
    return wiese(y, 360 + v, 0.9, 0.14)


def whirl(v: int) -> np.ndarray:
    """Der Wirbel dreht sich: Wind, der um einen herumläuft, darin raschelt es scharf."""
    d = 1.9
    t = zeit(d)
    wind = lang(q(G("bl/wind", ton=1.1, teil=(1 + v, 4 + v))), d) * (0.6 + 0.4 * np.sin(TAU * 2.6 * t + v))
    schnitt = viele(d, 30, 371 + v)
    y = zusammen(d, (raender(wind, 0.4, 0.6), 0.0, 1.0), (raender(schnitt, 0.4, 0.6), 0.0, 0.4), (raender(hoch(rauschen(d, 2600, 8000, 372 + v), 2400, 2) * (0.5 + 0.5 * np.sin(TAU * 5.2 * t)), 0.4, 0.6), 0.0, 0.18))
    return y


def swarm_call(v: int) -> np.ndarray:
    """Sie ruft ihr Gefolge: ein schnelles, gläsernes Zirpen."""
    r = rng(381)
    y = leer(1.7)
    for k in range(13):
        dazu(y, glas(1400 * 1.045 ** k, 0.25, 382 + k, 0.9, 0.35), 0.055 * k, 0.5 + 0.03 * k)
        dazu(y, glas(2100 * 1.05 ** k, 0.2, 402 + k, 0.9, 0.3), 0.055 * k + 0.02 + r.uniform(0, 0.01), 0.35)
    y = zusammen(1.9, (y, 0.0, 0.8), (huelle(lang(q(G("ms/cicada_08", ton=0.9, teil=(0, 1.0))), 1.1), (0, 0), (0.5, 1), (1.1, 0)), 0.0, 0.5), (raender(schrei(0.9, 1.0, 1.5, 383), 0.05, 0.3), 0.1, 0.5))
    return wiese(y, 380 + v, 1.4, 0.22)


def swarm_gather(v: int) -> np.ndarray:
    return wiese(viele(2.3, 120, 391, ((0, 0.05), (1.3, 1.0), (1.9, 0.9), (2.3, 0))), 391, 0.8, 0.1)


def swarm_lift(v: int) -> np.ndarray:
    """Alle Flügel auf einmal, und es geht hinauf."""
    wind = gleit(rauschen(3.6, 200, 2600, 401), 0.7, 1.5)
    y = zusammen(2.8, (viele(2.7, 170, 402, ((0, 0.7), (0.3, 1.0), (2.2, 0.9), (2.7, 0))), 0.0, 1.0), (huelle(wind, (0, 0), (0.5, 0.8), (2.4, 0.7), (2.7, 0), (9, 0)), 0.0, 0.5), (wumm(0.6, 130, 50), 0.0, 0.7), (huelle(gleit(reiben(3.0, 0.8), 0.8, 1.3), (0, 0), (1.5, 0.8), (2.5, 0), (9, 0)), 0.0, 0.3))
    return wiese(y, 400 + v, 1.0, 0.14)


def swarm_drop(v: int) -> np.ndarray:
    y = zusammen(1.6, (viele(1.4, 80, 411, ((0, 1.0), (0.3, 0.8), (1.4, 0))), 0.0, 0.9), (gleit(raender(rauschen(0.9, 300, 3000, 412), 0.02, 0.6), 1.5, 0.6), 0.05, 0.6), (glas(1174, 0.8, 413, 0.8, 0.8), 0.0, 0.3))
    return wiese(y, 410 + v, 0.9, 0.12)


def dive_warn(v: int) -> np.ndarray:
    """Anderthalb Sekunden: Sie steigt, der Ton steigt mit, und die Klingen klappen auf."""
    klinge = raender(q(G("ts/metal-knife-scrape-02", ton=0.8))[:int(0.5 * SR)], 0.02, 0.2)
    y = zusammen(1.7, (huelle(schrei(1.5, 0.7, 1.5, 421), (0, 0.2), (1.2, 1.0), (1.5, 0)), 0.0, 0.8), (schwung(0, 0.4), 0.0, 0.7), (schwung(2, 0.44), 0.55, 0.7), (klinge, 0.85, 0.6), (glas(1318, 0.8, 422, 0.9, 0.9), 0.95, 0.4))
    return wiese(y, 420 + v, 1.4, 0.2)


def dive(v: int) -> np.ndarray:
    """Sie stürzt herab."""
    y = zusammen(1.3, (huelle(gleit(rauschen(1.7, 300, 5200, 431), 1.9, 0.6), (0, 0.1), (0.5, 0.8), (0.9, 1.0), (1.05, 0), (9, 0)), 0.0, 0.9), (raender(schrei(1.0, 1.7, 1.0, 432), 0.03, 0.15), 0.0, 0.55), (schwung(1, 0.55), 0.35, 0.8))
    return wiese(y, 430 + v, 0.9, 0.12)


def impact(v: int) -> np.ndarray:
    y = zusammen(2.2, (wumm(1.0, 150, 32), 0.0, 1.0), (q(G(f"ki/impactMining_00{1 + v}", ton=0.46)), 0.0, 0.9), (q(G(f"ki/impactPlank_medium_00{(0, 2)[v]}", ton=0.44)), 0.0, 0.7), (raender(q(G("rd/stones_02", ton=0.7)), 0.02, 0.6), 0.10, 0.4), (splitter(1.0, 34, 441 + v, 1900, 7800, 1.8, 0.24), 0.02, 0.4),
                 (q(G("ms/node_dig_cracky.1", ton=0.5)), 0.01, 0.7))
    return wiese(warm(y, 1.6), 440 + v, 1.8, 0.24)


def claw_warn(v: int) -> np.ndarray:
    y = zusammen(0.5, (raender(q(G("ts/metal-knife-scrape-02", ton=1.15))[:int(0.36 * SR)], 0.03, 0.1), 0.0, 0.8), (raender(zischen(1.2, 0.42), 0.1, 0.05), 0.0, 0.4))
    return wiese(y, 450 + v, 0.6, 0.1)


def claw(v: int) -> np.ndarray:
    y = zusammen(0.6, (schwung(v, 0.95 + 0.08 * v, 0.34), 0.0, 1.0), (raender(q(G(("ts/metal-knife-scrape-02", "ts/metal-fork-scrape-01", "ts/handsaw-knife-scrape-01")[v], ton=1.2, teil=(0, 0.3)))[:int(0.2 * SR)], 0.01, 0.12), 0.05, 0.6), (glas(1500 + 200 * v, 0.4, 461 + v, 0.9, 0.4), 0.07, 0.3))
    return wiese(y, 460 + v, 0.7, 0.12)


def death(v: int) -> np.ndarray:
    """Gut fünf Sekunden: Ihr Lied bricht ab, die Spieluhr läuft aus, das Glas singt tiefer und tiefer."""
    uhr = np.pad(spieluhr(THEMA + [(74, 1), (72, 1.5), (71, 2), (69, 3)], 0.34, 471, 1.8), (0, SR))
    uhr = gleit(uhr, 1.15, 0.5)
    y = zusammen(5.9, (huelle(schrei(2.4, 1.5, 0.5, 472, 1.2), (0, 0.6), (0.4, 1.0), (1.6, 0.6), (2.4, 0)), 0.0, 0.9), (huelle(gleit(reiben(7.0, 1.0), 1.2, 0.5), (0, 0), (1.0, 0.7), (4.0, 0.6), (5.5, 0), (30, 0)), 0.3, 0.55), (uhr, 0.9, 0.5),
                 (huelle(chor(4.6, 0.8), (0, 0), (1.5, 0.8), (4.6, 0)), 0.9, 0.45), (splitter(4.2, 70, 474, 2200, 9000, 0.7, 0.22), 1.0, 0.3))
    return wiese(y, 470 + v, 2.6, 0.3)


def shatter(v: int) -> np.ndarray:
    """Sie zerspringt in tausend bunte Scherben."""
    akkord = lege([glas(f, 3.0, 480 + k, 0.8, 2.6) for k, f in enumerate((523, 659, 784, 1046, 1318))], [0.05, 0.10, 0.15, 0.20, 0.25], [0.5, 0.45, 0.4, 0.35, 0.3], [1] * 5)
    y = zusammen(4.6, (wumm(1.2, 170, 34), 0.0, 1.0), (q(G("ki/impactGlass_light_000", ton=0.36)), 0.0, 1.0), (q(G("ms/node_dug_ice", ton=0.42)), 0.0, 0.8), (splitter(0.6, 130, 481, 900, 6000, 1.1, 0.36), 0.0, 0.9), (splitter(3.9, 420, 482, 1500, 11500, 1.5, 0.30), 0.03, 1.0), (akkord, 0.0, 0.7),
                 (raender(chor(3.4, 1.5), 0.05, 2.4), 0.05, 0.5), (viele(2.6, 60, 483, ((0, 0.2), (0.6, 1.0), (2.6, 0))), 0.3, 0.3))
    return wiese(warm(y, 1.25), 480 + v, 2.8, 0.3)


# ------------------------------------------------------------------------------------------- ihre Beute

def fiep(sek: float, von: float, nach: float, saat: int) -> np.ndarray:
    """Ein winziges, weiches Stimmchen: ein Ton, der sich hebt, mit etwas Atem."""
    t = zeit(sek)
    u = t / sek
    f = von * (nach / von) ** (u ** 0.7) * (1 + 0.012 * np.sin(TAU * 27 * t + saat))
    ph = TAU * np.cumsum(f) / SR
    y = np.sin(ph) + 0.28 * np.sin(2 * ph + 0.4) + 0.10 * np.sin(3 * ph)
    return raender(y * np.sin(np.pi * np.clip(u, 0, 1)) ** 0.7 + 0.05 * rauschen(sek, 2500, 9000, saat)[:len(t)], 0.006, 0.03)


def little_munch(v: int) -> np.ndarray:
    """Die kleine Raupe frisst ein Blatt: schnelle, winzige Bissen, das Blatt reißt."""
    r = rng(700 + v)
    y = leer(0.95)
    for k in range(6):
        bei = 0.03 + 0.125 * k + r.uniform(-0.012, 0.012)
        ab = r.uniform(0.0, 0.8)
        blatt = q(G("ms/leaves_02", ton=1.35, teil=(ab, ab + 0.12)))[:int(0.075 * SR)]
        dazu(y, raender(hoch(blatt, 800, 2), 0.003, 0.04), bei, 0.9 * r.uniform(0.7, 1.0))
        dazu(y, raender(rauschen(0.022, 1800, 7500, 720 + k + 9 * v), 0.001, 0.015), bei + 0.045, 0.55)
    return wiese(y, 700 + v, 0.25, 0.05)


def little_chirp(v: int) -> np.ndarray:
    toene = [((1250, 1750), (1500, 2150)), ((1700, 1350), (1400, 1950), (1750, 2250)), ((1350, 2050),), ((1600, 1900), (1900, 1500))][v]
    y = leer(0.75)
    for k, (a, b) in enumerate(toene):
        dazu(y, fiep(0.10 + 0.03 * (k % 2), a, b, 730 + k + 5 * v), 0.02 + 0.15 * k, 0.9)
    return wiese(y, 730 + v, 0.4, 0.10)


def little_chime(v: int) -> np.ndarray:
    """Der kleine Falter: ein paar Töne wie aus einer winzigen Spieluhr, dazu sein Flattern."""
    toene = [[(96, 1), (100, 1), (103, 2)], [(98, 1), (96, 2)], [(103, .7), (100, .7), (105, 2)], [(100, 1), (96, 1), (93, 2)]][v]
    y = zusammen(1.5, (spieluhr(toene, 0.15, 750 + v, 0.9), 0.0, 0.8), (flattern(0.7, 760 + v, (20.0, 25.0), 0.7), 0.1, 0.22))
    return wiese(y, 750 + v, 0.7, 0.16)


def blade_swarm(v: int) -> np.ndarray:
    """Ein Schwarm löst sich aus der Klinge: ein Hieb durch die Luft, Glas, das klingend aufspringt, und lauter kleine Flügel."""
    y = leer(1.5)
    for k in range(9):
        dazu(y, glas(1250 * 1.09 ** k, 0.35, 770 + k, 0.9, 0.5), 0.05 + 0.032 * k, 0.45)
    y = zusammen(1.6, (schwung(1, 1.0, 0.35), 0.0, 0.8), (y, 0.0, 0.8), (splitter(0.5, 22, 771, 2400, 9800, 2.0, 0.22), 0.06, 0.5), (viele(1.3, 26, 772, ((0, 0.2), (0.25, 1.0), (1.3, 0))), 0.08, 0.9))
    return wiese(y, 770, 0.9, 0.16)


def wings_beat(v: int) -> np.ndarray:
    """Ein kräftiger Flügelschlag gleich hinter den Ohren: Wind, der unter die Scheiben greift, und ihr feines Klirren."""
    luft = lege([schwung(v, 0.52 + 0.04 * v), raender(rauschen(0.5, 70, 420, 780 + v), 0.05, 0.35)], [0.0, 0.02], [1.0, 0.9], [1, 1])
    y = zusammen(1.0, (raender(luft[:int(0.85 * SR)], 0.01, 0.4), 0.0, 1.0), (splitter(0.35, 12, 781 + v, 2600, 8800, 1.3, 0.2), 0.08, 0.24), (glas(820 + 110 * v, 0.6, 783 + v, 0.6, 0.8), 0.06, 0.20))
    return wiese(y, 780 + v, 0.6, 0.10)


def dew(v: int) -> np.ndarray:
    """Ein Tautropfen, so groß wie ein Haus, zerplatzt: ein Schwall, dann fallen die Tropfen, und es klingt frisch."""
    platsch = q(G("lu/big_splash", ton=1.05, teil=(0, 1.3)))[:int(1.2 * SR)]
    r = rng(491)
    tropf = leer(1.6)
    for _ in range(36):
        n = zeit(r.uniform(0.02, 0.06))
        f = r.uniform(700, 2600)
        dazu(tropf, np.sin(TAU * (f * n + f * 6 * n * n)) * np.exp(-n / 0.014) * np.minimum(1, n / 0.001), r.uniform(0.15, 1.4), r.uniform(0.2, 1.0))
    y = zusammen(1.9, (raender(platsch, 0.002, 0.6), 0.0, 1.0), (tropf, 0.0, 0.35), (lege([glas(f, 1.2, 492 + k, 0.5, 1.2) for k, f in enumerate((784, 988, 1174))], [0.10, 0.17, 0.24], [0.5, 0.45, 0.4], [1] * 3), 0.0, 0.35))
    return wiese(y, 490 + v, 0.9, 0.14)


#: Ereignis -> (Bau, Anzahl, Lautheit, Reichweite in Blöcken)
LAUTE = {
    "call": (call, 1, -14, 32),
    "caterpillar_ambient": (caterpillar_ambient, 4, -19, 48), "caterpillar_hurt": (caterpillar_hurt, 3, -15, 48), "hiss": (hiss, 2, -13, 80), "crawl": (crawl, 5, -21, 40),
    "bite_warn": (bite_warn, 2, -15, 40), "bite": (bite, 3, -12, 48), "spit_warn": (spit_warn, 2, -16, 40), "spit": (spit, 3, -14, 48), "bristles_warn": (bristles_warn, 1, -15, 48), "bristles": (bristles, 2, -12, 56),
    "bristle_hit": (bristle_hit, 4, -22, 20), "roll": (roll, 3, -15, 56), "crash": (crash, 2, -10, 80), "dazed": (dazed, 1, -16, 48), "spin": (spin, 1, -14, 72),
    "chrysalis_hurt": (chrysalis_hurt, 4, -16, 48), "heartbeat": (heartbeat, 1, -15, 64), "pulse_warn": (pulse_warn, 1, -15, 56), "pulse": (pulse, 2, -11, 64), "crack": (crack, 3, -15, 56), "burst": (burst, 1, -10, 90),
    "flitter_cut": (flitter_cut, 4, -19, 20), "flitter_break": (flitter_break, 4, -17, 32),
    "little_munch": (little_munch, 3, -20, 16), "little_chirp": (little_chirp, 4, -21, 16), "little_chime": (little_chime, 4, -22, 18),
    "blade_swarm": (blade_swarm, 1, -15, 40), "wings_beat": (wings_beat, 3, -15, 40),
    "unfold": (unfold, 1, -12, 90), "butterfly_ambient": (butterfly_ambient, 4, -19, 64), "butterfly_hurt": (butterfly_hurt, 3, -15, 56), "butterfly_rage": (butterfly_rage, 1, -10, 90), "flap": (flap, 4, -19, 48),
    "eyes_warn": (eyes_warn, 1, -14, 64), "eyes": (eyes, 1, -12, 72), "storm_warn": (storm_warn, 1, -15, 56), "storm": (storm, 1, -11, 80), "gust": (gust, 3, -15, 56), "whirl": (whirl, 3, -18, 28),
    "swarm_call": (swarm_call, 1, -14, 64), "swarm_gather": (swarm_gather, 1, -17, 32), "swarm_lift": (swarm_lift, 1, -14, 40), "swarm_drop": (swarm_drop, 1, -16, 40), "dive_warn": (dive_warn, 1, -13, 72),
    "dive": (dive, 1, -12, 80), "impact": (impact, 2, -10, 80), "claw_warn": (claw_warn, 1, -18, 32), "claw": (claw, 3, -14, 40), "death": (death, 1, -11, 90), "shatter": (shatter, 1, -9, 100), "dew": (dew, 1, -14, 40),
}


def main() -> None:
    nur = set(sys.argv[sys.argv.index("--nur") + 1].split(",")) if "--nur" in sys.argv else set(LAUTE)
    eintraege, bilder = {}, []
    for name, (bau, zahl, laut, weit) in LAUTE.items():
        if name not in nur:
            continue
        liste = []
        for v in range(zahl):
            x = stille_weg(bau(v), -42.0)
            x = raender(pegle(hoch(x, 28, 2), laut, -1.5), 0.002, 0.06)
            ziel = WURZEL / "sounds/entity/iridia" / f"{name}{v + 1}.ogg"
            ziel.parent.mkdir(parents=True, exist_ok=True)
            au.schreibe(x, ziel, 4.0, False)
            bilder.append((f"{name}{v + 1}", x))
            e = {"name": f"kingdomsatwar:entity/iridia/{name}{v + 1}"}
            if weit != 16:
                e["attenuation_distance"] = weit
            liste.append(e)
        eintraege[f"entity.iridia.{name}"] = {"sounds": liste, "subtitle": f"subtitles.kingdomsatwar.entity.iridia.{name}"}
        print(f"  {name}: {zahl} × {len(x) / SR:.1f} s", flush=True)
    datei = WURZEL / "sounds.json"
    alles = json.loads(datei.read_text(encoding="utf-8"))
    alles.update(eintraege)
    datei.write_text(json.dumps(alles, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if "--bogen" in sys.argv:
        ordner = Path(sys.argv[sys.argv.index("--bogen") + 1])
        ordner.mkdir(parents=True, exist_ok=True)
        au.bogen(bilder, ordner, "_iridia")


if __name__ == "__main__":
    main()
