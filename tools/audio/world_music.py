#!/usr/bin/env python3
"""
Die Musik der Welten (seit 4.0.10) – neun Stücke, im Code komponiert (Partitur wie music.py) und mit dem Soundfont FluidR3_GM
gespielt. Jede Welt bekommt ihr eigenes Stück; im Spiel laufen sie im Wechsel mit der Musik von Minecraft (client/music/WorldMusic):

* ``music/overworld_day`` – „Über den Feldern“: die Oberwelt am Tag. D-Dur, 72 BPM: Klavier in gebrochenen Akkorden, die Flöte
  singt das Thema, im Mittelteil antwortet ein Cello, zur Wiederkehr tragen es die Streicher.
* ``music/overworld_night`` – „Sternenwacht“: die Oberwelt bei Nacht. a-Moll, 60 BPM: ein einsames Klavier, ein warmer Teppich,
  im Mittelteil Geigen mit einer Celesta darüber.
* ``music/nether`` – „Asche und Glut“: e-phrygisch, 70 BPM: tiefe Streicher pochen, Taiko wie ein Herzschlag, das Englischhorn
  klagt, im Mittelteil Hörner und Posaunen über dem Chor (andalusische Kadenz).
* ``music/end`` – „Am Ende der Welt“: h-Moll, 56 BPM: Chor und gestrichenes Glas, eine langsame Geige, Harfe und Celesta,
  ferne Röhrenglocken.
* ``music/shadow_world`` – „Das Land ohne Sonne“: d-Moll mit phrygischem Es, 58 BPM: tiefer Bordun, ein Cello, eine Spieluhr wie
  aus einem verlassenen Haus, geisterhafte Stimmen, eine Kirchenglocke.
* ``music/void`` – „Zwischen den Sternen“: C-lydisch, 52 BPM: schwebende Flächen, Vibraphon und Klavier, Celesta-Funken,
  ein Chor ohne Worte.
* ``music/fae_realm`` – „Der Glimmerwald“: G-lydisch im Dreivierteltakt, 84 BPM: Harfe, Flöte, Pizzicato-Walzer, Glockenspiel.
* ``music/urmeer`` – „Die Tiefe des Urmeers“: d-dorisch, 62 BPM: Harfe in Wellen (Triolen), ein fernes Horn, Streicher und Chor.
* ``music/abyss`` – „Das Herz des Abgrunds“: c-Moll, 60 BPM: Orgel, ein Posaunenchoral, Tuba und Kontrabass, Taiko als
  pochendes Herz, eine Glocke in der Tiefe.

Die Partitur schreibt sich in Akkordfolgen („D | G | Bm | A“) und Melodien („A4:1 D5:1 F#5:1.5 E5:.5 | …“, Note:Dauer in
Schlägen, r = Pause, _ = die vorige Note klingt weiter). Vor dem Spielen prüft das Werkzeug jeden Takt auf seine Länge, jede
lange Melodienote darauf, ob sie in ihren Akkord passt, und alle Stimmen auf harte Reibungen (kleine Sekunde, kleine None).

Aufruf (aus dem Projektordner):
    python3 tools/audio/world_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only overworld_day nether …]
        [--out ORDNER] [--pruefen] [--keine-json]
"""
from __future__ import annotations

import argparse
import json
import math
import random
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402
import music  # noqa: E402
from music import Score, n  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/sounds/music"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
SR = 44100

# =====================================================================================
# Akkorde
# =====================================================================================

PC = music.NOTE
QUAL = {
    "": (0, 4, 7), "m": (0, 3, 7), "7": (0, 4, 7, 10), "maj7": (0, 4, 7, 11), "m7": (0, 3, 7, 10), "sus2": (0, 2, 7),
    "sus4": (0, 5, 7), "add9": (0, 4, 7, 2), "madd9": (0, 3, 7, 2), "m9": (0, 3, 7, 10, 2), "maj9": (0, 4, 7, 11, 2),
    "6": (0, 4, 7, 9), "m6": (0, 3, 7, 9), "dim": (0, 3, 6), "5": (0, 7),
}


def chord(name: str) -> tuple[int, int, list[int]]:
    """'Em7' -> (Grundton, Basston, Tonklassen; die ersten drei sind der Dreiklang), 'D/C' -> Basston C."""
    bass = None
    if "/" in name:
        name, b = name.split("/")
        bass = PC[b]
    root = name[:2] if len(name) > 1 and name[1] in "#b" else name[:1]
    r = PC[root]
    pcs = [(r + i) % 12 for i in QUAL[name[len(root):]]]
    return r, (r if bass is None else bass), pcs


def ab(pc: int, low: int) -> int:
    """Der tiefste Ton der Tonklasse pc ab low."""
    p = low
    while p % 12 != pc:
        p += 1
    return p


def voicing(pcs: list[int], prev: list[int] | None, low: int, high: int, k: int) -> list[int]:
    """Enge Lage mit k Stimmen in [low, high], möglichst kleine Schritte zum vorigen Akkord (wie music.voice_chord)."""
    cands = []
    for start in range(low, high + 1):
        if start % 12 not in pcs:
            continue
        i = pcs.index(start % 12)
        notes = [start]
        while len(notes) < k:
            i = (i + 1) % len(pcs)
            p = notes[-1] + 1
            while p % 12 != pcs[i]:
                p += 1
            notes.append(p)
        # keine kleine Sekunde oder None innerhalb der Lage (etwa Septime direkt unter dem Grundton)
        if notes[-1] <= high and not any(abs(x - y) in (1, 13) for i, x in enumerate(notes) for y in notes[i + 1:]):
            cands.append(notes)
    if not cands:
        return [ab(pcs[0], low)]
    if prev is None:
        mid = (low + high) / 2
        return min(cands, key=lambda c: abs(sum(c) / len(c) - mid))
    return min(cands, key=lambda c: sum(abs(a - b) for a, b in zip(c, sorted(prev))) + 0.01 * abs(len(c) - len(prev)))


def pool(name: str, bass_low: int, top: int, farbe_ab: int = 60) -> list[int]:
    """Töne für gebrochene Akkorde: der Basston, dann die Akkordtöne ab einer Quinte darüber bis top (Zusatztöne wie die
    Septime erst ab farbe_ab, damit unten nichts reibt)."""
    _, b, pcs = chord(name)
    bass = ab(b, bass_low)
    triad = pcs[:3]
    return [bass] + [p for p in range(bass + 7, top + 1) if p % 12 in triad or (p % 12 in pcs and p >= farbe_ab)]


# =====================================================================================
# Partitur
# =====================================================================================

# Anschlag je GM-Programm (Faktor): Klavier, Soloinstrumente, Harfe, Stabspiele und Schlagwerk kräftiger
ANSCHLAG = {
    0: 1.45, 8: 1.3, 9: 1.2, 10: 1.35, 11: 1.2, 14: 1.3, 42: 1.3, 43: 1.2, 45: 1.3, 46: 1.35, 47: 1.25, 57: 1.25, 58: 1.2,
    60: 1.25, 68: 1.25, 69: 1.25, 73: 1.25, 116: 1.25,
}


@dataclass
class Ton:
    spur: str
    beat: float
    dur: float
    pitch: int
    lang: bool = False     # in der Melodie eine lange (tragende) Note


class Stueck:
    """Eine Partitur mit Takten, Akkordraster und den Hilfen zum Setzen."""

    def __init__(self, key: str, titel: str, bpm: float, meter: int, seed: int):
        self.key, self.titel, self.meter = key, titel, meter
        self.sc = Score(bpm, seed)
        self.rng = random.Random(seed * 7 + 1)
        self.bar = 0
        self.grid: list[tuple[float, float, str]] = []
        self.toene: list[Ton] = []
        self.melodie_spuren: set[str] = set()
        self.schlag_spuren: set[str] = set()
        self._ch = 0
        self._offen: dict[tuple[str, int], int] = {}      # (Spur, Ton) -> Index des noch offenen Note-off
        self._lage: dict[str, list[int]] = {}             # Spur -> zuletzt gesetzte Akkordlage
        self._anschlag: dict[str, float] = {}

    # ------------------------------------------------------------------ Spuren und Töne
    def spur(self, name: str, program: int, bank: int = 0, pan: int = 64, melodie: bool = False, schlag: bool = False,
             anschlag: float | None = None, drums: bool = False) -> None:
        """anschlag: Faktor auf die Anschlagstärke. Die Lautstärke jeder Spur gleicht die Mischung ohnehin an; ein kräftigerer
        Anschlag wählt aber die helleren, lebendigeren Proben des Soundfonts (ein leise angeschlagenes Klavier klingt dort
        dumpf wie ein E-Piano). Solostimmen, Klavier, Harfe und Schlagwerk bekommen mehr, Flächen nur wenig.
        drums: ein Schlagzeug (Kanal 10, etwa das Orchester-Set: Bank 128, Programm 48)."""
        ch = self._ch if self._ch < 9 else self._ch + 1
        self._ch += 1
        if drums:
            schlag = True
        self.sc.track(name, 9 if drums else ch, program, bank=bank, drums=drums, pan=pan, volume=100)
        if anschlag is None:
            anschlag = ANSCHLAG.get(program, 1.1) if bank == 0 else 1.25
        self._anschlag[name] = anschlag
        if melodie:
            self.melodie_spuren.add(name)
        if schlag:
            self.schlag_spuren.add(name)

    def ton(self, spur: str, beat: float, dur: float, pitch: int, vel: int, human: bool = True, lang: bool = False) -> None:
        vel = int(min(118, vel * self._anschlag.get(spur, 1.0)))
        events = self.sc.tracks[spur].events
        key = (spur, pitch)
        if key in self._offen:                       # derselbe Ton klingt noch: vorher enden lassen, sonst schneidet sein
            i = self._offen[key]                     # Note-off den neuen Anschlag ab
            off = events[i]
            if off[0] > beat - 0.02:
                events[i] = (max(beat - 0.04, 0.0), 0, pitch, 0)
        self.sc.note(spur, beat, dur, pitch, vel, human)
        self._offen[key] = len(events) - 1
        self.toene.append(Ton(spur, beat, dur, pitch, lang))

    def halten(self, spur: str, pitch: int, von: float, bis: float) -> bool:
        """Verlängert einen Ton, der bis zum Schlag von klingt, bis zum Schlag bis (für gebundene Flächen)."""
        key = (spur, pitch)
        if key not in self._offen:
            return False
        events = self.sc.tracks[spur].events
        i = self._offen[key]
        off = events[i]
        if off[0] < von - 0.1:                      # der Ton ist schon verklungen: nicht über eine Lücke binden
            return False
        events[i] = (bis - 0.02, 0, pitch, 0)
        for t in reversed(self.toene):
            if t.spur == spur and t.pitch == pitch:
                t.dur = bis - t.beat
                break
        self.sc.length_beats = max(self.sc.length_beats, bis)
        return off[0] > 0

    @property
    def beat(self) -> float:
        return float(self.bar * self.meter)

    def weiter(self, bars: int) -> None:
        self.bar += bars

    # ------------------------------------------------------------------ Akkorde und Melodien
    def akkorde(self, prog: str) -> list[tuple[float, float, str]]:
        """'D | G | Em7 A | D' ab dem aktuellen Takt; je Takt ein oder mehrere Akkorde (gleich lang oder 'Em7:3 A:1')."""
        out = []
        for i, bar in enumerate(t.strip() for t in prog.split("|")):
            b0 = (self.bar + i) * self.meter
            toks = bar.split()
            durs = [float(t.split(":")[1]) if ":" in t else None for t in toks]
            names = [t.split(":")[0] for t in toks]
            frei = [d for d in durs if d is None]
            rest = self.meter - sum(d for d in durs if d is not None)
            je = rest / len(frei) if frei else 0.0
            b = float(b0)
            for nm, d in zip(names, durs):
                chord(nm)
                d = je if d is None else d
                out.append((b, d, nm))
                self.grid.append((b, b + d, nm))
                b += d
            if abs(b - (b0 + self.meter)) > 1e-6:
                raise ValueError(f"{self.key}: Takt {self.bar + i + 1} der Akkordfolge hat {b - b0} statt {self.meter} Schläge")
        return out

    def melodie(self, spur: str, b0: float, text: str, vel: int, transpose: int = 0, legato: float = 0.97,
                accent: int = 6, lang_ab: float = 1.5) -> None:
        noten: list[list] = []
        b = b0
        for i, bar in enumerate(t.strip() for t in text.split("|")):
            start = b
            for tok in bar.split():
                p, d = tok.split(":")
                d = float(d)
                if p == "r":
                    noten.append([b, d, None])
                elif p == "_":
                    noten[-1][1] += d
                else:
                    noten.append([b, d, n(p) + transpose])
                b += d
            if abs(b - start - self.meter) > 1e-6:
                raise ValueError(f"{self.key}/{spur}: Takt {i + 1} der Melodie hat {b - start} statt {self.meter} Schläge")
        for beat, dur, p in noten:
            if p is None:
                continue
            v = vel + (accent if abs((beat - b0) % self.meter) < 1e-6 else 0) + (3 if dur >= 2 else 0)
            self.ton(spur, beat, dur * legato, p, v, lang=dur >= lang_ab)

    # ------------------------------------------------------------------ Begleitung
    def flaeche(self, spur: str, ak: list[tuple[float, float, str]], low: int, high: int, k: int, vel: int,
                bind: bool = True, nur_dreiklang: bool = False, auswahl: tuple[int, ...] | None = None) -> None:
        """Gehaltene Akkorde; gemeinsame Töne zweier Akkorde klingen gebunden weiter. auswahl wählt die Akkordstufen
        (0 Grundton, 1 Terz, 2 Quinte, 3 … Zusatztöne), etwa (1, 2) für Glas über einem Akkord mit großer Septime."""
        prev = self._lage.get(spur)
        for b, d, nm in ak:
            _, _, pcs = chord(nm)
            if auswahl is not None:
                pcs = [pcs[i] for i in auswahl if i < len(pcs)]
            elif nur_dreiklang:
                pcs = pcs[:3]
            lage = voicing(pcs, prev, low, high, k)
            for p in lage:
                if bind and prev is not None and p in prev and self.halten(spur, p, b, b + d):
                    continue
                self.ton(spur, b, d, p, vel, human=False)
            prev = lage
        self._lage[spur] = prev

    def bass(self, spur: str, ak: list[tuple[float, float, str]], low: int, vel: int, quinte: bool = False,
             bind: bool = True) -> None:
        last = None
        for b, d, nm in ak:
            _, bpc, _ = chord(nm)
            p = ab(bpc, low)
            gebunden = bind and last == p and self.halten(spur, p, b, b + d)
            if not gebunden:
                self.ton(spur, b, d, p, vel, human=False)
            if quinte:
                r, _, _ = chord(nm)
                q = ab((r + 7) % 12, p + 1)
                if not (gebunden and self.halten(spur, q, b, b + d)):
                    self.ton(spur, b, d, q, vel - 6, human=False)
            last = p

    def gebrochen(self, spur: str, ak: list[tuple[float, float, str]], pattern: list[int], step: float, vel: int, ring: float,
                  bass_low: int, top: int, accent: int = 8, farbe_ab: int = 60, dyn: tuple[float, float] = (1.0, 1.0)) -> None:
        """Gebrochene Akkorde: pattern zeigt in die Tonfolge von pool()."""
        total = sum(d for _, d, _ in ak) or 1.0
        t0 = ak[0][0] if ak else 0.0
        for b, d, nm in ak:
            pl = pool(nm, bass_low, top, farbe_ab)
            k = 0
            t = 0.0
            while t < d - 1e-6:
                idx = pattern[k % len(pattern)]
                x = (b + t - t0) / total
                g = dyn[0] + (dyn[1] - dyn[0]) * x
                v = int((vel + (accent if k % len(pattern) == 0 else 0)) * g)
                # wie ein Pedalwechsel: nichts klingt über den nächsten Akkord hinaus
                self.ton(spur, b + t, min(ring, d - t + 0.12), pl[min(idx, len(pl) - 1)], v)
                t += step
                k += 1

    def rolle(self, spur: str, b: float, name: str, low: int, high: int, vel: int, gap: float = 0.09, dur: float = 4.0,
              abwaerts: bool = False) -> None:
        """Ein gerollter Akkord (Harfe, Klavier)."""
        _, _, pcs = chord(name)
        tones = [p for p in range(low, high + 1) if p % 12 in pcs[:3]]
        if abwaerts:
            tones.reverse()
        for i, p in enumerate(tones):
            self.ton(spur, b + i * gap, dur, p, max(20, vel - i * 2))

    def funken(self, spur: str, ak: list[tuple[float, float, str]], low: int, high: int, dichte: float, vel: int,
               raster: float = 0.5, dur: float = 1.5) -> None:
        """Vereinzelte hohe Töne aus dem jeweiligen Akkord (Celesta, Glockenspiel)."""
        for b, d, nm in ak:
            _, _, pcs = chord(nm)
            tones = [p for p in range(low, high + 1) if p % 12 in pcs]
            t = 0.0
            while t < d - 1e-6:
                if self.rng.random() < dichte:
                    self.ton(spur, b + t, min(dur, d - t + 0.12), self.rng.choice(tones), vel + self.rng.randint(-8, 4))
                t += raster

    def wirbel(self, spur: str, b: float, beats: float, pitch: int, v0: int, v1: int, rate: int = 8) -> None:
        steps = int(beats * rate)
        for i in range(steps):
            x = i / max(1, steps - 1)
            self.ton(spur, b + i / rate, 0.2, pitch, int(v0 + (v1 - v0) * x ** 1.4), human=False)

    def atem(self, spur: str, b0: float, bars: int, lo: float = 88, hi: float = 110, phrase: int = 2) -> None:
        """Ausdruck (CC11) wie ein Atem: in jeder Phrase anschwellen und zurücknehmen."""
        L = phrase * self.meter
        for i in range(0, bars, phrase):
            s = b0 + i * self.meter
            self.sc.ramp(spur, s, s + L * 0.55, lo, hi)
            self.sc.ramp(spur, s + L * 0.55, s + L, hi, lo)

    def schwelle(self, spur: str, b0: float, b1: float, v0: float, v1: float, curve: float = 1.0) -> None:
        self.sc.ramp(spur, b0, b1, v0, v1, curve=curve)


# =====================================================================================
# Die Stücke
# =====================================================================================

def overworld_day() -> Stueck:
    st = Stueck("overworld_day", "Über den Feldern", 72.0, 4, 4101)
    st.spur("piano", 0, pan=58)
    st.spur("flute", 73, pan=70, melodie=True)
    st.spur("cello", 42, pan=82, melodie=True)
    st.spur("strings", 49, pan=52)
    st.spur("bass", 43, pan=74)
    st.spur("harp", 46, pan=34)
    a = "D | G | Bm | A | D | G | Em7 A | D"
    thema = ("A4:1 D5:1 F#5:1.5 E5:.5 | D5:1 B4:1 D5:2 | F#5:1 A5:1 F#5:1 D5:1 | E5:3 r:1 | "
             "A4:1 D5:1 F#5:1.5 E5:.5 | D5:1 G5:1 B5:1.5 A5:.5 | G5:1 F#5:1 E5:1 C#5:1 | D5:4")
    thema2 = ("A4:1 D5:1 F#5:1.5 E5:.5 | D5:1 B4:1 G5:2 | F#5:1 A5:1 B5:1 A5:1 | E5:3 r:1 | "
              "A4:1 D5:1 F#5:1.5 E5:.5 | D5:1 G5:1 B5:1.5 A5:.5 | G5:1 F#5:1 E5:1 C#5:1 | D5:4")
    arp = [0, 1, 2, 3, 4, 3, 2, 1]
    # Einleitung: das Klavier allein
    ak = st.akkorde("D | G/D | D | Asus4 A")
    st.gebrochen("piano", ak, arp, 0.5, 34, 1.6, 38, 74, dyn=(0.8, 1.0))
    st.weiter(4)
    # A: die Flöte singt das Thema
    ak = st.akkorde(a)
    st.gebrochen("piano", ak, arp, 0.5, 40, 1.6, 38, 74)
    st.melodie("flute", st.beat, thema, 66)
    st.atem("flute", st.beat, 8)
    st.weiter(8)
    # A2: Streicher und Bass kommen hinzu, das Thema steigt höher
    ak = st.akkorde(a)
    st.rolle("harp", st.beat, "D", 50, 86, 52)
    st.gebrochen("piano", ak, arp, 0.5, 40, 1.6, 38, 74)
    st.flaeche("strings", ak, 55, 74, 4, 46)
    st.schwelle("strings", st.beat, st.beat + 16, 40, 96)
    st.bass("bass", ak, 28, 46)
    st.melodie("flute", st.beat, thema2, 68)
    st.atem("flute", st.beat, 8)
    st.weiter(8)
    # B: das Cello antwortet in h-Moll
    ak = st.akkorde("Bm | G | D | A | Bm | G | Em | Asus4 A")
    st.rolle("harp", st.beat, "Bm", 47, 83, 46)
    st.gebrochen("piano", ak, arp, 0.5, 34, 1.6, 38, 74)
    st.flaeche("strings", ak, 55, 72, 3, 40)
    st.schwelle("strings", st.beat, st.beat + 4, 96, 78)
    st.bass("bass", ak, 28, 42)
    st.melodie("cello", st.beat, "D4:2 C#4:1 B3:1 | B3:2 A3:1 G3:1 | F#3:1 A3:1 D4:2 | C#4:3 r:1 | "
                                 "D4:2 E4:1 F#4:1 | G4:2 F#4:1 E4:1 | E4:1 D4:1 B3:2 | A3:2 C#4:1 E4:1", 70, legato=1.0)
    st.atem("cello", st.beat, 8, 86, 112)
    st.weiter(8)
    # A3: Flöte und Cello (eine Oktave tiefer) singen das Thema gemeinsam, die Streicher tragen
    ak = st.akkorde(a)
    st.rolle("harp", st.beat, "D", 50, 86, 56)
    st.gebrochen("piano", ak, arp, 0.5, 42, 1.6, 38, 74)
    st.flaeche("strings", ak, 55, 74, 4, 50)
    st.schwelle("strings", st.beat, st.beat + 8, 78, 104)
    st.bass("bass", ak, 28, 48)
    st.melodie("flute", st.beat, thema, 68)
    st.melodie("cello", st.beat, thema, 64, transpose=-12, legato=1.0)
    st.atem("flute", st.beat, 8, 90, 114)
    st.atem("cello", st.beat, 8, 88, 112)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("D | G/D | D | D")
    st.gebrochen("piano", ak[:2], arp, 0.5, 36, 1.8, 38, 74, dyn=(1.0, 0.75))
    st.gebrochen("piano", ak[2:], [0, 2, 3, 4], 1.0, 30, 3.0, 38, 74, dyn=(1.0, 0.7))
    st.flaeche("strings", ak, 55, 74, 4, 44)
    st.schwelle("strings", st.beat, st.beat + 16, 104, 40)
    st.bass("bass", ak, 28, 40)
    st.rolle("harp", st.beat + 8, "D", 50, 90, 50, gap=0.12, dur=8.0)
    st.weiter(4)
    return st


def overworld_night() -> Stueck:
    st = Stueck("overworld_night", "Sternenwacht", 60.0, 4, 4207)
    st.spur("piano_lh", 0, pan=54)
    st.spur("piano", 0, pan=62, melodie=True)
    st.spur("cello", 42, pan=76, melodie=True)
    st.spur("celesta", 8, pan=84)
    st.spur("pad", 89, pan=64)
    st.spur("strings", 49, pan=52)
    st.spur("bass", 43, pan=70)
    st.spur("harp", 46, pan=36)
    a = "Am | Fmaj7 | C | G | Am | Fmaj7 | Dm7 | Esus4 E"
    thema = ("E5:2 D5:1 C5:1 | C5:1 A4:1 E5:2 | G4:1 C5:1 E5:1 G5:1 | D5:3 r:1 | "
             "E5:2 D5:1 C5:1 | A4:1 C5:1 F5:1 E5:1 | F5:1 E5:1 D5:1 C5:1 | B4:4")
    langsam = [0, 1, 2, 3]
    # Einleitung
    ak = st.akkorde("Am | Fmaj7 | Am | Fmaj7")
    st.gebrochen("piano_lh", ak, langsam, 1.0, 34, 2.6, 40, 72, accent=4)
    st.flaeche("pad", ak, 57, 72, 3, 34, nur_dreiklang=True)
    st.schwelle("pad", 0, 16, 30, 100)
    st.weiter(4)
    # A: das Klavier singt
    ak = st.akkorde(a)
    st.gebrochen("piano_lh", ak, langsam, 1.0, 36, 2.6, 40, 72, accent=4)
    st.flaeche("pad", ak, 57, 72, 3, 30, nur_dreiklang=True)
    st.melodie("piano", st.beat, thema, 50, legato=1.0)
    st.weiter(8)
    # B: ein Cello singt hoch über dem Klavier
    ak = st.akkorde("F | G | Em | Am | F | G | Esus4 E | E")
    st.gebrochen("piano_lh", ak, langsam, 1.0, 32, 2.6, 40, 72, accent=4)
    st.flaeche("strings", ak, 52, 70, 3, 40, nur_dreiklang=True)
    st.schwelle("strings", st.beat, st.beat + 8, 50, 100)
    st.bass("bass", ak, 28, 44)
    st.melodie("cello", st.beat, "A4:2 G4:1 F4:1 | G4:2 D4:2 | E4:1 G4:1 B4:2 | A4:3 r:1 | "
                                 "A4:1 C5:1 B4:1 A4:1 | G4:2 B4:1 D5:1 | A4:2 G#4:2 | E4:4", 66, legato=1.0)
    st.atem("cello", st.beat, 8, 86, 112)
    st.weiter(8)
    # A': wieder das Klavier, Harfe und Streicher darunter
    ak = st.akkorde("Am | Fmaj7 | C | G | Am | Fmaj7 | Dm7 E7 | Am")
    st.gebrochen("piano_lh", ak, [0, 1, 2, 3, 2, 1, 2, 3], 0.5, 32, 2.0, 40, 72, accent=6)
    for b, d, nm in ak:
        st.rolle("harp", b, nm, 45, 69, 40, gap=0.1, dur=d)
    st.flaeche("strings", ak, 52, 70, 3, 36, nur_dreiklang=True)
    st.schwelle("strings", st.beat, st.beat + 32, 100, 70)
    st.bass("bass", ak, 28, 40)
    st.melodie("piano", st.beat, "E5:2 D5:1 C5:1 | C5:1 A4:1 E5:2 | G4:1 C5:1 E5:1 G5:1 | D5:3 r:1 | "
                                 "E5:2 D5:1 C5:1 | A4:1 C5:1 F5:1 E5:1 | F5:1 E5:1 D5:1 B4:1 | A4:4", 52, legato=1.0)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("Am | Fmaj7 | Am | Am")
    st.gebrochen("piano_lh", ak[:3], langsam, 1.0, 30, 2.8, 40, 72, accent=4, dyn=(1.0, 0.7))
    st.flaeche("pad", ak, 57, 72, 3, 32, nur_dreiklang=True)
    st.schwelle("pad", st.beat, st.beat + 16, 100, 40)
    st.melodie("celesta", st.beat, "E6:2 C6:1 A5:1 | C6:2 A5:2 | r:4 | r:4", 34)
    st.rolle("harp", st.beat + 8, "Am", 45, 81, 42, gap=0.14, dur=8.0)
    st.weiter(4)
    return st


def nether() -> Stueck:
    st = Stueck("nether", "Asche und Glut", 70.0, 4, 4313)
    st.spur("lowstr", 48, pan=60)
    st.spur("bass", 43, pan=70)
    st.spur("taiko", 116, pan=64, schlag=True)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("choir", 52, pan=64)
    st.spur("trombones", 57, pan=76)
    st.spur("ehorn", 69, pan=56, melodie=True)
    st.spur("horns", 60, pan=82, melodie=True)
    ost = [0, 0, 12, 0, 7, 0, 12, 7]

    def ostinato(ak, vel):
        for b, d, nm in ak:
            _, bpc, _ = chord(nm)
            base = ab(bpc, 38)
            for k in range(int(d * 2)):
                st.ton("lowstr", b + k * 0.5, 0.42, base + ost[k % 8], vel + (14 if k % 8 == 0 else 6 if k % 8 == 4 else 0))

    def herz(b0, bars, voll=False):
        for i in range(bars):
            b = b0 + i * 4
            st.ton("taiko", b, 1.0, n("D2"), 70, human=False)
            st.ton("taiko", b + 2, 1.0, n("D2"), 56, human=False)
            if voll:
                st.ton("taiko", b + 1, 1.0, n("D2"), 46, human=False)
                st.ton("taiko", b + 3, 1.0, n("D2"), 50, human=False)
            if i % 2 == 1:
                st.ton("taiko", b + 3.5, 0.5, n("D2"), 44, human=False)

    thema = ("E4:2 F4:1 G4:1 | A4:1.5 G4:.5 F4:2 | G4:1 F4:1 E4:1 D4:1 | E4:1 F4:1 A4:2 | "
             "C5:2 B4:1 A4:1 | B4:1.5 A4:.5 G4:2 | A4:1 G4:1 F4:1 E4:1 | G#4:2 F4:1 E4:1")
    a = "Em | F | Em | F | Am | G | F | E"
    # Einleitung: erst der Herzschlag und ein tiefer Ton, dann das Pochen der Streicher
    ak = st.akkorde("Em | Em | Em | F | Em | F")
    herz(st.beat, 6)
    st.bass("bass", ak, 28, 44)
    st.schwelle("bass", 0, 8, 50, 100)
    ostinato(ak[2:], 42)
    st.schwelle("lowstr", 8, 24, 60, 100)
    st.flaeche("choir", ak[3:], 52, 67, 3, 34)
    st.schwelle("choir", 12, 24, 40, 90)
    st.weiter(6)
    # A: das Englischhorn
    ak = st.akkorde(a)
    herz(st.beat, 8)
    ostinato(ak, 44)
    st.bass("bass", ak, 28, 44)
    st.flaeche("choir", ak, 52, 67, 3, 38)
    st.melodie("ehorn", st.beat, thema, 72)
    st.atem("ehorn", st.beat, 8, 90, 114)
    st.weiter(8)
    # B: Hörner über Posaunen und Chor, die andalusische Kadenz
    ak = st.akkorde("Am | Dm Am | F | E | Dm | E | Am | E")
    herz(st.beat, 8, voll=True)
    ostinato(ak, 48)
    st.bass("bass", ak, 28, 50)
    st.flaeche("choir", ak, 52, 69, 4, 50)
    st.schwelle("choir", st.beat, st.beat + 8, 80, 110)
    st.flaeche("trombones", ak, 43, 60, 3, 52)
    st.melodie("horns", st.beat, "A3:2 C4:1 E4:1 | D4:2 C4:1 B3:1 | A3:2 C4:1 F4:1 | E4:4 | "
                                 "D4:2 F4:1 A4:1 | G#4:3 B4:1 | A4:2 E4:1 C4:1 | B3:4", 80, legato=1.0)
    st.atem("horns", st.beat, 8, 92, 116)
    st.wirbel("timpani", st.beat + 12, 4, n("E2"), 36, 84)
    st.wirbel("timpani", st.beat + 28, 4, n("E2"), 40, 92)
    st.weiter(8)
    # A': das Thema in Englischhorn und Hörnern (eine Oktave tiefer)
    ak = st.akkorde(a)
    herz(st.beat, 8)
    ostinato(ak, 46)
    st.bass("bass", ak, 28, 46)
    st.flaeche("choir", ak, 52, 67, 3, 44)
    st.schwelle("choir", st.beat, st.beat + 32, 110, 80)
    st.melodie("ehorn", st.beat, thema, 74)
    st.melodie("horns", st.beat, thema, 64, transpose=-12, legato=1.0)
    st.atem("ehorn", st.beat, 8, 90, 114)
    st.weiter(8)
    # Ausklang: das Pochen verlischt
    ak = st.akkorde("Em | F | Em | Em")
    herz(st.beat, 3)
    ostinato(ak[:2], 40)
    st.schwelle("lowstr", st.beat, st.beat + 8, 100, 50)
    st.bass("bass", ak, 28, 44)
    st.flaeche("choir", ak, 52, 67, 3, 40)
    st.schwelle("choir", st.beat, st.beat + 16, 80, 30)
    st.wirbel("timpani", st.beat + 8, 6, n("E2"), 70, 20)
    st.weiter(4)
    return st


def end() -> Stueck:
    st = Stueck("end", "Am Ende der Welt", 56.0, 4, 4421)
    st.spur("choir", 52, pan=64)
    st.spur("glass", 92, pan=70)
    st.spur("harp", 46, pan=38)
    st.spur("violin", 40, bank=8, pan=58, melodie=True)
    st.spur("oboe", 68, pan=66, melodie=True)
    st.spur("celesta", 8, pan=86)
    st.spur("bells", 14, pan=50)
    st.spur("bass", 43, pan=72)
    st.spur("strings", 49, pan=52)
    a = "Bm | G | D | A | Bm | Em | F#sus4 | F#"
    thema = ("F#5:2 E5:1 D5:1 | B4:3 D5:1 | A4:2 F#4:1 A4:1 | E5:4 | "
             "F#5:2 G5:1 F#5:1 | E5:2 D5:1 B4:1 | B4:2 C#5:1 B4:1 | A#4:4")
    # Einleitung: Chor und Glas, eine Glocke in der Ferne
    ak = st.akkorde("Bm | Gmaj7 | Bm | Gmaj7")
    st.flaeche("choir", ak, 57, 74, 4, 40)
    st.schwelle("choir", 0, 16, 30, 100)
    st.flaeche("glass", ak, 64, 79, 2, 32, auswahl=(1, 2))
    st.gebrochen("harp", ak[2:], [0, 2, 3, 4], 1.0, 36, 3.0, 40, 79)
    st.ton("bells", 0.0, 8.0, n("B3"), 50)
    st.weiter(4)
    # A: die Geige
    ak = st.akkorde(a)
    st.flaeche("choir", ak, 57, 74, 4, 38)
    st.flaeche("glass", ak, 64, 79, 2, 28, auswahl=(1, 2))
    st.gebrochen("harp", ak, [0, 2, 3, 4], 1.0, 38, 3.0, 40, 79)
    st.bass("bass", ak, 28, 38)
    st.melodie("violin", st.beat, thema, 62, legato=1.03)
    st.atem("violin", st.beat, 8, 86, 112)
    st.weiter(8)
    # B: eine einsame Oboe über dem Chor, die Harfe fließt, Celesta-Funken
    ak = st.akkorde("Em | G | D | A | G | A | Bm | F#")
    st.flaeche("choir", ak, 55, 72, 3, 36)
    st.gebrochen("harp", ak, [0, 1, 2, 3, 4, 3, 2, 1], 0.5, 36, 2.0, 40, 79)
    st.funken("celesta", ak, 79, 95, 0.18, 34, raster=1.0, dur=2.0)
    st.bass("bass", ak, 28, 38)
    st.melodie("oboe", st.beat, "G5:2 F#5:1 E5:1 | D5:2 B4:2 | A4:1 D5:1 F#5:2 | E5:4 | "
                                "B5:2 A5:1 G5:1 | A5:2 E5:2 | F#5:1 D5:1 B4:2 | C#5:2 A#4:2", 64)
    st.atem("oboe", st.beat, 8, 88, 112)
    st.weiter(8)
    # A': die Geige kehrt zurück, Streicher wärmen, der Schluss löst sich nach h-Moll
    ak = st.akkorde("Bm | G | D | A | Bm | Em | F#sus4 F# | Bm")
    st.ton("bells", st.beat, 8.0, n("B3"), 44)
    st.flaeche("choir", ak, 57, 74, 4, 42)
    st.flaeche("strings", ak, 50, 66, 3, 40)
    st.schwelle("strings", st.beat, st.beat + 8, 50, 100)
    st.gebrochen("harp", ak, [0, 2, 3, 4], 1.0, 38, 3.0, 40, 79)
    st.bass("bass", ak, 28, 42)
    st.melodie("violin", st.beat, "F#5:2 E5:1 D5:1 | B4:3 D5:1 | A4:2 F#4:1 A4:1 | E5:4 | "
                                  "F#5:2 G5:1 F#5:1 | E5:2 D5:1 B4:1 | B4:2 C#5:1 A#4:1 | B4:4", 64, legato=1.03)
    st.atem("violin", st.beat, 8, 86, 114)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("Bm | Gmaj7 | Bm | Bm")
    st.ton("bells", st.beat, 8.0, n("B3"), 40)
    st.flaeche("choir", ak, 57, 74, 4, 38)
    st.schwelle("choir", st.beat, st.beat + 16, 100, 30)
    st.flaeche("glass", ak, 64, 79, 2, 30, auswahl=(1, 2))
    st.schwelle("strings", st.beat, st.beat + 8, 100, 30)
    st.melodie("celesta", st.beat, "r:2 F#6:1 D6:1 | B5:4 | r:4 | r:4", 36)
    st.weiter(4)
    return st


def shadow_world() -> Stueck:
    st = Stueck("shadow_world", "Das Land ohne Sonne", 58.0, 4, 4523)
    st.spur("drone", 49, pan=60)
    st.spur("bass", 43, pan=70)
    st.spur("cello", 42, pan=76, melodie=True)
    st.spur("musicbox", 10, pan=40, melodie=True)
    st.spur("voices", 53, pan=64)
    st.spur("glass", 92, pan=84)
    st.spur("bell", 14, bank=8, pan=56)
    st.spur("timpani", 47, pan=64, schlag=True)
    a = "Dm | Bb | Gm | A | Dm | Eb | Dm | A"
    thema = ("A3:2 D4:1 E4:1 | F4:2 D4:2 | G4:1 F4:1 D4:1 Bb3:1 | A3:3 C#4:1 | "
             "D4:2 F4:1 A4:1 | G4:2 Eb4:1 Bb3:1 | A3:1 D4:1 F4:1 E4:1 | E4:2 C#4:1 A3:1")
    # Einleitung: tiefer Bordun, die Spieluhr
    ak = st.akkorde("Dm | Dm | Bb | A")
    st.bass("drone", ak, 38, 40, quinte=True)
    st.schwelle("drone", 0, 8, 40, 100)
    st.flaeche("voices", ak[2:], 55, 69, 3, 32)
    st.melodie("musicbox", st.beat, "A5:1 D6:1 F6:1 E6:1 | D6:2 A5:2 | r:4 | r:4", 52)
    st.ton("bell", 0.0, 8.0, n("D3"), 44)
    st.weiter(4)
    # A: das Cello
    ak = st.akkorde(a)
    st.bass("drone", ak, 38, 40, quinte=True)
    st.bass("bass", ak, 28, 40)
    st.flaeche("voices", ak, 55, 69, 3, 34)
    st.melodie("cello", st.beat, thema, 66, legato=1.0)
    st.atem("cello", st.beat, 8, 86, 114)
    st.wirbel("timpani", st.beat + 28, 4, n("A1") + 12, 26, 60)
    st.weiter(8)
    # B: die Spieluhr allein im Dunkel, Glas darüber
    ak = st.akkorde("Gm | Eb | Dm | A | Gm | Eb | A | A")
    st.ton("bell", st.beat, 8.0, n("G3"), 40)          # G klingt in g-Moll und Es-Dur
    st.ton("bell", st.beat + 16, 8.0, n("G3"), 36)
    st.bass("drone", ak, 38, 34, quinte=True)
    st.flaeche("glass", ak, 62, 74, 2, 30, nur_dreiklang=True)
    st.flaeche("voices", ak, 53, 67, 3, 30)
    st.melodie("musicbox", st.beat, "D6:1 Bb5:1 G5:2 | G5:1 Bb5:1 Eb6:2 | D6:1 F6:1 A5:2 | C#6:3 r:1 | "
                                    "D6:1 Bb5:1 G5:1 A5:1 | Bb5:2 G5:2 | E6:1 C#6:1 A5:2 | A5:4", 54)
    st.weiter(8)
    # A': das Cello mit den Stimmen, die Pauke pocht leise
    ak = st.akkorde(a)
    st.bass("drone", ak, 38, 42, quinte=True)
    st.bass("bass", ak, 28, 44)
    st.flaeche("voices", ak, 55, 72, 4, 40)
    st.schwelle("voices", st.beat, st.beat + 16, 80, 110)
    st.melodie("cello", st.beat, thema, 70, legato=1.0)
    st.atem("cello", st.beat, 8, 88, 116)
    for i in range(8):
        _, bpc, _ = chord(ak[i][2])
        st.ton("timpani", st.beat + i * 4, 1.5, ab(bpc, 40) if bpc != PC["Eb"] else n("Eb2"), 40)
    st.wirbel("timpani", st.beat + 28, 4, n("A1") + 12, 30, 70)
    st.weiter(8)
    # Ausklang: die Spieluhr noch einmal, langsamer, und die Glocke
    ak = st.akkorde("Dm | Bb | Dm | Dm")
    st.bass("drone", ak, 38, 40, quinte=True)
    st.schwelle("drone", st.beat, st.beat + 16, 100, 36)
    st.flaeche("voices", ak, 55, 69, 3, 32)
    st.schwelle("voices", st.beat, st.beat + 16, 110, 30)
    st.melodie("musicbox", st.beat, "A5:1 D6:1 F6:1 E6:1 | D6:2 Bb5:2 | A5:4 | r:4", 46)
    st.ton("bell", st.beat + 8, 8.0, n("D3"), 42)
    st.weiter(4)
    return st


def void() -> Stueck:
    st = Stueck("void", "Zwischen den Sternen", 52.0, 4, 4627)
    st.spur("himmel", 49, pan=64)                 # hohe, langsame Streicher statt eines Synthesizer-Teppichs
    st.spur("glass", 92, pan=74)
    st.spur("piano", 0, pan=56, melodie=True)     # ein Klavier hoch oben, wie in der Schwerelosigkeit
    st.spur("piano_lh", 0, pan=62)
    st.spur("celesta", 8, pan=86)
    st.spur("harp", 46, pan=40)
    st.spur("lowstr", 49, pan=60)
    a = "Cmaj7 | D/C | Em7 | D | Cmaj7 | D/C | Bm7 | Esus4"
    thema = ("G5:2 B5:2 | A5:2 F#5:2 | G5:1 E5:1 B4:2 | A4:4 | "
             "E5:2 G5:1 B5:1 | D6:2 A5:2 | F#5:2 D5:1 B4:1 | A4:2 B4:2")
    offen = [0, 1, 2, 3]
    # Einleitung: Flächen, Funken, das Klavier tastet sich herein
    ak = st.akkorde("Cmaj7 | D/C | Cmaj7 | D/C")
    st.flaeche("himmel", ak, 52, 72, 4, 40)
    st.schwelle("himmel", 0, 12, 30, 100)
    st.flaeche("glass", ak, 64, 79, 2, 30, auswahl=(1, 2))
    st.funken("celesta", ak, 76, 96, 0.16, 32, raster=1.0, dur=2.5)
    st.gebrochen("piano_lh", ak[2:], offen, 1.0, 28, 3.0, 36, 72, accent=4)
    st.bass("lowstr", ak, 36, 34)
    st.weiter(4)
    # A: das Klavier singt, die Celesta eine Oktave darüber wie ein ferner Stern
    ak = st.akkorde(a)
    st.flaeche("himmel", ak, 52, 72, 4, 38)
    st.flaeche("glass", ak, 64, 79, 2, 26, auswahl=(1, 2))
    st.gebrochen("piano_lh", ak, offen, 1.0, 30, 3.0, 36, 72, accent=4)
    st.bass("lowstr", ak, 36, 34)
    st.melodie("piano", st.beat, thema, 52, legato=1.0)
    st.melodie("celesta", st.beat, thema, 24, transpose=12)
    st.weiter(8)
    # B: die Harfe fließt, Klavier und Celesta singen in Oktaven
    ak = st.akkorde("Am9 | G/B | Cmaj7 | D | Am9 | G/B | Cmaj7 | D/C")
    st.flaeche("himmel", ak, 52, 72, 4, 36)
    st.gebrochen("harp", ak, [0, 1, 2, 3, 4, 3, 2, 1], 0.5, 34, 1.8, 40, 76)
    st.bass("lowstr", ak, 36, 36)
    zweit = ("B5:2 C6:1 E6:1 | D6:2 B5:2 | E6:2 G5:2 | F#5:4 | "
             "E5:1 G5:1 B5:2 | B5:2 D5:2 | B5:1 G5:1 E5:2 | F#5:4")
    st.melodie("piano", st.beat, zweit, 50, transpose=-12, legato=1.0)
    st.melodie("celesta", st.beat, zweit, 32)
    st.weiter(8)
    # A': das Thema noch einmal, Funken darüber
    ak = st.akkorde(a)
    st.flaeche("himmel", ak, 52, 72, 4, 40)
    st.flaeche("glass", ak, 64, 79, 2, 28, auswahl=(1, 2))
    st.gebrochen("piano_lh", ak, offen, 1.0, 30, 3.0, 36, 72, accent=4)
    for b, d, nm in ak:
        st.rolle("harp", b, nm, 43, 69, 30, gap=0.12, dur=d)
    st.bass("lowstr", ak, 36, 36)
    st.melodie("piano", st.beat, thema, 54, legato=1.0)
    st.funken("celesta", ak, 79, 96, 0.1, 28, raster=1.0, dur=2.5)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("Cmaj7 | D/C | Cmaj7 | Cmaj7")
    st.flaeche("himmel", ak, 52, 72, 4, 38)
    st.schwelle("himmel", st.beat, st.beat + 16, 100, 30)
    st.flaeche("glass", ak, 64, 79, 2, 28, auswahl=(1, 2))
    st.gebrochen("piano_lh", ak[:3], offen, 1.0, 28, 3.2, 36, 72, accent=4, dyn=(1.0, 0.7))
    st.bass("lowstr", ak, 36, 32)
    st.melodie("piano", st.beat, "G5:2 B5:2 | A5:2 F#5:2 | E5:4 | r:4", 44, legato=1.0)
    st.weiter(4)
    return st


def fae_realm() -> Stueck:
    st = Stueck("fae_realm", "Der Glimmerwald", 84.0, 3, 4733)
    st.spur("harp", 46, pan=36)
    st.spur("flute", 73, pan=66, melodie=True)
    st.spur("violins", 48, pan=50, melodie=True)
    st.spur("pad", 49, pan=56)
    st.spur("pizz", 45, pan=74)
    st.spur("celesta", 8, pan=86)
    st.spur("glock", 9, pan=80)
    a = "G | A/G | Em | Bm | C | G/B | Am7 | D | G | A/G | Em | Bm | C | D | G | G"
    thema = ("D5:1 G5:1 A5:1 | C#6:2 B5:1 | G5:2 E5:1 | F#5:3 | E5:1 G5:1 C6:1 | B5:2 D5:1 | E5:1 C5:1 A4:1 | "
             "E5:1 F#5:1 A5:1 | B5:1 D6:1 B5:1 | C#6:2 E6:1 | B5:2 G5:1 | F#5:2 D5:1 | E5:1 G5:1 E5:1 | "
             "F#5:1 A5:1 D6:1 | B5:1 A5:1 F#5:1 | G5:3")
    harfe = [0, 1, 2, 3, 4, 2]

    def walzer(ak, vel):
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            st.ton("pizz", b, 1.0, ab(bpc, 31), vel)
            two = voicing(pcs[:3], None, 55, 67, 2)
            for off in (1.0, 2.0):
                for p in two:
                    st.ton("pizz", b + off, 0.8, p, vel - 18)

    # Einleitung: die Harfe allein, ein Funkeln
    ak = st.akkorde("G | A/G | G | A/G")
    st.gebrochen("harp", ak, harfe, 0.5, 42, 1.4, 43, 84, dyn=(0.8, 1.0))
    st.ton("glock", 0.0, 3.0, n("D6"), 40)
    st.ton("glock", 6.0, 3.0, n("C#6"), 36)
    st.weiter(4)
    # A: die Flöte, dazu der Walzer
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, harfe, 0.5, 44, 1.4, 43, 84)
    walzer(ak, 56)
    st.flaeche("pad", ak[8:], 55, 72, 3, 34)
    st.schwelle("pad", st.beat + 24, st.beat + 36, 40, 96)
    st.melodie("flute", st.beat, thema, 64)
    st.atem("flute", st.beat, 16, 90, 112)
    st.weiter(16)
    # B: die Geigen in e-Moll, die Harfe rollt
    ak = st.akkorde("Em | C | G | D | Em | C | Am | B | C | D | Bm | Em | C | Am | D | D")
    for b, d, nm in ak:
        st.rolle("harp", b, nm, 52, 79, 40, gap=0.08, dur=3.0)
    walzer(ak, 52)
    st.flaeche("pad", ak, 55, 72, 3, 38)
    st.melodie("violins", st.beat, "B4:2 E5:1 | G5:2 E5:1 | D5:3 | F#5:3 | G5:2 B5:1 | C6:2 G5:1 | A5:1 E5:1 C5:1 | "
                                   "D#5:3 | E5:2 G5:1 | F#5:2 A5:1 | B5:2 F#5:1 | G5:3 | E5:1 G5:1 C6:1 | C6:2 A5:1 | "
                                   "A5:3 | A5:1 B5:1 C6:1", 60, legato=1.02)
    st.atem("violins", st.beat, 16, 86, 112)
    st.funken("celesta", ak[8:], 84, 98, 0.12, 30, raster=1.0, dur=2.0)
    st.weiter(16)
    # A': die Flöte noch einmal, das Glockenspiel singt in der zweiten Hälfte mit
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, harfe, 0.5, 46, 1.4, 43, 84)
    walzer(ak, 58)
    st.flaeche("pad", ak, 55, 72, 3, 38)
    st.melodie("flute", st.beat, thema, 66)
    st.melodie("glock", st.beat + 24, "B5:1 D6:1 B5:1 | C#6:2 E6:1 | B5:2 G5:1 | F#5:2 D5:1 | E5:1 G5:1 E5:1 | "
                                      "F#5:1 A5:1 D6:1 | B5:1 A5:1 F#5:1 | G5:3", 30, transpose=12)
    st.atem("flute", st.beat, 16, 90, 114)
    st.funken("celesta", ak[:8], 84, 98, 0.1, 28, raster=1.0, dur=2.0)
    st.weiter(16)
    # Ausklang
    ak = st.akkorde("G | A/G | G | G")
    st.gebrochen("harp", ak[:2], harfe, 0.5, 40, 1.6, 43, 84, dyn=(1.0, 0.8))
    st.flaeche("pad", ak, 55, 72, 3, 34)
    st.schwelle("pad", st.beat, st.beat + 12, 96, 30)
    st.rolle("harp", st.beat + 6, "G", 43, 91, 46, gap=0.1, dur=6.0)
    st.melodie("celesta", st.beat + 6, "D6:1 G6:1 B6:1 | G6:3", 34)
    st.ton("pizz", st.beat + 6, 1.0, n("G1"), 52)
    st.weiter(4)
    return st


def urmeer() -> Stueck:
    st = Stueck("urmeer", "Die Tiefe des Urmeers", 62.0, 4, 4831)
    st.spur("harp", 46, pan=38)
    st.spur("horn", 60, pan=74, melodie=True)
    st.spur("violins", 48, pan=50, melodie=True)
    st.spur("flute", 73, pan=60, melodie=True)
    st.spur("pad", 49, pan=58)
    st.spur("choir", 52, pan=64)
    st.spur("bass", 43, pan=70)
    st.spur("celesta", 8, pan=86)
    welle = [0, 1, 2, 3, 4, 5, 4, 3, 2, 1, 2, 3]
    a = "Dm | C | G/B | C | Dm | Am | G | Asus4 A"
    thema = ("A3:2 D4:1 E4:1 | G4:3 E4:1 | D4:2 B3:2 | C4:2 E4:1 G4:1 | "
             "A4:2 F4:1 D4:1 | E4:2 C4:1 A3:1 | B3:1 D4:1 G4:2 | E4:2 C#4:2")
    # Einleitung: Wellen
    ak = st.akkorde("Dm | C | Dm | C")
    st.gebrochen("harp", ak, welle, 1 / 3, 38, 1.0, 38, 81, accent=6, dyn=(0.75, 1.0))
    st.flaeche("pad", ak, 53, 70, 3, 34)
    st.schwelle("pad", 0, 16, 30, 96)
    st.bass("bass", ak, 28, 40)
    st.weiter(4)
    # A: das Horn aus der Tiefe
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, welle, 1 / 3, 40, 1.0, 38, 81, accent=6)
    st.flaeche("pad", ak, 53, 70, 3, 36)
    st.bass("bass", ak, 28, 42)
    st.melodie("horn", st.beat, thema, 70, legato=1.0)
    st.atem("horn", st.beat, 8, 88, 114)
    st.weiter(8)
    # B: die Flöte über dem Chor, wie Licht durchs Wasser
    ak = st.akkorde("F | C | G | Dm | F | C | G | A")
    st.gebrochen("harp", ak, welle, 1 / 3, 38, 1.0, 38, 81, accent=6)
    st.flaeche("pad", ak, 53, 70, 3, 36)
    st.flaeche("choir", ak, 57, 72, 3, 38)
    st.schwelle("choir", st.beat, st.beat + 8, 50, 100)
    st.bass("bass", ak, 28, 42)
    st.melodie("flute", st.beat, "A4:2 C5:1 F5:1 | E5:2 G5:2 | D5:2 B4:2 | A4:4 | "
                                 "C5:2 F5:1 A5:1 | G5:2 E5:2 | D5:1 G5:1 B5:2 | A5:2 E5:1 C#5:1", 66)
    st.atem("flute", st.beat, 8, 88, 112)
    st.funken("celesta", ak, 81, 96, 0.12, 30, raster=1.0, dur=2.0)
    st.weiter(8)
    # A': Horn und Geigen gemeinsam
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, welle, 1 / 3, 42, 1.0, 38, 81, accent=6)
    st.flaeche("pad", ak, 53, 70, 3, 38)
    st.flaeche("choir", ak, 57, 72, 3, 40)
    st.schwelle("choir", st.beat, st.beat + 32, 100, 80)
    st.bass("bass", ak, 28, 44)
    st.melodie("horn", st.beat, thema, 72, legato=1.0)
    st.melodie("violins", st.beat, thema, 46, transpose=12, legato=1.02)
    st.atem("horn", st.beat, 8, 88, 116)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("Dm | C | Dm | Dm")
    st.gebrochen("harp", ak[:3], welle, 1 / 3, 36, 1.2, 38, 81, accent=6, dyn=(1.0, 0.6))
    st.flaeche("pad", ak, 53, 70, 3, 34)
    st.schwelle("pad", st.beat, st.beat + 16, 96, 30)
    st.flaeche("choir", ak, 57, 72, 3, 36)
    st.schwelle("choir", st.beat, st.beat + 16, 80, 30)
    st.bass("bass", ak, 28, 38)
    st.weiter(4)
    return st


def abyss() -> Stueck:
    st = Stueck("abyss", "Das Herz des Abgrunds", 60.0, 4, 4937)
    st.spur("dunkel", 49, pan=64)                 # tiefe, langsame Streicher (die Kirchenorgel klang wie eine Hammondorgel)
    st.spur("trombones", 57, pan=74)
    st.spur("trombone", 57, pan=60, melodie=True)
    st.spur("tuba", 58, pan=70)
    st.spur("bass", 43, pan=58)
    st.spur("choir", 52, pan=64)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("trem", 44, pan=52)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("taiko", 116, pan=64, schlag=True)
    st.spur("bell", 14, bank=8, pan=48)
    a = "Cm | Ab | Fm | G | Cm | Db | Cm | G"
    choral = ("Eb4:2 D4:1 C4:1 | C4:2 Eb4:2 | F4:2 Ab4:1 G4:1 | D4:2 B3:2 | "
              "Eb4:2 G4:2 | F4:2 Ab4:1 F4:1 | Eb4:2 C4:2 | B3:4")

    def herz(b0, bars, v=56):
        for i in range(bars):
            b = b0 + i * 4
            st.ton("taiko", b, 1.0, n("C2"), v, human=False)
            st.ton("taiko", b + 0.75, 1.0, n("C2"), v - 12, human=False)

    # Einleitung: ein Herz schlägt in der Tiefe
    ak = st.akkorde("Cm | Cm | Ab | G")
    herz(st.beat, 4, 52)
    st.bass("bass", ak, 28, 42)
    st.bass("trem", ak, 36, 36, quinte=True)
    st.schwelle("trem", 0, 16, 30, 100)
    st.ton("bell", 0.0, 8.0, n("C3"), 44)
    st.weiter(4)
    # A: der Posaunenchoral über der Orgel
    ak = st.akkorde(a)
    herz(st.beat, 8)
    st.flaeche("dunkel", ak, 48, 64, 3, 34)
    st.flaeche("trombones", ak, 41, 58, 3, 46)
    st.melodie("trombone", st.beat, choral, 68, legato=1.0)
    st.atem("trombone", st.beat, 8, 90, 114)
    st.bass("bass", ak, 28, 44)
    st.bass("tuba", ak, 28, 40)
    st.ton("timpani", st.beat, 2.0, n("C2"), 64)
    st.ton("timpani", st.beat + 16, 2.0, n("C2"), 58)
    st.wirbel("timpani", st.beat + 28, 4, n("G1") + 12, 30, 76)
    st.weiter(8)
    # B: die Hörner erheben sich über dem Chor, Tremolo der Streicher
    ak = st.akkorde("Ab | Bb | Gm | Cm | Ab | Bb | G | G")
    herz(st.beat, 8, 62)
    st.ton("bell", st.beat, 8.0, n("C3"), 40)
    st.flaeche("dunkel", ak, 48, 64, 3, 38)
    st.flaeche("choir", ak, 55, 69, 3, 44)
    st.schwelle("choir", st.beat, st.beat + 16, 70, 110)
    st.bass("trem", ak, 36, 40, quinte=True)
    st.bass("bass", ak, 28, 46)
    st.bass("tuba", ak, 28, 42)
    st.melodie("horns", st.beat, "C5:2 Eb5:2 | D5:2 F5:2 | G5:2 D5:1 Bb4:1 | C5:4 | "
                                 "Eb5:2 Ab5:2 | F5:2 D5:2 | D5:2 B4:2 | G4:4", 70, transpose=-12, legato=1.0)
    st.atem("horns", st.beat, 8, 90, 116)
    st.wirbel("timpani", st.beat + 12, 4, n("C2"), 30, 80)
    st.wirbel("timpani", st.beat + 28, 4, n("G1") + 12, 34, 90)
    st.weiter(8)
    # A': der Choral mit dem Chor als Fläche, voll
    ak = st.akkorde(a)
    herz(st.beat, 8, 60)
    st.flaeche("dunkel", ak, 48, 64, 3, 40)
    st.flaeche("trombones", ak, 41, 58, 3, 50)
    st.flaeche("choir", ak, 55, 67, 3, 42)
    st.melodie("trombone", st.beat, choral, 72, legato=1.0)
    st.atem("trombone", st.beat, 8, 92, 116)
    st.bass("bass", ak, 28, 48)
    st.bass("tuba", ak, 28, 44)
    st.ton("timpani", st.beat, 2.0, n("C2"), 70)
    st.ton("timpani", st.beat + 16, 2.0, n("C2"), 64)
    st.weiter(8)
    # Ausklang: das Herz wird langsamer, die Glocke
    ak = st.akkorde("Cm | Ab | Cm | Cm")
    herz(st.beat, 2, 52)
    st.ton("taiko", st.beat + 10, 1.0, n("C2"), 40, human=False)
    st.ton("bell", st.beat, 8.0, n("C3"), 42)
    st.flaeche("dunkel", ak, 48, 64, 3, 36)
    st.schwelle("dunkel", st.beat, st.beat + 16, 100, 30)
    st.flaeche("choir", ak, 55, 67, 3, 36)
    st.schwelle("choir", st.beat, st.beat + 16, 90, 30)
    st.bass("bass", ak, 28, 40)
    st.wirbel("timpani", st.beat + 8, 6, n("C2"), 60, 18)
    st.weiter(4)
    return st


STUECKE = {
    "overworld_day": overworld_day, "overworld_night": overworld_night, "nether": nether, "end": end,
    "shadow_world": shadow_world, "void": void, "fae_realm": fae_realm, "urmeer": urmeer, "abyss": abyss,
}

# =====================================================================================
# Prüfung
# =====================================================================================

def akkord_bei(st: Stueck, beat: float) -> str | None:
    for b0, b1, nm in st.grid:
        if b0 - 1e-6 <= beat < b1 - 1e-6:
            return nm
    return None


def pruefen(st: Stueck) -> list[str]:
    """Lange Melodienoten gehören in ihren Akkord; keine kleine Sekunde/None zwischen einer langen Melodienote und einer
    anderen Stimme, die mindestens einen Schlag lang gleichzeitig klingt."""
    out = []
    pitched = [t for t in st.toene if t.spur not in st.schlag_spuren]
    for t in pitched:
        if t.spur not in st.melodie_spuren or not t.lang:
            continue
        for pos in (t.beat + 0.01, t.beat + t.dur * 0.6):
            nm = akkord_bei(st, pos)
            if nm is None:
                continue
            _, bpc, pcs = chord(nm)
            if t.pitch % 12 not in pcs and t.pitch % 12 != bpc:
                out.append(f"{st.key}: Takt {int(pos // st.meter) + 1} {t.spur} {t.pitch} nicht in {nm}")
                break
        for o in pitched:
            if o is t or o.spur == t.spur:
                continue
            ov = min(t.beat + t.dur, o.beat + o.dur) - max(t.beat, o.beat)
            if ov < 1.0:
                continue
            iv = abs(t.pitch - o.pitch)
            if iv in (1, 13):
                out.append(f"{st.key}: Takt {int(max(t.beat, o.beat) // st.meter) + 1} Reibung {t.spur} {t.pitch} / "
                           f"{o.spur} {o.pitch}")
    # auch die Begleitung untereinander: gehaltene Töne (ab einem Schlag), die eine kleine Sekunde oder None reiben
    # (kurze Durchgangsnoten der Melodie dürfen das)
    lange = sorted((t for t in pitched if t.dur >= 1.0 and (t.spur not in st.melodie_spuren or t.lang)),
                   key=lambda t: t.beat)
    for i, t in enumerate(lange):
        for o in lange[i + 1:]:
            if o.beat >= t.beat + t.dur - 1.0:
                break
            ov = min(t.beat + t.dur, o.beat + o.dur) - max(t.beat, o.beat)
            if ov >= 1.0 and abs(t.pitch - o.pitch) in (1, 13):
                out.append(f"{st.key}: Takt {int(max(t.beat, o.beat) // st.meter) + 1} Reibung {t.spur} {t.pitch} / "
                           f"{o.spur} {o.pitch}")
    return sorted(set(out))


# =====================================================================================
# Mischung
# =====================================================================================

# Pegel je Spur (dB, relativ) und Anteil im Hall; gilt für alle Stücke, ein Stück kann einzelne Werte ändern
LEVELS = {
    "piano": -9.0, "piano_lh": -11.0, "flute": -8.0, "violins": -9.0, "violin": -8.0, "cello": -8.5, "strings": -14.0,
    "bass": -15.0, "harp": -10.5, "celesta": -17.0, "glock": -19.0, "pad": -15.0, "lowstr": -12.0, "taiko": -12.0,
    "timpani": -14.0, "choir": -13.0, "trombones": -15.0, "ehorn": -8.5, "horns": -9.0, "horn": -9.0, "glass": -18.0,
    "voices": -10.0, "bells": -18.0, "bell": -17.0, "drone": -13.0, "musicbox": -10.0, "himmel": -13.5, "vibes": -9.0,
    "pizz": -13.0, "dunkel": -14.0, "trombone": -9.0, "tuba": -16.0, "trem": -15.0,
}
# Klangregelung einzelner Spuren: kein Tiefbass-Dröhnen von Trommeln, Bass und Tuba
STEM_EQ = {
    "taiko": [("highpass", 48, 0.707, 0), ("lowshelf", 110, 0.707, -2.0)],
    "timpani": [("highpass", 38, 0.707, 0)],
    "bass": [("highpass", 34, 0.707, 0)],
    "tuba": [("highpass", 38, 0.707, 0)],
    "glass": [("lowpass", 7000, 0.707, 0)],
}
SENDS = {
    "piano": 0.32, "piano_lh": 0.32, "flute": 0.4, "violins": 0.4, "violin": 0.42, "cello": 0.35, "strings": 0.42,
    "bass": 0.15, "harp": 0.4, "celesta": 0.55, "glock": 0.55, "pad": 0.45, "lowstr": 0.25, "taiko": 0.3, "timpani": 0.35,
    "choir": 0.5, "trombones": 0.35, "ehorn": 0.38, "horns": 0.38, "horn": 0.45, "glass": 0.55, "voices": 0.5, "bells": 0.6,
    "bell": 0.6, "drone": 0.3, "musicbox": 0.5, "himmel": 0.5, "vibes": 0.45, "pizz": 0.3, "dunkel": 0.45, "trombone": 0.38,
    "tuba": 0.2, "trem": 0.35,
}
# je Stück: Lautheit (LUFS integriert), Nachhall (Sekunden), Höhen (dB über 6 kHz), Tiefen (dB unter 150 Hz),
# Abweichungen der Pegel
MISCHUNG = {
    "overworld_day": (-20.5, 2.6, -1.5, 0.5, {}),
    "overworld_night": (-21.0, 3.2, -1.5, 0.5, {"piano": -8.0}),
    "nether": (-20.0, 2.4, -2.5, -2.0, {}),
    "end": (-21.0, 4.2, -2.5, 0.5, {}),
    "shadow_world": (-21.0, 3.6, -2.5, 0.0, {}),
    "void": (-21.0, 4.8, -2.0, 0.5, {"glass": -21.0}),
    "fae_realm": (-20.5, 2.8, -1.5, 0.5, {}),
    "urmeer": (-20.5, 3.6, -2.0, 0.0, {}),
    "abyss": (-20.0, 3.4, -2.5, -2.5, {}),
}


def render(st: Stueck, sf2: Path, out_dir: Path, quality: float = 4.0, wav: Path | None = None) -> dict:
    lufs_ziel, rt60, hoehen, tiefen, extra = MISCHUNG[st.key]
    stems = music.render_stems(st.sc, sf2, SR, tail_seconds=6.0)
    total = int(st.sc.seconds(st.sc.length_beats) * SR) + int(5.0 * SR)
    mix = np.zeros((total, 2), np.float32)
    send = np.zeros_like(mix)
    for stem, x in stems.items():
        x = x[:total]
        if stem in STEM_EQ:
            x = dsp.eq(x, SR, STEM_EQ[stem]).astype(np.float32)
        loud = dsp.lufs(x, SR)
        if not math.isfinite(loud):
            continue
        g = dsp.undb(extra.get(stem, LEVELS.get(stem, -12.0)) - 23.0 - loud)
        x = x * g
        mix[:len(x)] += x
        send[:len(x)] += x * SENDS.get(stem, 0.35)
    hall = dsp.impulse_response(SR, rt60=rt60, predelay=0.035, stereo=True, damping_hz=4800, seed=41, early=14)
    wet = dsp.reverb(send, hall, wet=1.0)[:len(mix)] - send
    master = mix + 0.9 * wet
    master = dsp.eq(master, SR, [("highpass", 36, 0.707, 0), ("lowshelf", 150, 0.707, tiefen), ("highshelf", 6000, 0.707, hoehen),
                                 ("lowpass", 14000, 0.707, 0)])
    master = dsp.fade(master, SR, fade_in=0.3, fade_out=3.5)
    master = dsp.normalize(master, SR, lufs_ziel, ceiling_db=-1.5)
    master = dsp.limiter(master, SR, -1.0)
    out_dir.mkdir(parents=True, exist_ok=True)
    dsp.write_ogg(master, SR, out_dir / f"{st.key}.ogg", quality=quality)
    if wav is not None:
        wav.mkdir(parents=True, exist_ok=True)
        dsp.write_wav(master, SR, wav / f"{st.key}.wav")
    info = {"dauer": round(len(master) / SR, 1), "lufs": round(dsp.lufs(master, SR), 2),
            "spitze": round(dsp.true_peak_db(master, SR), 2),
            "kb": round((out_dir / f"{st.key}.ogg").stat().st_size / 1024)}
    print(f"  {st.key} „{st.titel}“: {info['dauer']} s, {info['lufs']} LUFS, Spitze {info['spitze']} dB, {info['kb']} kB")
    return info


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sf2", type=Path, required=True)
    ap.add_argument("--only", nargs="*")
    ap.add_argument("--out", type=Path, default=OUT)
    ap.add_argument("--wav", type=Path, help="zusätzlich als WAV hierhin (zum Abhören)")
    ap.add_argument("--pruefen", action="store_true", help="nur die Partituren prüfen, nichts spielen")
    ap.add_argument("--keine-json", action="store_true", help="sounds.json nicht anfassen")
    ap.add_argument("--quality", type=float, default=4.0)
    args = ap.parse_args()
    keys = [k for k in STUECKE if not args.only or k in args.only]
    fehler = 0
    stuecke = {}
    for k in keys:
        st = STUECKE[k]()
        probleme = pruefen(st)
        for p in probleme:
            print("  ! " + p)
        fehler += len(probleme)
        stuecke[k] = st
        print(f"  {k}: {st.bar} Takte, {st.sc.seconds(st.sc.length_beats):.1f} s, {len(st.toene)} Töne, "
              f"{len(probleme)} Auffälligkeiten")
    if args.pruefen:
        sys.exit(1 if fehler else 0)
    for k, st in stuecke.items():
        render(st, args.sf2, args.out, args.quality, args.wav)
    if not args.keine_json:
        data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
        for k in STUECKE:
            data[f"music.{k}"] = {"sounds": [{"name": f"kingdomsatwar:music/{k}", "stream": True}]}
        SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print("Musik der Welten geschrieben")


if __name__ == "__main__":
    main()
