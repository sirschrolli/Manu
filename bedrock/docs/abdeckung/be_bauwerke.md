# Abdeckung: Bauwerke und eigene Welten

„Fertig“ heißt: Es steht im Addon und ist auf Mojangs Server geprüft. Alle 132 Bauwerke der Java-Mod kommen aus ihrem eigenen Baumeister (aufgezeichnet,
nicht nachgebaut); jede Kachel wurde gesetzt und Block für Block verglichen (4.289 Kacheln, 3,87 Millionen Blöcke; danach kamen nur noch die Burgruinen und Einstellungen einzelner Blöcke dazu). Dazu vier Orte, die in Java Merkmale der
Landschaft sind (Mondhain, Zauberbühne, Mondsteinbruch, Burgruine). Proben: `tests/tore.js`, `welten.js`, `welten_orte.js`, `spiegel.js`, `sternensturz.js`,
`pruefungen.js`, `fest.js`, für fremde Weltsamen `tests/lang/samen.js`, ein Spaziergang durch eine frische Welt `tests/lang/wanderer.js` (vier Weltsamen: erstes Bauwerk nach ein bis drei Minuten, drei bis
neun in zwölf Minuten, kein Tick über 100 ms).

Zwei fremde Weltsamen sind ganz abgesucht (`tests/lang/samen.js`): Auf 4711 fand die Suche jede Art und baute sie. Auf 31337 ebenso, nur Karawanserei und
Dünenruine nicht – sie brauchen eine Wüste, und die Suche fand dort keine. Am Erdnest fielen auf 31337 zuerst 74 Blöcke herab; seit dahinter aufgeräumt
wird, fällt an keinem der sechs Drachennester mehr etwas (nachgemessen, auch fünf Sekunden später).

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 12: Richtig in der Hand, schöne Burgen (Teil „Burgen und Bauwerke“) | fertig | Die Stammburgen, die Burgen der kleinen Reiche, Raubritterburg, Dornenschloss und die übrigen Bauwerke sind die neuen Fassungen. |
| Neu in 3.3.9: Archäologie (Teil „Grabungen“) | fertig | Grabungen und Dünenruinen stehen samt Fundstellen, Archäologe, Truhen und Mosaik; Pinsel, Fundstücke, Handel und Karten prüft `tests/finds.js`. |
| Neu in 2.0: Welten voller Wunder (Teil „Die Wunder der Welten“) | fertig | Alle 48 Wunder stehen in ihrer Welt, auf dem Grund, zu dem sie gehören. |
| Bauwerke der Schattenwelt | fertig |  |
| Die Leere | fertig | Man geht durch einen Riss und steht nach gut sechs Sekunden auf der Ankerinsel (so lange entsteht das Land). Die Bruchstücke treiben in zwei Lagen, die großen unten, flache Splitter hoch darüber. |
| Der Abgrund | fertig | Drei gewellte Lagen aus Bruchstücken statt eines Raums voller Rauschen, dazu die gekippten Splitter der Java-Mod. |
| Bauwerke der Oberwelt | fertig | An den Grenzen der Reiche stehen Wachtürme, und manches Dorf hat Höfe vor den Häusern: Schafstall, Scheune, Windmühle, Sägewerk, Stollen, Fischerhütte. Minecrafts eigene Bauwerke entstehen wie in Java in neuem Land nicht mehr: Die meisten gar nicht erst (`tools/kaw/lands.py`), Minen, Portalruinen und Festungen mit Endportal räumt ein Script weg, bevor jemand hinkommt. Enderaugen fliegen zum Sternensturz, sein Portal öffnet sich mit dem zwölften Auge. |
| Bauwerke des Nethers | fertig |  |
| Bauwerke des Ends | fertig | Die Elytren hängen in drei von fünf Sternwarten. |
| Das Urmeer | fertig | Weniger als halb so tief wie in Java (Wasser zu setzen kostet auf Bedrock mehr als jeder Stein). Die Reise dauert rund 15 Sekunden; der Tang wächst noch, wenn man schon angekommen ist. Seit 1.0.13 gehen Boote dort unter wie in Java 1.1 (`gear/boats.js`, Probe `tests/boote.js`). Gegenstände schwimmen in Bedrock nicht von selbst: Die Ladung hält ein Script oben (`boss/core/keep.js`). |
| Das Feenreich | fertig | Die Sonne steht dort nicht still: Die Tageszeit gilt auf Bedrock für alle Welten. |
| Bauwerke in der Welt | fertig | Burgruinen in Ebenen, Wäldern und Taiga, manche mit Banditen. |

## Wer was baut

Seit dem 26. Dezember 2026 setzt der Weltgenerator von Bedrock die meisten Bauwerke selbst, zusammen mit dem Land: 46 Arten an der Oberfläche und sieben in der Tiefe, jede in ihren
Spielarten und gedreht, wie es der Weltsamen will. Geprüft ist jede Art Block für Block gegen ihre Vorlage (`TESTS=generator_1`, `generator_2`, `generator_tief`). Was er nicht kann,
baut weiter ein Script, der Bauhof: Dörfer, Burgen, Wachtürme, Buchten, Einmaliges, Nether und End – eine Stelle zur Zeit, nie näher als 80 Blöcke an einem Spieler.

- Karten und Aufträge finden Bauwerke in Land, das es noch nicht gibt: Das Script rechnet aus dem Weltsamen, was der Generator dort setzen wird. An der Oberfläche stimmte
  das in 74 von 75 zufälligen Feldern, im Tiefen Dunkel in 29 von 30 (`TESTS=kathedrale`). Karten meiden Stellen, an denen die Landschaft gleich nebenan wechselt.
- Bauwerke halten Abstand: Der Generator setzt je Feld von 256 Blöcken höchstens eins. Burgen, Dörfer und Einmaliges, die der Bauhof dazustellt, lassen 48 Blöcke frei, wo es
  geht. Von 77 Burgen stehen drei näher als 32 Blöcke an etwas anderem (`TESTS=abstand`).
- Welten aus älteren Fassungen laufen weiter (`TESTS=altewelt`). Schneidet der Generator am Rand des schon erkundeten Landes ein Bauwerk durch, baut der Bauhof den Rest nach
  (`TESTS=angeschnitten`).

## Was für alle eigenen Welten gilt

- Das Land entsteht vor den Spielern her, auch vor einem Boot (acht Blöcke je Sekunde). Wer viel schneller fliegt, kommt an seinen Rand; dort hält ihn ein
  sanfter Fall, bis der Boden da ist. Es ist 14 Schichten dick (Urmeer 7), darunter liegt Grundgestein; Höhlen gibt es dort nicht. Sichtweite 144 Blöcke,
  auf Handys 92, dahinter Dunst. Jede Gegend hat ihren Dunst, ihre Klänge, ihre Wesen und ihren Bewuchs.
- Jedes Tor führt hin und zurück (Schattentor, Feentor, Leerenriss, Abgrundriss, Gezeitentor). Wer ins Nichts stürzt, wird verwundet am nächsten Anker oder dort
  ausgespuckt, wo er zuletzt sicher stand. Bricht ein Rahmen, erlischt sein Tor.
- Schlafen kann man wie in Java nur im Urmeer; im Feenreich und in der Schattenwelt merkt sich das Bett trotzdem, wo man erwacht.

## Damit das Bauen nicht ruckelt

Gemessen auf Mojangs Server, je Sekunde im Umkreis von 160 Blöcken um einen Spieler (ein „Würfel“ sind 16 × 16 × 16 Blöcke, die sein Gerät neu zeichnen muss):

| Lage | vorher | jetzt |
|---|---|---|
| vier Spieler rennen drei Minuten durch neues Land | bis 1.531 Aufrufe, bis 77 Würfel | bis 9 Aufrufe, bis 13 Würfel |
| Rennen durch Feenreich und Schattenwelt | bis 8.571 Aufrufe, bis 718 Würfel | bis 317 Aufrufe, bis 175 Würfel |
| Siedlung mit sechzehn Leuten, der Baumeister baut | im Mittel 7, bis 26 Würfel | im Mittel 3, bis 9 Würfel (gleiches Bautempo) |

Und trotzdem steht alles, bevor jemand ankommt (vier Spieler zugleich, Anteil der Zeit in einem Feld, das noch nicht bebaut ist):

| Lage | vorher | jetzt |
|---|---|---|
| Rennen durch neues Land | 0,0 % | 0,0 % |
| Reiten mit elf Blöcken je Sekunde | 10,0 % | 1,1 % |

Auf einem schwachen Server (ein Kern, davon die Hälfte, drei Spieler; Mojangs Server 1.26.71, 26. Dezember 2026, je eine Messung). Anteil der Ticks über 55 ms:

| Lage | ohne Addon | mit Addon |
|---|---|---|
| stehen in neuem Land | 0,0 % | 1,0 % |
| rennen in neues Land | 18,7 % | 19,1 % |
| reiten in neues Land | 35,2 % | 31,3 % |
| stehen danach, während der Bauhof baut | 2,1 % | 11,7 % |
| kämpfen, je zwölf Monster | 0,0 % | 6,4 % |

Land mit Addon zu erzeugen kostet rund 15 % mehr Rechenzeit als ohne: Bauwerke 4,5 %, Erze und Bewuchs 3,5 %, der Rest sind die Landschaften. Nachgemessen wird mit `STRECKE=3 SCHWACH=50`
(`tools/bds.sh`); was am meisten kostete und wie es behoben ist, steht im Kopf von `world/climate.js`, `world/yard.js` und `core/time.js`.

## Was nur ein echtes Gerät zeigen kann

Wie schnell das Land auf einem Handy nachwächst (der Takt richtet sich nach dem Gerät, `world/pace.js`), wie Himmel und Dunst der Welten aussehen und ob der
Übergang durch ein Tor (dunkler Bildschirm) lang wirkt.
