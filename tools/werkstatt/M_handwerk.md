# m-handwerk: Unterschiede Java 1.1.1 und Bedrock 1.0.14 (28.12.2026, ab 18:22)

Je Zeile: was er sähe · Java · Bedrock · Stand. Auffälliges zuerst.

## Gelesen und gleich – nicht noch einmal prüfen
Speisen (Nährwert, Sättigung, Dauer, Haltung, Rest: Export gegen Paket), Fischwirkungen, Rezepte, Seltenheiten, Brenn- und Kompostwerte, Kessel, Destille, Fass, Räucherkammer, Küche und
einfache Küche, stillgelegte Speiserezepte von Minecraft, 19 Verzauberungen, 8 Runen, Glas, Schneiderlogik, Schlinge und Kastenfalle, Lagerfeuer mit Wanderer und Sagen, Wettbewerb, Köder, Ruten
(Werte und Haltung in der Hand), Feldküche, Zelt, Fassschloss, eigene Tränke, Minecrafts Tränke (halbe Dauer), Wuchs und Felder. Bilder verglichen: Stationen, Pflanzen, Fallen, Zelt, Feldküche,
Ruten, Pokale.

## Gefunden

| Nr | Was anders ist | Java | Bedrock | Stand |
|---|---|---|---|---|
| 1 | **Die Angel zog nichts heran.** In Java (und in Minecraft selbst) hakt der Schwimmer an Tieren, Monstern, Mitspielern, Booten und Gegenständen am Boden fest, und wer einholt, reißt sie zu sich. Bei uns flog er durch alles hindurch, auch mit Minecrafts eigener Angel. | FishingHook (hookedIn, pullEntity), mixin/FishingHookMixin | fishing/cast.js | behoben in a12c5e0b |
| 2 | **Kein Wappen auf Umhang und Wappenrock** (galt als unmöglich): nur die Grundfarbe | client/tailoring/GarmentLayer, tailoring/TailorTableMenu | tools/kaw/crests.py, armor.py, items/outfit.js, craft/tailor.js | behoben in 272ddcfc (Bild und Server geprüft, am Gerät nicht) |
| 3 | **Minecrafts Bogen spannte sich nicht**, wenn man nur Stahl-, Silber-, Widerhaken- oder Brandpfeile dabeihatte | fletching (Marke minecraft:arrows) | gear/lent.js, gear/bows.js | behoben in 37b4cae3, nachgebessert in 09cda960 |
| 4 | Brandpfeil brannte nicht im Flug, Silberpfeil funkelte nicht, Einschlag war mager | fletching/CraftedArrowEntity | tools/kaw/shots.py, items/shots.js | behoben in c48ef3a4 |
| 5 | Am Rucksack stand nur, wie voll er ist, nicht was darin liegt | Tooltip der Komponente CONTAINER | hero/pack_store.js, hero/backpack.js | behoben in 4c6ee640 |
| 6 | Der Haken verschwand nach zehn Sekunden vom Boden (Java: eine Minute); Aufheben nutzte die Rute nicht ab | FishingHook.life, retrieve | fishing/cast.js | behoben in a12c5e0b |
| 7 | In Lava, Leere und Tiefe klangen Biss und Entkommen nach Wasser | fishing/Fishing.biteFx | fishing/cast.js | behoben in a12c5e0b |
| 8 | Klänge der Brauerei: Abfüllen und Eingießen klangen nach Eimer statt nach Flasche; Gärfass und Räucherkammer gingen lautlos auf und zu | brewing/* | craft/brewery.js, craft/larder.js, craft/station.js | behoben in b6cce64e |
| 9 | Herd: Feuerzeug statt Feuerkugel, Knistern zu leise; Runenschmiede: falscher Kristallklang; Sträucher alle gleich; Fischbuch blätterte lautlos | kitchen, rune, block/crop, fishing/Fishing.openBook | craft/hearth.js, craft/runes.js, blocks/growth.js, fishing/book.js | behoben in b6cce64e |
| 10 | Kastenfalle fiel mit dem Klang einer aufgehenden Falltür zu, Schlinge zu laut | trapping/* | craft/traps.js | behoben in b6cce64e |
| 11 | Fischbeutel: „Plopp“ statt der Klänge des Bündels | fishing/FishBag | fishing/bag.js | behoben in a12c5e0b |
| 12 | Verkauf an den Fischer nahm zuerst seltene Einzelstücke aus dem Beutel (Java: erst lose Fische, dann die Art, von der man am meisten hat) | fishing/FishBag.removeFish | fishing/bag.js | behoben in a12c5e0b |
| 13 | Der Glastisch sprach von elf Mustern, es sind zwölf | lore.glass_bench.2 | rp/texts/wortlaut.*.lang | behoben in b6cce64e |
| 14 | **Glasbläsertisch, Runenschmiede und Schneidertisch waren Listen** statt der Fenster aus Java (Fächer, Muster in den gewählten Farben, Tafel mit der Rune, Tuch mit Wappen) | client/glass, client/rune, client/tailoring | tools/kaw/boards_craft.py, craft/glass_board.js, rune_board.js, tailor_board.js, satchel.js | in Arbeit |
| 15 | Ein gelungenes Gericht hieß weiß wie ein einfaches (Java: Name in der Farbe der Güte, darunter die Werte, die dafür gelten) | kitchen/DishItem | craft/dishes.js, tools/kaw/machines.py | in Arbeit |

## Offen
- Angelwettbewerb: in Java eine blaue Leiste oben mit dem Rest des Tages, hier eine Zeile über der Schnellleiste (wie bei den Überfällen; Bereich m-anzeige).
- Räucherkammer: Hängt Verschiedenes darin, zeigt Bedrock nur, wovon am meisten da ist (vier Füllstufen); Java jeden Haken einzeln.
- craft/smith.js (main): Bei „Meisterhand“ fehlt AMETHYST_BLOCK_RESONATE (1.0, 1.3).
- Das Einholen der Angel hat in Bedrock keinen eigenen Klang im Spiel; es bleibt der leise Bogenklang.

## Geht in Bedrock nicht
- Gefärbte Namen und Schimmer je Stück (Güte der Gerichte, Verfluchtes, Runen): Beides steht fest am Gegenstand, die Güte steht darum in der Beschreibung.
- Füllbalken am Fischbeutel, Fische im Gepäck auf den Beutel ziehen.
- Spektralpfeile beim Pfeilmacher: Den Gegenstand gibt es in Bedrock nicht.
- Freigelassene Füchse und Hasen behalten ihre Rasse nicht (das Aussehen folgt dem Biom).

## Fehler in Java (nur gemeldet)
- Braukessel und Feldküche: „mit Schleichen der ganze Stapel“ ist unerreichbar – geduckt mit etwas in der Hand überspringt Minecraft den Block.
- Küchenherd: Der Dampf steigt links neben dem Topf auf (KitchenStationBlock.animateTick rechnet mit der falschen Seite; der Topf steht hinten rechts).
