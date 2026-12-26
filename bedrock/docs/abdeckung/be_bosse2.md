# Abdeckung: Die Bosse der Welten

„fertig“ heißt: im Addon und mit Proben auf Mojangs Server geprüft (`tests/bosse2_*.js`: jede Kunst einmal ausgelöst und getroffen, alle Phasen, Sieg mit Beute, danach frei
kämpfen gelassen; die Horte vom Betreten bis zur Gabe, die ihn zurückruft, und alle noch einmal in ihren echten Bauwerken; der letzte Kampf so, wie ihn ein Spieler erlebt:
Kapitel, Schöpferfunke, Altar, drei Gestalten, Beute, Epilog). Kein Boss der Java-Mod fehlt. Wie es aussieht und klingt, hat dort niemand gesehen: Das kann nur ein echtes Gerät. Für alle gilt:
Vor jeder Kunst warnt etwas (Kreis, Linie, Blasen, Haltung), auch wo die Java-Mod nur die Haltung zeigt. Waffen, Trophäen und Köpfe aus der Beute stehen bei den Gegenständen, die
Bauwerke bei den Bauwerken.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Die Tiefe des Meeres: Karkinos, der Riffkoloss | fertig | Den Zangengriff löst auch Schaden. Der Gezeitenspeer bricht beim Tod in einem von fünf Kämpfen aus der Kuppel. |
| Das Feenreich: Noctua, die Mottenkönigin | fertig | |
| Der Zerbrochene König | fertig | Seine freien Hände greifen gleich weit wie in Java, aber immer vor ihm (nicht genau zum Ziel). Den Sternenstrahl senkt er auf die Füße seines Ziels; wer springt, wenn er kommt, ist darüber (von vier Blöcken an, auch über einen Realm: `tests/springen.js`), direkt unter dem König geht er wie in Java über einen hinweg. |
| Der Weltenfresser | fertig | Er kreist in 34 statt 40 Blöcken (so bleibt sein Leib auf dem Handy geladen). Der Rissatem folgt dem Ziel, statt feste Kreise zu ziehen. Sein Kopf auf der Trophäe pulsiert nicht. |
| Der Kraken | fertig | Abgetaucht liegt er wirklich zwanzig Blöcke tief (in Java nur sein Bild). Der Armfeger lässt die Seite, über die er fegt, vorher aufschäumen, der Würgegriff zeigt eine Linie aus Blasen. |
| Malleus, der Glutschmied | fertig | Die Bahnen des Glutfächers leuchten vorher auf. |
| Asteria, die Sternenreiterin | fertig | Das Sternbild ist ein Fünfeck statt eines Pentagramms. |
| MissMystik, die Feen-Zauberkünstlerin | fertig | |
| Anni der Troll | fertig | Beim Gummiband fällt der Hieb immer nach 35 Ticks; springt er öfter, springt er dichter. |
| Schrolli der Schöpfer | fertig | Die Ehrentitel stehen vor dem Namen, aber nicht im Chat und nicht in der Spielerliste (das kann nur die Beta-Schnittstelle). Zeichen auf Weltkugel und Stola sind Edelsteine und Knöpfe statt Kreuze, der Prismenkäfig ein Sechseck, das pulsiert, statt eines Sechssterns. Das Sternbild zieht seine erste Linie nah am Ziel, die Augenstrahlen kreuzen sich dort, wo es stand. Sein Leuchten ist in die Bilder hineingerechnet. In stehender Zeit sind Laufen und Springen gesperrt (die Kamera nicht). Das weiße Licht der Verwandlungen hält, bis die neue Bühne steht (rund vier Sekunden länger). |
| Neue Angriffe der Bosse (Anteil der zehn Weltenbosse) | fertig | |
| Der Zorn der Bosse, Die Himmelswacht der Bosse, Die Bossleisten (Anteil der zehn Weltenbosse) | fertig | |
| Die Kampfdimensionen der großen Bosse (Anteil: Mondbühne, Glutesse, Sternenzelt, Fehlerraum, Thronreich, Weltenschlund, Schöpfung) | fertig | Der Kampfplatz bleibt geladen, solange gekämpft wird, auch wenn alle Spieler auf einer Seite stehen. |
