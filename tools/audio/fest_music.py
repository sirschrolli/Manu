#!/usr/bin/env python3
"""
Musik der Feste (seit 2.0) – eigene kleine Kompositionen im Ton alter Spielleute, gesetzt im Code (Partitur: music.py) und mit dem Soundfont FluidR3_GM gespielt:
Blockflöte, Fidel, Schalmei, Sackpfeife, Laute, Gambe, Rahmentrommel und Schellen.

* ``music/fest_tanz`` – der Reigen auf dem Dorffest: D-dorisch im Sechsachteltakt, Runde um Runde kommen mehr Spielleute dazu.
* ``music/hofball`` – der Ball im Schloss: erst ein Schreittanz in G-dorisch, ruhig und im Vierertakt, dann derselbe Gedanke als Springtanz im Dreiertakt.
* ``fair/market`` – ein Leiermann und eine Flöte auf dem Jahrmarkt: D-mixolydisch im schnellen Zweier, darunter der Bordun und die Schnarre.

Aufruf (aus dem Projektordner):
    python3 tools/audio/fest_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only fest_tanz] [--out ORDNER] [--wav ORDNER] [--keine-json]
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402
import world_music as wm  # noqa: E402
from music import Score, render_stems  # noqa: E402

SR = wm.SR
# Programme des Soundfonts
LAUTE, GAMBE, FIDEL, FLOETE, SCHALMEI, SACKPFEIFE, TROMMEL = 24, 42, 110, 74, 111, 109, 117
# Schlagzeug (Kanal 10)
KLATSCHEN, SCHELLEN, TIEF, RAND = 39, 54, 64, 62
TOENE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def noten(text: str, takt: float, vorzeichen: dict[str, int] | None = None) -> list[tuple[float, float, int]]:
    """Kurzschrift: ``D2 E F2 G | A3 z3`` – Großbuchstaben ab c′ (60), kleine eine Oktave höher, Ziffern die Länge in Achteln, ``^``/``_`` erhöht/erniedrigt, ``,``/``'`` Oktave."""
    vorzeichen = vorzeichen or {}
    out, t = [], 0.0
    for nr, bar in enumerate(b for b in text.split("|") if b.strip()):
        anfang = t
        for acc, buch, okt, lang in re.findall(r"([\^_=]?)([A-Ga-gz])([,']*)([\d.]*)", bar):
            d = float(lang) if lang else 1.0
            if buch != "z":
                p = 60 + TOENE[buch.upper()] + (12 if buch.islower() else 0) + 12 * okt.count("'") - 12 * okt.count(",")
                p += {"^": 1, "_": -1, "=": 0, "": vorzeichen.get(buch.upper(), 0)}[acc]
                out.append((t, d, p))
            t += d
        assert abs(t - anfang - takt) < 1e-6, f"Takt {nr + 1} hat {t - anfang} statt {takt} Achtel: {bar}"
    return out


AKKORDE = {"Dm": (38, (57, 62, 65)), "C": (36, (55, 60, 64)), "F": (41, (57, 60, 65)), "G": (43, (55, 59, 62)), "Am": (45, (57, 60, 64)), "Gm": (43, (55, 58, 62)), "Bb": (46, (58, 62, 65)),
           "D": (38, (57, 62, 66)), "Eb": (39, (55, 58, 63)), "Cm": (36, (55, 60, 63))}


class Satz:
    """Eine Partitur, deren Schlag eine Achtel ist."""

    def __init__(self, achtel: float, seed: int):
        self.sc = Score(achtel, seed)
        self.ch = 0
        self.t = 0.0

    def spur(self, name: str, programm: int, pan: int, drums: bool = False) -> None:
        ch = self.ch if self.ch < 9 else self.ch + 1
        self.ch += 1
        self.sc.track(name, 9 if drums else ch, programm, bank=128 if drums else 0, drums=drums, pan=pan)

    def spiel(self, spur: str, melodie, vel: int, oktave: int = 0, kurz: float = 0.92, triller: bool = False) -> None:
        for i, (t, d, p) in enumerate(melodie):
            betont = 7 if t % 3 < 0.01 else 0
            at = self.t + t
            if triller and d >= 2 and i % 3 == 0:                                 # ein kurzer Vorschlag von oben, wie es Spielleute tun
                self.sc.note(spur, at, 0.28, p + 12 * oktave + 2, vel - 6)
                at, d = at + 0.28, d - 0.28
            self.sc.note(spur, at, d * kurz, p + 12 * oktave, vel + betont)

    def schlag(self, spur: str, akkord: str, t: float, d: float, vel: int, auf: bool = False) -> None:
        toene = AKKORDE[akkord][1]
        for i, p in enumerate(reversed(toene) if auf else toene):
            self.sc.note(spur, self.t + t + i * 0.07, d, p, vel - i * 3)


# =====================================================================================
# Der Reigen
# =====================================================================================

def fest_tanz() -> tuple[Satz, dict]:
    st = Satz(312.0, 4101)
    st.spur("floete", FLOETE, 54)
    st.spur("fidel", FIDEL, 84)
    st.spur("schalmei", SCHALMEI, 42)
    st.spur("bordun", SACKPFEIFE, 64)
    st.spur("laute", LAUTE, 92)
    st.spur("gambe", GAMBE, 60)
    st.spur("trommel", TROMMEL, 64)
    st.spur("schlag", 0, 64, drums=True)
    teile = {
        "A": ("D2 E F2 G | A2 A A G F | G2 A G F E | F2 E D2 C | D2 E F2 G | A2 A A2 c | B A G F G E | D3 D2 z", "Dm Dm C Dm,C Dm F G,C Dm"),
        "B": ("d2 A A2 B | c2 B A2 G | F2 G A G F | E3 E2 C | d2 A A2 B | c B A G2 A | F G E F E C | D3 D2 z", "Dm Am F C Dm C,G Dm,C Dm"),
        "C": ("A2 A G F E | F2 F E D C | D2 E F G A | G3 E3 | A2 A G F E | F2 F E D C | D E F E D C | D3 D2 z", "F,C Dm,C Dm,F C F,C Dm,C Dm,C Dm"),
        "D": ("f2 e d2 c | d c B A3 | c2 B A2 G | A G F E3 | f2 e d2 c | d c B A2 F | G F E F E C | D3 D2 z", "F,Dm G,Am C,G F,C F,Dm G,F C,F Dm"),
    }
    melodie = {k: noten(v[0], 6) for k, v in teile.items()}

    def runde(teil: str, wer: dict[str, tuple[int, int]], kraft: int, klatschen: bool = False, laute: bool = True) -> None:
        for spur, (oktave, vel) in wer.items():
            st.spiel(spur, melodie[teil], vel, oktave, triller=spur != "schalmei")
        for i, paar in enumerate(teile[teil][1].split()):
            h = paar.split(",")
            for k in range(2):
                ak = h[k] if len(h) > 1 else h[0]
                t = i * 6 + k * 3
                if laute:
                    st.schlag("laute", ak, t, 1.6, 74 + kraft)
                    st.schlag("laute", ak, t + 2, 0.8, 58 + kraft, auf=True)
                st.sc.note("gambe", st.t + t, 2.6, AKKORDE[ak][0] + (12 if AKKORDE[ak][0] < 40 else 0), 74 + kraft)
        takte(8, kraft, klatschen)
        st.t += 48

    def takte(n: int, kraft: int, klatschen: bool) -> None:
        for i in range(n):
            b = st.t + i * 6
            for t, p, v in ((0, 45, 92), (2, 52, 60), (3, 48, 80), (5, 52, 58)) if i % 4 != 3 else ((0, 45, 92), (1, 52, 54), (2, 52, 62), (3, 48, 82), (4, 52, 60), (5, 52, 66)):
                st.sc.note("trommel", b + t, 0.9, p, v + kraft)
            if kraft >= 0:
                for t, v in ((0, 62), (2, 44), (3, 58), (5, 44)):
                    st.sc.note("schlag", b + t, 0.5, SCHELLEN, v + kraft)
            if klatschen:
                st.sc.note("schlag", b + 3, 0.5, KLATSCHEN, 78)

    def bordun(takte_: int, vel: int = 60) -> None:
        for i in range(0, takte_, 4):
            for p in (50, 57):
                st.sc.note("bordun", st.t + i * 6, 24.5, p, vel)

    # erst die Trommel und der Dudelsack, dann kommen sie einer nach dem anderen dazu
    bordun(4)
    takte(4, -8, False)
    st.t += 24
    bordun(8, 52)
    runde("A", {"floete": (1, 82)}, -6)
    runde("A", {"floete": (1, 86)}, -2)
    runde("B", {"floete": (0, 88), "fidel": (0, 74)}, 0)
    runde("B", {"floete": (1, 84), "fidel": (0, 82)}, 2, klatschen=True)
    bordun(16, 56)
    runde("C", {"schalmei": (0, 84), "fidel": (0, 70)}, 2, klatschen=True)
    runde("C", {"schalmei": (0, 88), "floete": (1, 80), "fidel": (0, 76)}, 4, klatschen=True)
    runde("D", {"fidel": (0, 92), "floete": (0, 70)}, 0)
    runde("D", {"fidel": (0, 90), "floete": (0, 84), "schalmei": (-1, 72)}, 4, klatschen=True)
    bordun(16, 60)
    runde("A", {"floete": (1, 90), "fidel": (0, 84), "schalmei": (0, 82)}, 6, klatschen=True)
    runde("B", {"floete": (0, 92), "fidel": (0, 86), "schalmei": (-1, 80)}, 8, klatschen=True)
    # Schluss: alle auf einen Ton
    st.schlag("laute", "Dm", 0, 5, 96)
    for spur, p in (("floete", 74), ("fidel", 62), ("schalmei", 69), ("gambe", 50)):
        st.sc.note(spur, st.t, 4.5, p, 92)
    st.sc.note("trommel", st.t, 2, 45, 112)
    st.sc.note("schlag", st.t, 1, SCHELLEN, 100)
    st.sc.length_beats = max(st.sc.length_beats, st.t + 6)
    return st, dict(floete=-9.5, fidel=-12.0, schalmei=-14.0, bordun=-21.0, laute=-14.0, gambe=-15.5, trommel=-10.5, schlag=-18.0)


# =====================================================================================
# Der Hofball
# =====================================================================================

def hofball() -> tuple[Satz, dict]:
    st = Satz(168.0, 4202)                                                        # Achtel im Schreittanz; der Springtanz nimmt kürzere Werte
    st.spur("floete", FLOETE, 50)
    st.spur("floete2", FLOETE, 78)
    st.spur("fidel", FIDEL, 88)
    st.spur("gambe", GAMBE, 60)
    st.spur("laute", LAUTE, 38)
    st.spur("trommel", TROMMEL, 64)
    st.spur("schlag", 0, 64, drums=True)
    b = {"B": -1}
    a = noten("G4 G2 A2 | B4 A2 G2 | A3 B c2 A2 | B6 z2 | d4 c2 B2 | A2 G2 F2 G2 | A3 G ^F E ^F2 | G6 z2", 8, b)
    a2 = noten("D4 D2 F2 | G4 F2 D2 | F3 G A2 F2 | F6 z2 | B4 A2 G2 | F2 E2 D2 E2 | ^F3 E D C D2 | D6 z2", 8, b)
    c = noten("B4 B2 c2 | d4 d4 | e2 d2 c2 B2 | c6 z2 | B3 c d2 B2 | A2 G2 A2 B2 | G3 A ^F4 | G6 z2", 8, b)
    c2 = noten("G4 G2 A2 | B4 B4 | c2 B2 A2 G2 | A6 z2 | G3 A B2 G2 | F2 E2 F2 G2 | _E3 _E D4 | D6 z2", 8, b)
    ak_a = "Gm Gm F Bb Bb F,Gm D Gm".split()
    ak_c = "Gm Gm,Bb C,Gm F Gm,Bb F Cm,D Gm".split()

    def schreit(oben, unten, akk, wer, kraft: int) -> None:
        st.spiel(wer[0], oben, 84 + kraft, 1 if wer[0] == "floete" else 0, kurz=0.95, triller=True)
        if len(wer) > 1:
            st.spiel(wer[1], unten, 72 + kraft, 1 if wer[1].startswith("floete") else 0, kurz=0.95)
        for i, paar in enumerate(akk):
            h = paar.split(",")
            for k in range(2):
                name = h[k] if len(h) > 1 else h[0]
                bass, toene = AKKORDE[name]
                t = i * 8 + k * 4
                for m, p in enumerate((toene[0], toene[1], toene[2], toene[1])):
                    st.sc.note("laute", st.t + t + m, 2.2, p, 70 + kraft - (m % 2) * 6)
                st.sc.note("gambe", st.t + t, 3.8, bass + (12 if bass < 41 else 0), 72 + kraft)
            for t, v in ((0, 78), (4, 56), (6, 52)):
                st.sc.note("trommel", st.t + i * 8 + t, 1.5, 45 if t == 0 else 52, v + kraft)
            st.sc.note("schlag", st.t + i * 8, 1, SCHELLEN, 40 + kraft)
        st.t += 64

    schreit(a, a2, ak_a, ["floete"], -8)
    schreit(a, a2, ak_a, ["floete", "floete2"], -2)
    schreit(c, c2, ak_c, ["floete", "floete2"], 0)
    schreit(c, c2, ak_c, ["fidel", "floete2"], 4)
    # der Springtanz: dieselben Töne im Dreiertakt, drei Achtel hier sind so lang wie zwei vorher
    s = noten("G2 G A2 z | B2 A G2 z | A B c B A2 | B3 B2 z | d2 c B2 z | A G F G2 z | A G ^F E ^F2 | G3 G2 z", 6, b)
    s2 = noten("B2 B c2 z | d2 d d2 z | e d c B c2 | c3 c2 z | B c d B2 z | A G A B2 z | G A G ^F2 z | G3 G2 z", 6, b)
    faktor = 0.62

    def spring(mel, akk, wer, kraft: int) -> None:
        for spur, okt in wer:
            for t, d, p in mel:
                st.sc.note(spur, st.t + t * faktor, d * faktor * 0.82, p + 12 * okt, 86 + kraft + (6 if t % 3 < 0.01 else 0))
        for i, paar in enumerate(akk):
            h = paar.split(",")
            for k in range(2):
                name = h[k] if len(h) > 1 else h[0]
                bass, toene = AKKORDE[name]
                t = st.t + (i * 6 + k * 3) * faktor
                for m, p in enumerate(toene):
                    st.sc.note("laute", t + m * 0.05, 1.1, p, 78 + kraft - m * 3)
                    st.sc.note("laute", t + 2 * faktor + m * 0.04, 0.5, p, 60 + kraft - m * 3)
                st.sc.note("gambe", t, 1.5, bass + (12 if bass < 41 else 0), 80 + kraft)
                st.sc.note("trommel", t, 0.8, 45 if k == 0 else 48, 88 + kraft)
                st.sc.note("trommel", t + 2 * faktor, 0.5, 52, 62 + kraft)
                for m in (0, 2):
                    st.sc.note("schlag", t + m * faktor, 0.4, SCHELLEN, 56 + kraft - m * 6)
        st.t += 48 * faktor

    spring(s, ak_a, [("floete", 1)], -4)
    spring(s2, ak_c, [("floete", 1), ("floete2", 0)], 0)
    spring(s, ak_a, [("fidel", 0), ("floete", 1)], 2)
    spring(s2, ak_c, [("fidel", 0), ("floete", 1), ("floete2", 0)], 6)
    for spur, p in (("floete", 79), ("floete2", 74), ("fidel", 67), ("gambe", 55)):
        st.sc.note(spur, st.t, 4.0, p, 88)
    st.schlag("laute", "Gm", 0, 4, 90)
    st.sc.note("trommel", st.t, 2, 45, 104)
    st.sc.length_beats = max(st.sc.length_beats, st.t + 5)
    return st, dict(floete=-9.0, floete2=-12.5, fidel=-12.0, gambe=-13.5, laute=-12.0, trommel=-13.0, schlag=-22.0)


# =====================================================================================
# Der Jahrmarkt
# =====================================================================================

def jahrmarkt() -> tuple[Satz, dict]:
    """Ein Leiermann und eine Flöte: D-mixolydisch im schnellen Zweier, der Bordun brummt von Anfang bis Ende, und die Schnarre schlägt den Takt dazu."""
    st = Satz(236.0, 7331)
    st.spur("leier", FIDEL, 70)
    st.spur("leier2", SCHALMEI, 74)
    st.spur("bordun", SACKPFEIFE, 66)
    st.spur("schnarre", FIDEL, 62)
    st.spur("floete", FLOETE, 46)
    st.spur("laute", LAUTE, 88)
    st.spur("trommel", TROMMEL, 64)
    fis = {"F": 1}
    teile = {
        "A": ("D F A2 | B A F2 | G F E C | D E F2 | D F A2 | B c d2 | c A G E | D3 z", "D G C D D G C D"),
        "B": ("d2 c A | B c d2 | c A G F | E3 z | d2 c A | B c d2 | c B A G | F2 D2", "D G C Am D G C D"),
        "C": ("A2 A F | G2 G E | F2 F D | E2 C2 | A2 A F | G2 G E | F D E C | D3 z", "D G D C D G D D"),
    }
    zweite = {
        "A": "F A d2 | d c A2 | B A G E | F G A2 | F A d2 | d e f2 | e c B G | F3 z",
        "B": "f2 e c | d e f2 | e c B A | G3 z | f2 e c | d e f2 | e d c B | A2 F2",
        "C": "c2 c A | B2 B G | A2 A F | G2 E2 | c2 c A | B2 B G | A F G E | F3 z",
    }

    def runde(teil: str, floete: int, kraft: int, hoch: int = 0) -> None:
        for t, d, p in noten(teile[teil][0], 4, fis):
            v = 84 + kraft + (8 if t % 4 < 0.01 else 3 if t % 2 < 0.01 else 0)
            st.sc.note("leier", st.t + t, d * 1.02, p + 12 * hoch, v)
            st.sc.note("leier2", st.t + t, d * 0.98, p + 12 * hoch - 12, v - 22)
        if floete:
            for i, (t, d, p) in enumerate(noten(zweite[teil] if floete == 2 else teile[teil][0], 4, fis)):
                at = st.t + t
                if d >= 2 and i % 3 == 0:                                                     # ein Triller, wie es Flötenspieler auf dem Markt tun
                    for k in range(3):
                        st.sc.note("floete", at + k * 0.22, 0.2, p + 12 + (2 if k % 2 == 0 else 0), 78 + kraft)
                    at, d = at + 0.66, d - 0.66
                st.sc.note("floete", at, d * 0.86, p + 12, 82 + kraft)
        for i, ak in enumerate(teile[teil][1].split()):
            b = st.t + i * 4
            st.schlag("laute", ak, i * 4, 1.4, 70 + kraft)
            st.schlag("laute", ak, i * 4 + 2, 1.0, 60 + kraft, auf=True)
            # die Schnarre: eins, und-zwei-und
            for t, v in ((0, 74), (1.5, 50), (2, 66), (3, 52), (3.5, 46)):
                st.sc.note("schnarre", b + t, 0.16, 50, v + kraft)
            for t, p, v in ((0, 45, 82), (2, 50, 66), (3, 52, 50)) if i % 4 != 3 else ((0, 45, 82), (1, 52, 52), (2, 50, 68), (2.5, 52, 48), (3, 52, 60)):
                st.sc.note("trommel", b + t, 0.8, p, v + kraft)
        st.t += 32

    lang = 4 + 32 * 9 + 6
    for p, v in ((38, 50), (50, 66), (57, 56)):                                              # der Bordun, in langen Zügen wie das Rad sich dreht
        for k in range(0, lang, 16):
            st.sc.note("bordun", k, min(16.6, lang - k), p, v + (4 if k // 16 % 2 else 0))
    for t, v in ((0, 60), (1.5, 48), (2, 62), (3, 50), (3.5, 52)):
        st.sc.note("schnarre", t, 0.16, 50, v)
    st.t = 4
    runde("A", 0, -6)
    runde("A", 1, -2)
    runde("B", 0, 0)
    runde("B", 1, 2)
    runde("C", 2, 0)
    runde("C", 2, 4)
    runde("A", 2, 4)
    runde("B", 2, 6)
    runde("A", 1, 8)
    st.schlag("laute", "D", 0, 4, 90)
    for spur, p, v in (("leier", 62, 92), ("leier2", 50, 72), ("floete", 86, 84)):
        st.sc.note(spur, st.t, 3.6, p, v)
    st.sc.note("trommel", st.t, 2, 45, 96)
    st.sc.length_beats = max(st.sc.length_beats, st.t + 6)
    return st, dict(leier=-10.5, leier2=-17.0, bordun=-20.0, schnarre=-21.0, floete=-12.0, laute=-15.5, trommel=-14.5)


#: einkanalig (im Spiel kommt die Musik von dort, wo die Spielleute stehen)
STUECKE = {"dance": ("Der Reigen", fest_tanz, 1.1, -18.0), "ball": ("Der Ball", hofball, 2.3, -19.0), "market": ("Der Jahrmarkt", jahrmarkt, 0.8, -18.5)}
OUT = wm.OUT.parent / "fair"


def render(key: str, sf2: Path, out_dir: Path, quality: float, wav: Path | None) -> None:
    titel, bau, rt60, ziel = STUECKE[key]
    st, pegel = bau()
    stems = render_stems(st.sc, sf2, SR, tail_seconds=3.0)
    ir = dsp.impulse_response(SR, rt60, predelay=0.012, stereo=True)
    mix = None
    for name, x in stems.items():
        laut = np.sqrt(np.mean(x[np.abs(x).max(axis=1) > 1e-4] ** 2) + 1e-12)
        y = x * (dsp.undb(pegel[name]) / laut)
        bands = [("highpass", 90.0 if name not in ("gambe", "trommel") else 45.0, 0.7, 0.0)]
        y = dsp.eq(y, SR, bands)
        y = dsp.reverb(y, ir, 0.12 if name in ("trommel", "schlag") else 0.20, keep_length=True)
        mix = y if mix is None else mix + y[:len(mix)]
    mix = dsp.compressor(mix, SR, threshold_db=-16.0, ratio=1.8)
    mix = np.repeat(mix.mean(axis=1, keepdims=True), 2, axis=1)
    master = dsp.normalize(dsp.fade(mix, SR, 0.02, 1.6), SR, ziel)
    out_dir.mkdir(parents=True, exist_ok=True)
    dsp.write_ogg(master[:, :1], SR, out_dir / f"{key}.ogg", quality=quality)
    if wav is not None:
        wav.mkdir(parents=True, exist_ok=True)
        dsp.write_wav(master, SR, wav / f"{key}.wav")
    print(f"  {key} „{titel}“: {len(master) / SR:.1f} s, {dsp.lufs(master, SR):.1f} LUFS, {(out_dir / (key + '.ogg')).stat().st_size // 1024} kB")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sf2", type=Path, required=True)
    ap.add_argument("--only", nargs="*")
    ap.add_argument("--out", type=Path, default=OUT)
    ap.add_argument("--wav", type=Path)
    ap.add_argument("--keine-json", action="store_true")
    ap.add_argument("--quality", type=float, default=4.0)
    args = ap.parse_args()
    for key in STUECKE:
        if not args.only or key in args.only:
            render(key, args.sf2, args.out, args.quality, args.wav)
    if not args.keine_json:
        data = json.loads(wm.SOUNDS_JSON.read_text(encoding="utf-8"))
        for key in STUECKE:
            data[f"fair.{key}"] = {"sounds": [{"name": f"kingdomsatwar:fair/{key}", "stream": True}], "subtitle": f"subtitles.kingdomsatwar.fair.{key}"}
        wm.SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
