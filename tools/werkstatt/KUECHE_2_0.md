# Essen und Küche (Version 2.0, Teil 5; seit 30.12.2026, 18:37)

**Auftrag (30.12., 18:37, wörtlich):** „Jetzt gehe das Essen durch gestalte das schöner füge mehr Koch Tische hinzu. Alles soll sehr professionell aussehen grade ist es eine 4/10“

**Seine Wahl (Karten, 18:52, alles angeklickt):**

- Aussehen: **3D und fein gezeichnet** (im Inventar feine Bilder, in der Hand und auf dem Tisch echte 3D-Gerichte auf Teller, Brett oder im Topf)
- Minecrafts eigenes Essen: **ja, alles passend**
- Am Feuer: Grill · Großer Kessel (Freunde rühren mit) · Steinofen (mit Brotschieber) · Drehspieß (ganzes Huhn, Lamm, Wildschwein)
- Vorbereiten: Teigtisch (Nudeln, Pizza, Knödel, Brot) · Mühle und Mörser (Mehl, Gewürze, die jedes Gericht besser machen) · Butterfass und Käsepresse (Butter, Sahne, Käse) · Fischtisch (schuppen, filetieren, Sushi)
- Süß und kalt: Konditortisch (schichten, verzieren, Pralinen, Kekse) · Eisfass (Eis, Sorbet) · Saftpresse (Säfte, Limonaden) · Teetisch (Tee, Kakao, Punsch, dampfende Kanne)
- Möbel: Schränke und Arbeitsplatten (verbinden sich, auch um die Ecke; der Herd nimmt sich die Zutaten daraus) · Regale und Hängetöpfe (Gewürze, Teller, Kupfertöpfe) · Spüle und Eisschrank (Pumpe; Schrank für viele Zutaten) ·
  Esstisch mit Gedecken (Tische, Stühle, Tischdecken, Teller, Becher, Kerzen)
- Ablauf: Zutaten sieht man (auf dem Tisch, im Topf, auf dem Rost, werden sichtbar gar) · Hinstellen und teilen (große Platten und Torten werden Stück für Stück weniger) · eigenes Minispiel je Tisch · schöneres Kochbuch (große Bilder,
  Suche, Lieblingsrezepte, was man gerade kochen kann)
- Neue Gerichte: Grill und Spieß (Rippchen, Burger, Bratwurst im Brötchen, Maiskolben, Spanferkel) · Pizza und Nudeln (mehrere Pizzen, Spaghetti, Lasagne, Maultaschen) · Torten und Eis (Schwarzwälder Kirschtorte, Donauwelle, Eisbecher,
  Kekse) · Hausmannskost (Rouladen, Knödel, Linseneintopf, Kartoffelpuffer, Sauerbraten)

Nur Java. Bedrock ruht.

**Berichtigung (30.12., 19:08, wörtlich):** „Stop es muss essen und trinken sein was in die Zeit passt“ (nach der Kostprobe mit Burger, Pizza, Spaghetti, Eisbecher, Kirschtorte). **Das gilt vor der Liste oben.** Karten (19:14):

- **Mittelalter mit Minecraft-Zutaten:** Kartoffel, Kürbis, Tomate bleiben erlaubt; die Gerichte sehen aus wie aus einer Burgküche. Kein Burger, keine Pizza, keine Spaghetti, kein Eisbecher, keine Kirschtorte.
- Moderne Gerichte, die schon in der Mod sind (Sushi, Paella, Curry …): **so lassen** (Name und Rezept), nur das neue Aussehen.
- Neue Gerichte: **Vom Feuer** (Spanferkel am Spieß, Rippchen, Hirschkeule, Gans, Fisch am Stock) · **Kessel und Topf** (Linseneintopf, Erbsensuppe mit Speck, Hirsebrei, Sauerbraten mit Knödeln) · **Pasteten und Brot** (Wildpastete,
  Flammkuchen, Roggenlaib, Schmalzbrot, Brezeln) · **Süßes** (Lebkuchen, Krapfen, Bratapfel, Marzipan, Honigwaffeln)
- Getränke: **Met und Bier** (Honigmet, Starkbier, Kräuterbier im Krug mit Schaum) · **Würzwein** (heißer Wein mit Gewürzen, Holunderwein im Kelch) · **Most und Säfte** (Apfelmost, Birnenmost, Beerensaft) · **Kräutertrank und Milch**
  (Kräutertee, Honigmilch, Buttermilch)
- Geschirr: nicht beantwortet. **Meine Annahme, ihm so gesagt:** Holz und Ton im Alltag, Zinn und Kupfer für Besseres, dicke Brotscheibe als Teller unter Braten, Silber und Gold nur für Festgerichte; kein weißes Porzellan.
- Tische geändert: **Zuckerbäckertisch** (Lebkuchen, Marzipan) statt Konditortisch, **Kühlfass** (Butter, Sülze, kalte Getränke) statt Eisfass, **Kräutertisch** (Würzwein, Kräutertrank) statt Teetisch.

## Stand 30.12., 20:30

**Vorschau 9 (fertig, im CI):**
- `tools/kueche`: jede Speise als Formbeschreibung (`speisen_*.py`, 325 Stück, davon 45 neue für Vorschau 10), daraus Bild (32 × 32, `bild.py`) und 3D-Modell (`voxel.py`, halbe Bildpunkte, eigenes Licht in der Textur).
  `bauen.py setzen [NAME…]` schreibt Bilder, Modelle, angeschnittene Stufen (`anschnitt.py`), die Haltung je Speise (`halten.py`, mit denselben Winkeln wie `client/kitchen/ServePose`) und die Tabelle `kitchen/ServedTable.java`.
  `bloecke.py`: Festmahl, Käselaib, Kuchen (auch mit Kerze) als Blockmodelle. `kochbuch.py`: das Kochbuch.
- Java: `Served` (Tabelle), `ServingBlock`/`ServingBlockEntity`/`ServingEvents` (der gedeckte Tisch), `ServingRenderer`, `ServePose` (drei eigene Armhaltungen über `META-INF/enumextensions.json`), `EatenShare` (Modell je gegessenem Stück),
  `Cookbook` + `CookbookArt` + `DishView(Renderer)` + `Favourites`. Datengenerierung: `ModModelProvider.served` (Bild im Inventar, sonst 3D; rohe Zutaten am Boden flach).
- Tests: `serving_table`, `serving_eating`, `serving_shared`, `serving_looks`. Vorführungen: `gedeck`, `tragen`, `speisen`, `kochbuch`.
- Regeln am Tisch (meine Festlegung, ihm so gesagt): Ein Stück von der großen Platte sättigt halb so viel wie die ganze Portion, die Wirkung bekommt jeder, der mitisst, einmal je Platte; angeschnittene Platten kann man nicht einpacken; im Kampf und hungrig auf
  gewachsenem Boden isst man beim Schleichen, statt hinzustellen.

## Stand 30.12., 22:00: Vorschau 10 (Tische, Minispiele, Gerichte, Möbel) ist gebaut

- **Tische** (`kitchen/Station`, 15): Modelle aus `tools/kueche/tische.py`, gesetzt von `teile.py setzen [NAME…]` (Blockmodell `models/block/kitchen/<block>.json`, vorn Norden; bewegte und lose Teile dazu
  `items/kitchen_part/<teil>.json`). Was darauf geschieht: `KitchenStationBlockEntity` (nichts wird gespeichert) und `client/kitchen/StationRenderer`. Orte dort in Bildpunkten, von vorn gesehen.
- **Minispiele** (`client/kitchen/*Game`, 16): Bühnen aus `tools/kueche/buehnen.py setzen [SPIEL…]` (schreibt auch `StageArt.java`), gemeinsame Anzeige `StageUi`, Zeichen im Kochbuch `kochbuch.py --symbole`.
- **Gerichte**: `kitchen/Dishes` (152), `.also(Tisch, Spiele)` = geht dort auch. Vorräte, Gefäße, Geschirr und Feldfrüchte: `registry/Provisions`. Einfache Kost an den neuen Tischen und die Vorarbeiten (Mehl, Gewürz, Butter …):
  `HomeCooking.elsewhere` und `.preparations`. Gewürz: `Cooking.SPICE` Punkte. Mitrühren: `Cooking.stir`, `STIRS` Schläge für eine Portion.
- **Vorratskammer** (`kitchen/Larder`): Inventar + alles, was `Larder.Cupboard` ist und zusammenhängt (auch über Kanten und einen Block Luft nach oben), höchstens 9 Blöcke weit; die Spüle gibt Wasser ohne Eimer.
- **Möbel**: `CounterBlock` (Ecken wie Treppen; Achtung: Die linke Außenecke der Treppe hat ihre zweite Front rechts), `CupboardBlock`, `ShelfBlock` + `ShelfRenderer`, `SinkBlock`, `PotRackBlock`. Eichentisch, Stuhl und Bank sind neu
  gezeichnet; Tischdecke = Eigenschaft `cloth` am Tisch (`tools/kueche/tischtuch.py`). Leuchter auf dem Tisch macht `served_dish` hell (`lit`).
- **In der Welt**: Küche und gedeckte Tafel (Decke in der Farbe des Reichs) im Bergfried der vier Stammburgen (`RealmCastle.keepGround`, `places`, `lay`; die kleineren Burgen haben keine Küche), Butterfass in der Sennhütte. Bei Häusern der Siedlung nichts geändert (die Baupläne bestehender Häuser dürfen sich nicht ändern).
- **Tests**: `castle_kitchen_*` (tables, spice, stir, provisions, crops, drinks, cupboards, corners, shelf, sink, cloth). **Vorführungen**: `burgkueche` (Tische kalt/kocht/gar/fertig), `minispiele`, `burgraum` (ganze Küche mit Tafel), `bergfried`.
- **Offen, klein**: Küchen in Dorfhäusern und Wirtshäusern der Welt; ein Hinweis für neue Spieler, welcher Tisch was kann (steht in der Beschreibung der Gegenstände).

**Vorschau 10 (Plan von 20:30):** `tools/kueche/tische.py` hat die ersten Entwürfe aller zwölf Tische (dazu bewegte Teile: Spieß, Läuferstein, Stampfer, Pressschrauben). Danach: `Station` um die zwölf Tische erweitern, je Tisch ein eigenes Minispiel, Zutaten sichtbar auf dem Tisch,
Gerichte und Getränke aus `speisen_neu.py` als Gegenstände, Zwischenprodukte (Butter, Rahm, Quark, Schmalz, Teig, Gewürze), Möbel (Schränke, Regale, Spüle, Esstisch mit Gedecken).
