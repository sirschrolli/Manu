#!/usr/bin/env python3
"""
Die Musik des Intros (seit 1.0 Beta 17): Filmmusik in d-Moll, 72 Schläge in der Minute, gespielt vom Filmorchester (filmorchester.py) und
im Raum gemischt (raumklang.py). Ihr Thema ist das Lied der Mod – Strophe und Refrain –, das in jedem Abschnitt anders wiederkehrt:

* Vorspiel – Wind, ein Gong aus der Ferne, die Harfe, eine einzelne Geige beginnt die Strophe.
* Der Schatten – tiefe Streicher zittern, ein Herzschlag aus Trommeln; bricht Nyxar hervor, bricht auch das Blech los.
* Die sechs Drachen – die Streicher treiben, Hörner rufen, große Trommeln; mit dem Siegel ein gewaltiger Schlag.
* Das Siegel zerfällt – Stille, Harfe und Celesta, die Strophe ganz leise; darunter wächst wieder das Dunkel.
* Die Ritter – der Refrain in den Hörnern über marschierenden Trommeln.
* Zum Schluss, unter dem Titel: der ganze Refrain mit Chor und vollem Orchester.

Die Partitur richtet sich nach dem Zeitplan der Erzählung (build_audio.plan_timeline); Taktzahlen und Einsätze passen sich an.
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

import filmorchester as film  # noqa: E402
import raumklang  # noqa: E402
from music import CHORDS, Score, chord_pcs, n, root_pc, voice_chord  # noqa: E402

CHORDS.setdefault("Am", ("A", ["A", "C", "E"]))

SR = 44100
BPM = 72.0
TAKT = 4 * 60.0 / BPM
REFRAIN_TAKTE = 8
SCHLUSS_TAKTE = 3
VORLAUF = 1.5           # so viele Sekunden vor dem ersten Schlag des Refrains beginnt die Aufnahme des gesungenen Liedes

# Das Lied: (Schlag, Dauer, Ton); die Strophe beginnt mit einem Auftakt
STROPHE = [(-1, 1, "A4"), (0, 1.5, "D5"), (1.5, 0.5, "E5"), (2, 1, "F5"), (3, 1, "E5"), (4, 2, "D5"), (6, 1, "A4"), (7, 1, "A4"),
           (8, 1.5, "Bb4"), (9.5, 0.5, "C5"), (10, 1, "D5"), (11, 1, "Bb4"), (12, 3, "A4"), (15, 1, "A4"),
           (16, 1.5, "D5"), (17.5, 0.5, "E5"), (18, 1, "F5"), (19, 1, "G5"), (20, 2, "A5"), (22, 1, "F5"), (23, 1, "F5"),
           (24, 1.5, "G5"), (25.5, 0.5, "F5"), (26, 1, "E5"), (27, 1, "C#5"), (28, 3.5, "D5")]
STROPHE_AKKORDE = ["Dm", "Bb", "Gm", "A", "Dm", "F", "Gm", "Dm"]
REFRAIN = [(0, 2, "A5"), (2, 1, "G5"), (3, 1, "F5"), (4, 1, "E5"), (5, 0.5, "F5"), (5.5, 0.5, "G5"), (6, 2, "A5"),
           (8, 1, "F5"), (9, 1.5, "Bb5"), (10.5, 0.5, "A5"), (11, 1, "G5"), (12, 0.5, "F5"), (12.5, 0.5, "G5"), (13, 2, "A5"), (15, 1, "D5"),
           (16, 1.5, "G5"), (17.5, 0.5, "A5"), (18, 1, "Bb5"), (19, 1, "A5"), (20, 1, "F5"), (21, 2, "A5"), (23, 1, "D5"),
           (24, 1.5, "G5"), (25.5, 0.5, "F5"), (26, 2, "E5"), (28, 4, "D5")]
REFRAIN_AKKORDE = ["Dm", "Am", "Bb", "F", "Gm", "Dm", "A", "Dm"]

PEGEL = {"flaeche": -11.0, "treiben": -9.0, "zittern": -12.0, "celli": -10.0, "bass": -9.5, "harfe": -10.0, "celesta": -17.0, "floete": -11.0,
         "geige": -9.0, "hoerner": -6.5, "posaunen": -9.0, "trompeten": -10.0, "tuba": -12.0, "pauken": -9.5, "chor": -8.0, "stimme": -12.0,
         "glocken": -14.0, "trommeln": -6.5, "schlagzeug": -10.0,
         "tief": -10.0, "rufe": -9.5, "schwellen": -12.5, "wind": -20.0, "gong": -13.0}
HALL = {"flaeche": 0.42, "treiben": 0.26, "zittern": 0.38, "celli": 0.35, "bass": 0.18, "harfe": 0.45, "celesta": 0.6, "floete": 0.45,
        "geige": 0.5, "hoerner": 0.42, "posaunen": 0.34, "trompeten": 0.36, "tuba": 0.22, "pauken": 0.4, "chor": 0.55, "stimme": 0.6,
        "glocken": 0.65, "trommeln": 0.45, "schlagzeug": 0.36, "tief": 0.1, "rufe": 0.36, "schwellen": 0.42, "wind": 0.15, "gong": 0.5}


def _akkord(sc: Score, spur: str, b: float, dauer: float, name: str, tief: int, hoch: int, stimmen: int, v: int, vor=None) -> list[int]:
    lage = voice_chord(name, vor, tief, hoch, stimmen)
    for p in lage:
        sc.note(spur, b, dauer, p, v)
    return lage


def _grund(name: str, tief: int) -> int:
    return tief + (root_pc(name) - tief) % 12


def _melodie(sc: Score, spur: str, b0: float, noten: list, v: int, transponiert: int = 0, von: float = -9, bis: float = 999,
             bogen: bool = True) -> None:
    for b, d, name in noten:
        if von <= b < bis:
            betont = 6 if b % 4 == 0 else 2 if b % 2 == 0 else -3
            sc.note(spur, b0 + b, d * (1.02 if bogen else 0.9), n(name) + transponiert, max(20, min(127, v + betont)))


def _spiccato(sc: Score, spur: str, b: float, name: str, v: int, dicht: bool) -> None:
    """Die Streicher treiben: Grundton, Oktave und Quinte in Achteln oder Sechzehnteln."""
    r = _grund(name, 50)
    q = r + 7
    muster = [r, r, q, r, r + 12, r, q, r] if not dicht else [r, r, r + 12, r, q, r, r + 12, r, r, r, r + 12, r, q, r, r + 12, q]
    schritt = 4.0 / len(muster)
    for k, p in enumerate(muster):
        sc.note(spur, b + k * schritt, schritt * 0.7, p, v + (10 if k % 4 == 0 else 0))


def _trommeln(sc: Score, b: float, v: int, art: str) -> None:
    if art == "herz":                       # ein Herzschlag
        sc.note("trommeln", b, 0.5, 38, v)
        sc.note("trommeln", b + 0.5, 0.5, 38, v - 16)
        sc.note("trommeln", b + 2, 0.5, 38, v - 6)
        sc.note("trommeln", b + 2.5, 0.5, 38, v - 20)
    elif art == "ruf":                      # die Drachen
        for off, d in ((0, 0), (1.5, -18), (2, -8), (2.75, -22), (3, -12), (3.5, -14)):
            sc.note("trommeln", b + off, 0.5, 38, v + d)
        sc.note("trommeln", b + 3.75, 0.25, 57, v - 20)
    elif art == "marsch":                   # die Ritter
        for off, d in ((0, 0), (0.75, -24), (1, -14), (2, -4), (2.5, -20), (2.75, -22), (3, -12), (3.5, -18), (3.75, -20)):
            sc.note("trommeln", b + off, 0.4, 38 if off % 1 == 0 else 57, v + d)
        for off, d in ((0, 0), (0.5, -26), (0.75, -20), (1, -8), (1.5, -26), (1.75, -20), (2, -4), (2.5, -24), (2.75, -20), (3, -8), (3.25, -24), (3.5, -16), (3.75, -18)):
            sc.note("schlagzeug", b + off, 0.2, 38, max(24, v - 28 + d))
    elif art == "sturm":                    # der Refrain
        for off, d in ((0, 0), (0.5, -22), (0.75, -18), (1, -10), (1.5, -20), (2, -2), (2.5, -20), (2.75, -16), (3, -8), (3.25, -20), (3.5, -12), (3.75, -14)):
            sc.note("trommeln", b + off, 0.4, 38 if off % 1 == 0 else 57, v + d)
        for off, d in ((1, -14), (3, -12), (3.5, -24), (3.75, -20)):
            sc.note("schlagzeug", b + off, 0.2, 38, max(24, v - 14 + d))


def _wirbel(sc: Score, spur: str, b: float, dauer: float, ton: int, v0: int, v1: int) -> None:
    k = int(dauer * 8)
    for i in range(k):
        x = i / max(1, k - 1)
        sc.note(spur, b + i / 8.0, 0.2, ton, int(v0 + (v1 - v0) * x ** 1.4))


def zeitplan(plan: dict) -> dict:
    """Wann (in Schlägen) welcher Abschnitt beginnt und wie viele Takte er hat; dahinter Refrain und Schluss."""
    ab = {}
    b = 0
    for name, takte in plan["sections"]:
        ab[name] = (b, takte)
        b += takte * 4
    # die letzte Zeile füllt einen ganzen Takt, dann fällt der Refrain ein
    ab["krieg"] = (b, 1)
    ab["refrain"] = (b + 4, REFRAIN_TAKTE)
    ab["schluss"] = (b + 4 + REFRAIN_TAKTE * 4, SCHLUSS_TAKTE)
    return ab


def komponieren(plan: dict, lied: bool = False) -> tuple[Score, dict]:
    sc = Score(BPM, 23)
    for name, kanal, prog in (("flaeche", 0, 49), ("treiben", 1, 48), ("zittern", 2, 44), ("celli", 3, 42), ("bass", 4, 43), ("harfe", 5, 46),
                              ("celesta", 6, 8), ("floete", 7, 73), ("geige", 8, 40), ("hoerner", 10, 60), ("posaunen", 11, 57), ("trompeten", 12, 56),
                              ("tuba", 13, 58), ("pauken", 14, 47), ("chor", 15, 52), ("stimme", 0, 53), ("glocken", 1, 14), ("trommeln", 2, 116)):
        sc.track(name, kanal, prog)
    sc.track("schlagzeug", 9, 48, bank=128, drums=True)
    ab = zeitplan(plan)
    schlag = lambda sekunde: sekunde * BPM / 60.0  # noqa: E731
    beginn = {z["index"]: schlag(z["start"]) for z in plan["lines"]}
    fx: dict[str, list] = {"tief": [], "rufe": [], "schwellen": [], "gong": []}

    # ---------------------------------------------------------------- Vorspiel
    b0, takte = ab["intro"]
    laenge = takte * 4
    sc.note("bass", b0, laenge, n("D2"), 58)
    sc.note("celli", b0, laenge, n("D3"), 46)
    sc.note("celli", b0 + 2, laenge - 2, n("A3"), 40)
    for k, p in enumerate(("D3", "A3", "D4", "F4", "A4", "D5", "F5", "A5")):
        sc.note("harfe", b0 + 0.5 + k * 0.5, 5, n(p), 62 - k * 2)
    _melodie(sc, "geige", b0 + laenge - 7, STROPHE, 54, bis=6)
    fx["gong"].append((0.15, "p", 0.6))
    fx["tief"].append((0.1, 0.35))

    # ---------------------------------------------------------------- Der Schatten
    b0, takte = ab["world"]
    folge = (["Dm", "Eb", "Dm", "Bb", "Gm", "Eb", "Dm", "A"] * 3)[:takte]
    folge[-1] = "A"
    ausbruch = beginn.get(2, b0 + 8)
    sc.ramp("zittern", b0, b0 + takte * 4, 55, 104, curve=1.5)
    sc.ramp("chor", b0, b0 + takte * 4, 62, 98, curve=1.3)
    for i, name in enumerate(folge):
        b = b0 + i * 4
        spaet = b >= ausbruch - 2
        _akkord(sc, "zittern", b, 4, name, 45, 63, 4, 74 if spaet else 56)
        _akkord(sc, "chor", b, 4, name, 48, 62, 3, 66)
        sc.note("bass", b, 4, _grund(name, 26) + (12 if _grund(name, 26) < 28 else 0), 72)
        sc.note("celli", b, 4, _grund(name, 38), 66)
        _trommeln(sc, b, 78 if spaet else 56, "herz")
        if spaet:
            for off in (0, 2):
                sc.note("posaunen", b + off, 1.7, _grund(name, 38), 92)
                sc.note("posaunen", b + off, 1.7, _grund(name, 38) + 7, 84)
            sc.note("tuba", b, 3.8, _grund(name, 26) + (12 if _grund(name, 26) < 28 else 0), 90)
    _melodie(sc, "hoerner", b0 + 4, [(0, 2, "D4"), (2, 1, "F4"), (3, 1, "A4"), (4, 3, "Bb4"), (7, 1, "G4"), (8, 4, "A4")], 62, -12, bis=max(0, ausbruch - b0 - 5))
    fx["tief"].append((sc.seconds(ausbruch), 1.0))
    fx["rufe"].append((sc.seconds(ausbruch), n("D2") + 0, 3.0, 1.0))
    fx["schwellen"].append((sc.seconds(ausbruch), 3.0, 0.9))
    fx["gong"].append((sc.seconds(ausbruch), "ff", 0.8))
    mitte = ausbruch + 8
    if mitte < b0 + takte * 4 - 2:
        fx["rufe"].append((sc.seconds(round(mitte)), n("Bb1"), 2.6, 0.75))
        fx["tief"].append((sc.seconds(round(mitte)), 0.7))

    # ---------------------------------------------------------------- Die sechs Drachen
    b0, takte = ab["dragons"]
    folge = (["Dm", "Dm", "Bb", "Gm", "Dm", "F", "Gm", "A"] * 3)[:takte]
    folge[-1] = "A"
    siegel = beginn.get(4, b0 + takte * 2)
    sc.ramp("treiben", b0, b0 + takte * 4, 84, 112)
    sc.ramp("chor", b0, b0 + takte * 4, 80, 112)
    for i, name in enumerate(folge):
        b = b0 + i * 4
        x = i / max(1, takte - 1)
        _spiccato(sc, "treiben", b, name, int(74 + 26 * x), dicht=i >= takte // 2)
        _akkord(sc, "flaeche", b, 4, name, 55, 74, 4, int(66 + 24 * x))
        _akkord(sc, "chor", b, 4, name, 55, 70, 3, int(68 + 30 * x))
        g = _grund(name, 26) + (12 if _grund(name, 26) < 28 else 0)
        for off in (0, 1.5, 3):
            sc.note("bass", b + off, 0.9 if off else 1.4, g, int(86 + 20 * x))
        sc.note("tuba", b, 3.6, g, int(76 + 26 * x))
        for off, d in ((0, 1.3), (1.5, 0.5), (2.5, 1.4)):
            for p in (_grund(name, 38), _grund(name, 38) + 7):
                sc.note("posaunen", b + off, d, p, int(84 + 30 * x))
        _trommeln(sc, b, int(84 + 26 * x), "ruf")
        sc.note("pauken", b, 1, 38 if root_pc(name) in (2, 10, 7, 5) else 45, int(82 + 24 * x))
    # sechs Rufe – ein Horn für jeden Drachen, jeder einen Ton höher
    for k, ton in enumerate(("D4", "F4", "A4", "Bb4", "C5", "D5")):
        b = b0 + 2 + k * 2
        if b + 2 <= siegel:
            sc.note("hoerner", b, 0.5, n(ton) - 12, 96)
            sc.note("hoerner", b + 0.5, 1.4, n(ton) - 5 if k % 2 == 0 else n(ton) - 12 + 5, 104)
    _melodie(sc, "hoerner", round(siegel / 4) * 4, REFRAIN, 92, -12, bis=max(0, b0 + takte * 4 - round(siegel / 4) * 4 - 1))
    fx["tief"] += [(sc.seconds(b0), 1.0), (sc.seconds(round(siegel)), 1.0)]
    fx["rufe"].append((sc.seconds(round(siegel)), n("D2"), 2.8, 0.9))
    fx["schwellen"] += [(sc.seconds(b0), 2.6, 0.8), (sc.seconds(b0 + takte * 4), 3.6, 0.9)]
    sc.note("schlagzeug", b0, 3, 57, 100)
    _wirbel(sc, "pauken", b0 + takte * 4 - 4, 4, 45, 46, 116)

    # ---------------------------------------------------------------- Das Siegel zerfällt
    b0, takte = ab["wonder"]
    folge = (["Bbmaj7", "F", "Gm", "Dm", "Bbmaj7", "Gm", "Eb", "A"] * 3)[:takte]
    folge[-1] = "A"
    fx["tief"].append((sc.seconds(b0), 0.9))
    fx["gong"].append((sc.seconds(b0), "mf", 0.5))
    vor = None
    for i, name in enumerate(folge):
        b = b0 + i * 4
        dunkel = i >= takte // 2
        vor = _akkord(sc, "flaeche", b, 4, name, 62 if not dunkel else 57, 81, 4, 46 if not dunkel else 58, vor)
        pcs = [n("C3") + p for p in sorted(chord_pcs(name))]
        for k in range(8):
            p = pcs[(k * 2) % len(pcs)] + 12 * (k // 3)
            sc.note("harfe", b + k * 0.5, 3, p + 12 if p < 55 else p, 58 - (k % 4) * 4)
        if not dunkel:
            for k, off in enumerate((0.75, 1.75, 2.5, 3.25)):
                sc.note("celesta", b + off, 1.5, 84 + (pcs[(i + k) % len(pcs)] % 12) - (12 if k == 3 else 0), 52)
        sc.note("bass", b, 4, _grund(name, 28), 48 if not dunkel else 70)
        if dunkel:
            _akkord(sc, "zittern", b, 4, name, 45, 62, 4, 52 + 10 * (i - takte // 2))
            _trommeln(sc, b, 48 + 8 * (i - takte // 2), "herz")
            sc.note("celli", b, 4, _grund(name, 38), 60 + 6 * (i - takte // 2))
    _melodie(sc, "geige", b0 + 1, STROPHE, 58, bis=min(23, takte * 4 - 8))
    _melodie(sc, "stimme", b0 + 1, STROPHE, 60, bis=min(23, takte * 4 - 8))
    fx["schwellen"].append((sc.seconds(b0 + takte * 4 - 0.5), 5.0, 1.0))
    _wirbel(sc, "pauken", b0 + takte * 4 - 6, 5.5, 45, 30, 118)

    # ---------------------------------------------------------------- Die Ritter
    b0, takte = ab["knights"]
    folge = (REFRAIN_AKKORDE * 3)[:takte]
    folge[-1] = "A"
    fx["tief"] += [(sc.seconds(b0), 1.0), (sc.seconds(b0 + 16), 0.9)]
    fx["rufe"].append((sc.seconds(b0), n("D2"), 2.2, 0.7))
    sc.note("schlagzeug", b0, 3, 57, 112)
    for i, name in enumerate(folge):
        b = b0 + i * 4
        x = i / max(1, takte - 1)
        _spiccato(sc, "treiben", b, name, int(84 + 18 * x), dicht=True)
        _akkord(sc, "flaeche", b, 4, name, 57, 76, 4, int(76 + 18 * x))
        g = _grund(name, 26) + (12 if _grund(name, 26) < 28 else 0)
        for off in range(4):
            sc.note("bass", b + off, 0.85, g, 100 if off % 2 == 0 else 84)
        for off, d in ((0, 0.9), (1, 0.45), (1.5, 0.45), (2, 0.9), (3, 0.9)):
            for p in (_grund(name, 38), _grund(name, 38) + 7):
                sc.note("posaunen", b + off, d, p, int(82 + 16 * x))
        sc.note("tuba", b, 3.6, g, 92)
        _trommeln(sc, b, int(92 + 14 * x), "marsch")
        sc.note("pauken", b, 1, 38 if root_pc(name) in (2, 10, 7, 5) else 45, 104)
        sc.note("pauken", b + 2, 1, 45, 92)
        if i >= 4:
            _akkord(sc, "chor", b, 4, name, 55, 72, 4, int(74 + 22 * x))
    _melodie(sc, "hoerner", b0, REFRAIN, 104, -12, bis=takte * 4 - 1)
    _melodie(sc, "trompeten", b0, REFRAIN, 92, 0, von=16, bis=takte * 4 - 1)

    # ---------------------------------------------------------------- „Dies ist dein Königreich.“ „Und dies ist dein Krieg.“
    b0, takte = ab["finale"]
    folge = (["Bb", "C", "Gm", "A"] * 2)[:takte] if takte > 1 else ["Bb"]
    fx["tief"].append((sc.seconds(b0), 0.8))
    for i, name in enumerate(folge):
        b = b0 + i * 4
        _akkord(sc, "flaeche", b, 4, name, 57, 79, 5, 84)
        _akkord(sc, "chor", b, 4, name, 55, 74, 4, 78)
        _akkord(sc, "hoerner", b, 3.9, name, 50, 64, 3, 86)
        sc.note("bass", b, 4, _grund(name, 28), 90)
        for k, p in enumerate(voice_chord(name, None, 50, 86, 6)):
            sc.note("harfe", b + k * 0.25, 4, p, 76)
    b0, _ = ab["krieg"]
    fx["tief"].append((sc.seconds(b0), 1.0))
    fx["rufe"].append((sc.seconds(b0), n("A1"), 2.4, 0.9))
    for p in (n("A2"), n("E3")):
        sc.note("posaunen", b0, 3.6, p, 100)
    _akkord(sc, "zittern", b0, 4, "A", 50, 76, 4, 100)
    sc.note("bass", b0, 4, n("A1"), 104)
    _wirbel(sc, "pauken", b0, 4, 45, 60, 124)
    for k in range(16):
        sc.note("trommeln", b0 + k * 0.25, 0.25, 38 if k % 4 == 0 else 57, 58 + k * 4)
    fx["schwellen"].append((sc.seconds(b0 + 4), 3.2, 1.0))

    # ---------------------------------------------------------------- Der Refrain, volles Orchester mit Chor (das gesungene Lied bringt sein eigenes mit)
    b0, takte = ab["refrain"]
    for i, name in enumerate([] if lied else REFRAIN_AKKORDE):
        b = b0 + i * 4
        _spiccato(sc, "treiben", b, name, 104, dicht=True)
        vor = _akkord(sc, "flaeche", b, 4, name, 60, 81, 5, 100)
        g = _grund(name, 26) + (12 if _grund(name, 26) < 28 else 0)
        for off in range(4):
            sc.note("bass", b + off, 0.9, g, 112 if off % 2 == 0 else 98)
        sc.note("celli", b, 4, _grund(name, 38), 104)
        for off, d in ((0, 1.4), (1.5, 0.45), (2, 1.9)):
            for p in (_grund(name, 38), _grund(name, 38) + 7, _grund(name, 38) + 12):
                sc.note("posaunen", b + off, d, p, 108)
        sc.note("tuba", b, 3.8, g, 110)
        _akkord(sc, "chor", b, 4, name, 52, 69, 4, 96)
        _trommeln(sc, b, 112, "sturm")
        sc.note("pauken", b, 1, 38 if root_pc(name) in (2, 10, 7, 5) else 45, 118)
        sc.note("pauken", b + 2, 1, 45, 106)
        if i % 2 == 0:
            sc.note("schlagzeug", b, 3, 57, 118 if i % 4 == 0 else 98)
        if i % 4 == 0:
            fx["tief"].append((sc.seconds(b), 1.0))
            sc.note("glocken", b, 4, n("D5") if i == 0 else n("G4"), 104)
    if lied:
        fx["tief"] += [(sc.seconds(b0), 1.0), (sc.seconds(b0 + 16), 0.8)]
    else:
        _melodie(sc, "chor", b0, REFRAIN, 118, 0)
        _melodie(sc, "chor", b0, REFRAIN, 110, -12)
        _melodie(sc, "trompeten", b0, REFRAIN, 112, 0)
        _melodie(sc, "hoerner", b0, REFRAIN, 116, -12)
        _melodie(sc, "geige", b0, REFRAIN, 100, 12, von=16)
        fx["schwellen"].append((sc.seconds(b0 + 16), 3.0, 0.7))
        fx["rufe"].append((sc.seconds(b0), n("D2"), 2.4, 0.7))
        _wirbel(sc, "pauken", b0 + 26, 6 - 0.5, 45, 70, 126)

    # ---------------------------------------------------------------- Schluss in D-Dur
    b0, takte = ab["schluss"]
    lang = takte * 4
    fx["tief"].append((sc.seconds(b0), 1.0))
    fx["gong"].append((sc.seconds(b0), "ff", 0.7))
    fx["schwellen"].append((sc.seconds(b0), 3.0, 1.0))
    for spur, toene, v in (("flaeche", ("D4", "F#4", "A4", "D5", "F#5"), 108), ("chor", ("D4", "F#4", "A4", "D5", "A5"), 112), ("hoerner", ("D3", "A3", "F#4"), 114),
                           ("posaunen", ("D3", "A3", "D4"), 106), ("trompeten", ("A4", "D5"), 100), ("celli", ("D3", "A3"), 104)):
        for t in toene:
            sc.note(spur, b0, lang - 2, n(t), v)
    sc.note("tuba", b0, lang - 3, n("D2"), 108)
    sc.note("bass", b0, lang - 1, n("D2"), 112)
    sc.note("pauken", b0, 2, 38, 126)
    sc.note("trommeln", b0, 2, 38, 127)
    sc.note("schlagzeug", b0, 4, 57, 124)
    for off, t, v in ((0, "D5", 112), (4, "A4", 84), (8, "D5", 72)):
        if off < lang - 1:
            sc.note("glocken", b0 + off, 4, n(t), v)
    for k, t in enumerate(("D3", "A3", "D4", "F#4", "A4", "D5", "F#5", "A5", "D6")):
        sc.note("harfe", b0 + 2 + k * 0.25, 6, n(t), 80 - k * 2)
    for spur in ("flaeche", "chor", "hoerner", "posaunen", "trompeten", "celli", "tuba", "bass"):
        sc.ramp(spur, b0, b0 + 0.25, 100, 104)
        sc.ramp(spur, b0 + 3, b0 + lang - 1, 104, 34, curve=0.8)
    sc.length_beats = b0 + lang + 2
    return sc, fx


def wind(sekunden: float, bis: float) -> np.ndarray:
    """Wind über leerem Land: Rauschen, das in Böen atmet; verliert sich bis ``bis``."""
    from scipy import signal
    rng = np.random.default_rng(8)
    k = int(sekunden * SR)
    aus = np.zeros((k, 2))
    t = np.arange(k) / SR
    for ohr in range(2):
        x = rng.standard_normal(k)
        boe = 0.55 + 0.45 * np.sin(2 * np.pi * 0.11 * t + ohr * 1.3) * np.sin(2 * np.pi * 0.047 * t + 0.7)
        tief = signal.sosfilt(signal.butter(2, [180, 700], "band", fs=SR, output="sos"), x)
        pfeif = signal.sosfilt(signal.butter(2, [900, 1500], "band", fs=SR, output="sos"), x) * 0.35 * boe ** 3
        aus[:, ohr] = (tief * boe + pfeif) * np.clip((bis - t) / 6.0, 0, 1) * np.clip(t / 0.8, 0, 1)
    return aus.astype(np.float32)


def mit_lied(mix: np.ndarray, plan: dict, datei: Path) -> np.ndarray:
    """Setzt den gesungenen Refrain ein. Die Aufnahme beginnt ``VORLAUF`` Sekunden vor dem ersten Schlag (Auftakt), hat ihre Blenden schon und
    klingt so laut wie der Schlussakkord des Orchesters, in den sie mündet."""
    import dsp
    import soundfile
    lied, sr = soundfile.read(datei, dtype="float32", always_2d=True)
    assert sr == SR, f"{datei}: {sr} Hz statt {SR}"
    lied = np.repeat(lied, 2, axis=1) if lied.shape[1] == 1 else lied
    titel = int(plan["title"] * SR)
    ziel = dsp.lufs(mix[titel:titel + int(2 * TAKT * SR)], SR)
    kern = lied[int(VORLAUF * SR):int((VORLAUF + REFRAIN_TAKTE * TAKT) * SR)]
    aus = mix.copy()
    a = int((plan["refrain"] - VORLAUF) * SR)
    k = min(len(lied), len(aus) - a)
    aus[a:a + k] += lied[:k] * dsp.undb(ziel - dsp.lufs(kern, SR))
    return aus


def rendern(plan: dict, sf2: Path, lied: bool = False) -> np.ndarray:
    """Die fertig gemischte Musik (noch ohne Rücksicht auf die Stimme), Länge = Ende des Schlusses. Mit ``lied`` bleibt der Refrain frei."""
    sc, fx = komponieren(plan, lied)
    total = int((sc.seconds(sc.length_beats) + 4.0) * SR)
    sp = film.Spieler(31)
    leer = lambda: np.zeros((total, 2), np.float32)  # noqa: E731
    tief, rufe, schwellen, gong = leer(), leer(), leer(), leer()
    for s, g in fx["tief"]:
        film._legen(tief, film.tiefschlag(g), s)
    for s, ton, dauer, g in fx["rufe"]:
        film._legen(rufe, film.braam(sp, ton + (12 if ton < 33 else 0), dauer, g), s)
    for ende, dauer, g in fx["schwellen"]:
        dauer = min(dauer, ende - 0.05)
        if dauer > 0.8:
            film._legen(schwellen, film.anschwellen(sp, dauer, g), ende - dauer)
    for s, wie, g in fx["gong"]:
        film._legen(gong, sp.schlag(rf"^gong_{wie}$|^gong_{wie}f$" if wie == "ff" else rf"^gong_{wie}$", [("gong1", "hit")], g, 0.84, 13.0), s)
    extras = [("tief", tief, film.PLATZ["tief"]), ("rufe", rufe, film.PLATZ["braam"]), ("schwellen", schwellen, film.PLATZ["anschwellen"]),
              ("gong", gong, raumklang.Platz(az=165, el=20, abstand=8.0, breite=40, hall=1.3)),
              ("wind", wind(total / SR, sc.seconds(zeitplan(plan)["dragons"][0])), raumklang.Platz(az=0, el=15, abstand=6.0, breite=170, kreis=37.0))]
    return film.auffuehren(sc, sf2, PEGEL, HALL, extras, total, rt60=2.7, saalhall=1.1, seed=5)
