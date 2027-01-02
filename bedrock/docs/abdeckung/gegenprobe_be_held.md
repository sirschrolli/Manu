# Gegenprobe: Heldenstufe, Talentbaum, Zubehör, Rucksack, Regeln der Welt (be_held)

Geprüft von be_magie am 25.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_held.md`, Satz für Satz gegen README, Java-Quelltext und Addon. Was sich zählen lässt, hat ein
Programm verglichen: alle 379 Knoten (Reihenfolge, 2.537 Punkte, Eltern, Voraussetzung, Stufe, Rang, Wert je Punkt) und alle 107 Schmuckstücke (Platz, Seltenheit, Herkunft, Welt,
Werte, Quelle im Paket) unabhängig aus dem Java-Quelltext gelesen, dazu alle deutschen und englischen Texte und bei jedem Wert, wer ihn verbraucht. Was dabei auffiel, prüft jetzt
`tests/gegenprobe_held.js` (sechs Proben: Schaden, Schutz und Leben, Pfeile, Feld und Erfahrung, Zubehör, jede der 27 Lagen); dazu liefen `held_talente`, `held_zubehoer`,
`held_handwerk`, `held_regeln`, `core`, `effects`, `items` und die Proben der Ausrüstung noch einmal.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Heldenstufe und Talente | rund 90 | **Stärke, Schwung und Glückstreffer zählten doppelt:** Schwertwind, Wirbelschlag, Schockwelle, Belagerungsgeschosse und jede Fähigkeit einer Waffe bekamen den ganzen Zuschlag des Helden noch einmal; jetzt zählt er nur beim Hieb selbst, und der Rundschlag nimmt seinen Teil vom bloßen Hieb. Was Stärke und Arkane Klinge dazugeben, ging an der Rüstung des Gegners vorbei. Der Schlag mit dem Streitkolben aus der Höhe bekam gar keine Stärke. Bogenschießen machte auch Wurfmesser und Dreizack stärker. Schutz vor Feuer und Stürzen hörte bei 80 % auf, in Java geht es bis zur völligen Sicherheit. **Wer die Welt betrat, war geheilt.** Segensglück kam im Dungeon nie an. Jeder Schleim gab gleich viel Erfahrung, ein großer damit rund das Neunfache; der Enderdrache keine. Büsche, Asche und Lavakruste galten als Feld, neu gesät wurde mit der Frucht statt mit dem Samen. | – |
| Herz- und Manakristalle | rund 15 | – | – |
| Regeln: freigegebene Mods, ohne Koordinaten, hart | rund 35 | – | – |
| Art der Welt (Standard, Hardcore, Vampir) | rund 10 | – | – |
| Neu in 1.0 Beta 11: Wünsche aus dem Test | 107 Schmuckstücke mit allen Werten und Quellen, rund 20 weitere | Kleine Sprung- und Schwerkraftwerte (Phasitreif, Wichtelgürtel, Schwebegürtel, Himmelseisenring, Sternenlichtamulett) taten nichts. Ring der Weberin, Skarabäus und Myzelamulett hielten auch das Gift der Bosse ab, obwohl ihr Text das Gegenteil sagt. | – |
| Neu in 1.0 Beta 7: Richtig stark ab 800 | rund 15 | Das Licht der Unsterblichkeit ließ Blutung und Versteinerung stehen. | – |
| Neu in 1.0 Beta 6 und Beta 5 (Teil des Helden) | rund 5 | – | – |
| Neu in 1.0 Beta 4: Kleinode | 20 Kleinode, rund 45 | – | – |
| Neu in 1.0 Beta 3: Seltener und steiler | rund 10 | – | – |
| Neu in 3.9.1: Taste K – der Talentbaum | rund 10 | – | – |
| Neu in 3.9.0: Der riesige Talentbaum | 379 Knoten, 20 Kronen, rund 30 weitere | Pfeilhagel und gesparte Pfeile kannten nur Minecrafts Pfeil; mit Stahl-, Silber-, Feuer-, Widerhaken- und Sternenpfeilen geschah nichts, und bei einem Bogen mit Mehrfachschuss konnte jeder Pfeil den Fächer noch einmal auslösen oder zurückkommen. Jetzt gibt es je Schuss einen Fächer (mit Stärke, Schlag und Flamme des Bogens) und höchstens einen Pfeil zurück, und zwar den richtigen. Ewiger Trank füllte die Tränke der Mod nicht nach, Trauben waren für den Feinschmecker keine Mahlzeit. Sternenauge machte schon den Abendhimmel grell. | – |
| Neu in 3.8.0, 3.7.2 und 3.6.2: die Bäume davor | rund 40 | Das Tempo beim Abbauen wurde zusammengezählt statt malgenommen. | – |
| Zubehör, Rucksack, Streicheln | rund 40 | – | – |

Bewusst so geblieben, weil es in Java genauso ist oder Bedrock es nicht anders hergibt:

- Trankkunde und Ewiger Trank rechnen mit der vollen Dauer: Wie in Java hebt der erste Punkt die Halbierung für alles auf, was man trinkt (seit dem Abgleich vom 26.12.).
- Grüner Daumen lässt Felder, Ranken und Sträucher wachsen, keine Setzlinge.
- Goldregen verdoppelt nicht die eine Münze, die jedes zehnte Monster von Minecraft bei sich trägt.
- Belesenheit zählt jede Erfahrung, die man bekommt, nicht nur Kugeln.
- Welche Rüstung ein Zombie gerade trägt, verrät das Spiel keinem Script: Gegen gerüstete Monster von Minecraft kommt der Zuschlag des Helden ganz an, gegen Spieler und die Wesen der Mod
  durch die Rüstung.

Die Fenster (Baum, Zubehör, Rucksack, Einstellungen) baut be_held gerade um; hier zählt nur, was sie sagen, nicht, wie sie aussehen.
