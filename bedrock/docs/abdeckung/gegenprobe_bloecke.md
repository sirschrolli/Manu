# Gegenprobe: Blöcke, Pflanzen und die Landschaft der Oberwelt (bloecke)

Geprüft von be_ereignisse am 25. und 26.12.: die mit „fertig“ gekennzeichneten Kapitel von `bloecke.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten. Wo sich etwas zählen
lässt, wurde es für alle auf einmal nachgerechnet statt an Beispielen: jedes Rezept, jede Erzhöhe, jeder Halt eines Blocks, jede Landschaftsregel mit ihren Biomen. Dazu eine Messung auf Mojangs
Server (1.26.71): 30 Biome der Oberwelt und die zwei neuen Landschaften, je zwei Flächen von 96 × 96 Blöcken, gezählt, was wirklich darin steht. Farben und Bilder beurteilt diese Gegenprobe nur, wo sie auffielen.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 3.3.9: Archäologie (Teil „Blöcke“) | rund 15 | – | – |
| Neu in 3.3.7: Treibsand in freier Natur | rund 25 | Wer im Treibsand oder Morast erstickte, hinterließ keine Meldung; jetzt liest man wie in Java „… wurde vom Treibsand verschluckt“ und „… versank im Morast“. | – |
| Neu in 3.2.1: Gärten und Statuen (Teil „Statuen, Rosenbogen, Formschnitt“) | rund 25 | – | – |
| Pflanzen der Schattenwelt | rund 20 (jede Pflanze je Gegend) | – | – |
| Die neue Oberwelt | rund 90; dazu alle 93 Landschaftsteile der Java-Mod | An Flüssen wuchs kein Schilf (gemessen: keins auf zwölf Fluss-Chunks): Die Regel verlangte schon für die Mitte des Beets eine Stelle am Ufer. Im Nebelmoor fehlten die Blasseichen, auf den Königsauen die Wildblumen und das hohe Gras, an der Korallenküste die Seegurken, im Urhain Büsche und Glühwürmchenbüsche, auf den Aschefeldern das trockene Gras. Alles von bloecke behoben (1c087c62) und danach nachgemessen: Auf den Fluss-Flächen steht jetzt Schilf, auf den Aschefeldern trockenes Gras, und Frostgipfel, Sturmküste, Bleicher Garten, Gipfel, Tafelland und Dschungel tragen ihre eigenen Steine, Kristalle, Felsen und Pflanzen. | – |
| Das lebendige Meer (Teil „Blöcke“) | rund 5 | – | – |
| Die Tiefe des Meeres (Landschaften und Meeresleuchten) | rund 20 | – | – |
| Unter Wasser: Meereshölzer und Meeresbäume | rund 25 | – | – |
| Köpfe und Schädel | rund 15 | – | – |
| Erze und Rohstoffe | rund 40 (jede Höhe, jede Beute) | – | – |
| Bauen und Einrichten | rund 45 | Der Käselaib fiel vom Eichentisch: Er hält jetzt wie in Java auf allem, was in der Mitte trägt. Unter Seelaternen und an durchwurzelter Erde hielt nichts (Kronleuchter, Leuchtkappen …), weil „lantern“ und „roots“ im Namen als weich galten; im Eis- und im Wassermagierturm fiel deshalb der große Kronleuchter herab. | – |

Für alle Rezepte zugleich: Zu jedem der 1.061 Rezepte der Java-Mod (Werkbank, Steinmetz, Öfen, Schmiedetisch, Braustand) gibt es eins im Addon, mit derselben Form und derselben Menge. Alle
Regeln, woran ein Block hält (39 Klassen mit eigenem `canSurvive`), sind mit denen im Addon verglichen; falsch war nur der Käselaib.

Nebenbei gefunden: Von Javas dreizehn eigenen Todesarten nannte das Addon nur zwei beim Namen (Sonnenlicht und Himmelsblitz). Jetzt meldet `core/epitaph.js` auch Treibsand, Morast,
Dungeonfalle, Felskugel, Einsturz, Verbluten, Koboldkniff, Steinkugel, Ballistenbolzen, Rammbock und das Licht des Schöpfers; dafür genügt bei `hurt` die Angabe `death`. Die Meldung des Spiels
steht weiterhin daneben, sie lässt sich nicht unterdrücken. Die Fensterbilder und das gekreuzte Fachwerk
sind keine Kreuzzeichen: Das Fachwerk hat eine Schrägstrebe wie eine Kiste, das Schwertfenster zeigt ein Schwert, das Rosenfenster eine Blüte.
