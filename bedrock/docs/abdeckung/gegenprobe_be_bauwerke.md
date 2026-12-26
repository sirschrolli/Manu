# Gegenprobe: Bauwerke und eigene Welten (be_bauwerke)

Geprüft von be_ereignisse am 25. und 26.12.: die mit „fertig“ gekennzeichneten Kapitel von `be_bauwerke.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten – und jedes Bauwerk
angesehen: gezeichnet von zwei Seiten, im Grundriss, dazu mit einem neuen Prüfwerkzeug (`tools/pruefe_bauwerke.py`: schwebt etwas, hängt etwas ohne Halt, ist eine Tür zugemauert, ein Bett ohne
Platz, eine Truhe zugedeckt oder ohne Beute, ein Raum stockfinster, eine Truhe unerreichbar). Auf Mojangs Server gesetzt und Block für Block mit ihren Kacheln verglichen sind 452 Spielarten aus
einem Stück (`tests/lang/pflege_alle.js`), die 20 Burgen (`tests/pflege.js`) und die Häuser aller 72 Dörfer (`tests/lang/pflege_dorf.js`): höchstens zehn Blöcke anders, fast immer keiner.
Spiegelhalle und Hort des Weltenfressers baut die Probe ihres Bosses.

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
Naturmagierturm, Dornenschloss, Korallenpalast, Fenster und Fahnen der Aschenesse, Burgruinen, dazu die 17 Lehmdörfer der Wüste: Ihre glatten Kästen mit leerem Flachdach haben jetzt Balkenköpfe,
hölzerne Erker, blühende Ecken und Dächer, auf denen gelebt wird (Sonnensegel, Dachterrasse mit Leiter, Kuppel). Die Umbauten stehen in `tools/kaw/pflege*.py` und wirken auf Kacheln
wie auf die ganzen Vorlagen des Weltgenerators.

Nebenbei gefunden: Einzelne Muster sahen wie ein Kreuz oder ein Sechsstern aus (Masten der Flöße, ein Mosaik der Arkansphäre, Strahlen am Leerenthron); sie haben jetzt eine andere Form. An den
Walgerippen des Wassernests waren die Rippen gepunktet und schwebten. Truhen, die zur Wand hin aufgingen, sind gedreht.
Alle Dorfhäuser außer den Pfahlbauten standen einen Block zu hoch auf dem Land statt darin, vor den meisten Haustüren lag dadurch eine Stufe. Jetzt richtet sich der Fußboden wie in Java nach
dem Weg vor der Tür. In denselben drei Dörfern (32 Türen) waren vorher 12 ebenerdig, jetzt sind es 25; die übrigen haben eine Stufe, wie Java sie auch zulässt.

## Zweite Prüfung: Der Weltgenerator in neuem Land

Auf drei Samen (11, 2024, 77) wurden 65 Orte aus 57 Arten in unberührtem Land aufgesucht, samt Umgebung Block für Block aufgenommen und von vier Seiten gezeichnet: Einbettung ins Gelände, Bäume,
Wasser, Kanten, Bewohner, Keller, Drehung. Gut waren von Anfang an Drehung, Keller, Bewohner und Wächter, die Lichtungen im Wald und die Burggräben. Behoben wurde:

| Befund | Jetzt |
|---|---|
| Über einem Wasserstollen war das Land auf 126 × 126 Blöcken eingeebnet, für ein Brunnenhaus von 7 × 7. Von Hügeln blieb ein Dach über einem Schlitz. Bei der Krypta war es ein Drittel zu viel. | Der Generator ebnet um jedes Stück einer Vorlage, auch um leere. Leere Randstücke entfallen (`puzzle.py`: `tiles`, `_visible`); Hügel, Bäche und Seen darüber bleiben. |
| Am Hang ragte die ebene Platte fünf Blöcke dick frei über das Tal, im See stand sie mit scharfen Ecken im Wasser (Fallentempel, Krypta, Grabungsstätte, Dünenruine). | `world/slopes.js` schüttet dort einen Hang an, mit dem Boden der Umgebung, mal breiter, mal schmaler. |
| Wo die Platte in einen Berg schneidet, stand eine gerade Wand, und nackter Stein lag als Rechteck davor. | Am Fuß der Wand liegt Geröll, der Stein bekommt den Boden der Umgebung. |
| Ein Fluss, der in den Grundriss reichte, blieb als schmaler Graben neben den Zelten stehen (Expedition). | Er wird mit aufgefüllt; Burggräben sind ringsum geschlossen und bleiben. |
| Uferdörfer mit Stegen und Booten standen mitten im Land. | `world/villages.js` nimmt dort ein anderes Dorf derselben Bauweise. |
| Nach dem Roden lagen Bambus, Schneebälle und Blumen herum, jedes Stück ein eigenes Wesen. | Der Bauhof räumt sie weg (`build.js`: `CHAFF`). |
| Dörfer am Hang: Jede Säule der Wege und Plätze bekam ihre eigene Höhe. Torbögen standen in Stufen zerschert, eine Torsäule fiel 16 Blöcke tief in einen Graben. | Der Platz ist eben wie in Java, Torbögen und Laternen bleiben in einem Stück, schmale Gräben werden überbrückt (`build.js`: `street`). |
| Die Tafeln an den Dorftoren waren leer. | Dort steht der Name des Dorfs. |
| In einer Reichsburg lagen zwei Kronleuchter am Boden: Ihre Kette kam erst mit der nächsten Kachel. Ebenso einzelne eigene Hängelaternen. | Sie werden mit dem Block darüber gesetzt (`structures.py`: `HANGS`, `kaw:hanging`). |
| Eine Turmwache lief auf Streife von der Plattform und fiel hinunter. | Wer auf einem Turm oder Wehrgang steht, hält dort die Stellung (in Java geht er Streife). |
