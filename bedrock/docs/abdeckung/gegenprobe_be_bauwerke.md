# Gegenprobe: Bauwerke und eigene Welten (be_bauwerke)

Geprüft von be_ereignisse am 25. und 26.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_bauwerke.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten – und jedes Bauwerk
angesehen: gezeichnet von zwei Seiten, im Grundriss, dazu mit einem neuen Prüfwerkzeug (`tools/pruefe_bauwerke.py`: schwebt etwas, hängt etwas ohne Halt, ist eine Tür zugemauert, ein Bett ohne
Platz, eine Truhe zugedeckt oder ohne Beute, ein Raum stockfinster, eine Truhe unerreichbar). Auf Mojangs Server hat `tests/pflege.js` und `tests/lang/pflege_alle.js` alle 474 Spielarten außer
den Dörfern gesetzt und Block für Block mit ihren Kacheln verglichen; was dabei noch abfällt, braucht nur sein Meer oder seinen Boden (Tang, Anemonen, Chorus auf der Wiese der Probe).

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 12 (Teil „Burgen und Bauwerke“) | rund 30, alle 20 Burgen und 40 Wachtürme | In sechs Burgen lag das Thronpodest neben dem Thron, und runde Wachtürme waren hinter der Tür zugemauert (beides auch in Java). Leitern, Wandbanner und Fackeln, deren Wand in der Nachbarkachel liegt, fielen beim Bauen ab. | – |
| Neu in 3.3.9: Archäologie (Teil „Grabungen“) | rund 25 | Eine der vier Dünenruinen hatte nur zwei statt drei verdächtige Sandstellen. Ausgrabungen in Wüste, Tafelland und roter Erde lagen in einer Wiese. | – |
| Neu in 2.0 (Teil „Die Wunder der Welten“) | rund 60, alle 48 Wunder | Die Schmugglerhöhle stand ohne Fels und ohne ihren Wasserarm im Freien, Palmen und Lagerfeuer der Piratenbucht schwebten bis neun Blöcke hoch, die Glocke der Seelenkapelle hing an einem schwebenden Balken. | – |
| Bauwerke der Schattenwelt | rund 35 | **Kristallmine:** Unter der Schattenwelt ist nach vierzehn Schichten Schluss; Halle und Stollen lagen 26 Blöcke tief offen über dem Nichts. Sie bringt jetzt ihren Fels mit. | – |
| Die Leere | rund 40 | – | – |
| Der Abgrund | rund 45 | Von keinem Bruchstück stürzte Wasser oder Lava, und in den „Bruchlanden“ trieben nur Wüstenstücke; jetzt Wiesen mit Eichen, manche kopfüber, und an jedem fünften Stück ein Fall. | – |
| Bauwerke der Oberwelt | rund 90; die Biome aller 132 Bauwerke nachgerechnet | **Wasserstollen:** ein Beispiel aus fünf Teilen statt eines Netzes; jetzt Netze aus 24 bis 29 Teilen mit Zisternen, Treppen und Nischen (`pflege_netze.py`), am Fuß der Leiter kommt man auch aus dem Becken. Dungeontor, Köhlerei, Muschelfeld, Ausgrabung, Räuberlager und Fehlerzone sahen in jeder Landschaft gleich aus; jetzt wie in Java passend zum Biom (`looks.py`). Im Rahmen der Glutpforte konnte Gras stehen, dann ließ sie sich nicht entzünden. | – |
| Bauwerke des Nethers | rund 60 | **Aschenesse:** Drei Tore führten ins Leere; jetzt gehen wie in Java vier Brücken ab, je zwei zu einem Wachturm und zu einer Felsstube (Glutkammer, Vorrat, Wachstube, Kerker). **Flammenheiligtum:** Ohne Stege kam niemand auf die Plattform, und sein Lavasee stand drei Blöcke über dem Lavameer; jetzt drei Stege, eine Anlegestelle, zwei Ufer. | – |
| Bauwerke des Ends | rund 30 | – | – |
| Das Urmeer | rund 45 | Gefütterte Delfine führten nirgendwohin; jetzt schwimmen sie zum nächsten Tempel, Muschelfeld oder Seedrachen voran (`world/dolphin.js`). | – |
| Das Feenreich | rund 45 | – | – |
| Bauwerke in der Welt | rund 15 | Die Burgruinen waren ein Hof von neun mal neun Blöcken mit vier Säulen; jetzt Ringmauer, vier Ecktürme, Tor, Bergfried, Efeu, bei den Banditen ein Lager (`pflege_ruinen.py`). | – |

**Warum gerade diese drei Lücken:** Wasserstollen, Aschenesse und Flammenheiligtum sind in Java die einzigen Bauwerke, deren Teile erst das Gelände festlegt. Der Exporter nimmt die Muster aus
der Werkstatt (`SiteLab`), und dort stehen sie verkürzt. Alle übrigen Arten bestehen aus einem Stück und sind vollständig.

**Schöner als in Java** („viele Gebäude, vor allem die Schlösser, echt hässlich“): alle Burgen und Wachtürme (Sockel, Gesims, Lisenen, Bogenfries, Portal mit Giebel, belebter Hof, eingerichtete Säle),
Naturmagierturm, Dornenschloss, Korallenpalast, Fenster und Fahnen der Aschenesse, Burgruinen. Die Umbauten stehen in `tools/kaw/pflege*.py` und wirken auf Kacheln wie auf die ganzen Vorlagen des
Weltgenerators.

Nebenbei gefunden: Einzelne Muster sahen wie ein Kreuz oder ein Sechsstern aus (Masten der Flöße, ein Mosaik der Arkansphäre, Strahlen am Leerenthron); sie haben jetzt eine andere Form. An den
Walgerippen des Wassernests waren die Rippen gepunktet und schwebten. Truhen, die zur Wand hin aufgingen, sind gedreht.
