# Offenes für die nächste Java-Fassung

(Neu angelegt am 28.12.2026, nachdem die Umgebung um 1:20 ausgetauscht wurde. Die alte Liste ist fort; jeder trägt nach, was er noch weiß.)

## Welt und Bauwerke (q-welt)
**Nicht der alte Wortlaut:** Von diesem Abschnitt (27.12., 23:57) kenne ich nur noch die drei Stichworte aus meiner Zusammenfassung, nicht mehr die genauen Stellen. Wer daran arbeitet, muss sie neu suchen.
- Uferdörfer (village_stilt): die Stege zwischen den Häusern.
- Stellen in Bauwerken, an die man nur springend kommt.
- Dorffeste: Seit eine Jahreszeit 32 Tage dauert, wird dasselbe Fest viermal in ihr gefeiert (alle acht Tage). Zu überlegen wäre, ob es sich dann wiederholt anfühlt.

## Bild (q-drachenbild)
Der alte Abschnitt ist fort, seine Punkte weiß ich nicht mehr einzeln. Neu gesehen am 28.12.:
- Erledigt für 1.1.1: Wappenzeichen Schwert schräg, Runen, Kreuze, Halbmond mit Stern und Fünfstern im Kreis aus den Bildern (Commits 5c46f7b0, a206fb89, 925d7947, bbbd5acc, 20070e44, db0feb54, db89a46d, 0035e89f).
- Gesehen und mit Absicht geblieben: gefüllte Fünfsterne (`block/temple/symbol_star`, `mob_effect/star_stride`, Bewertungssterne in Angel- und Küchenbuch, Sternbonbon, Sternfrucht, Seestern, Sternanis-Kekse), das Wurfnetz des Gladiators (`entity/ventor/net`, runde Maschen mit zwei dicken Hauptseilen) und der Zauberring (`entity/spell/ring`, vier dünne Speichen).
- `glass/WindowPattern.java`: Die Kommentare nennen noch „Kreuz: lateinisch“ und „gevierter Schild mit goldenem Kreuz“. Die Bilder zeigen längst einen Baum und einen Schrägbalken.

## Beim Abgleich mit Bedrock gefunden (28.12.)
- Erledigt für 1.1.3: schleichend der ganze Stapel in Braukessel und Feldküche, Fang aus der Falle mit etwas in der Hand (`event/SneakUse`), Ansicht und Grundriss eigener Baupläne spiegelverkehrt (`architect/PlanScan`), Dampf neben dem Topf (`kitchen/KitchenStationBlock`), Punkteanzeige
  über dem Kohl (`client/kitchen/StirGame`), Siebenstern unter den Erzmagiern und auf dem Zauberrad, Blitzzeichen am Magietisch wie eine Rune (`tools/magic_textures.py`).
- Erledigt für 1.1.4 (seine Meldungen vom 28.12., 23:03, 23:23 und 23:36): Mimiken nur noch in Bauwerken (`MimicLairs`), Soldaten gegen Creeper (`DodgeFuseGoal`), keine Zähne an der geschlossenen Truhe (`MimicModel`),
  Zaubertafeln in Truhen nur noch mit 0,0001 % (`ModChestLootProvider.tablets`).
- Erledigt für 1.1.5 (sein Video vom 29.12., 18:11): Das Rezeptbuch hielt jedes verzauberte Buch für das mit Reparatur (`enchant/ExactIngredients`, drei Mixins, Test `fix11_mending_recipe_book`). Dazu im Bestiarium bei der Mimik „in Bauwerken, als Truhe getarnt“
  statt „unter Tage“ (`advancement/Where.CHEST`). **Merksatz:** Minecrafts Rezeptbuch vergleicht nur den Gegenstand, nie, was in ihm steckt; Rezepte mit `DataComponentIngredient` gehen seit 1.1.5 über `ExactIngredients`.
- Erledigt für 1.1.6 (29.12., 21:15): alte Mimiken aus den Höhlen verschwinden, sie kehren nach der Jagd heim, häufiger in Bauwerken. **Wartet auf 1.1.7 oder 2.0** (schon im Hauptzweig): die Regel mit dem gewachsenen Fels (`MimicLairs.rock`; gefunden mit der Zählung `client/dev/MimicCensus`: nur die
  Erzkammern der Zwergenhalle), der Hinweis auf eine andere Fassung auf dem Server (`event/Versions`).
- **Merksatz:** Eine Probe, die `BlockState.useItemOn` ruft, geht am Spiel vorbei. Schleichend mit etwas in der Hand überspringt Minecraft den Block; das sieht nur, wer über `player.gameMode.useItemOn` klickt.
- Acht Fortschritte teilen sich mit einem anderen den Namen („Vom Himmel gefallen“, „Spieglein, Spieglein“, „Ruhe in Frieden“, „Halali“, „Feinschmecker“); in Bedrock heißen sie verschieden (M_geschichte.md, Nr. 6).
- Lauf im Rucksack: Die Parole eines Gefangenen stapelt in Java, in Bedrock nicht (ohne Folgen).

## Proben, die auf langsamen Rechnern umfielen (behoben am 28.12. für 1.1.1)
`fix11_lit_spawners`, `realm_chorus_maw`, `volcano_site` und `triton_defends` warten jetzt auf das, was nebenher gerechnet wird, oder versuchen es noch einmal. **Merksatz:** Der Testserver lässt seine Ticks rennen, Licht und Chunks rechnet er nebenher. Wer darauf wartet, nimmt
`ModGameTests.awaitLoading(…)` in einem `thenWaitUntil` und zählt keine Ticks.

## Übersetzen und Bilder ohne eigene Java-Umgebung
`java_cloud.sh NAME [SZENEN] [SIGNATUREN]` schickt den Arbeitsstand des Hauptordners (ohne ihn festzuschreiben) auf `ci/dev-tools`; dort wird er übersetzt, und eine Vorführung (`client/dev/…Showcase`) macht Bilder. Vier Minuten ohne Bilder, fünf mit. Zurück kommt nur das Protokoll
(`bds/NAME.java.log`) mit den Bildern darin (`bilder_java/NAME/`). `SIGNATUREN`: Klassen, deren Methoden `javap` auflisten soll.
