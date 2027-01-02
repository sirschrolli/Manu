#!/usr/bin/env python3
"""
Die Stimmen der Kriecher (seit 2.0): jede der elf Arten hat ihre eigene, dazu der Urkriecher.

Aus denselben freien Aufnahmen wie die Umgebungsklänge (aufnahmen_quellen.tsv; Nennung in licenses/aufnahmen/AUFNAHMEN.txt), tiefer und langsamer gespielt,
durch hohle Körper geschickt und übereinandergelegt. Es sind Creeper: Alle zischen, heiser und flatternd – und dazu klingt, woraus ihre Gegend gemacht ist: knarrendes
Holz, rasselnde Stacheln, knackendes Eis, raschelnde Blätter, Blasen im Morast, Muscheln, mahlender Fels, klirrende Kristalle …

    python3 tools/audio/kriecher_klang.py [ART …]           schreibt sounds/entity/creeper/*.ogg und die Einträge in sounds.json
    python3 tools/audio/kriecher_klang.py --bogen AUS.png   Spektrogramme aller Stimmen
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from aufnahme_dsp import SR, band, entrausche, finde, hoch, pegelkurve, pegle, raender, raum, rng, stille_weg, tief, tonhoehe  # noqa: E402
from aufnahmen import benutzt, hol, schreibe  # noqa: E402

WURZEL = Path(__file__).resolve().parent.parent.parent / "src/main/resources/assets/kingdomsatwar"
ORDNER = "entity/creeper"
ARTEN = ("wald", "wueste", "schnee", "hoehle", "dschungel", "sumpf", "kueste", "berg", "tiefe", "glut", "leere")


# ---------------------------------------------------------------------------------------------------------- Bausteine

def norm(x: np.ndarray) -> np.ndarray:
    """Auf gleiche Stärke (gemessen, wo es klingt)."""
    e = pegelkurve(x, 0.03)
    laut = np.sqrt(np.mean(np.sort(e)[-max(1, len(e) // 4):] ** 2))
    return x * (0.12 / (laut + 1e-9))


def st(kurz: str, nr: int = 0, *, f: float = 1.0, von: float = 120, bis: float = 9000, laenge: float = 3.0, sauber: float = 0.6, vor: float = 0.02, nach: float = 0.12) -> np.ndarray:
    """Die ``nr``-te Stelle einer Aufnahme, an der etwas geschieht (oder das Ganze), im Tempo ``f`` gespielt."""
    x = hol(kurz)
    funde = sorted(finde(x, von, bis, laenge=(0.06, laenge), pause=0.12), key=lambda q: -q[2])
    if funde:
        a, b, _ = funde[nr % len(funde)]
        x = x[max(0, a - int(vor * SR)):min(len(x), b + int(nach * SR))]
    if sauber and len(x) > 6000:
        x = entrausche(x, sauber)
    return norm(raender(tonhoehe(x, f), 0.004, 0.05))


def ab(kurz: str, t: float, dauer: float, f: float = 1.0, sauber: float = 0.5) -> np.ndarray:
    """Ein bestimmtes Stück einer Aufnahme."""
    x = hol(kurz)[int(t * SR):int((t + dauer) * SR)]
    return norm(raender(tonhoehe(entrausche(x, sauber) if sauber else x, f), 0.03, 0.08))


def biege(x: np.ndarray, *kurve: float) -> np.ndarray:
    """Das Tempo (und damit die Tonhöhe) ändert sich unterwegs: von Punkt zu Punkt."""
    n = len(x)
    tempo = np.interp(np.linspace(0, 1, n), np.linspace(0, 1, len(kurve)), kurve)
    weg = np.cumsum(tempo)
    ziel = int(np.sum(1.0 / tempo))
    zeit = np.concatenate([[0.0], np.cumsum(1.0 / tempo)])[:n]
    quelle = np.interp(np.arange(ziel), zeit, np.arange(n))
    del weg
    return np.interp(quelle, np.arange(n), tief(x, 15000, 2))


def hohl(x: np.ndarray, *toene: float, breite: float = 0.16, trocken: float = 0.35) -> np.ndarray:
    """Wie aus einem hohlen Körper: Ein paar Töne klingen mit."""
    y = x * trocken
    for i, t in enumerate(toene):
        y = y + band(x, t * (1 - breite), t * (1 + breite), 2) * (1.6 / (1 + i * 0.35))
    return norm(y)


def rau(x: np.ndarray, takt: float, tiefe_: float = 0.6, saat: int = 1) -> np.ndarray:
    """Eine raue Kehle: Der Ton flattert im Takt."""
    r = rng(saat)
    t = np.arange(len(x)) / SR
    phase = np.cumsum(takt * (1 + 0.18 * np.interp(t, np.linspace(0, t[-1] + 1e-6, 24), r.standard_normal(24)))) / SR
    return x * (1 - tiefe_ + tiefe_ * (0.5 + 0.5 * np.cos(2 * np.pi * phase)) ** 1.5)


def huelle(x: np.ndarray, *punkte: tuple[float, float]) -> np.ndarray:
    """Lautstärkeverlauf (Anteil der Länge, Lautstärke)."""
    u = np.linspace(0, 1, len(x))
    return x * np.interp(u, [p[0] for p in punkte], [p[1] for p in punkte])


def streu(teile: list[np.ndarray], n: int, dauer: float, saat: int, *, dicht: float = 1.0, laut=(0.5, 1.0), hoehe=(0.85, 1.2), fall: float = 0.0) -> np.ndarray:
    """Viele kurze Klänge verstreut: Kiesel, Muscheln, Splitter (``dicht`` < 1: am Anfang gehäuft; ``fall``: werden tiefer)."""
    r = rng(saat)
    aus = np.zeros(int((dauer + 0.6) * SR))
    for i in range(n):
        u = r.uniform(0, 1) ** (1.0 / dicht)
        s = tonhoehe(teile[r.integers(len(teile))], r.uniform(*hoehe) * (1 - fall * u))
        k = int(u * dauer * SR)
        s = s[:len(aus) - k]
        aus[k:k + len(s)] += s * r.uniform(*laut) * (1 - 0.5 * u)
    return norm(aus)


def misch(*lagen: tuple[np.ndarray, float, float]) -> np.ndarray:
    """Übereinander: (Klang, ab welcher Sekunde, dB)."""
    n = max(int(t * SR) + len(x) for x, t, _ in lagen)
    y = np.zeros(n)
    for x, t, db in lagen:
        k = int(t * SR)
        y[k:k + len(x)] += x * 10 ** (db / 20)
    return y


def fertig(x: np.ndarray, laut: float, hall: float = 0.0, saat: int = 1, unten: float = 45.0, lang: float = 2.4) -> np.ndarray:
    """Zuschneiden, Hall, Pegel; länger als ``lang`` Sekunden wird es nicht (sanft ausgeblendet)."""
    x = hoch(x, unten, 2)
    if len(x) > lang * SR:
        x = raender(x[:int(lang * SR)], 0.004, lang * 0.3)
    if hall:
        x = raum(x, 0.35, hall, saat, 3800)
    return raender(pegle(stille_weg(x, -42), laut, -1.5), 0.004, 0.09)


def rueck(x: np.ndarray) -> np.ndarray:
    return x[::-1].copy()


def dumpf(nr: int, f: float) -> np.ndarray:
    """Ein schwerer, weicher Aufschlag."""
    return st(f"ki/impactSoft_heavy_00{nr % 5}", f=f, sauber=0)


# ---------------------------------------------------------------------------------------------------------- Die Arten
# je Art: (Rufe, Schmerz, Tod) – v ist die Abwandlung (0, 1, 2)

def grollen(v: int, f: float) -> np.ndarray:
    return st(("ms/bear_01", "ms/bear_02", "ms/leopard_growl_01")[v % 3], f=f, laenge=1.8)


def zischen(v: int, f: float = 1.0, flattern: float = 26.0) -> np.ndarray:
    """Das heisere Zischen, an dem man jeden Creeper erkennt."""
    schlange = biege(st(("ms/cobra_01", "ms/cobra_02")[v % 2], f=0.62 * f), 0.9, 1.15, 0.8)
    luft = huelle(tief(ab(("ts/compressed-air-spray-01", "ts/compressed-air-spray-02")[(v + 1) % 2], 0.06, 0.42 if v % 2 else 0.9, 0.55 * f, 0), 4200 * f, 2), (0, 0.1), (0.25, 1), (0.7, 0.8), (1, 0))
    return norm(rau(misch((schlange, 0, 0), (luft, 0.03, -5)), flattern, 0.45, v))


def wald(was: str, v: int) -> np.ndarray:
    holz = [st("ms/tree_creak", v, f=0.62), st("esc/4-128659-A-33", v, f=0.55), st("esc/5-191497-A-33", v, f=0.7)]
    laub = st(("ms/leaves_01", "ms/leaves_02", "ms/leaves_01")[v], v, f=0.85, sauber=0.3)
    if was == "call":
        return fertig(misch((biege(holz[v], 0.9, 1.15, 0.8), 0, 0), (hohl(rau(grollen(v, 0.62), 27, 0.5, v), 170, 390, 860), 0.12, -4), (laub, 0.3, -9)), -21, 0.1, v)
    if was == "hurt":
        knacks = st("ki/impactPlank_medium_000" if v != 1 else "ki/impactPlank_medium_002", f=0.72 + v * 0.1, sauber=0)
        return fertig(misch((knacks, 0, 2), (st("ms/node_dig_cracky.%d" % (v + 1), f=0.7, sauber=0), 0.02, 0), (hohl(biege(grollen(v + 1, 0.95), 1.25, 0.8), 210, 520, 980), 0.03, -2), (laub, 0.05, -10)), -19)
    bruch = streu([st("ms/node_dig_cracky.%d" % i, f=0.75, sauber=0) for i in (1, 2, 3)], 9, 0.7, 5 + v, dicht=0.8)
    return fertig(misch((biege(holz[(v + 1) % 3], 1.1, 0.9, 0.5), 0, 0), (hohl(rau(biege(grollen(v, 0.7), 1.0, 0.55), 22, 0.6, v), 150, 360, 800), 0.05, -2), (bruch, 0.55, 0),
                        (dumpf(v, 0.7), 1.25, 5), (laub, 1.28, -4)), -19, 0.12, v)


def wueste(was: str, v: int) -> np.ndarray:
    rassel = ab("ms/snake_rattle", 0.3 + v * 0.8, 0.95, 0.8 + v * 0.07, 0.2)
    sand = st("ms/node_step_sand.%d" % (v + 1), f=0.7, sauber=0)
    if was == "call":
        return fertig(misch((huelle(rassel, (0, 0.1), (0.35, 1), (0.8, 0.7), (1, 0)), 0, 0), (hohl(st(("ms/cobra_01", "ms/cobra_02", "ms/cobra_01")[v], f=0.55 + v * 0.06), 420, 1100, 2300), 0.18, -4), (sand, 0.1, -10)), -21, 0.05, v)
    if was == "hurt":
        return fertig(misch((st("ms/node_dig_cracky.%d" % (v + 1), f=1.0, sauber=0), 0, 0), (hohl(biege(st("ms/cobra_02", f=0.8), 1.3, 0.7), 500, 1300, 2600), 0.01, 0), (rassel[:int(0.35 * SR)], 0.04, -6)), -19)
    lang = np.concatenate([rassel, tonhoehe(rassel, 0.8), tonhoehe(rassel, 0.6)])
    return fertig(misch((huelle(biege(lang, 1.2, 0.8, 0.45), (0, 1), (0.5, 0.7), (1, 0)), 0, 0), (hohl(biege(st("ms/cobra_01", f=0.6), 1.1, 0.5), 380, 980, 2100), 0.02, 0),
                        (streu([sand], 7, 0.5, v, dicht=1.4), 1.0, -3), (dumpf(v + 1, 0.9), 1.1, 2)), -19, 0.05, v)


def schnee(was: str, v: int) -> np.ndarray:
    eis = st("lu/icecrack", v, f=0.8, sauber=0.3)
    tritt = st("ms/node_step_snow.%d" % (v + 1), f=0.6, sauber=0)
    knack = streu([st("ms/node_dig_ice.1", f=0.9, sauber=0), st("ms/node_dig_ice.2", f=0.9, sauber=0)], 4 + v, 0.5, v + 2, laut=(0.4, 0.9))
    if was == "call":
        return fertig(misch((hohl(biege(zischen(v, 0.85, 19), 0.9, 1.1, 0.75), 260, 700, 1900), 0, 0), (hohl(grollen(v, 0.55), 110, 260), 0.05, -8), (eis, 0.2, -5), (knack, 0.35, -5), (tritt, 0.05, -9)), -20, 0.08, v)
    if was == "hurt":
        return fertig(misch((st("ms/node_dig_ice.%d" % (v % 2 + 1), f=0.8, sauber=0), 0, 1), (hohl(biege(zischen(v + 1, 1.15)[:int(0.42 * SR)], 1.4, 0.85), 380, 980, 2300), 0.01, 0), (eis[:int(0.4 * SR)], 0.03, -7)), -19)
    bruch = streu([st("ms/node_dug_ice", f=0.8, sauber=0), st("ms/node_dig_ice.1", sauber=0), st("ms/node_dig_ice.2", sauber=0)], 12, 0.9, v, dicht=1.0)
    return fertig(misch((hohl(biege(zischen(v, 0.8, 17), 1.1, 0.75, 0.5), 220, 600, 1600), 0, 0), (hohl(biege(st("ms/bear_02", f=0.5), 1.0, 0.5), 110, 250), 0, -7), (eis, 0.2, -3), (dumpf(v, 0.55), 1.05, 6),
                        (bruch, 1.05, -1), (tritt, 1.1, -3)), -19, 0.1, v)


def hoehle(was: str, v: int) -> np.ndarray:
    nass = streu([st("esc/4-188293-A-15", 0, f=0.7), st("ms/node_step_snow.2", f=0.5, sauber=0)], 5, 0.4, v)
    pfff = huelle(tief(ab("ts/compressed-air-spray-01", 0.08, 0.45, 0.5, 0), 3200, 2), (0, 0.2), (0.2, 1), (1, 0))
    if was == "call":
        klick = streu([st("ms/bat_0%d" % (v + 1), f=0.35, sauber=0.3)[:int(0.05 * SR)]], 6 + v, 0.35, v, laut=(0.8, 1), hoehe=(0.95, 1.05))       # er horcht: schnelles Klicken
        return fertig(misch((norm(tief(klick, 5200)), 0, -2), (hohl(biege(zischen(v, 0.75, 21), 0.8, 1.15, 0.7), 230, 610, 1500), 0.25, 0), (nass, 0.35, -8), (pfff, 0.8, -10)), -22, 0.2, v)
    if was == "hurt":
        return fertig(misch((pfff, 0, 0), (hohl(biege(zischen(v + 1, 1.1)[:int(0.4 * SR)], 1.5, 0.9), 360, 920, 2000), 0, 0), (nass, 0.02, -5)), -19, 0.12, v)
    luft = huelle(tief(ab("ts/compressed-air-spray-02", 0.1, 1.6, 0.6, 0), 2600, 2), (0, 0.3), (0.15, 1), (1, 0))
    return fertig(misch((biege(luft, 1.2, 0.5), 0, -2), (hohl(biege(zischen(v, 0.8, 15), 1.05, 0.5), 220, 560, 1350), 0.02, 0), (nass, 0.9, 0), (dumpf(v, 1.0), 1.3, 0)), -19, 0.18, v)


def dschungel(was: str, v: int) -> np.ndarray:
    laub = st("ms/leaves_02", f=0.9, sauber=0.3)
    laub2 = st("ms/leaves_01", v, f=1.05, sauber=0.3)
    if was == "call":
        return fertig(misch((laub2, 0, -2), (hohl(biege(zischen(v, 1.0, 29), 0.85, 1.2, 0.8), 330, 860, 2100), 0.12, 0), (laub, 0.35, -4), (streu([st("ms/node_dig_cracky.1", f=1.5, sauber=0)], 3, 0.4, v), 0.3, -10)), -21, 0.05, v)
    if was == "hurt":
        return fertig(misch((laub, 0, -1), (hohl(biege(zischen(v + 1, 1.3)[:int(0.4 * SR)], 1.5, 0.9), 430, 1080, 2500), 0, 0), (dumpf(v, 1.3), 0, -1)), -19)
    platsch = [st("esc/3-164592-A-15", f=0.8), st("esc/3-164593-A-15", f=0.8)][v % 2][:int(0.7 * SR)]
    return fertig(misch((hohl(biege(zischen(v, 0.95, 18), 1.15, 0.45), 290, 740, 1700), 0, 0), (streu([st("ms/node_dig_cracky.1", f=1.0, sauber=0), laub], 7, 0.6, v), 0.3, -2), (dumpf(v, 0.9), 0.95, 2),
                        (raender(platsch, 0.004, 0.2), 0.95, -2), (laub2, 1.0, -3)), -19, 0.05, v)


def sumpf(was: str, v: int) -> np.ndarray:
    blub = streu([st("esc/3-156907-A-15", f=0.45), st("esc/4-188293-A-15", f=0.4)], 6, 0.6, v, hoehe=(0.7, 1.2))
    gurgel = norm(rau(hohl(zischen(v, 0.62, 11), 150, 380, 900, trocken=0.2), 9 + v, 0.7, v + 4))
    if was == "call":
        return fertig(misch((biege(gurgel, 0.85, 1.15, 0.8), 0, 0), (blub, 0.1, -1), (biege(blub, 0.7, 1.0), 0.6, -4)), -20, 0.1, v)
    if was == "hurt":
        return fertig(misch((hohl(biege(zischen(v + 1, 0.95, 16)[:int(0.42 * SR)], 1.4, 0.85), 230, 580, 1300), 0, 0), (dumpf(v, 0.9), 0, 1), (blub, 0.02, -3)), -19)
    return fertig(misch((biege(gurgel, 1.1, 0.45), 0, 0), (blub, 0.4, 0), (biege(blub, 1.0, 0.5), 1.1, 0), (dumpf(v, 0.6), 1.15, 5)), -19, 0.1, v)


def kueste(was: str, v: int) -> np.ndarray:
    muschel = [st("ms/skeleton_bones", f=1.35)[:int(0.08 * SR)], st("ki/impactGlass_light_000", f=0.7, sauber=0), st("ki/impactWood_light_002", f=1.7, sauber=0)]
    klapper = streu(muschel, 13, 0.55, v + 3, laut=(0.4, 1), hoehe=(0.8, 1.5))
    welle = st("esc/3-164594-A-15", f=0.8)[:int(0.7 * SR)]
    if was == "call":
        return fertig(misch((klapper, 0, -1), (hohl(biege(zischen(v, 0.85, 23), 0.8, 1.15, 0.75), 250, 640, 1500), 0.15, 0), (raender(welle, 0.05, 0.3), 0.2, -7)), -21, 0.08, v)
    if was == "hurt":
        return fertig(misch((streu(muschel, 5, 0.09, v), 0, 1), (hohl(biege(zischen(v + 1, 1.15)[:int(0.4 * SR)], 1.4, 0.9), 360, 900, 2000), 0.01, 0), (raender(welle[:int(0.3 * SR)], 0.004, 0.15), 0.01, -6)), -19)
    return fertig(misch((hohl(biege(zischen(v, 0.85, 16), 1.1, 0.5), 220, 560, 1300), 0, 0), (streu(muschel, 24, 0.9, v, dicht=1.3), 0.6, 0), (dumpf(v, 0.8), 1.15, 3),
                        (raender(st("esc/3-164595-A-15", f=0.8)[:int(0.8 * SR)], 0.01, 0.3), 1.1, -4)), -19, 0.08, v)


def berg(was: str, v: int) -> np.ndarray:
    schab = st("ms/scrape_01" if v != 1 else "ms/scrape_04", f=0.42)
    steine = [st("rd/stones_0%d" % i, f=0.8, sauber=0) for i in (1, 2, 3, 4)]
    if was == "call":
        return fertig(misch((huelle(biege(schab, 0.8, 1.1, 0.7), (0, 0.3), (0.3, 1), (1, 0.2)), 0, 0), (hohl(rau(biege(grollen(v, 0.5), 0.9, 0.8), 13, 0.5, v), 90, 210, 470), 0.1, 1), (streu(steine, 4, 0.7, v), 0.2, -9)), -20, 0.12, v)
    if was == "hurt":
        return fertig(misch((st("ki/impactMining_00%d" % v, f=0.8, sauber=0), 0, 2), (steine[v], 0.01, -2), (hohl(biege(grollen(v + 1, 0.75), 1.2, 0.8), 130, 320, 700), 0.02, -3)), -19)
    return fertig(misch((hohl(rau(biege(st("ms/bear_02", f=0.42), 1.1, 0.5), 11, 0.6, v), 80, 190, 430), 0, 1), (schab, 0.1, -5), (streu(steine, 16, 1.1, v, dicht=1.1, hoehe=(0.6, 1.1)), 0.55, 0),
                        (st("ki/impactMining_004", f=0.5, sauber=0), 1.2, 5)), -19, 0.14, v)


def tiefe(was: str, v: int) -> np.ndarray:
    klang = [st("rd/item_gem_04", f=0.6, sauber=0), st("rd/item_gem_02", f=0.55, sauber=0), st("rd/item_gem_03", f=0.5, sauber=0)]
    reib = st("sp/ambi_glass_rub", v, f=0.7 + v * 0.1, laenge=1.2, nach=0.5)
    if was == "call":
        return fertig(misch((streu(klang, 5, 0.8, v + 1, hoehe=(0.6, 1.3)), 0, 0), (biege(reib, 0.8, 1.15, 0.9), 0.05, -2), (hohl(rau(grollen(v, 0.6), 23, 0.5, v), 340, 910, 2200, trocken=0.15), 0.2, -5)), -21, 0.28, v)
    if was == "hurt":
        return fertig(misch((st("ki/impactGlass_light_000", f=0.75 + v * 0.1, sauber=0), 0, 2), (streu(klang, 3, 0.12, v, hoehe=(0.9, 1.5)), 0, 0), (hohl(biege(grollen(v + 1, 1.0), 1.4, 0.9), 520, 1300, 2700, trocken=0.15), 0.01, -3)), -19, 0.18, v)
    glas = st(("esc/3-203374-A-39", "esc/3-203371-A-39")[v % 2], f=0.62, laenge=1.5)
    return fertig(misch((biege(st("sp/ambi_glass_rub", 1, f=0.8, laenge=1.2, nach=0.6), 1.3, 0.6), 0, 0), (hohl(rau(biege(grollen(v, 0.6), 1.1, 0.55), 17, 0.6, v), 300, 800, 1900, trocken=0.15), 0, -2), (glas, 0.6, 0),
                        (streu(klang, 12, 1.0, v, dicht=1.2, hoehe=(0.6, 1.5), fall=0.3), 0.7, -2)), -19, 0.25, v)


def glut(was: str, v: int) -> np.ndarray:
    feuer = ab("ms/fire_crackle", 0.8 + v * 2.6, 1.3, 0.75, 0)
    stoss = huelle(tief(st("sp/ambi_swoosh", f=1.5, sauber=0), 2600, 2), (0, 0.2), (0.4, 1), (1, 0))
    if was == "call":
        return fertig(misch((hohl(biege(zischen(v, 1.1, 33), 0.85, 1.2, 0.8), 300, 820, 2200), 0, 0), (feuer, 0, -4), (stoss, 0.1, -5)), -21)
    if was == "hurt":
        return fertig(misch((hohl(biege(zischen(v + 1, 1.35, 36)[:int(0.42 * SR)], 1.5, 0.95), 420, 1080, 2600), 0, 0), (stoss[:int(0.5 * SR)], 0, -2), (st("ms/fire_crackle", v, f=0.9, sauber=0), 0.03, -4)), -19)
    zisch = huelle(ab("ts/compressed-air-spray-02", 0.05, 1.7, 0.7, 0), (0, 0), (0.12, 1), (1, 0))
    return fertig(misch((hohl(biege(zischen(v, 1.0, 22), 1.1, 0.5), 240, 640, 1500), 0, 0), (stoss, 0.05, -2), (norm(tief(zisch, 7000, 2)), 0.75, -4), (streu([st("ms/fire_crackle", i, sauber=0) for i in range(4)], 12, 1.1, v), 0.4, -3),
                        (dumpf(v, 0.9), 1.1, 0)), -19)


def leere(was: str, v: int) -> np.ndarray:
    wal = [st("li/humpback", i, f=0.75, laenge=1.6) for i in (0, 2, 4)][v]
    summ = st("sp/ambi_haunted_hum", v, f=0.8 + v * 0.12, laenge=1.8)
    if was == "call":
        ruf = huelle(rueck(wal), (0, 0), (0.7, 1), (1, 0))
        return fertig(misch((biege(ruf, 0.8, 1.2), 0, 0), (huelle(summ, (0, 0.2), (0.5, 1), (1, 0)), 0, -3), (rueck(st("sp/elec_chime", f=0.4)), 0.2, -14)), -21, 0.3, v)
    if was == "hurt":
        x = biege(wal[:int(0.6 * SR)], 2.4, 1.2)
        t = np.arange(len(x)) / SR
        return fertig(misch((x * np.sin(2 * np.pi * 63 * t) * 1.5, 0, 0), (x, 0, -4), (rueck(st("ki/impactGlass_light_000", f=0.5, sauber=0)), 0, -3)), -19, 0.18, v)
    sog = huelle(biege(np.concatenate([summ, rueck(wal)]), 1.0, 0.4), (0, 0.5), (0.6, 1), (0.97, 1), (1, 0))
    return fertig(misch((sog, 0, 0), (huelle(biege(rueck(wal), 0.8, 2.2), (0, 0), (0.9, 1), (1, 0)), 0.3, -2), (dumpf(v, 0.6), min(2.2, len(sog) / SR - 0.1), 4)), -19, 0.26, v)


def riese(was: str, v: int) -> np.ndarray:
    """Der Urkriecher: ein ganzer Hügel, der atmet, knarrt und brüllt."""
    holz = biege(st(("ms/tree_creak", "esc/4-128659-A-33", "esc/5-191497-A-33")[v % 3], v % 2, f=0.36), 0.9, 1.15, 0.75)
    tief_ = hohl(rau(biege(st(("ms/lion_bellow", "ms/bear_02", "ms/gorilla_roar")[v % 3], f=0.42), 0.8, 1.1, 0.7), 11, 0.5, v), 62, 140, 330, 720)
    if was == "ambient":
        return fertig(misch((holz, 0, -2), (tief_, 0.2, 0), (st("ms/leaves_01", v, f=0.5, sauber=0.3), 0.4, -9)), -18, 0.2, v, 32, 4.0)
    if was == "hurt":
        return fertig(misch((st("ki/impactPlank_medium_000", f=0.4 + v * 0.05, sauber=0), 0, 3), (hohl(biege(st("ms/lion_bellow", f=0.6), 1.3, 0.8), 95, 220, 500), 0.02, 0), (st("ms/node_dig_cracky.%d" % (v + 1), f=0.45, sauber=0), 0.01, 0)), -16.5, 0.12, v, 32)
    bruch = streu([st("ms/node_dig_cracky.%d" % i, f=0.5, sauber=0) for i in (1, 2, 3)] + [st("rd/stones_02", f=0.6, sauber=0)], 18, 1.6, v, dicht=1.1)
    if was == "roar":
        gross = misch((biege(st("ms/lion_bellow", f=0.5), 0.8, 1.2, 0.7), 0, 0), (biege(st("ms/elephant_trumpet", f=0.4), 0.8, 1.1, 0.6), 0.1, -7), (biege(st("ms/leopard_roar_0%d" % (v + 1), f=0.5, laenge=2.5), 0.9, 1.1, 0.7), 0.05, -1))
        return fertig(misch((hohl(rau(gross, 26, 0.35, v), 75, 170, 400, 900), 0, 0), (biege(gross, 0.55, 0.6, 0.5), 0.0, -3), (holz, 0.3, -5), (st("ms/thunder_01", f=0.8, laenge=2.5), 0.1, -9)), -14.5, 0.3, v, 32, 4.5)
    if was == "stomp":
        return fertig(misch((dumpf(v, 0.42), 0, 6), (st("ki/impactMining_000", f=0.4, sauber=0), 0, 3), (st("sp/misc_cineboom", 0, f=1.2, laenge=1.2), 0, -4), (bruch[:int(1.0 * SR)], 0.05, -7)), -14.5, 0.12, v, 30)
    if was == "wake":
        erde = streu([st("ms/node_dug_gravel.%d" % i, f=0.5, sauber=0) for i in (1, 2, 3)], 22, 2.4, v, dicht=0.9)
        return fertig(misch((erde, 0, -2), (biege(holz, 0.7, 1.2), 0.2, 0), (holz, 1.3, -1), (biege(tief_, 0.7, 1.2), 0.9, 1), (bruch, 0.6, -3)), -16, 0.2, v, 30, 3.6)
    gross = biege(misch((st("ms/lion_bellow", f=0.45), 0, 0), (st("ms/whale", 0, f=0.6, laenge=2.0), 0.1, -4)), 1.0, 0.45)
    return fertig(misch((hohl(rau(gross, 14, 0.5, v), 60, 140, 330), 0, 1), (biege(holz, 1.0, 0.5), 0.3, 0), (bruch, 1.6, 0), (dumpf(0, 0.35), 3.0, 9), (st("sp/misc_cineboom", 0, f=1.0, laenge=1.6), 3.0, 0),
                        (streu([st("ms/node_dug_gravel.1", f=0.5, sauber=0), st("rd/stones_03", f=0.7, sauber=0)], 14, 1.2, v, dicht=1.4), 3.0, -4)), -15, 0.22, v, 30, 6.0)


STIMMEN = dict(wald=wald, wueste=wueste, schnee=schnee, hoehle=hoehle, dschungel=dschungel, sumpf=sumpf, kueste=kueste, berg=berg, tiefe=tiefe, glut=glut, leere=leere)
WIEVIEL = {"call": 3, "hurt": 3, "death": 2}
RIESE = {"ambient": (3, 40), "hurt": (3, 32), "death": (1, 64), "roar": (2, 64), "stomp": (3, 48), "wake": (1, 48)}


def alles(arten) -> dict[str, np.ndarray]:
    aus = {}
    for a in arten:
        if a == "riese":
            for was, (n, _) in RIESE.items():
                for v in range(n):
                    aus[f"urkriecher_{was}{v + 1}"] = riese(was, v)
        else:
            for was, n in WIEVIEL.items():
                for v in range(n):
                    aus[f"{a}_{was}{v + 1}"] = STIMMEN[a](was, v)
    return aus


def eintraege() -> dict[str, dict]:
    e = {}
    for a in ARTEN:
        for was, n in WIEVIEL.items():
            e[f"entity.creeper.{a}.{was}"] = dict(sounds=[dict(name=f"kingdomsatwar:{ORDNER}/{a}_{was}{i + 1}", attenuation_distance=24 if was == "death" else 16) for i in range(n)],
                                                  subtitle=f"subtitles.kingdomsatwar.entity.creeper.{a}.{was}")
    for was, (n, weit) in RIESE.items():
        e[f"entity.urkriecher.{was}"] = dict(sounds=[dict(name=f"kingdomsatwar:{ORDNER}/urkriecher_{was}{i + 1}", attenuation_distance=weit) for i in range(n)],
                                             subtitle=f"subtitles.kingdomsatwar.entity.urkriecher.{was}")
    return e


def bogen(klaenge: dict[str, np.ndarray], ziel: str) -> None:
    from PIL import Image, ImageDraw
    from scipy.signal import stft
    kachel, je = (190, 120), 8
    bild = Image.new("RGB", (je * kachel[0], (len(klaenge) + je - 1) // je * kachel[1]), (12, 12, 16))
    d = ImageDraw.Draw(bild)
    for i, (name, x) in enumerate(klaenge.items()):
        _, _, s = stft(x, SR, nperseg=1024, noverlap=768)
        f = np.geomspace(60, 12000, 100)
        zeilen = np.clip((f / (SR / 2) * (s.shape[0] - 1)).astype(int), 0, s.shape[0] - 1)
        m = 20 * np.log10(np.abs(s[zeilen]) + 1e-7)
        m = np.clip((m + 85) / 60, 0, 1)[::-1]
        b = Image.fromarray((m * 255).astype(np.uint8)).resize((min(kachel[0] - 4, max(8, int(len(x) / SR * 60))), 100))
        k = (i % je * kachel[0] + 2, i // je * kachel[1] + 18)
        bild.paste(Image.merge("RGB", (b, b.point(lambda v: int(v * 0.7)), b.point(lambda v: 255 - v if v > 60 else v * 2))), k)
        d.text((k[0], k[1] - 15), f"{name} {len(x) / SR:.1f}s", fill=(230, 230, 220))
    bild.save(ziel)


def main() -> None:
    a = sys.argv[1:]
    if a and a[0] == "--bogen":
        bogen(alles(a[2:] or [*ARTEN, "riese"]), a[1])
        return
    klaenge = alles(a or [*ARTEN, "riese"])
    ziel = WURZEL / "sounds" / ORDNER
    ziel.mkdir(parents=True, exist_ok=True)
    for name, x in klaenge.items():
        schreibe(x, ziel / f"{name}.ogg", 3.0, False)
    if not a:
        # für die Nennung der Urheber (aufnahmen.py schreibt sie)
        (Path(__file__).resolve().parent / "kriecher_quellen.txt").write_text("\n".join(sorted(benutzt)) + "\n", encoding="utf-8")
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    daten.update(eintraege())
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(len(klaenge), "Klänge,", sum(f.stat().st_size for f in ziel.glob("*.ogg")) // 1024, "KB")


if __name__ == "__main__":
    main()
