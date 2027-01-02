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

## Stand Java (fertig, geschickt am 29.12., 23:37 als 2.0 Vorschau 4)
- **Server:** `entity/creature/zombie/` (`ZombieMotor` ist die Mitte: Werte, Ausholen, Taumeln, Glieder, Kriechen, Tod; `Shambler` tragen die fünf Klassen; `SeveredLimb`, `BilePuddle`, `GraveHands` nicht gespeichert), `entity/combat/moves/ZombieMoves` (die fünf Attacken),
  `entity/combat/Floored` (umgeworfene Spieler). Alte Welten: `ZombieMotor.settle` beim Betreten; umgewandelte Zombies von Minecraft behalten ihren Anteil am Leben (`FarmAnimalConversion.convert`).
- **Client:** `client/renderer/monster/Zombie*` (`ZombieJoints` teilt die gebackenen Modelle, `ZombieAnimator` mischt die Bewegungen, `ZombiePartsLayer` Stümpfe), `JointedArmorModel` für Rüstung.
- **Tempo:** Temperament und Raserei wirken bei Zombies halb so stark (`Family.pace`). Wer eine Tür einschlägt, holt sichtbar aus.
- **Proben:** `ZombieGameTests` (11), Vorführung `zombies` und sechs Filme `film_zombies_*` (`client/dev/ZombieShowcase`, je Film ein Lauf von `java_cloud.sh` mit `BREITE=1280`).

## Bedrock (angefangen 29.12., 23:45, für Bedrock-Addon 1.0.17) – RUHT seit 30.12., 1:06, bis der Nutzer es ausdrücklich sagt
**Stand beim Anhalten (Commit ef194275):** Bild, Verhalten und Kampf sind geschrieben und auf dem Testserver geprüft (`tests/untote.js`, `untote_wandel.js`: Leben 80, 1,71 Blöcke je Sekunde statt 2,28, kriechend 0,89, alle fünf Attacken, Taumeln, abgefallene Glieder, sechs Arten zu sterben,
Umwandlungen, Heilung, Zombies aus einer nachgestellten alten Welt). **Ungeprüft ist die letzte Änderung:** Der letzte Treffer zählt, sobald einer fällt, nicht erst, wenn er vergeht (`countHit` in `core/damage.js`, auch für die Krieger der Reiche). **Es fehlen noch:** diese Prüfung (`untote,untote_wandel,erlegt,monster`),
der volle Bau von 1.0.17 samt `check.py`, Formeln, Gesamtläufe, Umzug von 1.0.16 (Zombies stehen schon in `hinterlassen.js` und `umzug.js`), Ausliefern. Mit in 1.0.17: Mimiken wie Java 1.1.6 samt der Regel mit dem Fels.

**Weg:** Die fünf Zombies bleiben die Wesen von Minecraft (`zombie`, `husk`, `drowned`, `zombie_villager_v2`, `zombie_pigman`), bekommen aber **eigenes Verhalten** wie schon Rind, Schwein und Fuchs (`entity_minds.OWN_MIND`): Nur so gibt es Eigenschaften, die jeder Mitspieler
sieht (was fehlt, welche Gestalt), einen flachen Kasten fürs Kriechen und das richtige Leben. Gruppen und Ereignisse heißen wie bei Minecraft, damit Zombies aus alten Welten sie wiederfinden. Nichts daraus abschreiben: selbst formulieren (`tools/kaw/untote.py`).
1. **Bild** (`tools/kaw/untote.py`): Gelenke in die fertige Geometrie schneiden (`gelenke`), Bewegungen aus `zombie.moves` mit `reichsleute.Motion/animation`, Stümpfe und fehlende Glieder über die Eigenschaft `kingdomsatwar:lost`, Rüstung selbst gezeichnet und mitgeteilt (`hide_armor`,
   Bilder von Minecraft nur über ihren Pfad), abgefallene Glieder, Pfütze und Hände als eigene Wesen.
2. **Verhalten:** Leben 40 (Härte verdoppelt), Tempo gemessen drei Viertel, Umwandlungen, Türen, Reiter, Ausrüstung wie bisher.
3. **Kampf** (`bp/scripts/mobs/untote/`): Ausholen vor dem Treffer, Taumeln, Glieder, Kriechen, fünf Attacken, Tode, umgeworfene Spieler – die Zahlen aus Java.
4. Proben auf dem Testserver, alte Welt, dann die Datei.
