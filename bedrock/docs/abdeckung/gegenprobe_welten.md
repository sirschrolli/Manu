# Gegenprobe: Die eigenen Welten aus Sicht des Spielers (be_bosse2, 26.12.)

Schattenwelt, Feenreich, Leere, Abgrund, Urmeer, Spiegelreich und die Kampfwelten, mit zwei Spielern auf Mojangs Server durchgespielt. „Gedrosselt“ heißt
`SCHWACH=50`: ein halber Rechenkern, so langsam wie ein schwacher Realm. „Mondinseln“ gibt es in der Mod nicht als Welt: Schwebende Inseln hat die Schattenwelt,
die Mondbühne ist eine Kampfwelt.

## Hin und zurück

Zeit vom Schritt in den Schleier, bis man drüben auf festem Boden steht (gedrosselt, beide treten zugleich ein; `TESTS=reise_zwei`, die Spalte mit Vorlauf aus
`reise_nebel`, kurz vor den letzten Änderungen gemessen). Die Läufe streuen: Die Schattenwelt brauchte in einem früheren 3,4 Sekunden.

| Welt | vorher (der Zweite) | jetzt (beide) | mit 20 Sekunden Vorlauf | noch einmal | zurück |
|---|---|---|---|---|---|
| Feenreich | 13,3 s | 3,3 s | 1,3 s | 1,9 s | 2,0 s |
| Urmeer | 25,3 s | 14,1 s | 1,1 s | 1,4 s | 1,4 s |
| Leere | 12,2 s | 1,3 s | 1,6 s | 0,9 s | 1,1 s |
| Abgrund | 12,2 s | 3,5 s | – | 0,9 s | 1,3 s |
| Schattenwelt | 19,3 s | 8,7 s | 1,4 s | 1,4 s | 9,4 s (der Siegelkreis lag 583 Blöcke weit) |

Auf einem gewöhnlichen Server (`TESTS=welten`): Feenreich 2,5 statt 7,4, Schattenwelt 3,0 statt 15,2, Leere 2,3 statt 6,9, Abgrund 2,3 statt 7,1, Urmeer 13,1 statt 16,2 Sekunden.
Im Urmeer ginge es in fünf bis sechs, dann aber holte ein Boot, das eine halbe Minute später losfährt, das Land fast ein (16 Blöcke voraus). Darum entsteht dort mehr schon
im Dunkeln.

Unterwegs, 50 Sekunden geradeaus, blieb in keinem Lauf des Endstands jemand ohne Land. Am knappsten war es im Urmeer mit 48 Blöcken voraus (im Boot; vorher 24 bis 72), im
Feenreich mit 88 (vorher 48 bis 88) und in der Schattenwelt mit 24. Dort waren es vorher 88 bis 96: Das ist schlechter geworden, denn wer früher ankommt, hat mehr Land noch vor sich.

Beide stehen an derselben Stelle (0,0 Blöcke auseinander), ohne Schaden und ohne Wasser unter den Füßen; drüben entsteht genau ein Tor.

| Gefunden | Jetzt |
|---|---|
| Wer in einer eigenen Welt starb und dort kein Bett hatte, erwachte auch dort, fern jedes Tores oder über dem Nichts (so hält es Bedrock) | Er erwacht daheim, am Bett oder am Anfang der Welt, auf festem Boden; aus den Kampfwelten ebenso (dort fiel er bisher aus Höhe 120) |
| Traten zwei zugleich durch ein Tor, bauten in Leere und Abgrund beide eines, und der Zweite kam Sekunden später an | Sie kommen im selben Augenblick an, das Tor baut nur der Erste |
| Der Blick wurde wieder hell, während das Land noch entstand; auf dem Rückweg war er es immer | Dunkel bis zur Ankunft, dann lichtet es sich |
| Solange war nur Schwarz zu sehen | Name der Welt, ein Satz über sie, ein Balken, wie weit das Land ist |
| Der Platz drüben wurde Scholle für Scholle gesucht, in der Leere bis zu 49 nacheinander | Nur, was näher liegen kann, und mehrere zugleich: in der Leere 26, im Feenreich 5 statt 22 |
| Man kam am Rand einer Scholle an, also mussten bis zu vier fertig werden | Man kommt in der Mitte an, eine genügt |
| Wer reiste, wartete, bis fertig war, was gerade für andere entstand, Land oder Bauwerk | Er hat eigene Hände; alles andere ruht solange |
| Wer im Dunkeln stand, konnte getroffen werden; ein Fehler im Land hätte ihn dort für immer stehen lassen | Nichts trifft ihn; nach zwei Minuten wird es hell, mit einer Nachricht |
| Wer sein Tor erst baut, wartete trotzdem die ganze Zeit | Das Land drüben entsteht schon, sobald der Rahmen wächst, der Schlüssel in der Hand liegt oder das Siegel bricht |
| Die Erze waren nach ihrer Dichte im Fels umgerechnet, ohne die Halbierung der Härte: Je Chunk lag meist weniger als in Java (Aquamarin 2 statt 15 Blöcke), nur Himmelseisen und Abyssit lagen öfter | Je Chunk so viel wie in Java, auf unser dünneres Land umgerechnet (gilt für Land, das neu entsteht) |

Auf dem Weg nach Tod, Abmelden mitten in der Reise und Neustart des Servers führt dasselbe Tor an dieselbe Stelle, kein zweites entsteht
(`TESTS=reise_heim`). Musik: Die Stücke der Welt beginnen kurz nach der Ankunft wie bisher, im Dunkeln klingt leise das Tor.

## Bauwerke

Von der Ankunft daneben, bis sie stehen, das Land darunter mitgezählt (`TESTS=welten_orte`, gewöhnlicher Server): Krakenschlund 41 statt 50 Sekunden, Meeresdorf 33 statt
44, Seelenpferch 18 statt 29. Gedrosselt sind es über 70, –, 36 bis 43. Zusehen kann trotzdem niemand:

- Wer sich umsieht, dem entsteht schon das nächste Bauwerk im Umkreis von 280 Blöcken; kommt jemand einem Bauplatz auf 96 Blöcke nah, geht es schneller.
- Der Dunst endet vor allem, was noch nicht fertig ist, in sechs Stufen von 144 bis 20 Blöcken, und lichtet sich danach. In drei Proben, in denen jemand geradewegs
  darauf zulief, war in keiner einzigen halben Sekunde etwas Unfertiges zu sehen.
- Man kommt nicht neben einem Bauplatz an, und wer unterwegs ist, bekommt zuerst das Land vor sich: Solange dort etwas fehlt, beginnt kein Bauwerk.

## Stimmung

- **Himmel**: Bedrock gibt eigenen Welten keinen. Über dem Feenreich hängt jetzt die Abendsonne knapp über dem Horizont, gegenüber der Mond; über der Schattenwelt
  Mond und Sterne, über der Leere Sterne und eine Milchstraße. Hinter Bergen sind Sonne und Mond untergegangen, im Nebel sieht man keine Sterne.
- **Dunst**: Er wechselt erst, wenn man anderthalb Sekunden in einer neuen Gegend ist (sonst flackerte er auf der Grenze).
- **Abgrund**: Seine weiten Platten waren so spärlich bewachsen wie in Java und wirkten kahl. Jetzt stehen auf den Bruchlanden Haine aus Eichen und Birken,
  umgestürzte Stämme, bemooste Felsen und Reste von Häusern, auf dem Nethergestein Felsnadeln, Glutschlote und Knochenbögen, auf dem Endstein mehr Chorus.
- **Schattenmeer**: in Java leer; hier glimmen Algen am Grund, dazwischen steht Tang.
- Musik, Klangteppiche und Teilchen kommen je Gegend an (`TESTS=ambience_welten`), die Bilder von oben zeichnet `tools/weltkarte.py`.

## Kampfwelten

`TESTS=kampfwelt_reise`, zu zweit, gedrosselt: beim ersten Mal Thronwelt 2,3, Weltenschlund 0,8, Schöpfung 1,4 Sekunden, danach je 0,2; zurück 0,1, genau an den alten Platz.
Bisher war es höchstens drei Sekunden dunkel: Entstand die Bühne länger, stand man noch einmal hell am Hort und war dann plötzlich fort. Jetzt bleibt es dunkel bis zur
Ankunft, mit Name und Satz (acht eigene). Der Boss erwacht erst, wenn seine Gegner die neue Welt vor sich sehen, nach ein bis zweieinhalb Sekunden: Vorher
verpassten sie den Anfang.

Nebenbei: Nahm das Spiel einen Text nicht an, blieb die ganze Anzeige dieses Spielers stehen (`core/screen.js`); jetzt fällt nur dieser eine aus.

## Grenzen

- Kein Mensch hat das gesehen: Geprüft sind Regeln, Zeiten und gezeichnete Bilder.
- Die Tageszeit der Oberwelt läuft in den eigenen Welten mit; feste Dämmerung kann ein Addon nicht.
- Die Himmelsbilder hängen 60 Blöcke weit; vor noch fernerem Land können Sterne stehen. Beim Laufen wandern sie mit (`core/drift.js`); wer scharf abbiegt oder stehen bleibt, sieht sie eine halbe Sekunde
  lang um ein, zwei Grad verschwimmen.
- Für die Zeit, die das Gerät selbst zum Laden braucht (im Film rund eine Sekunde Erdtapete), gibt es keinen eigenen Bildschirm.
