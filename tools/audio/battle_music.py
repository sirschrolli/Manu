#!/usr/bin/env python3
"""
Die Musik der Kämpfe (seit 4.0.11) – sieben Kampfthemen in je zwei Stufen und ein Siegesklang, im Code komponiert (mit den
Hilfen der Weltmusik, world_music.py) und mit dem Soundfont FluidR3_GM gespielt. Im Spiel wählt der Client das Thema nach der
Bossleiste (client/music/BattleMusic): Stufe 1, solange der Boss mehr als die Hälfte seines Lebens hat, Stufe 2 darunter; fällt
er, endet die Musik mit dem Siegesklang.

* ``music/battle_dragon_<1|2>`` – „Drachenkampf“ (die sechs Elementardrachen und Nyxar): d-Moll, galoppierende Streicher,
  Hörner mit dem Thema, Chor, Pauken und Taiko; in Stufe 2 Trompeten, Becken und der Chor eine Oktave höher.
* ``music/battle_magic_<1|2>`` – „Duell der Magie“ (Erzmagier, Hexen, Zauberinnen): ein Totentanz in e-Moll im
  Dreivierteltakt – Pizzicato, Harfe, Celesta, Geigen; in Stufe 2 Hörner, Chor und Pauken.
* ``music/battle_beast_<1|2>`` – „Ungeheuer“ (die großen Wesen): c-Moll mit phrygischem Des, schwere Taiko, tiefes Blech,
  Hörner wie ein Gebrüll; in Stufe 2 Taiko in Sechzehnteln, hohe Tremolo-Streicher, Trompeten.
* ``music/battle_dark_<1|2>`` – „Mächte der Finsternis“ (Untote, Geister, Schatten): a-Moll mit phrygischem B, ein Chor ohne
  Worte, Röhrenglocken, pochende tiefe Streicher; in Stufe 2 Posaunen und der Chor in Oktaven.
* ``music/battle_warrior_<1|2>`` – „Schwert und Schild“ (Ritter, Gladiatoren, Wächter aus Messing und Stein):
  g-Moll, Marschtrommel, Fanfaren der Trompeten und Hörner; in Stufe 2 Becken, Chor und Trompeten in der Höhe.
* ``music/battle_royal_<1|2>`` – „Krone und Klinge“ (die Herrscher der Reiche, seit 2.0): d-Moll mit dorischem G, ein stolzes Thema der
  Hörner über jagenden Streichern, Pauken und Röhrenglocken; bricht die Rüstung, rückt es nach e-Moll – schneller, mit Chor, Posaunen
  und Taiko.
* ``music/battle_glass_<1|2>`` – „Der gläserne Walzer“ (Iridia, seit 2.0): eine Spieluhr in a-Moll, unter der es schleicht; als Falter derselbe
  Walzer in c-Moll mit vollem Orchester und Chor, schnell und böse.
* ``music/victory`` – „Sieg“: eine kurze Fanfare in D-Dur, wenn der Boss fällt.

Aufruf (aus dem Projektordner):
    python3 tools/audio/battle_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only battle_dragon_1 victory …]
        [--out ORDNER] [--wav ORDNER] [--pruefen] [--keine-json]
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import dsp  # noqa: E402
import world_music as wm  # noqa: E402
from music import n  # noqa: E402
from world_music import Stueck, ab, chord  # noqa: E402

OUT = wm.OUT
SOUNDS_JSON = wm.SOUNDS_JSON
SR = wm.SR

# Orchester-Set (Bank 128, Programm 48): Konzert-Basstrommel, Konzert-Kleine-Trommel, Becken
BASS_DRUM, SNARE, CRASH, CRASH2, ROLL_CYM = 36, 38, 49, 57, 55


def schlagzeug(st: Stueck) -> None:
    st.spur("drums", 48, bank=128, pan=64, drums=True)


def marsch(st: Stueck, b: float, vel: int, dicht: bool) -> None:
    """Ein Takt Marschtrommel: kleine Trommel mit Vorschlägen, Basstrommel auf 1 und 3."""
    for off, v in ((0, 0), (0.75, -16), (1, -8), (2, -2), (2.5, -14), (2.75, -12), (3, -6), (3.5, -16)):
        st.ton("drums", b + off, 0.25, SNARE, vel + v)
    if dicht:
        for off in (1.25, 1.5, 3.25, 3.75):
            st.ton("drums", b + off, 0.2, SNARE, vel - 20)
    st.ton("drums", b, 0.5, BASS_DRUM, vel + 4)
    st.ton("drums", b + 2, 0.5, BASS_DRUM, vel - 2)


def becken(st: Stueck, b: float, vel: int = 90) -> None:
    st.ton("drums", b, 2.0, CRASH, vel)


# =====================================================================================
# Drachenkampf
# =====================================================================================

def dragon(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_dragon_{stufe}", "Drachenkampf", 140.0 if voll else 132.0, 4, 5101 + stufe)
    st.spur("ost", 48, pan=52)                    # galoppierende Streicher
    st.spur("lowstr", 48, pan=70)
    st.spur("horns", 60, pan=78, melodie=True)
    st.spur("trumpets", 56, pan=46, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("choir", 52, pan=64)
    st.spur("bass", 43, pan=66)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("taiko", 116, pan=60, schlag=True)
    schlagzeug(st)
    thema = ("D4:1.5 A3:.5 D4:1 F4:1 | F4:1.5 D4:.5 Bb3:2 | C4:1 E4:1 G4:1.5 F4:.5 | A4:3 r:1 | "
             "D4:1.5 A3:.5 D4:1 F4:1 | G4:1.5 F4:.5 D4:2 | F4:1 Bb4:1 A4:1 G4:1 | A4:2 C#4:2")
    a = "Dm | Bb | C | Dm | Dm | Gm | Bb | A"

    def galopp(ak, vel):
        # je Schlag ein Achtel und zwei Sechzehntel: Grundton, Grundton, Quinte
        for b, d, nm in ak:
            r, bpc, _ = chord(nm)
            base = ab(bpc, 50)
            q = ab((r + 7) % 12, base + 1)
            for k in range(int(d)):
                st.ton("ost", b + k, 0.45, base, vel + 6)
                st.ton("ost", b + k + 0.5, 0.22, base, vel - 4)
                st.ton("ost", b + k + 0.75, 0.22, q, vel - 2)
                if voll:
                    st.ton("ost", b + k, 0.45, base + 12, vel - 6)

    def trommeln(b0, bars, stark):
        for i in range(bars):
            b = b0 + i * 4
            st.ton("timpani", b, 1.0, n("D2"), 88 if stark else 76, human=False)
            st.ton("timpani", b + 2, 1.0, n("A1"), 78 if stark else 66, human=False)
            st.ton("taiko", b, 1.0, n("D2"), 74, human=False)
            st.ton("taiko", b + 1.5, 0.5, n("D2"), 58, human=False)
            st.ton("taiko", b + 2.5, 0.5, n("D2"), 62, human=False)
            if voll:
                for off in (1.0, 3.0):
                    st.ton("taiko", b + off, 0.5, n("D2"), 46, human=False)

    def stoesse(ak, vel):
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            lage = wm.voicing(pcs[:3], None, 50, 64, 3)
            for off in ((0.0, 2.5) if not voll else (0.0, 1.5, 2.5)):
                for p in lage:
                    st.ton("trombones", b + off, 0.45, p, vel)

    # Einleitung: Paukenwirbel, tiefe Streicher
    ak = st.akkorde("Dm | A")
    st.wirbel("timpani", 0.0, 8, n("D2"), 40, 100)
    st.bass("lowstr", ak, 38, 64, quinte=True)
    st.bass("bass", ak, 26, 70)
    st.schwelle("lowstr", 0, 8, 50, 110)
    if voll:
        st.ton("drums", 7.0, 1.0, ROLL_CYM, 80)
    st.weiter(2)
    # A: das Thema in den Hörnern
    ak = st.akkorde(a)
    galopp(ak, 70)
    trommeln(st.beat, 8, False)
    stoesse(ak, 74)
    st.bass("bass", ak, 26, 76)
    st.melodie("horns", st.beat, thema, 92, legato=1.0)
    if voll:
        becken(st, st.beat)
        st.flaeche("choir", ak, 57, 72, 3, 60)
    st.weiter(8)
    # A2: Trompeten (in Stufe 2) eine Oktave höher dazu
    ak = st.akkorde(a)
    galopp(ak, 74)
    trommeln(st.beat, 8, True)
    stoesse(ak, 78)
    st.bass("bass", ak, 26, 78)
    st.flaeche("choir", ak, 57, 72, 3, 56 if not voll else 66)
    st.melodie("horns", st.beat, thema, 96, legato=1.0)
    if voll:
        st.melodie("trumpets", st.beat, thema, 76)       # in der Lage der Hörner: voller, nicht grell
        becken(st, st.beat)
    st.weiter(8)
    # B: der Chor singt, die Streicher treiben
    ak = st.akkorde("Bb | C | Am | Dm | Bb | C | A | A")
    galopp(ak, 72)
    trommeln(st.beat, 8, False)
    st.bass("bass", ak, 26, 76)
    st.flaeche("lowstr", ak, 45, 60, 3, 70)
    st.melodie("choir", st.beat, "D5:2 F5:2 | E5:2 G5:2 | A5:2 E5:2 | F5:4 | D5:1 F5:1 Bb5:2 | C6:2 G5:2 | A5:2 E5:1 C#5:1 | E5:4",
               80 if voll else 72, transpose=0 if voll else -12, legato=1.02)
    st.atem("choir", st.beat, 8, 90, 118)
    if voll:
        st.flaeche("trombones", ak, 48, 62, 3, 70)
        st.wirbel("timpani", st.beat + 28, 4, n("A1"), 50, 110)
    else:
        st.wirbel("timpani", st.beat + 28, 4, n("A1"), 40, 96)
    st.weiter(8)
    # A3: alle zusammen
    ak = st.akkorde(a)
    galopp(ak, 78)
    trommeln(st.beat, 8, True)
    stoesse(ak, 82)
    st.bass("bass", ak, 26, 80)
    st.flaeche("choir", ak, 57, 74, 4, 68 if voll else 60)
    st.melodie("horns", st.beat, thema, 100, legato=1.0)
    st.melodie("trumpets", st.beat, thema, 80 if voll else 70)
    st.melodie("choir", st.beat, thema, 70 if voll else 60, transpose=12, legato=1.02)
    becken(st, st.beat, 96 if voll else 80)
    st.weiter(8)
    # Schluss: ein Schlag
    ak = st.akkorde("Dm")
    for p in (n("D3"), n("A3"), n("D4"), n("F4")):
        st.ton("trombones", st.beat, 2.0, p, 92)
    st.ton("horns", st.beat, 2.0, n("D4"), 100)
    st.ton("bass", st.beat, 2.0, n("D2"), 90)
    st.ton("timpani", st.beat, 2.0, n("D2"), 110, human=False)
    st.ton("taiko", st.beat, 2.0, n("D2"), 96, human=False)
    becken(st, st.beat, 100)
    st.weiter(1)
    return st


# =====================================================================================
# Duell der Magie: ein Totentanz im Dreivierteltakt
# =====================================================================================

def magic(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_magic_{stufe}", "Duell der Magie", 176.0 if voll else 168.0, 3, 5203 + stufe)
    st.spur("pizz", 45, pan=70)
    st.spur("harp", 46, pan=36)
    st.spur("celesta", 8, pan=88)
    st.spur("violins", 40, bank=8, pan=54, melodie=True)   # langsame Geige als Solo
    st.spur("oboe", 68, pan=60, melodie=True)
    st.spur("trem", 44, pan=50)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("choir", 52, pan=64)
    st.spur("bass", 43, pan=66)
    st.spur("timpani", 47, pan=64, schlag=True)
    schlagzeug(st)
    a = "Em | Em | Am | Am | B7 | B7 | Em | Em | C | C | Am | Am | F#dim | B7 | Em | B7"
    thema = ("B4:1 E5:1 G5:1 | B5:2 G5:1 | A5:1 C6:1 E6:1 | E6:2 C6:1 | B5:1 D#6:1 F#6:1 | A5:2 F#5:1 | G5:1 F#5:1 E5:1 | "
             "E5:3 | E5:1 G5:1 C6:1 | C6:2 G5:1 | A5:1 C6:1 E6:1 | C6:2 A5:1 | A5:1 C6:1 F#5:1 | D#6:2 B5:1 | G5:1 B5:1 E6:1 | "
             "D#6:2 B5:1")
    zweit = ("D4:1 G4:1 B4:1 | A4:2 F#4:1 | G4:1 E4:1 B3:1 | D#4:2 F#4:1 | B4:1 D5:1 G4:1 | F#4:2 A4:1 | G4:1 E4:1 C4:1 | "
             "B3:3")
    b_ak = "G | D | Em | B7 | G | D | C | B7"

    def walzer(ak, vel):
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            st.ton("pizz", b, 1.0, ab(bpc, 40), vel)
            lage = wm.voicing(pcs[:3] if len(pcs) == 3 else pcs[1:4], None, 55, 69, 3)
            for off in (1.0, 2.0):
                for p in lage:
                    st.ton("pizz", b + off, 0.6, p, vel - 16)
            st.ton("bass", b, 2.8, ab(bpc, 28), vel - 6)

    def harfe(ak, vel):
        for b, d, nm in ak:
            pl = wm.pool(nm, 52, 84)
            for k, idx in enumerate((1, 2, 3, 4, 5, 3)):
                st.ton("harp", b + k * 0.5, 0.9, pl[min(idx, len(pl) - 1)], vel - (k % 2) * 6)

    # Einleitung: der Tanz beginnt
    ak = st.akkorde("Em | Em | B7 | B7")
    walzer(ak, 66)
    st.ton("celesta", 0.0, 3.0, n("B6"), 48)
    st.ton("celesta", 6.0, 3.0, n("D#7"), 44)
    st.flaeche("trem", ak, 52, 64, 3, 44)
    st.weiter(4)
    # A: die Geige tanzt
    ak = st.akkorde(a)
    walzer(ak, 68)
    harfe(ak, 50)
    st.flaeche("trem", ak, 52, 64, 3, 46)
    st.melodie("violins", st.beat, thema, 84, transpose=-12, legato=1.0)
    st.atem("violins", st.beat, 16, 90, 116)
    if voll:
        st.flaeche("choir", ak, 55, 69, 3, 60)
        for i in range(0, 16, 4):
            st.ton("timpani", st.beat + i * 3, 1.0, n("E2"), 84, human=False)
    st.weiter(16)
    # B: die Oboe (in Stufe 2 die Hörner) in G-Dur
    ak = st.akkorde(b_ak)
    walzer(ak, 66)
    st.funken("celesta", ak, 84, 98, 0.3, 40, raster=1.0, dur=1.5)
    st.flaeche("trem", ak, 50, 64, 3, 48)
    if voll:
        st.melodie("horns", st.beat, zweit, 92, legato=1.0)
        st.flaeche("choir", ak, 57, 72, 3, 64)
    else:
        st.melodie("oboe", st.beat, zweit, 78, transpose=12)
    st.weiter(8)
    # A': die Geige noch einmal, voller
    ak = st.akkorde(a)
    walzer(ak, 72)
    harfe(ak, 54)
    st.flaeche("trem", ak, 52, 66, 3, 52)
    st.flaeche("choir", ak, 55, 69, 3, 58 if voll else 48)
    st.melodie("violins", st.beat, thema, 88, transpose=-12, legato=1.0)
    st.atem("violins", st.beat, 16, 92, 118)
    if voll:
        st.melodie("horns", st.beat, thema, 70, transpose=-24, legato=1.0)
        for i in range(16):
            st.ton("timpani", st.beat + i * 3, 1.0, n("E2") if i % 2 == 0 else n("B1"), 80, human=False)
        becken(st, st.beat, 84)
    st.weiter(16)
    # B': und noch einmal in G-Dur, dann zurück
    ak = st.akkorde(b_ak)
    walzer(ak, 70)
    st.funken("celesta", ak, 84, 98, 0.35, 42, raster=1.0, dur=1.5)
    st.flaeche("trem", ak, 50, 64, 3, 52)
    st.melodie("horns" if voll else "oboe", st.beat, zweit, 94 if voll else 80, transpose=0 if voll else 12,
               legato=1.0 if voll else 0.97)
    st.flaeche("choir", ak, 57, 72, 3, 66 if voll else 52)
    st.wirbel("timpani", st.beat + 21, 3, n("B1"), 40, 96)
    st.weiter(8)
    return st


# =====================================================================================
# Ungeheuer
# =====================================================================================

def beast(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_beast_{stufe}", "Ungeheuer", 122.0 if voll else 116.0, 4, 5307 + stufe)
    st.spur("taiko", 116, pan=60, schlag=True)
    st.spur("timpani", 47, pan=66, schlag=True)
    st.spur("lowbrass", 57, pan=74)
    st.spur("tuba", 58, pan=70)
    st.spur("horns", 60, pan=82, melodie=True)
    st.spur("trombone", 57, pan=56, melodie=True)
    st.spur("trumpets", 56, pan=44)
    st.spur("lowstr", 48, pan=58)
    st.spur("trem", 44, pan=48)
    st.spur("choir", 52, pan=64)
    st.spur("bass", 43, pan=66)
    schlagzeug(st)
    a = "Cm | Db | Cm | Db | Ab | Bb | Cm | G"
    gebruell = ("C4:2 Eb4:1 G4:1 | Ab4:2 F4:2 | G4:1 Eb4:1 C4:2 | Db4:4 | C4:1 Eb4:1 Ab4:2 | Bb4:2 F4:2 | G4:2 Eb4:1 C4:1 | "
                "B3:2 D4:2")

    def schlaege(b0, bars, dichte):
        for i in range(bars):
            b = b0 + i * 4
            for off, v in ((0, 84), (0.75, 60), (1.5, 70), (2, 80), (3, 66), (3.5, 72)):
                st.ton("taiko", b + off, 0.5, n("C2"), v, human=False)
            if dichte:
                for k in (1, 3, 5, 7):
                    st.ton("taiko", b + k * 0.5, 0.25, n("G2"), 44, human=False)
            st.ton("timpani", b, 1.0, n("C2"), 80, human=False)

    skala = {0, 1, 3, 5, 7, 8, 10}                # c-phrygisch

    def drohen(ak, vel):
        # das tiefe Blech: Grundton, Grundton, der Nachbarton darüber (in der Tonleiter: über C das Des), Grundton
        for b, d, nm in ak:
            _, bpc, _ = chord(nm)
            base = ab(bpc, 36)
            nach = next(i for i in (1, 2, 3) if (bpc + i) % 12 in skala)
            for k, (off, dd, iv) in enumerate(((0, 0.9, 0), (1, 0.4, 0), (1.5, 0.9, nach), (2.5, 1.4, 0))):
                if off < d:
                    st.ton("lowbrass", b + off, dd, base + iv, vel - (6 if k % 2 else 0))
                    st.ton("lowstr", b + off, dd, base + 12 + iv, vel - 10)

    # Einleitung: nur die Trommeln und ein tiefes C
    ak = st.akkorde("Cm | Cm | Cm | G")
    schlaege(st.beat, 4, False)
    st.bass("bass", ak, 24, 70)
    st.bass("tuba", ak, 24, 64)
    st.schwelle("tuba", 0, 16, 50, 110)
    st.wirbel("timpani", 12, 4, n("G1"), 40, 104)
    st.weiter(4)
    # A: das Gebrüll der Hörner
    ak = st.akkorde(a)
    schlaege(st.beat, 8, voll)
    drohen(ak, 80)
    st.bass("bass", ak, 24, 76)
    st.melodie("horns", st.beat, gebruell, 98, legato=1.0)
    if voll:
        st.flaeche("trem", ak, 67, 79, 3, 62)
        becken(st, st.beat, 88)
    st.weiter(8)
    # A': Posaunen dazu, eine Oktave tiefer
    ak = st.akkorde(a)
    schlaege(st.beat, 8, True)
    drohen(ak, 84)
    st.bass("bass", ak, 24, 80)
    st.flaeche("choir", ak, 48, 63, 3, 62)
    st.melodie("horns", st.beat, gebruell, 100, legato=1.0)
    st.melodie("trombone", st.beat, gebruell, 88, transpose=-12, legato=1.0)
    if voll:
        st.flaeche("trem", ak, 67, 79, 3, 66)
        st.melodie("trumpets", st.beat, gebruell, 74, transpose=12)
    st.weiter(8)
    # B: die Posaunen klagen, der Chor tief
    ak = st.akkorde("Fm | Fm | Ab | Ab | Db | Db | G | G")
    schlaege(st.beat, 8, False)
    st.bass("bass", ak, 24, 74)
    st.bass("tuba", ak, 24, 70)
    st.flaeche("choir", ak, 48, 63, 3, 64)
    st.flaeche("lowstr", ak, 45, 60, 3, 62)
    st.melodie("trombone", st.beat, "F3:2 Ab3:2 | C4:4 | Eb4:2 C4:2 | Ab3:4 | F4:2 Db4:2 | Ab3:4 | B3:2 D4:2 | G3:4", 92,
               legato=1.0)
    st.atem("trombone", st.beat, 8, 92, 118)
    if voll:
        st.flaeche("trem", ak, 65, 77, 3, 60)
    st.wirbel("timpani", st.beat + 28, 4, n("G1"), 44, 108)
    st.weiter(8)
    # A'': alles
    ak = st.akkorde(a)
    schlaege(st.beat, 8, True)
    drohen(ak, 88)
    st.bass("bass", ak, 24, 82)
    st.bass("tuba", ak, 24, 76)
    st.flaeche("choir", ak, 55, 70, 3, 70)
    st.melodie("horns", st.beat, gebruell, 104, legato=1.0)
    st.melodie("trombone", st.beat, gebruell, 90, transpose=-12, legato=1.0)
    if voll:
        st.melodie("trumpets", st.beat, gebruell, 82, transpose=12)
        st.flaeche("trem", ak, 67, 79, 3, 70)
    becken(st, st.beat, 96)
    st.weiter(8)
    return st


# =====================================================================================
# Mächte der Finsternis
# =====================================================================================

def dark(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_dark_{stufe}", "Mächte der Finsternis", 104.0 if voll else 96.0, 4, 5409 + stufe)
    st.spur("choir", 52, pan=64, melodie=True)
    st.spur("choirpad", 52, pan=58)
    st.spur("bells", 14, pan=46)
    st.spur("ost", 48, pan=70)
    st.spur("bass", 43, pan=66)
    st.spur("trombone", 57, pan=78, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("taiko", 116, pan=58, schlag=True)
    st.spur("trem", 44, pan=50)
    schlagzeug(st)
    a = "Am | Bb | Am | Bb | F | E | Am | E"
    gesang = ("A4:2 C5:1 B4:1 | Bb4:2 D5:2 | C5:2 A4:2 | F4:4 | A4:2 C5:1 A4:1 | G#4:2 B4:2 | A4:1 C5:1 E5:2 | E5:2 B4:2")
    tief = "D3:2 F3:2 | A3:4 | C4:2 A3:2 | E3:4 | D4:2 Bb3:2 | F3:4 | G#3:2 B3:2 | E3:4"
    b_ak = "Dm | Dm | Am | Am | Bb | Bb | E | E"

    def pochen(ak, vel):
        for b, d, nm in ak:
            _, bpc, _ = chord(nm)
            base = ab(bpc, 45)
            for k in range(int(d * 2)):
                st.ton("ost", b + k * 0.5, 0.4, base + (12 if k % 4 == 2 else 0), vel + (10 if k % 2 == 0 else 0))
                if voll and k % 2:
                    st.ton("ost", b + k * 0.5 + 0.25, 0.2, base, vel - 10)

    def schlag(b0, bars):
        for i in range(bars):
            b = b0 + i * 4
            st.ton("timpani", b, 1.5, n("A1") + 12, 78, human=False)
            st.ton("taiko", b + 2, 1.0, n("A1") + 12, 66, human=False)
            if voll:
                st.ton("taiko", b + 3.5, 0.5, n("A1") + 12, 56, human=False)
                st.ton("timpani", b + 2.5, 1.0, n("E2"), 66, human=False)

    # Einleitung: Glocken über einem tiefen Bordun
    ak = st.akkorde("Am | Am | Bb | E")
    st.bass("bass", ak, 28, 70)
    st.flaeche("choirpad", ak, 45, 57, 3, 50)
    st.schwelle("choirpad", 0, 16, 50, 110)
    for i, p in enumerate((n("A3"), n("E3"), n("F3"), n("E3"))):
        st.ton("bells", i * 4.0, 4.0, p, 76)
    st.weiter(4)
    # A: der Chor
    ak = st.akkorde(a)
    pochen(ak, 66)
    schlag(st.beat, 8)
    st.bass("bass", ak, 28, 74)
    st.flaeche("choirpad", ak, 45, 57, 3, 56)
    st.melodie("choir", st.beat, gesang, 84, legato=1.02)
    st.atem("choir", st.beat, 8, 90, 118)
    for i in (0, 4):
        st.ton("bells", st.beat + i * 4, 4.0, n("A3"), 70)
    st.weiter(8)
    # B: die Posaunen in der Tiefe, die Glocken schlagen
    ak = st.akkorde(b_ak)
    pochen(ak, 68)
    schlag(st.beat, 8)
    st.bass("bass", ak, 28, 76)
    st.flaeche("trem", ak, 52, 64, 3, 56)
    st.melodie("trombone", st.beat, tief, 92, legato=1.0)
    st.atem("trombone", st.beat, 8, 92, 118)
    for i, p in enumerate((n("D4"), n("A3"), n("D4"), n("E3"))):
        st.ton("bells", st.beat + i * 8, 6.0, p, 66)
    if voll:
        st.flaeche("choirpad", ak, 50, 62, 3, 66)
    st.weiter(8)
    # A': der Chor, in Stufe 2 in Oktaven, mit Posaunen
    ak = st.akkorde(a)
    pochen(ak, 72)
    schlag(st.beat, 8)
    st.bass("bass", ak, 28, 78)
    st.flaeche("choirpad", ak, 45, 57, 3, 60)
    st.flaeche("trombones", ak, 45, 59, 3, 64 if voll else 52)
    st.melodie("choir", st.beat, gesang, 90, legato=1.02)
    if voll:
        st.melodie("choir", st.beat, gesang, 74, transpose=-12, legato=1.02)
        becken(st, st.beat, 80)
    st.atem("choir", st.beat, 8, 92, 120)
    st.weiter(8)
    # B': noch einmal die Tiefe, dann zurück zum Anfang
    ak = st.akkorde(b_ak)
    pochen(ak, 70)
    schlag(st.beat, 8)
    st.bass("bass", ak, 28, 78)
    st.flaeche("trem", ak, 52, 66, 3, 60)
    st.flaeche("choirpad", ak, 50, 62, 3, 62)
    st.melodie("trombone", st.beat, tief, 94, legato=1.0)
    if voll:
        st.melodie("choir", st.beat, tief, 70, transpose=12, legato=1.02)
    st.wirbel("timpani", st.beat + 28, 4, n("E2"), 40, 100)
    st.weiter(8)
    return st


# =====================================================================================
# Schwert und Schild
# =====================================================================================

def warrior(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_warrior_{stufe}", "Schwert und Schild", 146.0 if voll else 140.0, 4, 5511 + stufe)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("trumpets", 56, pan=44, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("strings", 48, pan=54)
    st.spur("pad", 49, pan=60)
    st.spur("lowstr", 48, pan=70)
    st.spur("choir", 52, pan=64)
    st.spur("choirmel", 52, pan=58, melodie=True)
    st.spur("bass", 43, pan=66)
    st.spur("timpani", 47, pan=64, schlag=True)
    schlagzeug(st)
    a = "Gm | F | Eb | D | Gm | F | Eb:2 D:2 | Gm"
    fanfare = ("G4:1 G4:.5 G4:.5 Bb4:1 D5:1 | C5:1.5 A4:.5 F4:2 | Bb4:1 G4:1 Eb5:2 | D5:1 C5:.5 Bb4:.5 A4:2 | "
               "G4:1 G4:.5 G4:.5 Bb4:1 D5:1 | F5:1.5 Eb5:.5 C5:2 | Bb4:1 G4:1 F#4:1 A4:1 | G4:4")
    lied = "D4:2 F4:2 | C4:2 A3:2 | Bb3:2 D4:2 | A3:4 | G4:2 Bb4:2 | F4:4 | E4:2 G4:2 | F#4:4"
    b_ak = "Bb | F | Gm | D | Eb | Bb | C | D"

    def bogen(ak, vel):
        # die Streicher: ein Schritt im Takt statt Dauerfeuer (Viertel, zwei Achtel, Viertel, Viertel), dazu der Bass
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            lage = wm.voicing(pcs[:3], None, 55, 67, 3)
            for off, dur, acc in ((0.0, 0.85, 10), (1.0, 0.4, 0), (1.5, 0.4, -2), (2.0, 0.85, 6), (3.0, 0.85, 2)):
                if off < d:
                    for p in lage:
                        st.ton("strings", b + off, min(dur, d - off), p, vel + acc)
            st.ton("lowstr", b, d * 0.95, ab(bpc, 43), vel)

    def blech(ak, vel):
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            lage = wm.voicing(pcs[:3], None, 48, 62, 3)
            for off in (0.0, 1.5, 3.0) if voll else (0.0, 3.0):
                if off < d:
                    for p in lage:
                        st.ton("trombones", b + off, 0.6, p, vel)

    def trommel(b0, bars, vel, dicht):
        # die Marschtrommel nur in jedem zweiten Takt ganz (in Stufe 1), sonst Basstrommel und ein Schlag auf die Vier
        for i in range(bars):
            b = b0 + i * 4
            if i % 2 == 0:
                marsch(st, b, vel, dicht)
            else:
                st.ton("drums", b, 0.5, BASS_DRUM, vel)
                st.ton("drums", b + 2, 0.5, BASS_DRUM, vel - 8)
                st.ton("drums", b + 3, 0.25, SNARE, vel - 6)
            if voll:
                # in Stufe 2 treiben die Pauken
                st.ton("timpani", b, 1.0, n("G2") if i % 2 == 0 else n("D2"), 84, human=False)
                st.ton("timpani", b + 2, 1.0, n("D2"), 74, human=False)

    # Einleitung: ein Trommelwirbel, das tiefe G
    ak = st.akkorde("Gm | D")
    for k in range(16):
        st.ton("drums", k * 0.5, 0.25, SNARE, 40 + k * 3)
    st.bass("bass", ak, 26, 74)
    st.bass("lowstr", ak, 43, 70)
    st.wirbel("timpani", 4.0, 4, n("D2"), 50, 104)
    st.weiter(2)
    # A: die Fanfare der Hörner
    ak = st.akkorde(a)
    bogen(ak, 62)
    st.flaeche("pad", ak, 50, 65, 3, 56)
    blech(ak, 72)
    trommel(st.beat, 8, 56, False)
    st.bass("bass", ak, 26, 78)
    st.melodie("horns", st.beat, fanfare, 94, legato=1.0)
    if voll:
        becken(st, st.beat, 84)
    st.weiter(8)
    # A': die Trompeten (in Stufe 2) singen mit, der Chor dazu
    ak = st.akkorde(a)
    bogen(ak, 66)
    st.flaeche("pad", ak, 50, 65, 3, 58)
    blech(ak, 76)
    trommel(st.beat, 8, 60, True)
    st.bass("bass", ak, 26, 80)
    st.flaeche("choir", ak, 55, 70, 3, 62 if voll else 52)
    st.melodie("horns", st.beat, fanfare, 96, legato=1.0)
    if voll:
        st.melodie("choirmel", st.beat, fanfare, 72, legato=1.02)
    becken(st, st.beat, 84)
    st.weiter(8)
    # B: das Lied der Hörner
    ak = st.akkorde(b_ak)
    bogen(ak, 60)
    st.flaeche("pad", ak, 50, 65, 3, 60)
    trommel(st.beat, 8, 50, False)
    st.bass("bass", ak, 26, 76)
    st.flaeche("choir", ak, 55, 70, 3, 60)
    st.melodie("horns", st.beat, lied, 96, legato=1.0)
    st.atem("horns", st.beat, 8, 92, 118)
    st.wirbel("timpani", st.beat + 28, 4, n("D2"), 48, 108)
    st.weiter(8)
    # A'': alle
    ak = st.akkorde(a)
    bogen(ak, 70)
    st.flaeche("pad", ak, 50, 65, 3, 62)
    blech(ak, 82)
    trommel(st.beat, 8, 64, True)
    st.bass("bass", ak, 26, 84)
    st.flaeche("choir", ak, 55, 72, 4, 68)
    st.melodie("horns", st.beat, fanfare, 100, legato=1.0)
    st.melodie("trumpets", st.beat, fanfare, 66)
    if voll:
        st.melodie("choirmel", st.beat, fanfare, 74, legato=1.02)
    becken(st, st.beat, 92)
    becken(st, st.beat + 16, 82)
    st.weiter(8)
    return st


# =====================================================================================
# Krone und Klinge – die Herrscher der Reiche (seit 2.0)
# =====================================================================================

def royal(stufe: int) -> Stueck:
    voll = stufe == 2
    st = Stueck(f"battle_royal_{stufe}", "Krone und Klinge", 150.0 if voll else 134.0, 4, 6120 + stufe)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("trumpets", 56, pan=44, melodie=True)
    st.spur("violins", 48, pan=48, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("ost", 48, pan=56)
    st.spur("pad", 49, pan=60)
    st.spur("lowstr", 48, pan=70)
    st.spur("choir", 52, pan=64)
    st.spur("choirmel", 52, pan=58, melodie=True)
    st.spur("bass", 43, pan=66)
    st.spur("bells", 14, pan=36, schlag=True)
    st.spur("timpani", 47, pan=64, schlag=True)
    schlagzeug(st)
    hoch = 2 if voll else 0                                   # die zweite Stufe steht einen Ganzton höher

    def ak_(text: str) -> str:
        if not voll:
            return text
        neu = {"Dm": "Em", "C": "D", "Bb": "C", "A": "B", "F": "G", "Gm": "Am", "G": "A", "Am": "Bm", "Eb": "F"}
        return " | ".join(" ".join(neu[t.split(":")[0]] + (":" + t.split(":")[1] if ":" in t else "") for t in takt.split())
                          for takt in (x.strip() for x in text.split("|")))

    a = ak_("Dm | C | Bb | A | Dm | F:2 C:2 | Gm:2 A:2 | Dm")
    a_mel = ("D4:1.5 E4:.5 F4:1 A4:1 | G4:1.5 F4:.5 E4:1 C4:1 | D4:1 F4:1 Bb4:2 | A4:3 A4:1 | "
             "D5:1.5 C5:.5 A4:1 F4:1 | A4:1.5 C5:.5 G4:1 E4:1 | Bb4:1 G4:1 A4:1 C#5:1 | D5:4")
    b_ak = ak_("F | C | Dm | Bb | F | C | Gm | A")
    b_mel = ("C5:2 A4:1 F4:1 | G4:3 E4:1 | F4:1 A4:1 D5:2 | D5:1 C5:1 Bb4:2 | A4:2 C5:1 F5:1 | E5:3 C5:1 | D5:1.5 C5:.5 Bb4:1 G4:1 | A4:2 C#5:2")
    gegen = "A4:4 | G4:2 E4:2 | F4:4 | E4:2 C#4:2 | F4:2 A4:2 | C5:2 G4:2 | D4:2 E4:2 | F4:4"

    def jagen(ak, vel, sechzehntel=False):
        # die Streicher jagen: Grundton, Quinte, Oktave, Terz … in Achteln (in Stufe 2 dazwischen Sechzehntel)
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            g0 = ab(bpc, 50)
            q = ab(pcs[2], g0 + 1)
            t = ab(pcs[1], g0 + 1)
            folge = [g0, q, g0 + 12 if g0 + 12 <= 74 else q, t if t > g0 else q, g0, q, t, q]
            for k in range(int(d * 2)):
                p = folge[k % 8]
                st.ton("ost", b + k * 0.5, 0.42, p, vel + (12 if k % 4 == 0 else 5 if k % 2 == 0 else 0))
                if sechzehntel and k % 2 == 1:
                    st.ton("ost", b + k * 0.5 + 0.25, 0.2, p, vel - 6)
            st.ton("lowstr", b, d * 0.95, ab(bpc, 38), vel)

    def blech(ak, vel):
        for b, d, nm in ak:
            _, _, pcs = chord(nm)
            lage = wm.voicing(pcs[:3], None, 48, 63, 3)
            for off in (0.0, 1.5, 2.5) if voll else (0.0, 2.5):
                if off < d:
                    for p in lage:
                        st.ton("trombones", b + off, 0.55, p, vel + (6 if off == 0 else 0))

    def trommeln(b0, bars, vel, dicht):
        for i in range(bars):
            b = b0 + i * 4
            # Pauken: schreitend, am Ende jeder zweiten Periode ein Lauf
            st.ton("timpani", b, 1.0, n("D2") + hoch, vel + 18, human=False)
            st.ton("timpani", b + 1.5, 0.5, n("D2") + hoch, vel, human=False)
            st.ton("timpani", b + 2, 1.0, n("A1") + hoch, vel + 12, human=False)
            if i % 4 == 3:
                for k in range(4):
                    st.ton("timpani", b + 3 + k * 0.25, 0.25, n("A1") + hoch, vel - 4 + k * 6, human=False)
            st.ton("drums", b, 0.5, BASS_DRUM, vel + 14)
            st.ton("drums", b + 2, 0.5, BASS_DRUM, vel + 4)
            if dicht:
                for off, v in ((0.5, -14), (1, -4), (1.5, -12), (2.5, -14), (3, -2), (3.25, -14), (3.5, -8), (3.75, -14)):
                    st.ton("drums", b + off, 0.2, SNARE, vel + v)
            elif i % 2 == 1:
                st.ton("drums", b + 3, 0.25, SNARE, vel - 8)
                st.ton("drums", b + 3.5, 0.25, SNARE, vel - 12)

    # Einleitung: Glocken schlagen, die Streicher setzen an
    ak = st.akkorde(ak_("Dm | A"))
    for k in range(4):
        st.ton("bells", k * 2.0, 3.0, n("D4") + hoch if k % 2 == 0 else n("A3") + hoch, 84 - k * 4, human=False)
    jagen(ak, 48 if not voll else 60, voll)
    st.bass("bass", ak, 26, 74)
    st.wirbel("timpani", 4.0, 4, n("A1") + hoch, 48, 108)
    if voll:
        becken(st, 0.0, 96)
    st.weiter(2)
    # A: das Thema der Hörner
    ak = st.akkorde(a)
    jagen(ak, 58, voll)
    st.flaeche("pad", ak, 50, 66, 3, 52)
    trommeln(st.beat, 8, 56 if not voll else 64, voll)
    st.bass("bass", ak, 26, 78)
    st.melodie("horns", st.beat, a_mel, 96, transpose=hoch, legato=1.0)
    if voll:
        blech(ak, 78)
        becken(st, st.beat, 90)
    st.ton("bells", st.beat, 3.0, n("D4") + hoch, 74, human=False)
    st.weiter(8)
    # A': die Trompeten antworten, der Chor hält
    ak = st.akkorde(a)
    jagen(ak, 62, voll)
    st.flaeche("pad", ak, 50, 66, 3, 56)
    blech(ak, 74)
    trommeln(st.beat, 8, 60 if not voll else 66, True)
    st.bass("bass", ak, 26, 80)
    st.flaeche("choir", ak, 55, 71, 3, 64 if voll else 54)
    st.melodie("horns", st.beat, a_mel, 96, transpose=hoch, legato=1.0)
    st.melodie("violins", st.beat, gegen, 74, transpose=12 + hoch, legato=1.02)
    if voll:
        st.melodie("choirmel", st.beat, a_mel, 74, transpose=hoch, legato=1.02)
    becken(st, st.beat, 86)
    st.weiter(8)
    # B: das Lied vom Reich – die Geigen singen, darunter die Hörner
    ak = st.akkorde(b_ak)
    jagen(ak, 54, False)
    st.flaeche("pad", ak, 50, 66, 3, 60)
    trommeln(st.beat, 8, 50 if not voll else 60, voll)
    st.bass("bass", ak, 26, 76)
    st.flaeche("choir", ak, 55, 72, 4, 62)
    st.melodie("violins", st.beat, b_mel, 92, transpose=hoch, legato=1.03)
    st.melodie("horns", st.beat, b_mel, 84, transpose=hoch - 12, legato=1.0)
    st.wirbel("timpani", st.beat + 28, 4, n("A1") + hoch, 46, 112)
    becken(st, st.beat, 78)
    st.weiter(8)
    # A'': alle
    ak = st.akkorde(a)
    jagen(ak, 66, True)
    st.flaeche("pad", ak, 50, 66, 3, 60)
    blech(ak, 84)
    trommeln(st.beat, 8, 66, True)
    st.bass("bass", ak, 26, 84)
    st.flaeche("choir", ak, 55, 72, 4, 70)
    st.melodie("horns", st.beat, a_mel, 102, transpose=hoch, legato=1.0)
    st.melodie("trumpets", st.beat, a_mel, 70, transpose=hoch)
    st.melodie("violins", st.beat, gegen, 78, transpose=12 + hoch, legato=1.02)
    if voll:
        st.melodie("choirmel", st.beat, a_mel, 78, transpose=hoch, legato=1.02)
    for k in (0, 8, 16, 24):
        st.ton("bells", st.beat + k, 3.0, n("D4") + hoch, 78, human=False)
    becken(st, st.beat, 96)
    becken(st, st.beat + 16, 84)
    st.weiter(8)
    return st


# =====================================================================================
# Der gläserne Walzer
# =====================================================================================

TONLEITER = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]


def um(text: str, k: int) -> str:
    """Eine Akkordfolge um k Halbtöne versetzt."""
    if k == 0:
        return text

    def eins(t: str) -> str:
        name, _, dauer = t.partition(":")
        r, _, _ = chord(name)
        wurzel = name[:2] if len(name) > 1 and name[1] in "#b" else name[:1]
        return TONLEITER[(r + k) % 12] + name[len(wurzel):] + (":" + dauer if dauer else "")
    return " | ".join(" ".join(eins(t) for t in takt.split()) for takt in text.split("|"))


def glass(stufe: int) -> Stueck:
    """Iridia (2.0): Stufe 1 (die Raupe, der Kokon) eine Spieluhr in a-Moll, unter der es auf Zehenspitzen schleicht – Tuba, Pizzicato, eine einsame Geige; Stufe 2 (der Falter)
    derselbe Walzer in c-Moll, viel schneller, mit vollem Orchester und Chor: schön und böse."""
    voll = stufe == 2
    k = 3 if voll else 0
    st = Stueck(f"battle_glass_{stufe}", "Der gläserne Walzer", 198.0 if voll else 152.0, 3, 7420 + stufe)
    st.spur("musicbox", 10, pan=84)
    st.spur("celesta", 8, pan=40)
    st.spur("glass", 92, pan=64)
    st.spur("pizz", 45, pan=70)
    st.spur("harp", 46, pan=36)
    st.spur("solo", 40, bank=8, pan=54, melodie=True)
    st.spur("violins", 48, pan=50, melodie=True)
    st.spur("flute", 73, pan=58, melodie=True)
    st.spur("ost", 48, pan=60)
    st.spur("trem", 44, pan=50)
    st.spur("horns", 60, pan=80, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("tuba", 58, pan=70)
    st.spur("choir", 52, pan=64)
    schlagzeug(st)
    st.spur("bass", 43, pan=66)
    st.spur("timpani", 47, pan=64, schlag=True)
    a = um("Am | Am | Bb | Bb | E7 | E7 | Am | Am | F | F | Dm | Dm | Bb | E7 | Am | E7", k)
    thema = ("E5:1 F5:.5 E5:.5 D#5:.5 E5:.5 | A5:2 E5:1 | D5:1 Eb5:.5 D5:.5 C#5:.5 D5:.5 | Bb5:2 F5:1 | G#5:1 B5:1 D6:1 | F6:.5 E6:1.5 D6:1 | C6:1 B5:.5 C6:.5 A5:1 | E5:3 | "
             "A5:1 Bb5:.5 A5:.5 G#5:.5 A5:.5 | C6:2 F5:1 | F5:1 A5:1 D6:1 | F6:2 D6:1 | D6:1 Bb5:1 F5:1 | E5:1 G#5:1 B5:1 | C6:1 A5:1 E6:1 | D6:1 B5:1 G#5:1")
    b_ak = um("F | C | Dm | Am | Bb | F | E7 | E7", k)
    lied = "C5:2 A5:1 | G5:2 E5:1 | F5:1 A5:1 D6:1 | C6:2 A5:1 | Bb5:1.5 A5:.5 F5:1 | A5:2 F5:1 | E5:1 G#5:1 B5:1 | E6:3"
    c_ak = um("Am | G#dim | Gm | F#dim | F | E7 | Am | E7 | Dm | Am | Bb | F | Dm | E7 | Am | E7", k)
    sturz = ("E6:3 | D6:2 B5:1 | D6:3 | C6:2 A5:1 | C6:3 | B5:2 G#5:1 | A5:1 C6:1 E6:1 | D6:2 B5:1 | F6:3 | E6:2 C6:1 | D6:2 Bb5:1 | C6:2 A5:1 | A5:1 F5:1 D5:1 | E5:1 G#5:1 B5:1 | "
             "A5:3 | r:1 B5:1 G#5:1")

    def walzer(ak, vel, tief=True):
        """Eins – zwei – drei: unten der Schritt, oben gezupft."""
        for i, (b, d, nm) in enumerate(ak):
            _, bpc, pcs = chord(nm)
            grund = ab(bpc, 28)
            if tief:
                st.ton("bass", b, 1.1 if not voll else 2.6, grund if i % 2 == 0 or voll else ab(pcs[2], 28), vel + 2)
                st.ton("pizz", b, 0.8, ab(bpc, 40), vel)
            lage = wm.voicing(pcs[:3] if len(pcs) == 3 else pcs[1:4], None, 55, 70, 3)
            for off in (1.0, 2.0):
                for p in lage:
                    st.ton("pizz", b + off, 0.6, p, vel - 14 - (4 if off == 2.0 else 0))

    def schleichen(ak, vel):
        """Die Raupe kriecht: Die Tuba geht in kleinen Schritten hinauf und hinunter."""
        for i, (b, d, nm) in enumerate(ak):
            _, bpc, pcs = chord(nm)
            g = ab(bpc, 33)
            t = ab(pcs[1], g + 1)
            q = ab(pcs[2], g + 1)
            for off, p in ((0.0, g), (1.5, t), (2.0, q)) if i % 2 == 0 else ((0.0, q), (1.0, t), (2.0, g)):
                st.ton("tuba", b + off, 0.4, p, vel + (8 if off == 0.0 else 0))

    def flattern(ak, vel):
        """Sechs Achtel je Takt: Flügel, die nicht stillhalten."""
        for b, d, nm in ak:
            _, bpc, pcs = chord(nm)
            g = ab(bpc, 55)
            t = ab(pcs[1], g + 1)
            q = ab(pcs[2], t + 1)
            for j, p in enumerate((g, q, t, q, g + 12 if g + 12 <= 76 else t, q)):
                st.ton("ost", b + j * 0.5, 0.4, p, vel + (12 if j == 0 else 0))

    def trommeln(b0, bars, vel):
        for i in range(bars):
            b = b0 + i * 3
            st.ton("drums", b, 0.5, BASS_DRUM, vel + 16)
            st.ton("timpani", b, 1.0, n("C2") if i % 2 == 0 else n("G1"), vel + 14, human=False)
            for off, v in ((1.0, -6), (2.0, -10)) if i % 4 != 3 else ((1.0, -6), (1.5, -12), (2.0, -6), (2.25, -14), (2.5, -8), (2.75, -12)):
                st.ton("drums", b + off, 0.2, SNARE, vel + v)

    def spieluhr(b0, text, vel, takte=None):
        teile = [t.strip() for t in text.split("|")][:takte]
        b = b0
        for takt in teile:
            for tok in takt.split():
                p, d = tok.split(":")
                if p not in ("r", "_"):
                    st.ton("musicbox", b, float(d) * 0.98, n(p) + 12 + k, vel)
                    if float(d) >= 1.0:
                        st.ton("celesta", b + (0.5 if float(d) >= 2.0 else 0.0), float(d) * 0.95 - (0.5 if float(d) >= 2.0 else 0.0), n(p) + k, vel - 16)
                b += float(d)

    # Einleitung: eine Spieluhr, irgendwo im Gras
    ak = st.akkorde(um("Am | Am | E7 | E7", k))
    spieluhr(st.beat, "E5:1 F5:.5 E5:.5 D#5:.5 E5:.5 | A5:2 E5:1 | G#5:1 B5:1 D6:1 | F6:.5 E6:2.5", 62)
    st.flaeche("glass", ak, 57, 72, 3, 48)
    if voll:
        walzer(ak, 74)
        flattern(ak, 58)
        trommeln(st.beat, 4, 62)
        becken(st, 0.0, 98)
        st.rolle("harp", 9.0, um("E7", k).strip(), 48, 91, 78, gap=0.08, dur=3.0)
    st.weiter(4)
    # A: der Walzer
    ak = st.akkorde(a)
    walzer(ak, 76 if voll else 66)
    if voll:
        flattern(ak, 56)
        trommeln(st.beat, 16, 62)
        st.melodie("violins", st.beat, thema, 92, transpose=k, legato=1.0)
        st.melodie("solo", st.beat, thema, 78, transpose=k - 12, legato=1.0)
        st.flaeche("choir", ak, 56, 71, 3, 62)
        for i in (0, 8):
            becken(st, st.beat + i * 3, 88)
    else:
        schleichen(ak, 62)
        st.melodie("solo", st.beat, thema, 84, transpose=-12, legato=1.0)
        st.atem("solo", st.beat, 16, 90, 116)
        st.flaeche("trem", ak, 52, 64, 3, 40)
        st.funken("musicbox", ak, 81, 96, 0.22, 46, raster=1.0, dur=1.6)
    st.weiter(16)
    # B: trügerisch lieblich
    ak = st.akkorde(b_ak)
    walzer(ak, 70 if voll else 60)
    st.gebrochen("harp", ak, [1, 2, 3, 4, 3, 2], 0.5, 56, 1.2, 48, 86)
    st.flaeche("glass", ak, 57, 74, 3, 50)
    st.melodie("flute", st.beat, lied, 86, transpose=k + (0 if voll else 0), legato=1.0)
    spieluhr(st.beat, lied, 54)
    if voll:
        st.melodie("violins", st.beat, lied, 80, transpose=k, legato=1.02)
        st.melodie("horns", st.beat, lied, 78, transpose=k - 12, legato=1.0)
        st.flaeche("choir", ak, 57, 74, 3, 62)
    st.wirbel("timpani", st.beat + 21, 3, n("G1") if voll else n("E2"), 44, 100)
    st.weiter(8)
    if voll:
        # C: der Sturzflug – die Akkorde gleiten Halbton um Halbton hinab
        ak = st.akkorde(c_ak)
        walzer(ak, 78)
        flattern(ak, 62)
        trommeln(st.beat, 16, 66)
        st.melodie("violins", st.beat, sturz, 96, transpose=k, legato=1.02)
        st.melodie("horns", st.beat, sturz, 88, transpose=k - 24, legato=1.0)
        st.flaeche("choir", ak, 57, 75, 4, 72)
        for b, d, nm in ak:
            _, _, pcs = chord(nm)
            for p in wm.voicing(pcs[:3], None, 48, 63, 3):
                st.ton("trombones", b, 0.9, p, 76)
        for i in (0, 4, 8, 12):
            becken(st, st.beat + i * 3, 92)
            st.rolle("harp", st.beat + i * 3, ak[i][2], 60, 96, 70, gap=0.07, dur=2.0, abwaerts=True)
        st.weiter(16)
    # A': alle tanzen
    ak = st.akkorde(a)
    walzer(ak, 80 if voll else 70)
    if voll:
        flattern(ak, 62)
        trommeln(st.beat, 16, 68)
        st.melodie("violins", st.beat, thema, 98, transpose=k, legato=1.0)
        st.melodie("flute", st.beat, thema, 78, transpose=k, legato=1.0)
        st.melodie("horns", st.beat, thema, 92, transpose=k - 24, legato=1.0)
        st.flaeche("choir", ak, 57, 75, 4, 74)
        spieluhr(st.beat, thema, 60)
        for i in (0, 4, 8, 12):
            becken(st, st.beat + i * 3, 94)
    else:
        schleichen(ak, 68)
        st.melodie("solo", st.beat, thema, 88, transpose=-12, legato=1.0)
        st.melodie("horns", st.beat, thema, 66, transpose=-24, legato=1.0)
        st.flaeche("trem", ak, 52, 66, 3, 48)
        st.flaeche("choir", ak, 55, 69, 3, 46)
        spieluhr(st.beat, thema, 54)
        for i in range(0, 16, 2):
            st.ton("timpani", st.beat + i * 3, 1.0, n("A1"), 66, human=False)
    st.weiter(16)
    # B': und zurück an den Anfang
    ak = st.akkorde(b_ak)
    walzer(ak, 72 if voll else 62)
    st.gebrochen("harp", ak, [1, 2, 3, 4, 3, 2], 0.5, 58, 1.2, 48, 86)
    st.flaeche("glass", ak, 57, 74, 3, 52)
    if voll:
        flattern(ak, 54)
        trommeln(st.beat, 8, 60)
        st.melodie("violins", st.beat, lied, 90, transpose=k, legato=1.02)
        st.melodie("horns", st.beat, lied, 84, transpose=k - 12, legato=1.0)
        st.flaeche("choir", ak, 57, 74, 3, 68)
        st.wirbel("timpani", st.beat + 18, 6, n("G1"), 44, 112)
    else:
        st.melodie("solo", st.beat, lied, 82, transpose=-12, legato=1.0)
        spieluhr(st.beat, lied, 50)
    st.weiter(8)
    return st


# =====================================================================================
# Sieg
# =====================================================================================

def victory() -> Stueck:
    st = Stueck("victory", "Sieg", 84.0, 4, 5617)
    st.spur("violins", 48, pan=50, melodie=True)
    st.spur("horns", 60, pan=78, melodie=True)
    st.spur("trumpets", 56, pan=44)
    st.spur("trombones", 57, pan=84)
    st.spur("pad", 49, pan=58)
    st.spur("choir", 52, pan=64)
    st.spur("bass", 43, pan=66)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("harp", 46, pan=36)
    schlagzeug(st)
    ak = st.akkorde("D | G:2 A:2 | D | D")
    # die Geigen singen, die Hörner eine Oktave tiefer; die Trompeten halten nur den letzten Ton
    sieg = "A4:.5 D5:.5 F#5:1 A5:2 | B5:1 G5:1 C#6:1 E6:1 | D6:4 | r:4"
    st.melodie("violins", 0.0, sieg, 88, legato=1.03)
    st.melodie("horns", 0.0, sieg, 90, transpose=-12, legato=1.0)
    st.ton("trumpets", 8.0, 6.0, n("D5"), 70)
    st.flaeche("trombones", ak[:4], 45, 59, 3, 72)
    st.flaeche("pad", ak, 55, 72, 4, 64)
    st.flaeche("choir", ak[1:], 57, 74, 4, 70)
    st.bass("bass", ak, 26, 80)
    st.wirbel("timpani", 0.0, 2.0, n("A1") + 12, 44, 96)
    st.ton("timpani", 4.0, 1.0, n("D2"), 96, human=False)
    st.wirbel("timpani", 6.5, 1.5, n("A1") + 12, 50, 104)
    st.ton("timpani", 8.0, 2.0, n("D2"), 108, human=False)
    becken(st, 8.0, 92)
    st.rolle("harp", 8.0, "D", 50, 93, 66, gap=0.07, dur=6.0)
    st.schwelle("pad", 8.0, 16.0, 110, 50)
    st.schwelle("choir", 8.0, 16.0, 110, 40)
    st.weiter(4)
    return st


STUECKE = {
    "battle_dragon_1": lambda: dragon(1), "battle_dragon_2": lambda: dragon(2),
    "battle_magic_1": lambda: magic(1), "battle_magic_2": lambda: magic(2),
    "battle_beast_1": lambda: beast(1), "battle_beast_2": lambda: beast(2),
    "battle_dark_1": lambda: dark(1), "battle_dark_2": lambda: dark(2),
    "battle_warrior_1": lambda: warrior(1), "battle_warrior_2": lambda: warrior(2),
    "battle_royal_1": lambda: royal(1), "battle_royal_2": lambda: royal(2),
    "battle_glass_1": lambda: glass(1), "battle_glass_2": lambda: glass(2),
    "victory": victory,
}

# =====================================================================================
# Mischung
# =====================================================================================

LEVELS = dict(wm.LEVELS)
LEVELS.update({
    "ost": -10.0, "trumpets": -10.5, "trombones": -12.0, "horns": -8.5, "choir": -11.5, "choirpad": -14.0, "lowstr": -12.0,
    "bass": -14.0, "timpani": -11.5, "taiko": -11.0, "drums": -12.5, "pizz": -11.0, "harp": -12.0, "celesta": -17.0,
    "violins": -8.5, "oboe": -9.0, "trem": -14.0, "lowbrass": -11.5, "tuba": -14.5, "trombone": -9.5, "bells": -15.0,
    "strings": -11.0, "choirmel": -11.0,
})
SENDS = dict(wm.SENDS)
SENDS.update({"ost": 0.22, "trumpets": 0.3, "drums": 0.2, "choirpad": 0.45, "lowbrass": 0.25, "bells": 0.5, "pizz": 0.25})
# seit 1.0 Beta 17: Pegel für das Filmorchester – die großen Trommeln, die Hörner und das tiefe Blech vorn
FILM = {**LEVELS, "ost": -11.5, "lowstr": -12.5, "horns": -7.0, "trumpets": -10.0, "trombones": -9.5, "trombone": -8.0, "lowbrass": -9.0,
        "tuba": -11.5, "choir": -9.5, "choirmel": -9.5, "bass": -11.0, "timpani": -10.0, "taiko": -7.0, "drums": -9.5, "trem": -13.0,
        "violins": -8.0, "strings": -10.5, "solo": -8.0, "glass": -17.0, "musicbox": -11.5, "flute": -10.0, "celesta": -16.0}
# je Thema: tiefer Schlag, dunkler Ruf, Anschwellen, Puls (dB; None: ohne) – der Totentanz im Dreivierteltakt braucht keinen Puls
ZUTATEN = {"dragon": (-10.5, -9.5, -13.0, -15.0), "magic": (-12.5, -13.0, -13.5, None), "beast": (-10.0, -8.5, -13.0, -15.5),
           "dark": (-10.5, -10.0, -12.5, -16.0), "warrior": (-11.0, -11.5, -13.0, -16.5), "royal": (-10.5, -11.0, -12.5, -15.5),
           "glass": (-11.5, -13.0, -13.0, None)}


def render(st: Stueck, sf2: Path, out_dir: Path, quality: float = 4.0, wav: Path | None = None) -> dict:
    """Seit 1.0 Beta 17 spielt das Filmorchester (filmorchester.py); die Schlacht tobt ringsum (raumklang.py)."""
    import filmorchester
    if st.key == "victory":
        kino = filmorchester.Kino(schnitte=[8.0], tief=-12.0, schwellen=-14.0)
        mix = filmorchester.filmmusik(st.sc, sf2, {**FILM, "horns": -7.5, "trumpets": -9.0}, SENDS, kino, st.grid, 3.5, 2.6, 1.2)
        master = filmorchester.kino_master(mix, -16.5, 0.02, 2.5, tiefen=1.0, hoehen=1.5, druck=0.35)
    else:
        thema, stufe = st.key.split("_")[1], int(st.key[-1])
        tief, rufe, schwellen, puls = ZUTATEN[thema]
        lauter = 1.0 if stufe == 2 else 0.0
        schnitte = [b for b, _ in st.abschnitte if b > 0]
        if stufe == 2:
            schnitte = [0.0, *schnitte]     # die zweite Stufe schlägt ein, wenn der Boss die Hälfte seines Lebens verliert
        ende = float(st.sc.length_beats)
        dazwischen = [b for a, takte in st.abschnitte if takte >= 4 and a > 0
                      for b in (a + k * st.meter for k in range(2, takte, 4 if st.meter == 3 else 2))]
        kino = filmorchester.Kino(schnitte=schnitte, dazwischen=dazwischen, tief=tief + lauter * 0.5, rufe=rufe + lauter, schwellen=schwellen,
                                  puls=None if puls is None else (next(b for b, _ in st.abschnitte if b > 0), ende),
                                  pulspegel=(puls or -15.0) + lauter)
        mix = filmorchester.filmmusik(st.sc, sf2, FILM, SENDS, kino, st.grid, 2.5, 2.2, 1.05)
        # Blech, Trommeln und Chor klingen dunkel; damit es funkelt und nicht nur grollt, dürfen die Höhen vor
        hoehen = {"beast": 6.0, "dark": 6.5, "dragon": 4.5}.get(thema, 3.5)
        master = filmorchester.kino_master(mix, -15.5 if stufe == 1 else -15.0, 0.02, 1.5, tiefen=1.0, hoehen=hoehen)
    out_dir.mkdir(parents=True, exist_ok=True)
    dsp.write_ogg(master, SR, out_dir / f"{st.key}.ogg", quality=quality)
    if wav is not None:
        wav.mkdir(parents=True, exist_ok=True)
        dsp.write_wav(master, SR, wav / f"{st.key}.wav")
    info = {"dauer": round(len(master) / SR, 1), "lufs": round(dsp.lufs(master, SR), 2),
            "spitze": round(dsp.true_peak_db(master, SR), 2), "kb": round((out_dir / f"{st.key}.ogg").stat().st_size / 1024)}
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
        probleme = wm.pruefen(st)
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
        print("Musik der Kämpfe geschrieben")


if __name__ == "__main__":
    main()
