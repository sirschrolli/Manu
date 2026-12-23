# Gegenprobe: Dungeons (be_dungeon)

Geprüft von be_held am 23.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_dungeon.md`, Satz für Satz gegen den Java-Quelltext und das Addon gehalten. Gezählt sind nachprüfbare
Aussagen (Zahlen, Rezepte, Regeln, Orte, Texte, Fortschritte), nicht das Aussehen. Was gefehlt hat, prüft jetzt `tests/gegenprobe_dungeon.js`; dazu liefen `dungeon_flueche`, `dungeon_fallen`,
`dungeon_mirror`, `dungeon_haendler`, `dungeon_tempel`, `dungeon_gruppe` und `spiegel` noch einmal.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 6: Kampf und Manuel | rund 20 | – | – |
| Neu in 3.3.6: Das Uhrwerk | rund 25 | – | – |
| Neu in 3.3.5: Die Pilzhöhlen | rund 20 | – | – |
| Neu in 3.3.4: Das Spinnennest | rund 20 | – | – |
| Neu in 3.3.3: Das Sandgrab | rund 25 | – | – |
| Neu in 3.3.2: Händler, Pirscher und Ränge | rund 30 | Der Rang überschrieb im Dungeon die Heldenstufe über dem Kopf; jetzt steht er darunter. | – |
| Neu in 3.3.1: Neue Räume im Dungeon | rund 25 | Der Segen des Opferaltars hielt zwei statt drei Minuten. | – |
| Neu in 3.3.0: Fallentempel und Wiederbelebungsschrein | rund 25 | – | – |
| Neu in 3.2.13: Zuschauen und Einsturz | rund 20 | – | – |
| Neu in 3.2.11: Dungeon-Monster | rund 25 | Champions trugen keinen Namen und wichen vor jedem Hieb ganz zurück; jetzt „Gruftwächter (Champion)“ und halber Rückstoß. | – |
| Neu in 3.2.10: Neue Flüche | 62 Flüche und Segen | „Sterblichkeit“: Ein Totem rettete trotzdem und war danach fort; jetzt bleibt es kalt und liegt beim Erwachen wieder in der Hand. „Gefallene Schatten“: Je Gefallenem erhoben sich zwei. „Blindes Vertrauen“ verbarg die Herzen in Schichten nicht. „Fremde Gesichter“ gab den Namen nicht vollständig zurück. | – |
| Neu in 3.2.9: Dungeonhändler und Dungeonkarten | rund 20 | Zu zweit am Stand konnte das Fenster bei dem aufgehen, der näher stand, statt bei dem, der tippte. | – |
| Neu in 3.2.8: Manuel der Dungeon Master | rund 35 | – | – |
| Neu in 3.2.7: Dungeon-Beute | rund 20 | – | Beim Herstellen an der Werkbank verliert Beute ihr Zeichen (steht schon in `be_dungeon.md`): Das Addon erfährt nicht, woraus etwas hergestellt wurde. |
| Neu in 3.2.6: Dungeon-Räume | rund 25 | – | – |
| Neu in 3.2.5: Dungeons | rund 60 | Wer im Dungeon starb und noch auf dem Todesbildschirm die Welt verließ, erwachte an seinem Bett – und fand sich erst nach seinem nächsten Tod, egal wo, vor dem Schlund wieder. Jetzt steht er gleich beim Wiederkommen dort. | – |
| Neu in 3.2.3: Geheimgänge | rund 20 | Eine Kette aus Trittsteinen löste beliebig weit aus; jetzt höchstens 24 Stufen wie in Java. | – |
| Neu in 3.2.2: Die Spiegelwelt | rund 25 | Spiegelbilder hatten immer zwanzig Leben; jetzt so viel wie der Spieler. | – |
| Neu in 3.1.2: Tiefe Kerker | rund 10 | – | – |
| Neu in 3.1.1: Labyrinth und Minotaurus | rund 10 | – | Asterions Künste und seine Beute gehören zu den Bossen (be_bosse); hier nicht geprüft. |

Nebenbei gefunden, weil es dieselbe Lücke war (Tod, dann die Welt verlassen): In den Kampfwelten der Bosse lag das Gepäck dessen, der das Licht der Unsterblichkeit trägt, bis zum
Wiedererscheinen nur im Speicher; ging die Welt vorher zu, war trotz Licht alles fort. Jetzt bekommt er es im Augenblick des Todes zurück, jedes Stück genau einmal (`boss/core/arena_rules.js`,
geprüft zu zweit in `tests/gegenprobe_kampfwelt.js`: mit und ohne „keepInventory“, durch einen Treffer oder einen Befehl). Zwei Grenzen: Ein simulierter Spieler kommt immer als neuer Spieler
wieder, darum ist nur geprüft, dass schon der Gefallene alles bei sich hat, nicht das Wiederkommen selbst. Und was gerade im Handwerksfeld liegt, kann ein Addon nicht sehen; es ist verloren.
