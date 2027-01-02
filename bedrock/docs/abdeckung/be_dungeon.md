# Abdeckung: Dungeons, Flüche, Fallentempel, Geheimgänge, Spiegelwelt, Tiefer Kerker, Labyrinth

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/dungeon_*.js`, `tests/spiegel.js`). Jede der acht Dungeonarten wurde einmal ganz zu Fuß
durchgespielt – vom Schlund durch alle Hallen bis in die Schatzkammer und wieder heim (`tests/dungeon_gang.js`, `SAMEN=0` bis `7`).

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 6: Kampf und Manuel | fertig | Hier nur Manuels drei Stufen (Leben, Schaden, Flüche, Erfahrung, Beute); der Talentbaum gehört zum Helden. |
| Neu in 3.3.6: Das Uhrwerk | fertig | Wächter, Endgegner, Aufziehsoldat, Zahnradroller und die Beute liegen bei den Themen Bosse, Kampf und Ausrüstung. Die Sprungfeder steht in `blocks/touch.js` (gemessen: 5,35 Blöcke hoch, in Java 5,1). |
| Neu in 3.3.5: Die Pilzhöhlen | fertig | wie beim Uhrwerk |
| Neu in 3.3.4: Das Spinnennest | fertig | wie beim Uhrwerk |
| Neu in 3.3.3: Das Sandgrab | fertig | wie beim Uhrwerk. In den Bildern des Sandgrabs und des Fallentempels kommt kein Ankh vor (Sonne, Mond, Stern, Auge, Schlange, Skarabäus). |
| Neu in 3.3.2: Händler, Pirscher und Ränge | fertig | Der Rang steht im Dungeon unter dem Namen über dem Kopf; in Chat und Spielerliste kann ein Addon ihn nicht schreiben. Die Sanduhr am Bildschirmrand zittert nicht, in der letzten Minute wechselt die Zeit die Farbe. |
| Neu in 3.3.1: Neue Räume im Dungeon | fertig |  |
| Neu in 3.3.0: Fallentempel und Wiederbelebungsschrein | fertig | Wer zusehen will, wird gefragt, sobald er vor dem Schlund erwacht ist (den Todesbildschirm kann ein Addon nicht ändern). |
| Neu in 3.2.13: Zuschauen und Einsturz | fertig | Die Kamera folgt dem Kopf des Gefährten; seine Hände zeigt sie nicht. Wie viele Herzen er hat, steht über der Schnellleiste. |
| Neu in 3.2.11: Dungeon-Monster | fertig | Die Künste der Gegner gehören zum Kampf; Champions mit Aura, Leben, Beute und Erfahrung stehen hier. |
| Neu in 3.2.10: Neue Flüche | fertig | Alle 62. Was der diebische Kobold gerade trägt, bekommt der Bestohlene zurück, wenn die Welt schließt oder er selbst geht (in Java bleibt der Kobold damit stehen). Anders umgesetzt, weil Bedrock es nicht hergibt: Lahme Arme (kein Angriffstempo: halber Nahkampfschaden, wie Javas halbes Tempo), Kein Sprint (Rennen ist nicht schneller als Gehen), Falsche Richtung (Schritte von der Gegenseite kommen dazu), Misstrauen (die Maske sehen alle), Beute für jeden (die Truhe füllt sich für den Nächsten noch einmal), Leuchtende Gefährten (ein Licht über dem Kopf, das durch Wände scheint), Die Zielscheibe (ein Hauch von einem Treffer lenkt die Gegner), Halbes Herz (unter zwanzig Leben zählt jeder Treffer doppelt), Grauer Schleier (ein grauer Schleier über dem Bild statt entzogener Farben). |
| Neu in 3.2.9: Dungeonhändler und Dungeonkarten | fertig | Die Karten zeigen Pfeil und Entfernung statt eines gezeichneten Blatts (Thema Funde). Einen Stand gibt es in den Dörfern der Mod, nicht in denen von Minecraft: Die kann ein Addon nicht finden. |
| Neu in 3.2.8: Manuel der Dungeon Master | fertig | Sein Spieltisch ist ein Fenster mit den vier Stufen. |
| Neu in 3.2.7: Dungeon-Beute | fertig | Der kleine Endgegner auf seiner Trophäe steht still (in Java atmet er). Der Kompass der Tiefe zeigt Pfeil und Entfernung über der Schnellleiste. Das Zeichen der Beute gilt auch an angelegtem Schmuck und im Rucksack; in Bündel und Kisten im Rucksack kann ein Addon nicht hineinsehen, und beim Herstellen geht es verloren. Wie karg eine Truhe ist, rechnet das Script nach Javas Regel aus Ebene, Manuels Stufe und dem Glück des Finders (`dungeon/loot.js`); `tests/dungeon_beute.js` vergleicht elf Truhen mit Javas Mittelwerten. Weil die Truhen schon beim Bau gefüllt werden, legt das Glück beim ersten Öffnen nach, statt die Truhe neu zu würfeln; im Mittel ist es gleich viel. |
| Neu in 3.2.6: Dungeon-Räume | fertig | Grundrisse, Bauformen und Einrichtung übersetzt der Bau aus dem Java-Quelltext: dieselben Räume wie dort. |
| Neu in 3.2.5: Dungeons | fertig | Eine neue Fassung mitten im Dungeon (geprüft mit `NACHLASS=dungeon tools/umzug.sh`): Grundriss, Stufe, Flüche, Truhen, Wächter, Fristen und Rückweg gehen weiter, wo sie aufhörten. Die Karte des Kartographen ist ein Gegenstand, der ein Fenster öffnet (eigene Zeichen je Feld): Gemalte Karten gibt es für Addons nicht. |
| Neu in 3.2.3: Geheimgänge | fertig | Die Blöcke gehören zum Thema Blöcke; hier geprüft: Die verborgenen Kammern der Dungeons öffnen sich mit ihrem Schalter. |
| Neu in 3.2.2: Die Spiegelwelt | fertig | Die Spiegelbilder tragen Rüstung und Gegenstand des Spielers, aber eine schlichte Haut: Die eines Spielers bekommt in Bedrock kein anderes Wesen zu sehen. Verzauberungen und Farben der Abschrift sind nicht zu sehen. |
| Neu in 3.1.2: Tiefe Kerker | fertig | Der Bau selbst steht bei den Bauwerken; hier die Namen der Ebenen und der Fortschritt. |
| Neu in 3.1.1: Labyrinth und Minotaurus | fertig | Bau und Asterion bei Bauwerken und Bossen; hier der Bann (nichts abbauen, nichts setzen, nicht über die Mauern). |
