# Funde b13-wesen (Bedrock 1.0.13, Teil D: Kobold, Mimik, Zähmen; danach Abgleich mit Java 1.1)

Arbeitsbaum `/home/claude/werk/agenten/b13-wesen`, Zweig `agent/b13-wesen`. „Gemessen“ heißt: Mojangs Server in der Cloud, mit simulierten Spielern.

## Läufe
| Lauf | Was | Ergebnis |
|---|---|---|
| b13_wesen_1 | besondere, begleiter_tiere, begleiter_reiten, dungeon_flueche, java_gleich, lampenlicht … | alles grün bis auf fünf Zeilen in zwei Proben, beides Fehler der Proben |
| b13_wesen_4 | tiefe, zaehmen | 347 gut, 0 schlecht |
| b13_wesen_5 | begleiter_reiten, dungeon_flueche, dungeon_beute, gefaehrten_*, reiter_teleport, hand_*, walk*, erste_schritte | 665 gut, 0 schlecht |
| b13_wesen_6 | tiefe (mit tiefe_zu_zweit) | 37 gut, 0 schlecht |
| b13_wesen_8 | bossgeruest, dungeon_rueckweg, gear_schutz, held_talente, items, krieg_herrschen, krieg_lager, krieg_soldaten | 325 gut, 1 schlecht: Probe `insel`, unter dem Goldblock wird Gras zu Erde (berichtigt, 19861628, danach nicht noch einmal gelaufen) |
| b13_wesen_10 | java_elf (Abgleich), tore, mehrspieler_kommen, kampfwelt, gegenprobe_kampfwelt, dungeon_mirror | 218 gut, 0 schlecht |

## 1. Kobold (72d149df)
- Rennt immer davon, wie `Kobold.java` 1.1. **Gemessen:** im Hof 198 von 200 Ticks in Bewegung, im geschlossenen Gang 200 von 200; 4,9 / 5,5 / 7,0 Blöcke je Sekunde (Java 4,9 / 5,5 / 6,4, der Schlag stößt ihn zusätzlich voran).
- `core/walk.js: escape` sucht den Platz, der am weitesten weg ist, ohne dicht am Verfolger vorbeizuführen; `walkAlong` geht den Weg, ohne stehen zu bleiben. Kosten der Flucht: 1,3 ms.

## 2. Kobold und Mimik unter Tage (72d149df, 75698769)
- `mobs/beasts/depths.js` (Takt wie `CavePace`), `burrows.js`, `lairs.js`. **Gemessen:** der Takt gibt Kobold alle 4,0 und Mimik alle 7,5 Minuten frei; zwei Freunde im selben Gang bekommen zusammen je genau eine.
- Findet sich kein Platz, wird erst nach 30 Ticks wieder gesucht (Java: jede Sekunde). Alle 1089 Plätze anzusehen kostet 34 ms, verteilt auf 55 Schritte.
- **Nur gerechnet:** wie oft man ihnen in echten Höhlen begegnet. **Nur aus dem Quelltext geschlossen:** dass das höhere Gewicht die Höhlen nicht überfüllt (Kobold und Mimik zählen jetzt in `mobs/lamplight.js` mit).
- Dungeontruhen: jede zwölfte ohne Fluch. Dabei gefunden und behoben: Eine mit dem Gewölbeschlüssel geöffnete Truhe konnte unter dem Fluch „Truhenmonster“ zur Mimik werden, die Beute des Schlüssels war weg.

## 3. Zähmen (75162509, 175b2c79, 6611f008)
- `companions/taming.js`: Zahlen aus `Taming.java`, der Fortschritt steht am Tier (`kaw:taming`, `kaw:temper`).
- **Reittiere:** `world.beforeEvents.entityTamed` lässt sich abbrechen wie `AnimalTameEvent`. Bedrock selbst zähmte Pferde nach 1 bis 7 Ritten und entscheidet immer erst nach 60 Ticks. Jetzt entscheiden wir nach 18 bis 50 Ticks,
  mit Gemüt ab null. **Wirklich geritten:** Pferd 14, Esel 16, Lama 11, Mammut 20. Eine Probe wacht darüber, dass das Spiel uns nicht zuvorkommt.
- **Wildkatze:** `minecraft:trusting` nimmt nach dem ersten Erfolg nichts mehr an, darum zählen wir selbst bis drei.
- Kamel und Kamelhusk braucht man weder in Java noch in Bedrock zu zähmen.
- **Mit Absicht anders:** Beim Wolf zeigt Bedrock dieselben Hinweise wie bei den übrigen Tieren; der wilde Nautilus gibt den Wassereimer zurück.
- **Nicht messbar:** echte Klicks an Geräten (Testspieler lösen `playerInteractWithEntity` nie aus); der Tipp mit Futter am Handy.

## 4. Abgleich: Was Java 1.1 außerhalb der Wünsche bekam (37572025, 2388d594)
**Schwerer als der Abgleich selbst, dabei gefunden:** Mit einem zahmen Papagei auf der Schulter ließ Bedrock niemanden per Script in eine andere Welt („needs to dismount passengers before teleporting to a different dimension“), auch
noch in dem Tick, in dem der Papagei absteigt. Betroffen waren alle eigenen Tore, der Spiegel, der Dungeon, das Zusehen, die Kampfwelten und der Sprung des Spielleiters. `core/riding.js: offShoulders` (wartet zwei Ticks) und
`lightly` (wo nicht gewartet werden kann) stehen jetzt vor jedem dieser Wege. **Regel:** vor jedem `player.teleport(…, { dimension })` erst `await offShoulders(player)`, dann `dismount(player)`.
**Gemessen mit Papagei:** das Schattentor und die Kampfwelt. Dungeon, Spiegel, Zusehen und Spielleiter benutzen denselben Baustein, sind mit Papagei aber nicht eigens gemessen.

- **Geworfene Waffen** (`items/shots.js: thrownGear, glimpseOf, deflect`): Minecrafts Dreizack verrät einem Script nicht, was an ihm hängt; wir merken es uns beim Wurf. Am Spiegelschild und an den Augenringen wurde er durch einen
  neuen ersetzt (Name und Verzauberungen fort), jetzt prallt er selbst ab. Treffen kann er seinen Werfer dabei nicht (in Java schon).
- **Ende einer Kampfwelt:** Was noch steckt, kommt mit der Beute heim. Die Beute wird erst beim Übergeben gezählt: Vorher konnte man ein Stück aufheben, während daheim noch das Land lud, und bekam es doppelt.
- **Geliehene Soldaten:** `promote` prüft `me.lent`. Vorher bekam der Entleiher beim Ausbilden das Rüstzeug des Verleihers.
- **Heerbann:** `men.js: returnGear`, wenn der Tag um ist.
- **Chronik:** `hint.rule_together` und `hint.friend_crowned`, sobald jemand mitspielt. Hat ein Freund schon eine Siedlung, nennt ihn der nächste Schritt weiter beim Namen.
- **Odem:** schont Gefangene (`companions/dragon/breath.js`, eine Zeile).
- **Bauwerke:** Der Export ist vom 26.12., die Änderungen in Java vom 27.12. Karawanserei, Kettenfeste, Raubritterburg und Lampenschalen der Arkansphäre berichtigt schon `tools/kaw/pflege_orte.py`; neu dort: die Koppeltore der Hortfeste.
  Der Dungeon wird aus dem Java-Quelltext übersetzt und hat die neue Kopffreiheit (geprüft im gebauten Paket).
- **Schmieden, mit Absicht anders:** Die goldene Mitte ist in Java seit 1.1 breiter (0,068 bis 0,060; hier 0,046). Dafür zählt hier die beste von drei Stellen eines Ticks, und auf langem Weg werden die Felder breiter: Gerechnet gelingt
  einem mittleren Spieler über einen Realm jedes zweite legendäre Stück, in Java gut vier von zehn. Im eigenen Spiel ohne Verzug etwa jedes dritte.

## Für Java (nur gelesen, nicht geprüft)
- `Taming.onOffer` zieht mit `stack.consume(1, player)` ab. Füttert jemand einen wilden Nautilus aus einem Kugelfischeimer, ist vermutlich der ganze Eimer weg, ohne Wassereimer zurück. In Bedrock kommt er zurück.
