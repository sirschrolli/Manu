#!/usr/bin/env python3
"""speicher.py PROTOKOLL… – wie viel Speicher die Skripte halten und was davon wächst (Zeilen „[KAW] SPEICHER …“ der Probe tests/lang/speicher.js).

Beides zählt auch, was niemand mehr braucht: Aufgeräumt wird erst, wenn genug zusammengekommen ist. Ob wirklich etwas wächst, sagen darum die Täler: Aus jedem
Drittel des Laufs steht hier der kleinste Wert. Einträge in Map und Set nennt die Aufstellung nirgends; sie stecken nur im Unterschied zwischen „belegt“ und „benutzt“. Ab 100 MB warnt der Server, bei 250 MB speichert er und schließt die Welt."""
import re
import sys

ROW = re.compile(r"\[KAW\] SPEICHER ([\d.]+) benutzt ([\d.]+) belegt ([\d.]+) Grenze (-?[\d.]+) \| Objekte (\d+)k ([\d.]+), Eigenschaften (\d+)k ([\d.]+), Texte (\d+)k ([\d.]+), "
                 r"Namen (\d+)k ([\d.]+), Funktionen (\d+)k ([\d.]+) \(Code ([\d.]+)\), Reihen (\d+)k, schnelle (\d+)k mit (\d+)k Werten \((\d+) ms\)")
NAMES = ["Minute", "benutzt", "belegt", "Grenze", "Objekte Tsd.", "Objekte", "Eigenschaften Tsd.", "Eigenschaften", "Texte Tsd.", "Texte", "Namen Tsd.", "Namen", "Funktionen Tsd.", "Funktionen", "Code",
         "Reihen Tsd.", "schnelle Tsd.", "Werte Tsd.", "ms", "Maps, Verschnitt"]


def main(files) -> int:
    for file in files:
        text = open(file, encoding="utf-8", errors="replace").read()
        rows = [[float(n) for n in found] for found in ROW.findall(text)]
        rows = [[*row, row[2] - row[1]] for row in rows]
        print(f"== {file.split('/')[-1]}: {len(rows)} Messungen, Warnungen des Servers: {text.count('High memory usage')}")
        if not rows:
            continue
        third = max(1, len(rows) // 3)
        parts = [rows[1:third + 1] or rows[:1], rows[third:2 * third] or rows[-1:], rows[2 * third:] or rows[-1:]]
        print(f"   {'':20s}{'zu Beginn':>10s}{'Täler: 1.':>11s}{'2.':>8s}{'3. Drittel':>11s}{'zuletzt':>9s}{'höchstens':>11s}")
        for i, name in enumerate(NAMES):
            if name in ("Minute", "Grenze", "ms"):
                continue
            low = [min(row[i] for row in part) for part in parts]
            grows = "   WÄCHST" if low[2] > low[1] * 1.03 and low[1] > low[0] * 1.03 and low[2] - low[0] > 1 else ""
            print(f"   {name:20s}{rows[0][i]:10.1f}{low[0]:11.1f}{low[1]:8.1f}{low[2]:11.1f}{rows[-1][i]:9.1f}{max(row[i] for row in rows):11.1f}{grows}")
        print(f"   Zählen dauerte höchstens {max(row[-2] for row in rows):.0f} ms")
        peaks = re.findall(r"SPEICHER SPITZE ([\d.]+) belegt ([\d.]+) benutzt ([\d.]+)", text)
        if peaks:
            print("   neue Höchststände: " + ", ".join(f"{size} MB bei Minute {at}" for at, size, _ in peaks))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
