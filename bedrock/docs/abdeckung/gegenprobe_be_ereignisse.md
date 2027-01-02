# Gegenprobe: Himmel, Jahreszeiten, Vampire, Geister (geprüft von „gegenstaende“, 23.12.)

Hier zählen Zahlen, Zeiten, Orte und Verhalten, die sich in Scripts, Tabellen und JSON nachsehen lassen; wie etwas aussieht, habe ich nicht beurteilt. Was
behoben ist, deckt die Probe `tests/gegenprobe.js` ab.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 3.7.4: Waldbrand | 11 | – | – |
| Neu in 3.7.3: Seltene Sternbilder | 8 | – | – |
| Neu in 3.7.1: Vulkanausbruch | 9 | – | – |
| Neu in 3.7.0: Sonnenfinsternis | 9 | – | – |
| Neu in 3.6.4: Sternbilder | 7 | – | – |
| Neu in 3.6.1: Die Wahrsagerin | 16 | – | – |
| Neu in 3.5.2: Die Wilde Jagd | 8 | – | – |
| Neu in 3.3.11: Das Geisterdorf | 6 | Eine Glocke, die über Hebel und Draht läutet, hörten die Geister nicht (26.12., `tests/abgleich_rest.js`) | – |
| Neu in 3.3.10: Die verschollene Expedition | 5 | – | – |
| Neu in 3.3.8: Sandstürme und wandernde Dünen | 5 | – | – |
| Neu in 2.4.3: Dorffeste | 12 | – | Ob auch die Siedlung des Spielers feiert, fragt das Fest nach, aber niemand antwortet (`festival_places`, be_siedlung) – in Java feiern nur Dörfer, darum ist es kein Fehler |
| Neu in 2.4.2: Sternschnuppen und Meteoriten | 16 | – | Meteoriten fallen ab 48 statt ab 60 Blöcken: Bei kleiner Sichtweite ist weiter draußen kein Land geladen (so gewollt) |
| Neu in 2.4.1: Jahreszeiten | 8 | – | – |
| Neu in 2.4.0: Blutmond | 14 | Im Zelt ließ sich die Blutmondnacht verschlafen | – |
| Neu in 2.3.3: Vampire im Sarg | 5 | – | – |
| Neu in 2.3.0: Blutpfad | 9 | – | – |
| Neu in 2.2.4: Vampire behalten ihre Heldenkraft | 3 | – | – |
| Neu in 2.1.1: Fledermausgestalt | 13 | Als Fledermaus konnte man Heldenfähigkeiten einsetzen | – |
| Neu in 2.1: Kinder der Nacht | 6 | – | – |

Außerdem quer durch alle Themen nachgesehen:

- **Schnittstelle:** Alle Scripts gegen die Beschreibung der stabilen Schnittstelle geprüft (Typen aus der Dokumentation, `tsc`): Keins benutzt ein Mitglied, das es
  dort nicht gibt oder das noch nicht freigegeben ist – außer der Abfrage des Ziels beim Enderman (behoben) und einer wirkungslosen beim Dungeonfluch „Der
  Gezeichnete“ (`dungeon/curses/group.js`, schadet nicht).
- **Nachrichten:** Jede Frage und jede Meldung zwischen den Themen hat jetzt jemanden, der antwortet oder sie sendet. Gefehlt hatte auch „sky_mood“: Der gemalte
  Himmel flammt jetzt beim Zorn des Weltenfressers auf und geht mit den Gestalten des Schöpfers mit.
- **Benutzen:** Zu jedem der 49 Gegenstände und zu jedem Block, der in Java beim Benutzen etwas tut, gibt es ein Script. Gefehlt hatte das Wechseln der Münzen.
