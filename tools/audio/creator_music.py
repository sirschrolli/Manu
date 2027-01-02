#!/usr/bin/env python3
"""
Die Musik der Schöpfung (0.75) – komponiert im Code (Partitur wie music.py) und mit dem Soundfont FluidR3_GM gespielt:

* ``music/creation`` – die stille Musik des Hofs: ein schwebender Chor in D-Dur (lydisch), Harfe, Celesta, Glockenspiel,
  weiche Streicher und eine Flöte (66 BPM, etwa zwei Minuten, als Schleife);
* ``music/creation_battle`` – der Kampf gegen Schrolli den Schöpfer: Orgel, Chor, Streicher-Ostinato, Blechbläser mit dem
  Thema des Schöpfers, Pauken und Trommeln in d-Moll (136 BPM);
* ``music/creation_true`` – die Wahre Gestalt: dasselbe Thema entfesselt, schneller, höher (e-Moll, 152 BPM), mit
  Orchesterschlägen, Fanfaren und doppelter Trommel;
* ``music/creation_almighty`` (seit 0.78) – Schrolli der Allmächtige im Herzen der Sonne: das Thema als Hymne (fis-Moll,
  164 BPM), Chor und Hörner eine Oktave höher, Trompeten in jedem Teil, Blech auf jedem Achtel, Trommeln in Sechzehnteln,
  Glocken und Orchesterschläge.

Aufruf (aus dem Projektordner):
    python3 tools/audio/creator_music.py --sf2 /pfad/zu/FluidR3_GM.sf2 [--only creation creation_battle creation_true creation_almighty]
"""
from __future__ import annotations

import argparse
import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402
import music  # noqa: E402
from music import CHORDS, Score, bass_note, n, voice_chord  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/sounds/music"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
SR = 44100

CHORDS.update({
    "Am": ("A", ["A", "C", "E"]), "Em": ("E", ["E", "G", "B"]), "G": ("G", ["G", "B", "D"]), "Bm": ("B", ["B", "D", "F#"]),
    "Dmaj7": ("D", ["D", "F#", "A", "C#"]), "Gmaj7": ("G", ["G", "B", "D", "F#"]), "Bm7": ("B", ["B", "D", "F#", "A"]),
    "Em7": ("E", ["E", "G", "B", "D"]), "Asus4": ("A", ["A", "D", "E"]), "Cmaj7": ("C", ["C", "E", "G", "B"]),
    "B": ("B", ["B", "D#", "F#"]), "E": ("E", ["E", "G#", "B"]), "Fmaj7": ("F", ["F", "A", "C", "E"]), "Cm": ("C", ["C", "Eb", "G"]),
    "F#": ("F#", ["F#", "A#", "C#"]), "F#m": ("F#", ["F#", "A", "C#"]), "Ab": ("Ab", ["Ab", "C", "Eb"]),
})

# GM-Programme
CHOIR, VOICE, ORGAN, STRINGS, SLOW_STRINGS, HARP, TIMPANI, CELESTA, GLOCK, BELLS = 52, 53, 19, 48, 49, 46, 47, 8, 9, 14
HORN, TRUMPET, TROMBONE, BRASS, HIT, FLUTE, PAD, CONTRABASS, PIZZ = 60, 56, 57, 61, 55, 73, 89, 43, 45


def transpose_chord(chord: str, semis: int) -> str:
    """Akkordname um Halbtöne verschieben (nur für die verwendeten Namen)."""
    if semis == 0:
        return chord
    names = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]
    root = CHORDS[chord][0]
    rest = chord[len(root):]
    idx = (music.NOTE[root] + semis) % 12
    new = names[idx] + rest
    if new not in CHORDS:
        pcs = [(music.NOTE[x] + semis) % 12 for x in CHORDS[chord][1]]
        CHORDS[new] = (names[idx], [names[p] for p in pcs])
    return new


# =====================================================================================
# Die stille Musik der Schöpfung
# =====================================================================================

def compose_creation(seed: int = 5) -> Score:
    sc = Score(66.0, seed)
    sc.track("choir", 0, CHOIR, pan=64, volume=96)
    sc.track("strings", 1, SLOW_STRINGS, pan=54, volume=90)
    sc.track("harp", 2, HARP, pan=80, volume=88)
    sc.track("celesta", 3, CELESTA, pan=44, volume=84)
    sc.track("glock", 4, GLOCK, pan=70, volume=70)
    sc.track("pad", 5, PAD, pan=64, volume=80)
    sc.track("flute", 6, FLUTE, pan=58, volume=82)
    sc.track("bass", 7, CONTRABASS, pan=64, volume=80)
    prog = ["Dmaj7", "Dmaj7", "Bm7", "Bm7", "Gmaj7", "Gmaj7", "Asus4", "A",
            "Dmaj7", "Dmaj7", "Em7", "Em7", "Gmaj7", "Gmaj7", "Asus4", "A"] * 2
    r = random.Random(seed)
    prev = None
    penta = [n("D5"), n("E5"), n("F#5"), n("A5"), n("B5"), n("D6"), n("E6"), n("F#6")]
    melody = [(0, 3, "F#5"), (3, 1, "E5"), (4, 2, "D5"), (6, 2, "A4"), (8, 3, "B4"), (11, 1, "C#5"), (12, 4, "D5"),
              (16, 3, "F#5"), (19, 1, "G5"), (20, 2, "A5"), (22, 2, "F#5"), (24, 3, "E5"), (27, 1, "D5"), (28, 4, "E5")]
    for bar, chord in enumerate(prog):
        b = bar * 4.0
        voices = voice_chord(chord, prev, 55, 76, 4)
        prev = voices
        swell = 48 + int(10 * math.sin(bar / len(prog) * math.pi * 2.0 + 1.0))
        for p in voices:
            sc.note("choir", b, 4.0, p, swell)
            sc.note("pad", b, 4.0, p - 12, 40)
        sc.note("strings", b, 4.0, bass_note(chord, 38), 46)
        sc.note("strings", b, 4.0, voices[1] - 12, 38)
        sc.note("bass", b, 4.0, bass_note(chord, 33), 50)
        # Harfe: aufsteigendes Arpeggio in Achteln über zwei Oktaven
        pcs = music.chord_pcs(chord)
        notes = sorted({p for p in range(n("D4"), n("D6")) if p % 12 in pcs})
        for k in range(8):
            sc.note("harp", b + k * 0.5, 1.5, notes[(k * 2 + bar) % len(notes)], 44 + (k % 4 == 0) * 10)
        # Celesta: vereinzelte Funken
        beat = 0.0
        while beat < 4.0:
            if r.random() < 0.45:
                sc.note("celesta", b + beat, 1.0, r.choice(penta), r.randint(36, 50))
            beat += r.choice([1.0, 1.5, 2.0])
        if bar % 4 == 0:
            sc.note("glock", b, 3.0, voices[-1] + 12, 52)
    # die Flöte singt in der zweiten Hälfte
    start = 16 * 4.0
    for beat, dur, name in melody:
        sc.note("flute", start + beat, dur * 0.95, n(name), 62)
        sc.note("flute", start + 32.0 + beat, dur * 0.95, n(name) + 12 if beat > 16 else n(name), 56)
    sc.ramp("choir", 0.0, 8.0, 40, 110, ctrl=11)
    sc.ramp("strings", 0.0, 8.0, 40, 110, ctrl=11)
    return sc


# =====================================================================================
# Der Kampf gegen den Schöpfer (und die Wahre Gestalt)
# =====================================================================================

# Das Thema des Schöpfers (d-Moll, je Takt vier Schläge): (Beat, Dauer, Note)
THEME = [
    (0, 1.5, "D5"), (1.5, 0.5, "A4"), (2, 1, "D5"), (3, 1, "F5"),
    (4, 1.5, "E5"), (5.5, 0.5, "D5"), (6, 1, "C5"), (7, 1, "A4"),
    (8, 1.5, "Bb4"), (9.5, 0.5, "C5"), (10, 1, "D5"), (11, 1, "F5"),
    (12, 3, "E5"), (15, 1, "C#5"),
    (16, 1.5, "D5"), (17.5, 0.5, "A4"), (18, 1, "D5"), (19, 1, "F5"),
    (20, 1.5, "G5"), (21.5, 0.5, "F5"), (22, 1, "E5"), (23, 1, "D5"),
    (24, 1, "C#5"), (25, 1, "E5"), (26, 1, "A5"), (27, 1, "G5"),
    (28, 4, "D5"),
]
THEME_B = [
    (0, 2, "G5"), (2, 1, "F5"), (3, 1, "D5"),
    (4, 2, "F5"), (6, 1, "E5"), (7, 1, "D5"),
    (8, 2, "D5"), (10, 1, "F5"), (11, 1, "Bb5"),
    (12, 3, "A5"), (15, 1, "E5"),
    (16, 2, "G5"), (18, 1, "A5"), (19, 1, "Bb5"),
    (20, 2, "A5"), (22, 1, "F5"), (23, 1, "D5"),
    (24, 2, "Eb5"), (26, 1, "D5"), (27, 1, "C5"),
    (28, 4, "A4"),
]


def compose_battle(level: int, seed: int = 11) -> Score:
    """level 0: der Schöpfer, 1: die Wahre Gestalt, 2: der Allmächtige (seit 0.78)."""
    true_form = level >= 1
    almighty = level >= 2
    semis = 4 if almighty else 2 if true_form else 0
    bpm = 164.0 if almighty else 152.0 if true_form else 136.0
    sc = Score(bpm, seed)
    sc.track("organ", 0, ORGAN, pan=64, volume=88)
    sc.track("choir", 1, CHOIR, pan=64, volume=100)
    sc.track("strings", 2, STRINGS, pan=40, volume=96)
    sc.track("lowstr", 3, STRINGS, pan=88, volume=92)
    sc.track("horns", 4, HORN, pan=76, volume=100)
    sc.track("trumpets", 5, TRUMPET, pan=52, volume=92)
    sc.track("brass", 6, BRASS, pan=64, volume=96)
    sc.track("timpani", 7, TIMPANI, pan=64, volume=110)
    sc.track("bells", 8, BELLS, pan=60, volume=80)
    sc.track("drums", 9, 0, drums=True, pan=64, volume=104)
    sc.track("bass", 10, CONTRABASS, pan=64, volume=96)
    sc.track("hits", 11, HIT, pan=64, volume=96)
    sc.track("voices", 12, VOICE, pan=64, volume=90)
    r = random.Random(seed)

    def T(note: str) -> int:
        return n(note) + semis

    intro = ["Dm"] * 4
    part_a = ["Dm", "Bb", "C", "Am", "Dm", "Gm", "A", "A"] * 2
    part_b = ["Gm", "Dm", "Bb", "A", "Gm", "Dm", "Eb", "A"] * 2
    bridge = ["Bb", "C", "Dm", "Dm", "Bb", "C", "A", "A"]
    sections = [("intro", intro), ("a", part_a), ("b", part_b), ("a2", part_a), ("bridge", bridge)]
    bar = 0
    prev = None
    sc.raster = []          # (von, bis, Akkord) in Schlägen, für die tiefen Rufe und den Puls der Filmmischung
    for name, prog in sections:
        for i, raw in enumerate(prog):
            chord = transpose_chord(raw, semis)
            b = bar * 4.0
            sc.raster.append((b, b + 4.0, CHORDS[chord][0]))
            voices = voice_chord(chord, prev, 55, 74, 4)
            prev = voices
            root = bass_note(chord, 36)
            pcs = music.chord_pcs(chord)
            full = name != "intro"
            loud = 90 if name in ("a2", "bridge") else 80
            if true_form:
                loud = min(118, loud + 14)
            if almighty:
                loud = min(124, loud + 6)
            # Orgel und Chor: getragene Akkorde
            for p in voices:
                sc.note("organ", b, 4.0, p - 12, 62 if full else 50 + i * 6)
                up = 12 if true_form and name == "a2" or almighty and full else 0
                sc.note("choir", b, 4.0, p + up, loud - 12 if full else 46 + i * 8)
            sc.note("organ", b, 4.0, root - 12, 70)
            # Bass in Achteln (punktiert)
            if full:
                for k, (at, d) in enumerate([(0, 0.75), (0.75, 0.75), (1.5, 0.5), (2, 0.75), (2.75, 0.75), (3.5, 0.5)]):
                    sc.note("bass", b + at, d, root + (12 if k == 4 else 0), 84)
                    sc.note("lowstr", b + at, d, root + 12, 70)
            # Streicher-Ostinato in Sechzehnteln
            if full:
                arp = sorted({p for p in range(n("A4") + semis - 3, n("E6") + semis) if p % 12 in pcs})
                pattern = [0, 2, 1, 2, 0, 3, 1, 2] if name != "b" else [0, 1, 2, 3, 2, 1, 0, 1]
                steps = 16
                for k in range(steps):
                    p = arp[min(len(arp) - 1, pattern[k % len(pattern)] + (k // 8))]
                    sc.note("strings", b + k * 0.25, 0.22, p, 62 + (k % 4 == 0) * 14 + (8 if true_form else 0))
            # Blech: Akzente auf 1 und 3+
            if full:
                accents = (0.0, 0.5, 1.5, 2.0, 2.5, 3.5) if almighty else (0.0, 1.5, 2.5, 3.5) if true_form else (0.0, 2.5)
                for at in accents:
                    for p in voices[:3]:
                        sc.note("brass", b + at, 0.45, p - 12, loud - 6)
            # Pauken und Trommeln
            if name == "intro":
                for k in range(16):
                    sc.note("timpani", b + k * 0.25, 0.25, root - 12, 40 + i * 14 + k * 2)
                if i == 3:
                    sc.note("drums", b + 3.5, 0.5, 49, 110)
            else:
                sc.note("timpani", b, 1.0, root - 12, 100)
                sc.note("timpani", b + 2.0, 1.0, root - 5, 92)
                kick = [0, 1.5, 2, 3.5] if not true_form else [0, 0.75, 1.5, 2, 2.75, 3.5]
                if almighty:
                    kick = [0, 0.5, 0.75, 1.5, 2, 2.5, 2.75, 3.5]
                for at in kick:
                    sc.note("drums", b + at, 0.3, 36, 104)
                for at in (1.0, 3.0):
                    sc.note("drums", b + at, 0.3, 38, 96)
                if true_form:
                    steps = 16 if almighty else 8
                    for k in range(steps):
                        sc.note("drums", b + k * 4.0 / steps, 0.2, 42, 56 + (k % 2) * 12)
                if i % 4 == 0 or almighty and i % 2 == 0:
                    sc.note("drums", b, 1.0, 49, 112)
                    sc.note("hits", b, 0.5, voices[0], 100 if true_form else 80)
                if i % 8 == 7:
                    for k, tom in enumerate((50, 48, 47, 45, 43, 41)):
                        sc.note("drums", b + 2.0 + k * 0.33, 0.3, tom, 90 + k * 3)
            if (i % 8 == 0 or almighty and i % 4 == 0) and full:
                sc.note("bells", b, 3.0, voices[-1], 76 if almighty else 70)
            bar += 1
    # das Thema: Hörner (Teil A), Chor (Teil B), Trompeten in der Wiederholung
    starts = {"a": 4, "b": 20, "a2": 36}
    for sec, start in starts.items():
        theme = THEME_B if sec == "b" else THEME
        for rep in (0, 1):
            for beat, dur, note in theme:
                at = (start + rep * 8) * 4.0 + beat
                p = T(note)
                if sec == "b":
                    sc.note("voices", at, dur * 0.95, p, 96 if true_form else 88)
                    sc.note("choir", at, dur * 0.95, p + 12, 70)
                    if almighty:
                        sc.note("trumpets", at, dur * 0.9, p, 90)
                else:
                    sc.note("horns", at, dur * 0.9, p - 12 if not true_form else p, 104)
                    if sec == "a2" or true_form:
                        sc.note("trumpets", at, dur * 0.9, p, 96)
                    if almighty:
                        sc.note("voices", at, dur * 0.95, p + 12, 84)
    # Brücke: Fanfare der Trompeten
    fanfare = [(0, 0.5, "A4"), (0.5, 0.5, "A4"), (1, 1, "D5"), (2, 1, "F5"), (3, 1, "A5"), (4, 2, "G5"), (6, 2, "E5")]
    for rep in range(4):
        for beat, dur, note in fanfare:
            sc.note("trumpets", (52 + rep * 2) * 4.0 + beat, dur * 0.9, T(note) + (rep // 2) * 2, 100)
    sc.ramp("choir", 0.0, 16.0, 50, 115, ctrl=11)
    return sc


def compose_eternal(seed: int = 23) -> Score:
    """Schrolli der Ewige, das Sternenwesen (seit 2.0): das Thema in doppelter Länge, von einem Chor in weiten Quinten gesungen, darüber ohne Ende die Sterne (Celesta und Harfe);
    in der Mitte hält alles den Atem an, dann bricht das ganze Orchester herein. e-Moll mit der erniedrigten zweiten Stufe."""
    semis = 2
    sc = Score(104.0, seed)
    sc.track("organ", 0, ORGAN, pan=64, volume=92)
    sc.track("choir", 1, CHOIR, pan=64, volume=104)
    sc.track("strings", 2, STRINGS, pan=40, volume=92)
    sc.track("lowstr", 3, STRINGS, pan=88, volume=94)
    sc.track("horns", 4, HORN, pan=76, volume=104)
    sc.track("trumpets", 5, TRUMPET, pan=52, volume=88)
    sc.track("brass", 6, BRASS, pan=64, volume=98)
    sc.track("timpani", 7, TIMPANI, pan=64, volume=112)
    sc.track("bells", 8, BELLS, pan=60, volume=84)
    sc.track("drums", 9, 0, drums=True, pan=64, volume=104)
    sc.track("bass", 10, CONTRABASS, pan=64, volume=98)
    sc.track("hits", 11, HIT, pan=64, volume=92)
    sc.track("voices", 12, VOICE, pan=64, volume=98)
    sc.track("celesta", 13, CELESTA, pan=36, volume=92)
    sc.track("harp", 14, HARP, pan=92, volume=90)

    def T(note: str) -> int:
        return n(note) + semis

    intro = ["Dm", "Bb", "Eb", "Dm"]
    weit = ["Dm", "Dm", "Bb", "Bb", "Gm", "Gm", "Eb", "A"] * 2
    still = ["Gm", "Dm", "Eb", "Dm", "Bb", "F", "Eb", "A"]
    voll = ["Dm", "Bb", "C", "Am", "Dm", "Gm", "Eb", "A"] * 2
    ende = ["Bb", "C", "Dm", "Dm", "Eb", "Eb", "A", "A"]
    takte = [(teil, i, raw) for teil, prog in (("intro", intro), ("weit", weit), ("still", still), ("voll", voll), ("ende", ende)) for i, raw in enumerate(prog)]
    wirbel = (50, 48, 47, 45, 43, 41)
    prev = None
    sc.raster = []
    for bar, (teil, i, raw) in enumerate(takte):
        chord = transpose_chord(raw, semis)
        b = bar * 4.0
        sc.raster.append((b, b + 4.0, CHORDS[chord][0]))
        voices = voice_chord(chord, prev, 55, 74, 4)
        prev = voices
        root = bass_note(chord, 36)
        pcs = music.chord_pcs(chord)
        laut = {"intro": 52, "weit": 88, "still": 50, "voll": 108, "ende": 112}[teil]
        gross = teil in ("voll", "ende")
        # die Sterne: Celesta und Harfe laufen gegeneinander, immer
        hell = sorted({p for p in range(n("E5"), n("E7")) if p % 12 in pcs})
        tief = sorted({p for p in range(n("E4"), n("E6")) if p % 12 in pcs})
        for k in range(16):
            welle = 0.5 + 0.5 * math.sin((bar * 16 + k) * 0.21)
            sc.note("celesta", b + k * 0.25, 0.5, hell[(k * 3 + bar * 2) % len(hell)], 40 + int(26 * welle) + (k % 4 == 0) * 10)
            if k % 2 == 0:
                sc.note("harp", b + k * 0.25, 0.9, tief[(len(tief) - 1 - k // 2 + bar) % len(tief)], 46 + (k % 8 == 0) * 12)
        # Orgel: eine tiefe Quinte, die nie aufhört; der Chor hält die Akkorde
        sc.note("organ", b, 4.0, root - 12, 50 if teil == "still" else 72)
        sc.note("organ", b, 4.0, root - 5, 40 if teil == "still" else 60)
        for p in voices:
            sc.note("choir", b, 4.0, p, laut - 14)
            if gross:
                sc.note("organ", b, 4.0, p - 12, 62)
                sc.note("choir", b, 4.0, p + 12, laut - 26)
        if teil == "intro":
            for k in range(8):
                sc.note("timpani", b + k * 0.5, 0.5, root - 12, 34 + i * 12 + k * 3)
            continue
        if teil == "still":
            # nur noch tiefe Streicher; die Zeit scheint zu stehen
            sc.note("lowstr", b, 4.0, root, 54)
            sc.note("lowstr", b, 4.0, root + 7, 46)
            if i == 7:
                for k in range(16):
                    sc.note("timpani", b + k * 0.25, 0.25, root - 12, 44 + k * 5)
                for k, tom in enumerate(wirbel):
                    sc.note("drums", b + 2.0 + k * 0.33, 0.3, tom, 86 + k * 5)
            continue
        # schwere Schritte im halben Tempo; im vollen Teil jagen die Streicher darüber
        sc.note("timpani", b, 1.4, root - 12, 112)
        sc.note("timpani", b + 2.5, 0.5, root - 12, 92)
        sc.note("timpani", b + 3.0, 1.0, root - 5, 100)
        for at in (0.0, 0.75, 1.5, 2.5, 3.25) if gross else (0.0, 2.5):
            sc.note("drums", b + at, 0.3, 36, 112)
        sc.note("drums", b + 2.0, 0.3, 38, 108)
        if i % 4 == 0:
            sc.note("drums", b, 1.0, 49, 112)
            sc.note("hits", b, 0.5, voices[0], 96)
            sc.note("bells", b, 4.0, voices[-1], 84)
        schritte = ((0, 0.75), (0.75, 0.75), (1.5, 1.0), (2.5, 0.75), (3.25, 0.75)) if gross else ((0, 1.5), (1.5, 1.0), (2.5, 1.5))
        for k, (at, d) in enumerate(schritte):
            sc.note("bass", b + at, d, root, 92)
            sc.note("lowstr", b + at, d, root + 12, 82)
            for p in voices[:3]:
                sc.note("brass", b + at, min(0.9, d), p - 12, laut - 10 + (k == 0) * 8)
        if gross:
            arp = sorted({p for p in range(n("A4") + semis - 3, n("E6") + semis) if p % 12 in pcs})
            for k in range(16):
                sc.note("strings", b + k * 0.25, 0.22, arp[min(len(arp) - 1, (0, 2, 1, 3, 2, 4, 3, 1)[k % 8])], 74 + (k % 4 == 0) * 14)
                sc.note("drums", b + k * 0.25, 0.2, 42, 50 + (k % 4 == 0) * 16)
        else:
            for p in voices[1:]:
                sc.note("strings", b, 4.0, p + 12, 62)
        if i % 8 == 7:
            for k, tom in enumerate(wirbel):
                sc.note("drums", b + 2.0 + k * 0.33, 0.3, tom, 92 + k * 4)
    # das Thema, doppelt so lang: Hörner und Chor in Quinten (Teil „weit“)
    for beat, dur, note in THEME:
        at = 16.0 + beat * 2.0
        sc.note("horns", at, dur * 1.9, T(note) - 12, 104)
        sc.note("voices", at, dur * 1.9, T(note), 100)
        sc.note("voices", at, dur * 1.9, T(note) - 5, 78)
    # die Stille: eine einzelne Stimme
    for beat, dur, note in ((0, 3, "D5"), (3, 1, "F5"), (4, 4, "A5"), (8, 3, "G5"), (11, 1, "F5"), (12, 4, "D5"), (16, 3, "F5"), (19, 1, "G5"), (20, 3, "A5"), (23, 1, "C6"), (24, 4, "Bb5"), (28, 4, "A5")):
        sc.note("voices", 80.0 + beat, dur * 0.97, T(note), 74)
    # alles: das Thema zweimal in voller Kraft
    for rep in (0, 1):
        for beat, dur, note in THEME:
            at = 112.0 + rep * 32.0 + beat
            sc.note("horns", at, dur * 0.92, T(note), 112)
            sc.note("voices", at, dur * 0.95, T(note) + 12, 100)
            sc.note("trumpets", at, dur * 0.9, T(note), 94 + 8 * rep)
    for beat, dur, note in THEME_B[:12]:
        at = 176.0 + beat * 2.0
        sc.note("voices", at, dur * 1.9, T(note), 108)
        sc.note("horns", at, dur * 1.9, T(note) - 12, 108)
        sc.note("trumpets", at, dur * 1.9, T(note), 92)
    sc.ramp("choir", 0.0, 12.0, 40, 118, ctrl=11)
    return sc


# =====================================================================================
# Mischung
# =====================================================================================

# seit 0.76 weicher: Trompeten, Glocken, Celesta, Glockenspiel und Orchesterschläge leiser, der Chor etwas zurück
LEVELS = {
    "choir": -6.5, "voices": -8.0, "organ": -11.0, "strings": -8.0, "lowstr": -11.0, "horns": -6.0, "trumpets": -12.0, "brass": -10.0,
    "timpani": -7.0, "bells": -18.0, "drums": -8.0, "bass": -10.0, "hits": -14.0,
    "harp": -9.0, "celesta": -16.0, "glock": -20.0, "pad": -13.0, "flute": -10.0,
}
SENDS = {"choir": 0.45, "voices": 0.45, "organ": 0.4, "strings": 0.3, "lowstr": 0.25, "horns": 0.35, "trumpets": 0.3, "brass": 0.25,
         "timpani": 0.3, "bells": 0.5, "drums": 0.15, "bass": 0.1, "hits": 0.35, "harp": 0.4, "celesta": 0.5, "glock": 0.5, "pad": 0.4,
         "flute": 0.4}


# seit 1.0 Beta 17: Pegel für das Filmorchester, mit einer echten Orgel hinten auf der Empore
FILM = {**LEVELS, "choir": -8.0, "voices": -7.5, "organ": -11.5, "strings": -11.0, "lowstr": -12.0, "horns": -6.5, "trumpets": -9.5, "brass": -9.5,
        "timpani": -9.0, "bells": -15.0, "drums": -7.5, "bass": -11.0}


def render(sc: Score, sf2: Path, name: str, target_lufs: float, rt60: float) -> None:
    """Seit 1.0 Beta 17 spielt das Filmorchester (filmorchester.py), gemischt im Saal rund um den Kopf (raumklang.py)."""
    import filmorchester
    if name == "creation":
        kino = filmorchester.Kino(schnitte=[64.0], tief=-19.0, schwellen=-21.0)
        mix = filmorchester.filmmusik(sc, sf2, LEVELS, SENDS, kino, [], 2.5, rt60, 1.25)
        master = filmorchester.kino_master(mix, target_lufs, 0.4, 2.4, tiefen=0.5, hoehen=5.0, druck=0.3)
    else:
        stufe = ("creation_battle", "creation_true", "creation_almighty", "creation_eternal").index(name)
        # 4 Takte Einleitung, dann Teile zu 16, 16, 16 und 8 Takten; alle 8 Takte ein Einschnitt (das Sternenwesen: 16, 8, 16 und 8)
        takte = 52 if stufe == 3 else 60
        schnitte = [float(b * 4) for b in range(4, takte, 8) if stufe < 3 or b != 20]
        dazwischen = [float(b * 4) for b in range(6, takte, 2) if (b - 4) % 8 and (stufe < 3 or not 20 <= b < 28)]
        kino = filmorchester.Kino(schnitte=[0.0, *schnitte] if stufe else schnitte, dazwischen=dazwischen, tief=-10.5 + 0.4 * stufe,
                                  rufe=-9.5 + 0.5 * stufe, schwellen=-13.0, puls=(16.0, takte * 4.0), pulspegel=-16.0 + stufe)
        mix = filmorchester.filmmusik(sc, sf2, FILM, SENDS, kino, sc.raster, 2.5, rt60, 1.15)
        master = filmorchester.kino_master(mix, target_lufs, 0.02 if stufe else 0.3, 2.4, tiefen=1.0, hoehen=3.5)
    OUT.mkdir(parents=True, exist_ok=True)
    dsp.write_ogg(master, SR, OUT / f"{name}.ogg", quality=5)
    print(f"  {name}: {len(master) / SR:.1f} s")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sf2", type=Path, required=True)
    ap.add_argument("--only", nargs="*")
    args = ap.parse_args()
    todo = {
        "creation": lambda: render(compose_creation(), args.sf2, "creation", -20.5, 3.6),
        "creation_battle": lambda: render(compose_battle(0), args.sf2, "creation_battle", -15.5, 2.8),
        "creation_true": lambda: render(compose_battle(1), args.sf2, "creation_true", -15.0, 2.6),
        "creation_almighty": lambda: render(compose_battle(2), args.sf2, "creation_almighty", -14.5, 2.5),
        "creation_eternal": lambda: render(compose_eternal(), args.sf2, "creation_eternal", -14.5, 3.4),
    }
    for key, fn in todo.items():
        if not args.only or key in args.only:
            fn()
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for key in todo:
        data[f"music.{key}"] = {"sounds": [{"name": f"kingdomsatwar:music/{key}", "stream": True}]}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("Musik der Schöpfung geschrieben")


if __name__ == "__main__":
    main()
