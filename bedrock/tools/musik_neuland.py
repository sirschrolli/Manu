#!/usr/bin/env python3
"""Die Musik der beiden Landschaften, die es nur in Bedrock gibt – komponiert und gespielt mit dem Werkzeug der Java-Mod (tools/audio/world_music.py: Partitur im Code,
Soundfont FluidR3_GM, Filmorchester).

* ``wisteria_vale`` – „Unter dem Blauregen“: E-Dur, fünf Töne, 60 BPM: eine Harfe wie fallende Tropfen, eine Koto dazwischen, die Bambusflöte singt; im Mittelteil antwortet
  ein Cello über Streichern, am Ende bleiben nur Harfe und Celesta.
* ``dragon_graveyard`` – „Wo Drachen schlafen“: g-Moll, 54 BPM: ein tiefer Bordun, eine einsame Flöte im Wind; im Mittelteil erinnern sich Hörner an das, was hier einmal
  flog, dazu eine Trommel wie ein fernes Herz.

Aufruf:  python3 bedrock/tools/musik_neuland.py [--nur wisteria_vale] [--pruefen] [--ziel bedrock/export/musik]"""
from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(os.environ.get("KAW_JAVA") or ROOT) / "tools/audio"))

import world_music as wm  # noqa: E402
from music import n  # noqa: E402

wm.MISCHUNG["wisteria_vale"] = (-20.0, 3.4, 3.0, 0.5, {"pizz": -14.0, "flute": -9.0}, (None, None, -23.0))
wm.MISCHUNG["dragon_graveyard"] = (-19.5, 4.4, 3.5, 1.0, {"flute": -9.0, "taiko": -13.0, "horns": -11.0}, (-17.0, None, -19.0))


def wisteria_vale() -> wm.Stueck:
    st = wm.Stueck("wisteria_vale", "Unter dem Blauregen", 60.0, 4, 7301)
    st.spur("harp", 46, pan=46)
    st.spur("pizz", 107, pan=84)
    st.spur("flute", 77, pan=60, melodie=True)
    st.spur("cello", 42, pan=78, melodie=True)
    st.spur("strings", 49, pan=52)
    st.spur("bass", 43, pan=70)
    st.spur("celesta", 8, pan=36)
    a = "E | C#m | A | B | E | C#m7 | A B | E"
    thema = ("B4:1.5 C#5:.5 B4:1 G#4:1 | E5:2 C#5:1 B4:1 | C#5:1 E5:1 C#5:1 A4:1 | B4:3 r:1 | "
             "B4:1.5 C#5:.5 E5:1 F#5:1 | G#5:2 E5:1 C#5:1 | E5:1 C#5:1 B4:1 F#4:1 | E5:3 r:1")
    tropfen, lang = [0, 2, 4, 3, 5, 4, 3, 2], [0, 2, 3, 4]
    # Einleitung: die Harfe allein, ein paar helle Tropfen
    ak = st.akkorde("E | A/E | E | Bsus4 B")
    st.gebrochen("harp", ak, lang, 1.0, 36, 3.2, 40, 83, dyn=(0.75, 1.0))
    st.funken("celesta", ak, 76, 95, 0.5, 26)
    st.weiter(4)
    # A: die Bambusflöte
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, tropfen, 0.5, 34, 2.0, 40, 83)
    st.melodie("flute", st.beat, thema, 62, legato=1.0)
    st.atem("flute", st.beat, 8, 84, 110)
    st.weiter(8)
    # B: das Cello antwortet, Streicher tragen, die Koto setzt Lichter
    ak = st.akkorde("A | E/G# | F#m | C#m | A | E | F#m7 | Bsus4 B")
    st.gebrochen("harp", ak, lang, 1.0, 32, 3.0, 40, 78)
    st.flaeche("strings", ak, 54, 73, 3, 38)
    st.schwelle("strings", st.beat, st.beat + 16, 40, 92)
    st.bass("bass", ak, 28, 38)
    st.melodie("cello", st.beat, "C#4:2 B3:1 A3:1 | B3:3 G#3:1 | A3:1 C#4:1 F#4:2 | E4:3 r:1 | C#4:2 E4:1 F#4:1 | G#4:2 F#4:1 E4:1 | C#4:1 E4:1 A3:2 | B3:2 D#4:1 F#4:1", 66, legato=1.0)
    st.atem("cello", st.beat, 8, 84, 110)
    st.funken("pizz", ak, 64, 86, 0.6, 40)
    st.weiter(8)
    # A: Flöte und Koto zusammen, darunter leise Streicher
    ak = st.akkorde(a)
    st.gebrochen("harp", ak, tropfen, 0.5, 36, 2.0, 40, 83)
    st.flaeche("strings", ak, 56, 74, 3, 36)
    st.bass("bass", ak, 28, 36)
    st.melodie("flute", st.beat, thema, 64, legato=1.0)
    st.atem("flute", st.beat, 8, 86, 112)
    st.funken("pizz", ak, 64, 84, 0.5, 36)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("E | A/E | E | E")
    st.gebrochen("harp", ak, lang, 1.0, 32, 4.0, 40, 83, dyn=(1.0, 0.6))
    st.flaeche("strings", ak, 56, 74, 3, 32)
    st.schwelle("strings", st.beat, st.beat + 16, 84, 26)
    st.funken("celesta", ak[:3], 76, 95, 0.6, 26)
    st.rolle("harp", st.beat + 12, "E", 40, 88, 40, gap=0.16, dur=8.0)
    st.weiter(4)
    return st


def dragon_graveyard() -> wm.Stueck:
    st = wm.Stueck("dragon_graveyard", "Wo Drachen schlafen", 54.0, 4, 7411)
    st.spur("drone", 49, pan=60)
    st.spur("bass", 43, pan=72)
    st.spur("flute", 75, pan=54, melodie=True)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("strings", 48, pan=48)
    st.spur("voices", 52, pan=64)
    st.spur("harp", 46, pan=38)
    st.spur("taiko", 116, pan=64, schlag=True)
    a = "Gm | Eb | Cm | Gm | Gm | Bb | Cm7 | Dsus4 Dm"
    ruf = ("G4:2 Bb4:1 C5:1 | Bb4:3 G4:1 | C5:1 Eb5:1 D5:1 C5:1 | D5:3 r:1 | "
           "G5:2 F5:1 D5:1 | F5:2 D5:1 Bb4:1 | C5:1 Eb5:1 G4:2 | A4:3 r:1")
    herz = lambda beat, v: (st.ton("taiko", beat, 1.0, n("C2"), v), st.ton("taiko", beat + 0.75, 1.0, n("C2"), v - 16))  # noqa: E731
    # Einleitung: nur der Bordun, zwei Schläge der Trommel
    ak = st.akkorde("Gm | Gm | Eb/G | Gm")
    st.bass("drone", ak, 31, 40, quinte=True)
    st.schwelle("drone", 0, 12, 30, 96)
    herz(st.beat + 4, 46)
    herz(st.beat + 12, 40)
    st.rolle("harp", st.beat + 8, "Gm", 43, 79, 34, gap=0.2, dur=6.0)
    st.weiter(4)
    # A: eine einsame Flöte
    ak = st.akkorde(a)
    st.bass("drone", ak, 31, 38, quinte=True)
    st.melodie("flute", st.beat, ruf, 64, legato=1.0)
    st.atem("flute", st.beat, 8, 80, 112)
    for bar in (0, 4):
        st.rolle("harp", st.beat + bar * 4, ak[bar][2], 43, 79, 32, gap=0.18, dur=6.0)
    st.weiter(8)
    # B: Hörner erinnern sich
    ak = st.akkorde("Eb | Bb | Cm | Gm | Eb | F | Gm | D")
    st.bass("drone", ak, 31, 40, quinte=True)
    st.bass("bass", ak, 28, 42)
    st.flaeche("strings", ak, 53, 72, 4, 40)
    st.schwelle("strings", st.beat, st.beat + 24, 50, 108)
    st.flaeche("voices", ak, 55, 70, 3, 32)
    st.melodie("horns", st.beat, "Bb3:2 Eb4:1 G4:1 | F4:3 D4:1 | Eb4:2 D4:1 C4:1 | D4:3 r:1 | Bb3:2 Eb4:1 G4:1 | A4:2 G4:1 F4:1 | G4:2 D4:2 | F#4:3 r:1", 66, legato=1.0)
    st.atem("horns", st.beat, 8, 82, 114)
    for bar in range(0, 8, 2):
        herz(st.beat + bar * 4, 44 + bar * 2)
    st.weiter(8)
    # A: die Flöte noch einmal, Stimmen und Streicher bleiben als Schatten
    ak = st.akkorde(a)
    st.bass("drone", ak, 31, 38, quinte=True)
    st.flaeche("strings", ak, 55, 70, 3, 32)
    st.flaeche("voices", ak, 55, 70, 3, 28)
    st.schwelle("voices", st.beat, st.beat + 24, 96, 60)
    st.melodie("flute", st.beat, ruf, 62, legato=1.0)
    st.atem("flute", st.beat, 8, 80, 110)
    herz(st.beat, 42)
    herz(st.beat + 16, 38)
    st.weiter(8)
    # Ausklang
    ak = st.akkorde("Gm | Eb/G | Gm | Gm")
    st.bass("drone", ak, 31, 38, quinte=True)
    st.schwelle("drone", st.beat, st.beat + 16, 96, 24)
    st.melodie("flute", st.beat, "D5:2 C5:1 Bb4:1 | G4:4 | r:4 | r:4", 54, legato=1.0)
    st.rolle("harp", st.beat + 8, "Gm", 43, 79, 30, gap=0.24, dur=8.0)
    herz(st.beat + 8, 34)
    st.weiter(4)
    return st


PIECES = {"wisteria_vale": wisteria_vale, "dragon_graveyard": dragon_graveyard}


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--nur", nargs="*", choices=list(PIECES))
    ap.add_argument("--ziel", type=Path, default=ROOT / "bedrock/export/musik")
    ap.add_argument("--sf2", type=Path, default=Path("/usr/share/sounds/sf2/FluidR3_GM.sf2"))
    ap.add_argument("--guete", type=float, default=2.0)
    ap.add_argument("--pruefen", action="store_true", help="nur die Partitur prüfen, nichts spielen")
    a = ap.parse_args()
    bad = 0
    for name in a.nur or PIECES:
        st = PIECES[name]()
        found = wm.pruefen(st)
        for line in found:
            print(f"  {name}: {line}")
        bad += len(found)
        if not a.pruefen and not found:
            wm.render(st, a.sf2, a.ziel, a.guete)
    return 1 if bad else 0


if __name__ == "__main__":
    raise SystemExit(main())
