# Version 2.0, Teil 2: Die Zombies

Angefangen am 29.12.2026, 21:55. Java zuerst, Bedrock danach. Erst ein Film der Bewegungen in den Chat (so zugesagt), dann die Java-Datei.

## Sein Auftrag (wörtlich, 29.12., 21:53)
„Und jetzt mach mit der v2.0 weiter unzwar möchte ich das zombis neue Animationen haben dadurch auch langsamer sind aber mehr Leben haben zudem sollen nur Zombies eigene Attacken haben“

## Seine Wahl (Karten, 29.12., 21:57)
- **„Nur Zombies eigene Attacken“ heißt:** Zombies bekommen ganz eigene, die kein anderes Monster kann. Die anderen Monster behalten ihre.
- **Welche:** alle vier Gruppen – normale Zombies (Wiedergänger, auch die untoten Dorfbewohner), Mumien, Ertrunkene (Wasserleichen), Zombie-Piglins (Moderborstlinge).
- **Tempo:** etwas langsamer, **drei Viertel so schnell wie heute** (gemessen in Blöcken je Sekunde, nicht am Attribut: Das Tempo wächst mit dem Quadrat des Attributs, also mal 0,866).
- **Leben: 80** (bisher 40; das Attribut 40 mal 2 durch `Hardness`). Kinder behalten 40 (von mir so entschieden: schnell und klein, 80 wäre zu viel; ihm sagen).
- **Attacken:** Umwerfen, Galle spucken, Arm abreißen und werfen, Hände aus dem Boden, Die Horde rufen, Weiterkriechen (ohne Beine). **Nicht gewählt:** Festkrallen und Beißen, Noch einmal aufstehen.
- **Gang:** Ein Bein schleift nach, Zucken und Rucken. **Nicht gewählt:** Arme erst hoch, wenn sie dich sehen; jede Art geht anders.
- **Treffer:** Er taumelt zurück, Körperteile fallen ab, verschiedene Tode. **Nicht gewählt:** umfallen und wieder aufstehen.
- Es bleibt bei seinem Wunsch aus 1.0 Beta 8: Jedes Monster beherrscht genau **einen** besonderen Angriff (ausgewürfelt); Taumeln, Körperteile und Kriechen haben alle.

## Bauplan
1. **Bewegungen:** `tools/entitygen/zombies/` – eigenes Gerüst mit den Maßen der Zombies (`rig.py`; die Sprache der Bewegungen kommt aus `rulers/moves.py`), `clips.py`, Film mit `film.py`, Ausgabe als `assets/kingdomsatwar/zombie/zombie.moves` (gelesen von `RulerMotion`).
2. **Bild:** Die Bilder (Texturen) bleiben, wie sie sind. Das Modell bekommt beim Laden Gelenke: Leib, Arme und Beine werden an Hüfte, Ellbogen, Knie und Knöchel geteilt (`client/model/monster/…`), auch bei Rüstung, Kindern, untoten Dorfbewohnern und Moderborstlingen.
3. **Kampf (Server):** Attribute, Taumeln, Verlust von Arm und Beinen, Kriechen, fünf neue `MoveKind`, Tode.
4. Klänge, Tests, Vorführung, Bilder, README.
