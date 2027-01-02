# NEU, 23:29 – die Wunschliste des Nutzers für 1.1 (geht vor allem anderen)

> (28.12., 1:30: nach dem Tausch des Rechners aus dem Verlauf von b13-schloss wieder hingeschrieben, wörtlich. Meine Ausgabe war auf 80 Zeilen begrenzt und hörte vorher auf, also ist es wohl das ganze Blatt.)

Wörtlich: „Ja unzwar sind die Tage zwischen den Jahreszeiten zu kurz unzwar viel zu kurz. Zudem schmilzt der Schnee und das Eis nicht wirklich schnell und der ist bis zum nächsten Winter immernoch da (probiere das auch
rückwirkend zu machen). Zudem will ich auch das alle Essens Sachen die man kochen muss oder herstellen kann über kochblöcke herstellen muss. Zudem sollen Blutmondsplitter seltener sein. Spawner sollen auch bei Licht spawnen. Die Kobolde
sollen permanent weg rennen und die spawnen viel zu selten. Die mimik spwant auch viel zu selten. Man soll Fässer (die Vanilla) mit einen Schloss (craftbar) zuschließen können und man soll jedes Mal eine 4stellige pin eingeben müssen die
man vorher ausgewählt hat. Zudem ist der wegkompass etwas verbugged weil dort innendrinne der Kompass nie die richtige Richtung zeigt. Im Urmeer sollen keine Boote mehr exestieren und die die es schon gibt gehen unter. Alle mobs die man
zähmen kann kann man zu einfach zähmen das soll schwerer sein. Zudem möchte ich das man für Reperatur als Verzauberung quasi wie beim Armor Trimm ein Rezept hat um es zu verdoppeln. Man braucht ein Verzaubertes Buch ohne enchants (das stellt
man mit 8 Goldmünzen und einen Buch in der Werkbank her (Buch in der Mitte Goldmünzen drum herum) dann muss man das Buch ohne irgend eine Verzauberung in die Mitte machen das Reperatur Buch dadrüber und auf alle anderen slots xp Flaschen.“

Zugesagt habe ich ihm (23:33): 32 statt 8 Tage je Jahreszeit (einstellbar) · Schnee und Eis tauen zügig, alte Reste verschwinden, sobald man in die Gegend kommt · alles Essen nur noch an den Kochstellen, auch Minecrafts eigenes; Ofen und
Werkbank machen kein Essen mehr · Splitter deutlich seltener · Spawner auch bei Licht · Kobolde rennen immer weg, viel öfter, Mimik auch · Fass-Schloss mit 4-stelliger PIN bei jedem Öffnen · Wegkompass zeigt richtig · Urmeer ohne Boote ·
Zähmen etwa dreimal so schwer · Reparatur-Buch verdoppeln genau nach seinem Rezept.

**Zeit:** jeder Teil einzeln festgeschrieben und gemeldet, erster Teil möglichst bis 0:15, alles bis **1:05**. Danach laufen Datengenerierung, alle Spieltests und Bilder; Auslieferung gegen 2 Uhr. Schreibt zu jedem Teil einen kleinen Spieltest
(eigene Klasse je Helfer: `Fix11Welt…`, `Fix11Wesen…`, `Fix11Kueche…`, `Fix11Schloss…GameTests`, in `ModGameTests` mit einer Zeile angemeldet – Muster `Fix11GameTests`). Texte in einer eigenen Lang-Klasse (Muster `SeasonLang`,
`KitchenLang`), damit ihr euch in `ModLanguageProvider` nicht in die Quere kommt. Alles für Server UND Client, mehrere Spieler, bestehende Welten.

## q-welt: Jahreszeiten, Tauen, Spawner, Boote im Urmeer
- **Länge:** `Seasons.DAYS` (8) wird Einstellung `seasonDays` in `ModServerConfig` (Standard 32, 4 bis 120; prüfe, dass der Client den Wert kennt – beide rechnen die Jahreszeit aus der Uhr). Bestehende Welt: Beim ersten Start mit 1.1 darf die
  Jahreszeit NICHT springen – die laufende geht an derselben Stelle weiter (Tag 3 von 8 → Tag 12 von 32), dafür ein gespeicherter Versatz an der Oberwelt, der auch zum Client kommt. Alles nachsehen, was auf 8 Tagen beruht
  (Feste, Vollmond, Angelwettbewerb, Umfärben in den ersten Tagen, Texte „von Vollmond zu Vollmond“, Befehl, Anzeige „Tag x von y“). Feste sollen dadurch nicht viermal so selten werden, wenn sie je Jahr kommen: sinnvoll verteilen.
- **Tauen:** Ist es warm genug, taut in ALLEN geladenen Chunks um die Spieler (nicht nur acht Stellen je Blick) alles binnen etwa zehn Spielminuten: Schnee Schicht um Schicht, Eis zu Wasser. Chunks, die außerhalb des Winters geladen werden, sind
  sofort frei (rückwirkend, auch in alten Welten – jede Spalte des Chunks einmal, sparsam gerechnet: nur wo die Oberfläche Schnee oder Eis ist, ohne Nachbar-Stürme, verteilt über Ticks). Nur Landschaften, die die Jahreszeit spüren und wo es gerade
  warm genug zum Regnen ist; ewiger Schnee in Bergen und kalten Ländern bleibt. Nur `SNOW` und `ICE` an der Oberfläche (auch unter Laub), nie Schneeblöcke, Packeis, Blaueis. Schau, was im Winter in der Mod sonst noch Schnee legt.
- **Spawner auch bei Licht:** alle Spawner (Minecrafts und unsere, nicht nur dein Gewölbe): `MobSpawnEvent.SpawnPlacementCheck` und `PositionCheck` bei `EntitySpawnReason.SPAWNER` – nur die Lichtregel fällt weg (Wasser, Platz, Friedlich bleiben).
  Die Grenze aus 686773f4 wird damit überflüssig (alles Licht erlaubt).
- **Urmeer ohne Boote:** Boote, Truhenboote, Flöße (auch eigene Wasserfahrzeuge der Mod, falls es welche gibt) lassen sich dort nicht mehr setzen (Hinweis über der Leiste) und jedes, das schon da ist, geht unter: läuft voll (Blasen, Knarren),
  wirft den Insassen ab, sinkt ein paar Blöcke und zerbricht; was in der Truhe lag, treibt als Gegenstände oben (nichts geht verloren).

## q-drachen: Kobolde, Mimik, Zähmen
- **Kobold rennt immer weg:** Er schleicht nicht mehr nach und erstarrt nicht mehr – sobald ein Spieler in der Nähe ist (etwa 16 Blöcke, auch ohne Blick), rennt er davon und hört nicht auf, solange jemand in der Nähe ist; er stiehlt Fackeln und Erz, wenn
  gerade keiner nah ist oder im Vorbeirennen. Einholen kann man ihn, aber mit Mühe. Text im Handbuch/Tipp anpassen, wenn er Schleichen beschreibt.
- **Viel öfter:** Kobold und Mimik. Heute: Kobold Gewicht 10, 1–2, dazu Zufall 1/2, höchstens 3 je 48 Blöcke, y ≤ 40; Mimik Gewicht 3, dazu Zufall 1/5, y ≤ 50. Ziel: In der Höhle begegnet man etwa alle fünf Minuten einem Kobold und alle zehn bis
  fünfzehn einer Mimik (auch unter y 60). Dazu `KoboldBurrows` und alle Stellen, an denen Truhen in Bauwerken zu Mimiken werden (falls es das gibt; sonst: ein kleiner Teil der Truhen in unseren Dungeons). Rechne nach, wie oft der natürliche Spawn
  bei der Monstergrenze wirklich trifft (die Gewichte der übrigen Monster im Biom liegen bei 100).
- **Zähmen schwerer – ALLE:** Minecrafts Tiere (Wolf, Katze, Papagei, Pferd, Esel, Lama, Ozelot, Fuchs, Kamel …) und unsere (Greif, Schneeleopard, Wildfuchs, Wildwolf, Schildkröte, Vögel, Bluthund, Trüffelschwein, Salamander, Pilzling, Mimik,
  Lindwurm …). Im Mittel dreimal so viele Versuche wie heute (wo es heute schon 1/5 oder 1/6 ist, zweimal), aber kein endloses Pech: Das Tier merkt sich die Versuche (gespeichert), die Aussicht steigt mit jedem, spätestens beim Doppelten des
  Mittels gelingt es. Am einfachsten zentral über `AnimalTameEvent` (alle rufen `EventHooks.onAnimalTame`) mit eigener Rechnung je Tier. Drachen bleiben, wie sie sind (sie schlüpfen).
- Danach (oder dazwischen, wenn du mitten drin bist): doppelter/endloser Bosskampf wie besprochen.

## q-eingaben: Essen nur noch an den Kochstellen
Zuerst die Angel (`FishFight`) festschreiben und melden, dann nur noch das hier. Schmieden/Backofen nur, wenn dort klar derselbe Fehler ist.
- **Weg** aus Werkbank, Ofen, Räucherofen und Lagerfeuer: jedes Rezept, dessen Ergebnis Essen ist (`DataComponents.FOOD`, dazu Kuchen) – Minecrafts eigene und unsere. Umpacken bleibt (Seetangblock ↔ Seetang, Honigblock ↔ Flasche, Kisten und
  Säcke ↔ Inhalt), ebenso Zutaten, die kein Essen sind (Zucker, Mehl, Teig, wenn nicht essbar). Lagerfeuer: Frage an den Nutzer läuft; ohne Antwort auch weg – bau es so, dass es EIN Schalter ist (`campfireCooksFood`, Standard aus).
- **Dafür an Küchenherd (`STOVE`), Backofen (`OVEN`), Schneidebrett (`BOARD`):** jedes dieser Essen mit denselben Zutaten und demselben Ergebnis (Steak, Schnitzel, Huhn, Hammel, Kaninchen, Fisch, Ofenkartoffel, getrockneter Seetang, Brot, Kekse, Kuchen,
  Kürbiskuchen, Suppen, goldener Apfel, goldene Karotte … und alle aus der Mod). Von Anfang an bekannt (keine Rezeptkarte nötig), eigene Rubrik „Einfache Küche“ zuoberst.
- **Es darf nicht nerven:** Menge wählen (1 bis 64, „alles“), EIN kurzes Minispiel je Ladung; schlecht gemacht = ein Teil geht verloren (höchstens ein Viertel), sonst volle Menge, sehr gut = ein paar mehr. Der Küchenherd muss am ersten Tag baubar sein
  (Rezept prüfen: Bruchstein, Kohle/Holz, vielleicht der Ofen – nichts Selteneres).
- Wer in der Mod über Ofenrezepte an Essen kommt (Bürger, Räucherkammer, Bürgerberufe, Fortschritte, Handbuch, Quests), muss weiter funktionieren – durchsuchen. Fortschritte von Minecraft, die ein Rezept freischalten, dürfen keine Fehler im Protokoll
  erzeugen. Spieltest: Kein Rezept außerhalb der Kochstellen ergibt Essen, und jedes Essen, das es vorher so gab, gibt es an einer Kochstelle.

## q-kampf: Fass-Schloss, Reparatur-Buch, Blutmondsplitter
Die Gegenprobe Bedrock/Java abbrechen (was du sicher hast, festschreiben).
- **Fass-Schloss** (`barrel_lock`, „Fassschloss“; Werkbank: Eisen, Kette, Redstone o. Ä.): Rechtsklick auf ein Fass von Minecraft öffnet „PIN festlegen“ (vier Ziffern, Tastatur und Klick), danach ist es zu. JEDES Öffnen (auch für den Besitzer) fragt die PIN;
  richtig = das Fass geht auf, falsch = Klacken, nach fünf Fehlern 30 Sekunden Sperre. Prüfen tut nur der Server; die PIN geht nie an einen Client. Im PIN-Fenster nach richtiger Eingabe: „Öffnen“ und „Schloss abnehmen“ (Schloss zurück), „PIN ändern“
  darf fehlen. Abbauen kann ein verschlossenes Fass nur, wer es verschlossen hat (Inhalt fällt heraus, Schloss auch; so ist eine vergessene PIN kein Verlust), sonst niemand: nicht mit der Hand, nicht durch Explosion, Feuer, Enderman, Kolben. Trichter und
  Trichterloren ziehen nichts heraus und schieben nichts hinein. Spielleiter im Kreativmodus darf immer. Das Lager der Siedlung, Bürger, Plünderer und Kobolde rühren verschlossene Fässer nicht an.
  Daten: Anhang am BlockEntity (`ModAttachments`), Zustand „verschlossen“ zum Client. Ein kleines Vorhängeschloss auf der Vorderseite ist zu sehen (BlockEntityRenderer für `BlockEntityType.BARREL`; das Bild malt q-drachenbild).
- **Reparatur verdoppeln:** neues Ding `blank_enchanted_book` („Leeres verzaubertes Buch“, schimmert): Werkbank, Buch in der Mitte, acht Goldmünzen drum herum. Dann: leeres Buch in der Mitte, Buch mit Reparatur (nur diese Verzauberung) darüber, die sieben
  übrigen Felder Erfahrungsfläschchen → ein neues Buch mit Reparatur, das alte bleibt im Feld liegen (wie beim Abschreiben eines Buchs in Minecraft: `BookCloningRecipe`; verzauberte Bücher stapeln nicht, darum nicht „2 Stück“). Möglichst im Rezeptbuch sichtbar.
- **Blutmondsplitter:** `BloodMoon.SHARD_CHANCE` 0.05 → 0.015, und alle anderen Quellen (Truhen, Handel) nachsehen und entsprechend senken.

## q-drachenbild: Wegkompass, neue Bilder
Zuerst fertig machen und melden: junge Köpfe, sitzender Schwanz, Rucksack-Riemen, Kreuze. Die Spinnenkönigin und alles Weitere entfällt für 1.1. Dann:
- **Wegkompass:** „dort innendrinne zeigt der Kompass nie die richtige Richtung“. Prüfe BEIDES: das Fenster (`WaystoneCompassScreen`: Nadel, Buchstaben N/O/S/W, Marken, Zifferblatt-Bild) und das Ding in der Hand/im Inventar (`waystoneCompass(...)` im
  `ModModelProvider`, die Winkel-Eigenschaft, die Bilder `item/waystone_compass_XX`). Gegenrechnen mit Spieler an fester Stelle, Blick N/O/S/W, Ziel in allen acht Richtungen; auch wenn das Fenster offen ist, der Spieler sich vorher gedreht hat, andere Welt,
  kein Ziel gewählt (dann nach Norden statt kreiseln?). Fehler benennen, beheben, Spieltest oder Rechenprobe dazu.
- **Bilder** in der Art der Mod: `barrel_lock` (Ding), das Schloss am Fass (für q-kampf, Größe mit ihm absprechen), `blank_enchanted_book` (eigenes Bild, nicht Mojangs).
