#!/usr/bin/env python3
"""
Musik der Großen Krönung (seit 2.0) – drei eigene Stücke, gesetzt wie die Musik der Welten (world_music.py) und vom Filmorchester gespielt:

* ``crown/rite`` – „Die Krone“: die Feier im Thronsaal. 75 Schläge in der Minute, ein Takt dauert genau 64 Ticks. Fanfare und Einzug (2 Takte), der Herold spricht (4), die Krone
  wird hereingetragen (3), sie schwebt über dem Haupt (1) – und mit dem elften Takt sitzt sie. Der Ablauf im Spiel (``festival/crown/Rite``) rechnet mit genau diesen Takten.
* ``crown/march`` – „Der Königszug“: ein Marsch in D-Dur, ein Schlag dauert 13 Ticks (so lang wie ein Schritt des Zuges); er beginnt von vorn, solange der Zug unterwegs ist.
* ``crown/night`` – „Feuer über der Stadt“: die Musik zum Feuerwerk. 120 Schläge in der Minute, ein Takt dauert genau 40 Ticks; jede Rakete (``festival/crown/SkyPlan``) platzt auf einen Schlag.

Aufruf (aus dem Projektordner):
    python3 tools/audio/crown_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only rite march night] [--out ORDNER] [--wav ORDNER] [--pruefen] [--keine-json]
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
from world_music import Stueck  # noqa: E402

SR = wm.SR
OUT = wm.OUT.parent / "crown"
GROSS, KLEIN, BECKEN, ANSCHWELLEN = 36, 38, 49, 55


def orchester(st: Stueck) -> None:
    st.spur("trumpet", 56, pan=78, melodie=True)
    st.spur("trumpet2", 56, pan=86)
    st.spur("horns", 60, pan=40, melodie=True)
    st.spur("trombones", 57, pan=84)
    st.spur("tuba", 58, pan=72)
    st.spur("violins", 48, pan=42, melodie=True)
    st.spur("strings", 49, pan=56)
    st.spur("lowstr", 48, pan=74)
    st.spur("bass", 43, pan=80)
    st.spur("choir", 52, pan=64)
    st.spur("harp", 46, pan=30)
    st.spur("flute", 73, pan=52, melodie=True)
    st.spur("bells", 14, pan=60)
    st.spur("timpani", 47, pan=64, schlag=True)
    st.spur("kit", 48, bank=128, drums=True)


def pauke(st: Stueck, b0: float, text: str, vel: int) -> None:
    """„D2:1 A2:1 …“ – einzelne Paukenschläge, r = Pause."""
    b = b0
    for tok in text.replace("|", " ").split():
        p, d = tok.split(":")
        if p != "r":
            st.ton("timpani", b, float(d), n(p), vel + (8 if abs((b - b0) % st.meter) < 1e-6 else 0))
        b += float(d)


# =====================================================================================
# Die Krone
# =====================================================================================

def rite() -> Stueck:
    st = Stueck("rite", "Die Krone", 75.0, 4, 8801)
    orchester(st)
    # 1–2: Fanfare, die Gäste ziehen ein
    ak = st.akkorde("D | A")
    b = st.beat
    st.melodie("trumpet", b, "D4:.75 D4:.25 A4:1 D5:1 F#5:1 | E5:1.5 D5:.5 E5:2", 84, legato=0.9)
    st.melodie("trumpet2", b, "D4:.75 D4:.25 F#4:1 A4:1 D5:1 | C#5:1.5 B4:.5 C#5:2", 72, legato=0.9)
    st.flaeche("horns", ak, 50, 66, 3, 60)
    st.flaeche("strings", ak, 50, 69, 3, 44)
    st.bass("bass", ak, 28, 54)
    st.bass("trombones", ak, 38, 52, quinte=True)
    pauke(st, b, "D2:.75 D2:.25 A2:1 D2:1 D2:1", 74)
    st.wirbel("timpani", b + 6, 2, n("A2"), 40, 76)
    st.ton("kit", b, 2, BECKEN, 78)
    st.weiter(2)
    # 3–6: der Herold spricht; darunter nur Streicher, Harfe und ein Horn
    ak = st.akkorde("D | A/C# | Bm | G")
    b = st.beat
    st.flaeche("strings", ak, 52, 69, 4, 42)
    st.flaeche("choir", ak, 57, 69, 3, 34)
    st.bass("bass", ak, 28, 42)
    st.gebrochen("harp", ak, [0, 1, 2, 3, 4, 3, 2, 1], 0.5, 50, 2.4, 38, 76)
    st.melodie("horns", b, "F#4:2 E4:1 D4:1 | E4:3 C#4:1 | D4:2 C#4:1 B3:1 | D4:3 G4:1", 58, legato=1.0)
    st.atem("horns", b, 4, 84, 108)
    for i in range(4):
        st.ton("timpani", b + i * 4, 1.5, n("D2") if i != 1 else n("A2") - 12, 40)
    st.weiter(4)
    # 7–9: die Krone kommt, Stufe um Stufe höher
    ak = st.akkorde("Em | F#m | G")
    b = st.beat
    st.flaeche("strings", ak, 52, 71, 4, 48)
    st.flaeche("choir", ak, 55, 71, 3, 44)
    st.schwelle("strings", b, b + 12, 84, 116)
    st.schwelle("choir", b, b + 12, 76, 116)
    st.bass("bass", ak, 28, 50)
    st.bass("lowstr", ak, 40, 46)
    st.gebrochen("harp", ak, [0, 2, 3, 4, 5, 4, 3, 2], 0.5, 58, 2.0, 40, 79, dyn=(0.9, 1.2))
    st.melodie("violins", b, "G4:1.5 A4:.5 B4:2 | A4:1.5 B4:.5 C#5:2 | B4:1.5 C#5:.5 D5:2", 62, legato=1.0)
    st.melodie("flute", b, "G5:1.5 A5:.5 B5:2 | A5:1.5 B5:.5 C#6:2 | B5:1.5 C#6:.5 D6:2", 54, legato=1.0)
    for i in range(12):
        st.ton("timpani", b + i, 0.8, n("E2") if i < 4 else n("F#2") if i < 8 else n("G2"), 34 + i * 2)
    st.weiter(3)
    # 10: sie schwebt über dem Haupt
    ak = st.akkorde("Asus4:2 A7:2")
    b = st.beat
    st.flaeche("strings", ak, 55, 74, 4, 58)
    st.flaeche("choir", ak, 57, 74, 3, 56)
    st.flaeche("horns", ak, 52, 67, 3, 56)
    st.bass("trombones", ak, 40, 54, quinte=True)
    st.bass("bass", ak, 28, 58)
    st.melodie("violins", b, "E5:4", 72, legato=1.0)
    st.melodie("flute", b, "E6:4", 58, legato=1.0)
    st.wirbel("timpani", b, 3.9, n("A2"), 34, 104)
    st.wirbel("kit", b + 1, 2.9, KLEIN, 12, 66, rate=10)
    st.ton("kit", b, 4, ANSCHWELLEN, 104)
    for spur in ("strings", "choir", "horns"):
        st.schwelle(spur, b, b + 4, 80, 122)
    st.weiter(1)
    # 11–14: sie sitzt
    ak = st.akkorde("D | G D/F# | Em A | D")
    b = st.beat
    oben = "D5:1.5 E5:.5 F#5:1 A5:1 | B5:1 A5:1 F#5:1 D5:1 | G5:1 F#5:.5 E5:.5 E5:1 C#5:1 | D5:4"
    st.melodie("trumpet", b, oben, 92, legato=0.96)
    st.melodie("trumpet2", b, "A4:1.5 A4:.5 D5:1 F#5:1 | G5:1 F#5:1 D5:1 A4:1 | B4:1 A4:.5 B4:.5 C#5:1 A4:1 | A4:4", 80, legato=0.96)
    st.melodie("violins", b, oben, 78, transpose=12, legato=1.0)
    st.flaeche("choir", ak, 57, 76, 4, 74)
    st.flaeche("horns", ak, 50, 69, 3, 72)
    st.flaeche("strings", ak, 50, 74, 4, 62)
    st.bass("trombones", ak, 38, 68, quinte=True)
    st.bass("tuba", ak, 26, 66)
    st.bass("bass", ak, 26, 66)
    for i, p in enumerate(("D5", "A4", "B4", "D5", "G4", "A4", "D5")):
        st.ton("bells", b + i * 2, 4, n(p), 78)
    pauke(st, b, "D2:1.5 D2:.5 A2:1 D2:1 | G2:1 G2:1 F#2:1 D2:1 | E2:1 E2:1 A2:1 A2:1", 84)
    st.wirbel("timpani", b + 12, 3, n("D2"), 90, 40)
    st.ton("kit", b, 3, BECKEN, 112)
    st.ton("kit", b, 2, GROSS, 110)
    st.ton("kit", b + 8, 2, BECKEN, 84)
    st.ton("kit", b + 12, 3, BECKEN, 108)
    st.ton("kit", b + 12, 2, GROSS, 104)
    st.weiter(4)
    return st


# =====================================================================================
# Der Königszug
# =====================================================================================

def march() -> Stueck:
    st = Stueck("march", "Der Königszug", 1200.0 / 13.0, 4, 8802)
    orchester(st)
    a = "D4:1.5 E4:.5 F#4:1 A4:1 | B4:1.5 A4:.5 A4:1 F#4:1 | G4:1.5 A4:.5 B4:1 G4:1 | A4:3 r:1 | D4:1.5 E4:.5 F#4:1 A4:1 | D5:1.5 C#5:.5 B4:1 A4:1 | G4:1 F#4:1 E4:1 A4:1 | D4:3 r:1"
    a_ak = "D | G D | Em G | A | D | Bm | G A | D"
    mitte = "B4:1.5 C#5:.5 D5:1 B4:1 | A4:3 F#4:1 | G4:1.5 A4:.5 B4:1 G4:1 | F#4:3 r:1 | B4:1.5 C#5:.5 D5:1 E5:1 | F#5:2 D5:1 A4:1 | B4:1 C#5:1 D5:1 B4:1 | C#5:2 A4:2"
    m_ak = "G | D/F# | Em | Bm | G | D | Em | A"
    oben = "F#5:2 A5:2 | G5:2 F#5:2 | G5:4 | E5:3 r:1 | F#5:4 | F#5:2 D5:2 | B4:2 C#5:2 | D5:3 r:1"

    def gang(bars: int, kraft: int, wirbel: bool = True) -> None:
        for i in range(bars):
            b = st.beat + i * 4
            st.ton("kit", b, 1, GROSS, 70 + kraft)
            st.ton("kit", b + 2, 1, GROSS, 58 + kraft)
            if wirbel:
                for t, v in ((1, 52), (1.5, 38), (3, 52), (3.25, 34), (3.5, 42), (3.75, 36)) if i % 2 == 0 else ((1, 52), (2.5, 38), (2.75, 34), (3, 54), (3.5, 44)):
                    st.ton("kit", b + t, 0.3, KLEIN, v + kraft)

    def tiefe(ak, vel: int) -> None:
        for b, d, nm in ak:
            _, bpc, pcs = wm.chord(nm)
            unten = wm.ab(bpc, 28)
            quint = wm.ab(pcs[2], unten + 1)
            t = 0.0
            while t < d - 1e-6:
                st.ton("bass", b + t, 0.9, unten if t % 2 < 0.01 else quint, vel)
                st.ton("lowstr", b + t, 0.85, (unten if t % 2 < 0.01 else quint) + 12, vel - 6)
                t += 1.0

    # 1–2: die Trommeln
    ak = st.akkorde("D | A")
    b = st.beat
    gang(2, 8)
    st.melodie("trumpet", b, "r:2 D4:.5 D4:.25 D4:.25 A4:1 | D5:1 A4:.5 D5:.5 E5:2", 78, legato=0.88)
    st.melodie("trumpet2", b, "r:2 D4:.5 D4:.25 D4:.25 F#4:1 | A4:1 F#4:.5 A4:.5 C#5:2", 70, legato=0.88)
    pauke(st, b, "D2:1 r:1 D2:1 D2:1 | A2:1 r:1 A2:1 A2:1", 70)
    st.weiter(2)
    # 3–10: Hörner und Streicher stellen das Thema vor
    ak = st.akkorde(a_ak)
    b = st.beat
    gang(8, -4)
    tiefe(ak, 54)
    st.melodie("horns", b, a, 76, legato=0.97)
    st.melodie("violins", b, a, 56, transpose=12, legato=0.97)
    st.flaeche("strings", ak, 52, 69, 3, 42)
    st.ton("kit", b, 2, BECKEN, 62)
    st.weiter(8)
    # 11–18: die Trompeten, dazu die Posaunen
    ak = st.akkorde(a_ak)
    b = st.beat
    gang(8, 4)
    tiefe(ak, 62)
    st.melodie("trumpet", b, a, 84, transpose=12, legato=0.92)
    st.melodie("horns", b, "F#4:2 D4:2 | G4:2 F#4:2 | E4:2 D4:2 | E4:3 r:1 | F#4:2 D4:2 | F#4:2 D4:2 | D4:2 C#4:2 | D4:3 r:1", 64, legato=1.0)
    st.flaeche("trombones", ak, 43, 60, 3, 54, bind=False)
    st.flaeche("strings", ak, 52, 71, 3, 48)
    pauke(st, b, "D2:1 r:1 D2:1 r:1 | G2:1 r:1 D2:1 r:1 | E2:1 r:1 G2:1 r:1 | A2:1 A2:1 A2:.5 A2:.5 A2:1 | D2:1 r:1 D2:1 r:1 | B2:1 r:1 F#2:1 r:1 | G2:1 r:1 A2:1 r:1 | D2:1 A2:1 D2:1 r:1", 66)
    st.ton("kit", b, 2, BECKEN, 74)
    st.weiter(8)
    # 19–26: ein weicher Mittelteil, Flöte und Chor
    ak = st.akkorde(m_ak)
    b = st.beat
    gang(8, -14, wirbel=False)
    st.melodie("flute", b, mitte, 70, transpose=12, legato=1.0)
    st.melodie("violins", b, mitte, 58, legato=1.0)
    st.flaeche("choir", ak, 55, 72, 3, 46)
    st.atem("choir", b, 8, 84, 110)
    st.flaeche("strings", ak, 50, 69, 3, 42)
    st.gebrochen("harp", ak, [0, 1, 2, 3, 4, 3, 2, 1], 0.5, 50, 1.8, 38, 76)
    st.bass("bass", ak, 28, 48)
    st.wirbel("timpani", b + 28, 4, n("A2"), 26, 84)
    st.ton("kit", b + 28, 4, ANSCHWELLEN, 88)
    st.weiter(8)
    # 27–34: alle
    ak = st.akkorde(a_ak)
    b = st.beat
    gang(8, 12)
    tiefe(ak, 68)
    st.melodie("horns", b, a, 82, legato=0.97)
    st.melodie("violins", b, a, 70, transpose=12, legato=0.97)
    st.melodie("trumpet", b, oben, 84, legato=0.96)
    st.flaeche("choir", ak, 57, 74, 3, 62)
    st.flaeche("trombones", ak, 43, 60, 3, 60, bind=False)
    st.flaeche("strings", ak, 50, 71, 3, 50)
    st.bass("tuba", ak, 26, 58)
    for i, p in enumerate(("D5", "D5", "B4", "A4", "D5", "B4", "G4", "D5")):
        st.ton("bells", b + i * 4, 3.9 if i != 6 else 1.9, n(p), 66)
    pauke(st, b, "D2:1 r:1 D2:1 D2:1 | G2:1 r:1 D2:1 D2:1 | E2:1 r:1 G2:1 G2:1 | A2:1 A2:1 A2:.5 A2:.5 A2:1 | D2:1 r:1 D2:1 D2:1 | B2:1 r:1 B2:1 F#2:1 | G2:1 r:1 A2:1 A2:1 | D2:1 A2:1 D2:1 r:1", 74)
    for t in (0, 16):
        st.ton("kit", b + t, 3, BECKEN, 96)
    st.weiter(8)
    # 35–37: Schluss
    ak = st.akkorde("G A | D | D")
    b = st.beat
    gang(1, 8)
    st.melodie("trumpet", b, "B4:1 D5:1 E5:1 C#5:1 | D5:4", 88, legato=0.95)
    st.melodie("horns", b, "G4:2 E4:2 | F#4:4", 78, legato=1.0)
    st.flaeche("choir", ak[:3], 57, 74, 3, 64)
    st.flaeche("strings", ak[:3], 50, 74, 4, 56)
    st.flaeche("trombones", ak[:3], 43, 60, 3, 60)
    st.bass("bass", ak[:3], 26, 62)
    st.ton("bells", b + 4, 5, n("D5"), 74)
    pauke(st, b, "G2:1 G2:1 A2:1 A2:1 | D2:2", 80)
    st.ton("kit", b + 4, 3, BECKEN, 100)
    st.ton("kit", b + 4, 2, GROSS, 100)
    st.weiter(3)
    return st


# =====================================================================================
# Feuer über der Stadt
# =====================================================================================

def night() -> Stueck:
    st = Stueck("night", "Feuer über der Stadt", 120.0, 4, 8803)
    orchester(st)

    def treiben(ak, vel: int, muster=(0, 2, 1, 2, 0, 2, 1, 2)) -> None:
        """Die Streicher treiben in Achteln."""
        for b, d, nm in ak:
            _, _, pcs = wm.chord(nm)
            lage = wm.voicing(pcs[:3], None, 52, 69, 3)
            t, k = 0.0, 0
            while t < d - 1e-6:
                st.ton("lowstr", b + t, 0.34, lage[min(muster[k % len(muster)], len(lage) - 1)], vel + (8 if k % 4 == 0 else 0))
                t, k = t + 0.5, k + 1

    def trommeln(bars: int, kraft: int, dicht: bool = False) -> None:
        for i in range(bars):
            b = st.beat + i * 4
            for t, v in ((0, 84), (1.5, 56), (2, 74), (3, 60)) + (((3.5, 62), (0.5, 46), (2.5, 50)) if dicht else ()):
                st.ton("kit", b + t, 1, GROSS, v + kraft)
            for t, v in ((1, 54), (3, 56), (3.5, 42), (3.75, 42)):
                st.ton("kit", b + t, 0.3, KLEIN, v + kraft)

    # 1–4 (Tick 0): ein Horn ruft in die Nacht
    ak = st.akkorde("D | D | G | A")
    b = st.beat
    st.bass("bass", ak, 26, 46)
    st.flaeche("strings", ak, 50, 69, 4, 40)
    st.schwelle("strings", b, b + 16, 60, 112)
    st.melodie("horns", b, "A3:1 D4:1 F#4:2 | E4:1 D4:1 A4:2 | B4:2 A4:1 G4:1 | E4:4", 70, legato=1.0)
    st.ton("timpani", b, 2, n("D2"), 62)
    st.ton("timpani", b + 8, 2, n("G2"), 56)
    st.wirbel("timpani", b + 12, 4, n("A2"), 24, 92)
    st.ton("kit", b + 12, 4, ANSCHWELLEN, 92)
    st.ton("bells", b, 5, n("D5"), 52)
    st.ton("bells", b + 8, 5, n("G4"), 52)
    st.weiter(4)
    # 5–12 (Tick 160): das Thema, auf jeden halben Takt eine Rakete
    thema = ("D5:1 A4:.5 A4:.5 D5:1 F#5:1 | G5:1.5 F#5:.5 E5:1 D5:1 | C#5:1 A4:.5 A4:.5 E5:1 G5:1 | F#5:2 r:1 D5:.5 E5:.5 | "
             "F#5:1 D5:1 G5:1 F#5:1 | E5:1.5 F#5:.5 E5:1 B4:1 | C#5:1 D5:1 E5:1 A4:1 | D5:3 r:1")
    ak = st.akkorde("D | G D | A | D | D G | Em | A | D")
    b = st.beat
    trommeln(8, 2)
    treiben(ak, 62)
    st.melodie("trumpet", b, thema, 88, legato=0.9)
    st.melodie("violins", b, thema, 66, legato=0.95)
    st.flaeche("horns", ak, 50, 67, 3, 62)
    st.bass("trombones", ak, 38, 60, quinte=True)
    st.bass("bass", ak, 26, 62)
    for t, v in ((0, 100), (16, 88)):
        st.ton("kit", b + t, 3, BECKEN, v)
    pauke(st, b, "D2:1 r:1 D2:1 D2:1 | G2:1 r:1 D2:1 D2:1 | A2:1 r:1 A2:1 A2:1 | D2:1 D2:1 D2:1 r:1 | D2:1 r:1 G2:1 G2:1 | E2:1 r:1 E2:1 E2:1 | A2:1 r:1 A2:1 A2:1 | D2:1 A2:1 D2:1 r:1", 72)
    st.weiter(8)
    # 13–16 (Tick 480): es steigt
    ak = st.akkorde("Bm | F#m | G | A")
    b = st.beat
    trommeln(4, 6, dicht=True)
    treiben(ak, 68)
    st.melodie("trumpet", b, "D5:1.5 C#5:.5 B4:2 | C#5:1.5 B4:.5 A4:2 | B4:1.5 C#5:.5 D5:2 | E5:2 A5:2", 90, legato=0.96)
    st.melodie("violins", b, "D5:1.5 C#5:.5 B4:2 | C#5:1.5 B4:.5 A4:2 | B4:1.5 C#5:.5 D5:2 | E5:2 A5:2", 72, transpose=12, legato=1.0)
    st.flaeche("choir", ak, 55, 74, 3, 58)
    st.flaeche("horns", ak, 50, 67, 3, 66)
    st.bass("trombones", ak, 38, 64, quinte=True)
    st.bass("bass", ak, 26, 64)
    st.ton("kit", b, 3, BECKEN, 90)
    st.wirbel("timpani", b + 12, 3.8, n("A2"), 50, 104)
    st.weiter(4)
    # 17–20 (Tick 640): Stille, es regnet Silber
    ak = st.akkorde("G | D/F# | Em7 | A")
    b = st.beat
    st.flaeche("choir", ak, 57, 74, 4, 46)
    st.atem("choir", b, 4, 84, 112, phrase=4)
    st.flaeche("strings", ak, 50, 69, 3, 40)
    st.melodie("violins", b, "D5:4 | F#5:4 | G5:2 B5:2 | A5:4", 56, legato=1.0)
    st.gebrochen("harp", ak, [1, 2, 3, 4, 5, 6, 5, 4], 0.5, 56, 2.2, 43, 86)
    st.bass("bass", ak, 28, 40)
    for i, p in enumerate(("G5", "F#5", "E5", "A5")):
        st.ton("bells", b + i * 4, 3.8, n(p) - 12, 44)
    st.weiter(4)
    # 21–26 (Tick 800): der Drache
    ak = st.akkorde("Dm | Dm | Bb | C | Dm | A")
    b = st.beat
    for i in range(6):
        for t, v in ((0, 96), (0.75, 66), (1.5, 78), (2, 90), (2.75, 64), (3.5, 78)):
            st.ton("kit", b + i * 4 + t, 1, GROSS, v + i * 2)
    treiben(ak, 64, muster=(0, 0, 1, 0, 0, 2, 1, 0))
    st.melodie("horns", b, "D4:1.5 E4:.5 F4:2 | A4:1.5 G4:.5 F4:2 | F4:1.5 G4:.5 Bb4:2 | G4:1.5 A4:.5 C5:2 | D5:2 A4:2 | C#5:4", 86, legato=1.0)
    st.flaeche("trombones", ak, 41, 58, 3, 70, bind=False)
    st.bass("tuba", ak, 26, 66)
    st.bass("bass", ak, 26, 62)
    st.flaeche("choir", ak, 53, 70, 3, 58)
    st.schwelle("choir", b, b + 24, 70, 122)
    st.melodie("violins", b + 16, "A5:2 D6:2 | C#6:4", 74, legato=1.0)
    st.wirbel("timpani", b + 20, 3.9, n("A2"), 46, 112)
    st.wirbel("kit", b + 20, 3.9, KLEIN, 20, 84, rate=8)
    st.ton("kit", b + 20, 4, ANSCHWELLEN, 112)
    st.ton("kit", b, 3, BECKEN, 92)
    st.weiter(6)
    # 27–32 (Tick 1040): die Krone am Himmel; mit dem letzten Schlag alles auf einmal
    ak = st.akkorde("D | Bm | G | Em A | D G | D")
    b = st.beat
    krone = "A5:2 F#5:1 D5:1 | B5:2 F#5:2 | G5:1.5 A5:.5 B5:1 G5:1 | G5:1 F#5:1 E5:1 C#5:1 | D5:2 G5:2 | F#5:4"
    trommeln(4, 12, dicht=True)
    treiben(ak[:5], 72)
    st.melodie("trumpet", b, krone, 94, legato=0.96)
    st.melodie("trumpet2", b, "F#5:2 D5:1 A4:1 | D5:2 D5:2 | D5:1.5 D5:.5 G5:1 D5:1 | B4:1 B4:1 C#5:1 A4:1 | A4:2 B4:2 | D5:4", 82, legato=0.96)
    st.melodie("violins", b, krone, 80, legato=1.0)
    st.flaeche("choir", ak, 57, 76, 4, 76)
    st.flaeche("horns", ak, 50, 69, 3, 74)
    st.flaeche("strings", ak, 50, 74, 4, 62)
    st.bass("trombones", ak, 38, 70, quinte=True)
    st.bass("tuba", ak, 26, 66)
    st.bass("bass", ak, 26, 66)
    for i, p in enumerate(("D5", "A4", "B4", "F#4", "G4", "B4", "E4", "A4", "D5", "G4", "D5")):
        st.ton("bells", b + i * 2, 1.9 if i < 10 else 5, n(p), 76)
    for t, v in ((0, 116), (8, 94), (16, 96), (20, 118)):
        st.ton("kit", b + t, 4, BECKEN, v)
    pauke(st, b, "D2:1 D2:1 D2:1 D2:1 | B2:1 B2:1 B2:1 F#2:1 | G2:1 G2:1 G2:1 G2:1 | E2:1 E2:1 A2:1 A2:1 | D2:1 D2:1 G2:1 G2:1", 84)
    st.wirbel("timpani", b + 20, 2.8, n("D2"), 104, 60)
    st.ton("kit", b + 20, 3, GROSS, 118)
    st.weiter(6)
    return st


STUECKE = {"rite": rite, "march": march, "night": night}
LEVELS = {**wm.LEVELS, "trumpet": -8.0, "trumpet2": -11.5, "horns": -9.5, "trombones": -12.5, "tuba": -15.0, "violins": -10.0, "strings": -14.0, "lowstr": -13.0, "bass": -14.0,
          "choir": -11.5, "harp": -13.0, "flute": -12.0, "bells": -14.0, "timpani": -11.5, "kit": -11.0}
SENDS = {**wm.SENDS, "trumpet": 0.38, "trumpet2": 0.40, "kit": 0.30}
#: Lautheit, Nachhall, Höhen, Tiefen, Abweichungen der Pegel, Ausklang in Sekunden
MISCHUNG = {"rite": (-18.0, 3.4, 3.0, 1.0, {}, 4.0), "march": (-18.0, 2.2, 3.5, 1.0, {"bells": -17.0}, 3.0), "night": (-17.0, 2.8, 4.0, 1.5, {}, 5.0)}


def render(st: Stueck, sf2: Path, out_dir: Path, quality: float, wav: Path | None) -> None:
    import filmorchester
    lufs_ziel, rt60, hoehen, tiefen, extra, nach = MISCHUNG[st.key]
    mix = filmorchester.filmmusik(st.sc, sf2, {**LEVELS, **extra}, SENDS, filmorchester.Kino(), st.grid, nach, rt60, 1.2)
    master = filmorchester.kino_master(mix, lufs_ziel, 0.02, 2.0, tiefen=tiefen, hoehen=hoehen, druck=0.3)
    out_dir.mkdir(parents=True, exist_ok=True)
    dsp.write_ogg(master, SR, out_dir / f"{st.key}.ogg", quality=quality)
    if wav is not None:
        wav.mkdir(parents=True, exist_ok=True)
        dsp.write_wav(master, SR, wav / f"{st.key}.wav")
    print(f"  {st.key} „{st.titel}“: {len(master) / SR:.1f} s ({st.bar} Takte zu {st.sc.seconds(st.meter) * 20:.1f} Ticks), {dsp.lufs(master, SR):.1f} LUFS, "
          f"{(out_dir / (st.key + '.ogg')).stat().st_size // 1024} kB", flush=True)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sf2", type=Path, required=True)
    ap.add_argument("--only", nargs="*")
    ap.add_argument("--out", type=Path, default=OUT)
    ap.add_argument("--wav", type=Path)
    ap.add_argument("--pruefen", action="store_true")
    ap.add_argument("--keine-json", action="store_true")
    ap.add_argument("--quality", type=float, default=4.0)
    args = ap.parse_args()
    for key, bau in STUECKE.items():
        if args.only and key not in args.only:
            continue
        st = bau()
        for z in wm.pruefen(st):
            print("  ", z)
        if not args.pruefen:
            render(st, args.sf2, args.out, args.quality, args.wav)
    if not args.keine_json and not args.pruefen:
        data = json.loads(wm.SOUNDS_JSON.read_text(encoding="utf-8"))
        for key in STUECKE:
            data[f"crown.{key}"] = {"sounds": [{"name": f"kingdomsatwar:crown/{key}", "stream": True}], "subtitle": f"subtitles.kingdomsatwar.crown.{key}"}
        wm.SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
