# Funde b13-wesen (Bedrock 1.0.13, Teil D: Kobold, Mimik, Zähmen)

Arbeitsbaum `/home/claude/werk/agenten/b13-wesen`, Zweig `agent/b13-wesen`. „Gemessen“ heißt: Mojangs Server in der Cloud. Der erste Lauf (begl_1) stammt von vor dem Rechnertausch um 1:20;
sein Protokoll lag noch bei GitHub (Lauf 52193734495).

## 1. Kobold (Commit 72d149df)
- **Vorher:** Er schlich Spielern nach und erstarrte, wenn man hinsah. Im schmalen Gang suchte er Fluchtplätze nur neun Blöcke weit in sieben Richtungen; lag dort Fels, blieb er stehen.
- **Jetzt:** wie `Kobold.java` 1.1. `core/walk.js: escape` sucht statt eines Ziels den Platz, der am weitesten weg ist, ohne dicht am Verfolger vorbeizuführen; `walkAlong` geht den Weg, ohne stehen zu bleiben.
- **Gemessen (begl_1):** 4,89 / 5,5 / 6,99 Blöcke je Sekunde (Java 4,9 / 5,5 / 6,4; der Schlag stößt ihn zusätzlich voran), keine Pause im Rennen, Griff im Vorbeirennen, Fackel im Vorbeirennen, Suche 0,75 ms.
- **Fehler aus begl_1, behoben, noch ungeprüft:** Am Ende eines ringsum geschlossenen Gangs blieb er stehen (alle Plätze waren gleich viel wert). Jetzt rennt er hin und her oder am Verfolger vorbei.

## 2. Kobold und Mimik unter Tage (Commit 72d149df)
- `mobs/beasts/depths.js` (Takt wie `CavePace`), `burrows.js` (Kobold), `lairs.js` (Mimik). Gerechnet: alle 4,01 und alle 7,45 Minuten, wenn man immerzu unterwegs ist und sich ein Platz findet.
- Die vier Fehler von `tiefe_plaetze` in begl_1 halte ich für Fehler der Probe: Die Wegsuche merkt sich Blöcke 100 Ticks lang und kannte den eben gebauten Gang nicht. Im Spiel hätte aber auch ein Kobold in einem
  eben erst zugebauten Block auftauchen können; darum sieht `floor()` jetzt direkt an den Blöcken nach. Ungeprüft.
- **Menge:** Das Gewicht des Kobolds ist in Java 1.1 viermal so hoch. In Bedrock ersetzt das Spiel jeden Fehlenden nach einer Sekunde; Kobold und Mimik zählten in `mobs/lamplight.js` nicht mit, es stünden also
  fast immer drei in jeder Höhle. Jetzt zählen sie wie in Java zur Menge der Ungeheuer und brauchen Dunkelheit. Aus dem Quelltext geschlossen, nicht gemessen.
- **Dungeontruhen:** jede zwölfte ohne Fluch (`stray`). Dabei gefunden: Eine mit dem Gewölbeschlüssel geöffnete Truhe konnte unter dem Fluch „Truhenmonster“ zur Mimik werden, und die Beute des Schlüssels war weg.
  In Java geht das nicht. Behoben (`dungeon/rooms.js`, `loot.js: holds`). Ungeprüft.

## 3. Zähmen (Commits 75162509, 175b2c79; noch nichts davon gemessen)
- `companions/taming.js`: Zahlen aus `Taming.java`, der Fortschritt steht am Tier (`kaw:taming`).
- Minecrafts Katze, Papagei, Nautilus: Klick vorher abgefangen, Futter abgezogen, Rauch oder Herzen. Wolf 10 bis 20 Knochen (wie `WildWolf`; wer schon gefüttert ist, behält seine Zahl).
- Reittiere: `world.beforeEvents.entityTamed` (stabile Schnittstelle 2.12) lässt sich abbrechen, genau wie `AnimalTameEvent`. Offen, was das Spiel danach mit Reiter und Gemüt macht: Probe `zaehmen_ritt_roh`.
- Kamel und Kamelhusk braucht man weder in Java noch in Bedrock zu zähmen.

## Für Java (nur gelesen, nicht geprüft)
- `Taming.onOffer` zieht mit `stack.consume(1, player)` ab. Füttert jemand einen wilden Nautilus aus einem Kugelfischeimer, ist vermutlich der ganze Eimer weg, ohne Wassereimer zurück. In Bedrock kommt er zurück.
