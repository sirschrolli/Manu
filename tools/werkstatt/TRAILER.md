# Trailer für die Mod (Wunsch vom 1.1.2027, 18:05)

Seine Worte, zu einem mitgeschickten Sound (17,3 Sekunden, `noctis_7626415572787465490.mp3`): „Mach dann mit dem Sound ein edit als Trailer für die Mod“

Seine Antworten auf die Karte (18:11):

1. Inhalt: **Drachen** und **Kriege, Burgen und Armeen**. (Nicht gewählt: Schrolli und seine Arenen, Bosse und Monster.)
2. Format: **Quer** (16:9).
3. Stil: **Düster, dann explodiert es** – ruhiger Anfang, ab dem ersten großen Schlag schnelle Schnitte, Zooms, Blitze und Wackeln.
4. Text: **Gar kein Text**, auch kein Name am Ende.

Der Sound (gemessen): tiefer Ton ab 0,0 · Anschwellen von 2,0 bis 3,05 · Loch von 3,05 bis 4,5 · Schläge bei 4,55 (groß), 4,9, 5,67 (Klatschen), 5,95, 6,3, 7,02 (groß), 8,07 (groß, hält an), 9,3, 10,42 (Klatschen), 11,47 (Klatschen), 12,57, 12,95, 13,78 (groß, hält an) · Nachhall und Schwellen um 16,0 · Ende 17,0.

## Fertig und geschickt (1.1.2027, 20:11)

- **Aufnahmen:** `client/dev/TrailerShowcase` (Szenen `trailer_burg, _hort, _feuer, _angriff, _kanone, _luft, _reiter, _zwei, _ende`), gestartet mit `tools/werkstatt/trailer/los.sh KLEIN|GROSS NAME "SZENE -Dkingdomsatwar.shots=film_…"` (klein: Probe, groß: 1080p, 8 bis 12 Minuten). Schlachten laufen jedes Mal anders: nach jeder Aufnahme die Stelle neu aussuchen.
- **Schnitt:** `tools/werkstatt/trailer/schnitt.py PLAN ZIEL.mp4` mit `plan.py` (Wege in Ticks der Aufnahme über Sekunden, Schläge, Lichtstimmungen). Einzelbilder: `probe=ZEIT,ZEIT`; ein Stück allein: `teil=BILD-BILD`. Die Aufnahmen liegen als Verknüpfungen in `clips/` neben dem Programm (nicht im Projekt, auch der Sound nicht: er gehört ihm nicht uns).
- **Lehre:** Bis zum 1.1. bewegten sich in allen Filmen Wesen, Teilchen und Regen nur zwanzigmal in der Sekunde (nur die Kamera lief fließend), weil NeoForges Bildereignis erst nach dem Einsammeln der Wesen kommt. Seit `ShowcaseRunner.FilmClock` gibt die Uhr des Spiels selbst den Zwischenstand vor: alles fließt.
- **Soll er eine andere Fassung wollen** (Hochformat, mit Namen am Ende, andere Szene): nur die Szene neu rechnen und die Stücke ohne neues Rechnen zusammensetzen.
