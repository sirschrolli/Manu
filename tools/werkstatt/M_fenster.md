# Fenster: Java und Bedrock nebeneinander (Helfer m-fenster)

Eine Zeile je Unterschied: was er sähe · Java-Datei · Bedrock-Datei · Stand. Vorher waren es fast überall Listen. Jetzt gibt es eigene Seiten mit dem Aufbau aus Java (Werkzeug `tools/kaw/board_ui.py`, Seiten `tools/kaw/boards*.py`, Script `core/board.js`). Finger und einfache Fenster behalten die Listen.
„geprüft“ heißt: Probe `fenster_brett` auf dem Server grün und das echte Fenster aus dem Protokoll neben das Java-Bild gelegt.

## Siedlung (client/town/TownScreen.java)
- Ein Fenster mit blauem Tuch und acht Reitern statt einer Liste mit Unterlisten · TownScreen · town/board.js · behoben in a976d241, geprüft
- Übersicht: Stufe mit Balken, Betten, Zuzug, Stimmung (Gesicht), Essen, Ansehen; rechts Baustellen als Karten, Rat, Lager · TownScreen · town/board.js · behoben in a976d241, geprüft
- Anheuern: neun Karten mit Gesicht, Werkzeug und Lohn, ein Klick heuert an (vorher drei) · TownScreen · town/board.js · behoben in a976d241, geprüft
- Bewohner: Tabelle mit Gesicht, Beruf, Tätigkeit, Bett, Werkstatt, Kreuz zum Entlassen · TownScreen · town/board.js · behoben in a976d241, geprüft
- Bauen: drei Seiten mit Feldern, Preis und Stufe, ein Klick nimmt den Bauplan · TownScreen · town/board.js · behoben in a976d241, geprüft
- Herrschaft, Rat, Reiche, Krone als Reiter mit Feldern und Balken · TownScreen · town/board.js, war/realm/lordwindows.js · behoben in a976d241, geprüft
- „Dorf ab 8 Bewohnern“ statt „3 bis Dorf“ · Sprachdatei · wortlaut.de_DE.lang · Absicht (der Wortlaut ist in Bedrock bewusst anders)

## Handel (client/town/TradeScreen.java)
- Angebote als Zeilen „gibt → bekommt“ mit Münzbildern, rechts Börse, Balken bis zur Pause, Ansehen, Rabatt; ein Klick ist ein Handel · TradeScreen · core/trade.js · behoben in a976d241, geprüft
- Gesicht des Händlers (auch Kobold, Vampir, Meerjungfrau) und Beruf im Kopf · TradeFace · core/board.js · behoben in a976d241, geprüft
- Java rollt mit dem Mausrad, Bedrock blättert, weil das Fenster nach jedem Handel neu kommt und ein gerolltes oben anfinge · TradeScreen · core/trade.js · Absicht
- Umbrer tauschten in einer Liste · UmbrerEntity (Handelsfenster) · town/umbrer.js · behoben in 13cbd4b5, ungeprüft

## Held
- Figur mit Werten, „Nächstes Ziel“, Stufenabzeichen, acht Wegkarten, Reiter Fähigkeiten, Lesezeichen am Rand · CharacterScreen · hero/board.js · behoben in a976d241, geprüft (die lebende Figur kann nur das Spiel zeigen)
- Schaden stand als „[object Object]“ da, sobald er eine Nachkommastelle hatte · – · hero/board.js · behoben in 26926415
- Fähigkeitenrad: schwebende Scheibe mit Text in der Mitte, ein Klick wählt · AbilityWheelScreen · hero/board.js · behoben in a976d241, geprüft
- Fähigkeitenrad geht nur über Held → Fähigkeiten → Rad auf (Java: Taste halten) · AbilityWheelScreen · hero/board.js · geht nicht, weil ein Formular keine gehaltene Taste kennt
- Talentbaum: je Weg ein Holzbaum mit Laub statt der Sternkarte · TalentTreeScreen · tools/kaw/hero_ui.py · behoben in 20489833 (Nebel, Linien, goldene Mitte), am Bild geprüft
- Talentbaum: eine Karte zum Ziehen und Zoomen gibt es in Bedrock nicht, dort sind es acht Blätter und „Ganzer Baum“ · TalentTreeScreen · hero/tree_view.js · geht nicht, weil ein Formular weder zieht noch zoomt
- Zubehör: Plätze unter dem Helden, Gepäck nach Fächern statt der Anordnung aus Java · AccessoryScreen · hero/worn_board.js · behoben in f838c575, ungeprüft
- Umblättern und Glöckchen beim Reiter und beim Wählen einer Fähigkeit fehlten · CharacterScreen, AbilityWheelScreen · hero/board.js · behoben, ungeprüft

## Aufträge, Gruppe, Einstieg
- Auftragstafel und Questreihen als Karten mit Sternen, Balken, Lohn, Kapitelpunkten · QuestScreen · story/boardview.js · behoben in a976d241, geprüft
- „neue in … Minuten“ und lange Reihennamen brachen um · QuestScreen · tools/kaw/boards_quest.py · behoben in 26926415
- Gruppe mit Lebensbalken, Einladungen, Aktionen · GroupScreen · story/groupview.js · behoben in a976d241, geprüft
- Truppen verleihen und zurückrufen steht beim angeklickten Mitglied; wie viele je Gattung, fragt ein zweites Fenster mit Reglern (Java: Zähler im selben Fenster) · GroupScreen · war/army/loans.js · gleich genug
- Start: zwei große Bildkarten; Warteraum mit Lagerfeuer, Figuren und Gesprächsfeld · StartChoiceScreen, LobbyScreen · story/start.js · behoben in a976d241, geprüft
- Häute der anderen Spieler am Feuer und in der Gruppe · LobbyScreen, GroupScreen · – · geht nicht, weil ein Fenster in Bedrock nur die eigene Haut kennt

## Heer
- Feldherrentisch: Karten mit Gesicht, Stufe und Gesundheit, der Gewählte im Bilderrahmen, Werte jetzt und danach, Preise in Fächern, untere Leiste · WarTableScreen · war/army/board.js · behoben in 6efc023e, geprüft
- Söldnertafel ebenso, mit Sold in Münzen · MercenaryScreen · war/army/board.js · behoben in 6efc023e, geprüft
- Gesandter im Bilderrahmen mit Wappen, je Angebot ein Knopf mit Preis · EnvoyScreen · war/realm/envoyview.js · behoben in d35db25d, ungeprüft
- Turniertafel mit Regeln, Startgeld, eigenem Rang und Rangliste mit Wappen und Kronen · TourneyScreen · war/tourney/view.js · behoben in d35db25d, ungeprüft
- Steckbriefe: drei Blätter an der Holztafel, das große Blatt mit Stempel · WantedBoardScreen, WantedPosterScreen · war/bounty/view.js · behoben in d35db25d, ungeprüft (Stempel gerade statt schräg: Schrift lässt sich nicht drehen)
- Kerkerbuch: Gefangene links, Kerkerordnung rechts · JailLedgerScreen · war/bounty/view.js · behoben in d35db25d, ungeprüft

## Weitere
- Fischbuch: aufgeschlagenes Buch mit zehn Lesezeichen, Gewässer zum Rollen, Fächer mit Schatten, rechts die Art · FishBookScreen · fishing/board.js · behoben in b1921b98, geprüft
- Fischbeutel mit Fächern, ein Klick nimmt einen Stapel, kleine Knöpfe stellen auf eins oder alle um (Java: Rechtsklick, Umschalt) · FishBagScreen · fishing/board.js · behoben in b1921b98, geprüft
- Brieftaube: Blatt mit Marke und Siegel, Karten je Empfänger · PigeonScreen · companions/pigeon/view.js · behoben in 26926415, ungeprüft
- Blutpfad: drei Reihen, Karten, Plus, rote Linien · BloodPathScreen · events/vampire/view.js · behoben in 26926415, ungeprüft
- Manuels Spieltisch: vier Karten mit Würfeln und goldenem Band · DungeonMasterScreen · dungeon/table.js · behoben in 26926415, ungeprüft
- Wegkompass, Zauberkreis, Magietisch: Aufbau stimmte schon · WaystoneCompassScreen, SpellWheelScreen, MagicTableScreen · – · verglichen, gleich genug

## Bei anderen Helfern
Fortschritte, Chronik, Tarot, Rätselkarte: m-geschichte · Kartentisch, Marktstand, Bauplan zeichnen: m-siedlung · Glasbank, Runenschmiede, Schneiderei: m-handwerk · Küche mit Kochbuch, Schmiede, Fass, Angelspiel: main
