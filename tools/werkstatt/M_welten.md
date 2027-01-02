# M_welten – Unterschiede Java / Bedrock: Welten, Landschaft, Blöcke, Pflanzen, Bauwerke

Je Zeile: was er sähe · Java · Bedrock · Stand.

## Blöcke
- Alle 701 Blöcke der Java-Mod sind da. Jeder in bis zu 20 Zuständen zweimal gezeichnet (nach den Java-Dateien, nach dem gebauten Paket) und Bild für Bild verglichen: kein falsches Bild, keine falsche Form. Abweichungen nur mit Grund: Mauern (Zustände, die Bedrock zusammenfasst), Erze mit
  Fels von Minecraft darunter, Trophäen (die Figur ist hier Teil des Blocks), Leuchter (die Flamme ist hier Teil des Blocks), Throne und Kokon (einen Hauch gestaucht, Bedrock zeichnet höchstens 30 Pixel hoch).
- **Alle Tore waren stumm** (Schattentor, Feentor samt eigenem Klang `block.fae_portal.ambient`, Leerenriss, Abgrundriss, Gezeitentor, Dungeontor und -ausgang), ebenso Kerzen am Kronleuchter und am Wandleuchter · `block/*/…Block.java` `animateTick`, `playLocalSound` · `blocks/sparkle.js` · behoben
- **Vor den Toren wirbelten nur ein Drittel der Funken** (Java würfelt nahe beim Spieler viel dichter: vor einem Tor 2,7 Züge je Sekunde mit je zwei Funken), im Dungeontor fehlten die Seelen, im Gezeitentor Nautilus-Wirbel und Spritzer, an Fackel- und Kerzenleuchtern Rauch und Flammen, an Altären und
  Siegeln ein Teil ihrer Funken (Elementfunken der Siegelrunen und Sockel, Schmelzfeuer, Sternfeuer) · dieselben Dateien · `blocks/sparkle.js` · behoben

  Beides behoben in 295d3395 (Probe welten_klang grün).

## Tore und Wege
- **Zünden**: Am Leerenriss und am Abgrundriss fehlten die Herzschläge mit Seelen und Lavaspritzern, der Nahklang vor dem Riss, der zweite Schlag beim Aufreißen des Abgrunds; beim Zünden eines Rahmens sprühte halb so viel · `block/voidrealm`, `block/abyss` · `worlds/gates.js` · behoben in a662159e
- **Durchgehen**: Feentor und Gezeitentor klangen wie das Netherportal statt mit eigenem Klang; im Schleier fehlten die Funken und das Leuchten um den Spieler · `worlds/gates.js` · behoben in a662159e (Probe tore: 101 Prüfungen grün)

## Welten
- **Feenreich und Spiegelreich waren nachts finster**: In Java steht dort die Uhr (ewiger Abend), Bedrock hat für eigene Welten keine eigene Uhr · `fae/FaeDimension`, `mirror` · `worlds/light.js` (Nachtsicht unter freiem Himmel, nur nachts) · behoben in a662159e
- Schattenwelt, Leere und Abgrund sind nachts dunkler als in Java (dort fester Lichtwert) · geht nicht: keine eigene Uhr, und Nachtsicht würde den fast schwarzen Himmel dort grell machen.
- **Unter dem Land war nach 14 Schichten Schluss (Urmeer: 7)**: Grundgestein, darunter nichts; keine Höhlen in der Schattenwelt. Und in den Bergen und an den Abgründen brach, wer sich 8 bis 16 Blöcke waagrecht in den Hang grub, ins Nichts durch (gerechnet: an 3,6 % aller Stellen, 22 % der Chunkgrenzen haben
  eine Stufe) · `shadow/ShadowTerrain`, `fae/FaeTerrain` · neu `worlds/depths.js`, `worlds/hollows.js` · in Arbeit: Die Tiefe wächst nach, sobald jemand hinuntergeht, auch in alten Welten

  (Regeln von main: nur in Luft unter der Sohle, je Chunk genau einmal und im Chunk selbst vermerkt, höchstens wenige Millisekunden je Tick, keine Löcher unter Bauwerken)
- **Die Riesen fehlten in allen eigenen Welten**: Große Gewächse suchten sich ihren Platz zuletzt, da war er vergeben. Gerechnet über 25 Schollen je Welt, zustande kamen (vorher -> jetzt): Glimmerriesen 0 -> 76 %, Schattenriesen 2 -> 71 %, Kristallriesen 1 -> 8 Stück, große Splitternadeln 1 -> 6 Stück,
  Pilzgruppen 0 -> 72 %, Korallenbäume 25 -> 74 %; auch die Wälder waren dünner (Schattenbäume 43 -> 53 %, dazu die Riesen) · placed_feature der Welten · `worlds/flora.js` · behoben in 8ea3648d (Probe bewuchs grün)
- **Unter den Bäumen blühte es wie auf der Wiese**: Java misst von oben, auf ihr Laub; dort beginnt kein Grüppchen. In Bedrock warf Laub keinen Schatten (sein Zustand „waterlogged=false“ galt als Wasser), der Halbmesser war 1,7 statt 3,6, bei den Riesen 3 statt 7 Blöcke ·
  `tools/kaw/flora.py` (`roof`) · behoben in 8ea3648d (Probe bewuchs grün: im Freien 10 bis 16 Pflanzen je hundert Säulen, unter Kronen 3 bis 6)
- **Die violetten Riesenpilze fehlten ganz** (Violettglocke, der höchste, in Java jeder dritte): Von zwölf Mustern des Exports waren die sechs „ordentlichsten“ genommen, fünf blaue und ein rosafarbener · `fae/feature/GiantMushroomFeature` · `tools/kaw/flora.py` (je Farbe zwei) · behoben in 8ea3648d
- Werte aller 701 Blöcke gegen die Java-Ausgabe: Härte, Werkzeug, Sprengfestigkeit, Rutschen, Licht und Klangart stimmen alle; Beute gleich bei 644 von 650, die übrigen sechs macht ein Script oder ein Zustand (reifes Getreide, Käse, Buntglas).

## Bauwerke
- Vorlagen gegen Java, Zelle für Zelle (`vergleiche_java.py`): Bauwerke 2096, Kampfwelten 11, Generator 216, Siedlung 264, Dungeon 16 Vorlagen: 0 unerklärte Abweichungen in 12 Mio. Zellen, 0 falsche Übersetzungen, Beute, Wesen, Text und Farben stimmen.

## Fremde Bereiche (nur gemeldet)
- Noctuas Kokon: beim Aufreißen fehlen WOOL_BREAK 2.0/0.6, SNIFFER_EGG_CRACK 2.0/0.7 und 20 Wölkchen · `block/fae/MothCocoonBlock.awaken` · `boss/welten/lairs.js` (Bosse)

## Werkzeuge
- `vergleiche_java.py --was gewaechse` brach ab (Vorlagen mit Gegendnummer „shadow_tree_land2_0“): behoben, 617 Vorlagen, 525 Zelle für Zelle wie in Java, 0 unerklärt.
- `schau.py`: Blöcke mit Zahlenbereichen (Grenzstein) und Bedingungen mit „true“ (Trittplatte) brachen ab: behoben.
