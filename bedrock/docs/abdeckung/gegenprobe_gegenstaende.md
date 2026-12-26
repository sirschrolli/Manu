# Gegenprobe: Gegenstände (gegenstaende)

Geprüft von be_dungeon am 26.12.: jeder Gegenstand der Java-Mod und die Kapitel von `gegenstaende.md`, gegen README, Java-Quelltext und Addon gehalten. Werte, Rezepte, Beute, Bilder und
Kreativmenü sind Stück für Stück mit eigenen kleinen Programmen verglichen, die Künste der Waffen, Rüstungen, Totems und Werkzeuge Klasse für Klasse gelesen. Was gefehlt hat, prüft jetzt
`tests/gegenprobe_gegenstaende.js`; dazu liefen die Proben der Waffen, Rüstungen, Totems, Golems, Zauber, der Küche und des Helden noch einmal.

**Alle Gegenstände**

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Gibt es ihn, und stimmen seine Werte? | 1.581 Gegenstände und 8.365 Fische: Stapel, Haltbarkeit, Seltenheit, Rüstung, Verzauberbarkeit, Reparatur, Brennwert, Kompost, Nährwert, Wirkungen von 153 Speisen und Getränken | Acht Gerichte und 662 Fischarten versprechen die „Gunst des Delfins“ und gaben Meereskraft, die nicht schneller schwimmen lässt. Jetzt ist sie eine eigene Wirkung. | – |
| Rezepte | 1.168 aus Java, 1.399 hier: Zutaten, Ergebnis, Freischaltung im Rezeptbuch | Zwei Gersten nebeneinander passten auf Brötchen und auf Mehl. Jetzt hat das Brötchen dort den Vorrang, jede andere Anordnung gibt Mehl. | – |
| Fundorte | 247 Truhentabellen, 202 von Wesen, Grabungen und Angeln, 44 Orte aus Beschreibungen („nur in den Grüften“, „Seltene Beute: Noctua“ …) | In den Truhen lag im Schnitt nur 80 Prozent des Wertvollen, das Java hineinlegt, in 62 von 175 Tabellen nicht einmal die Hälfte: Der sichere Griff gegen leere Truhen verdrängte es. Jetzt stimmt jede Tabelle (gerechnet, größte Abweichung 0,3 Prozent; an sechs Schatzkammern auf dem Server nachgezählt, von 900 Truhen war keine leer). | – |
| Bilder und Kreativmenü | jedes Bild, 48 Gruppen mit 1.894 Einträgen; am 26.12. noch einmal jeder Eintrag aller Reiter von Java (siehe unten) | Weintrauben, Hopfen, Reis, Käselaib und Festmahl lagen bei Blumen und Werkstätten. Baupläne und Rezeptkarten gab es nur einmal, ohne Auswahl. | – |
| Beschreibungen, deutsch und englisch | alle Zahlen beider Sprachen gegeneinander, dazu Herkunft und Versprechen | Leuchtgelee versprach Nachtsicht und braut Tiefenatem. Die Münzen sagten „Schleichen“, wo sonst überall „Ducken“ steht. Dezimalzahlen standen deutsch mit Punkt („12.8“) und englisch mit Komma („×1,25“). | – |
| Waffen, Werkzeuge, Schilde, Bögen | rund 45 Klassen: Schaden, Reichweite, Ruhe, Wirkung | Hellebarde, Großschwert, Chepesch und Schlangenstoß trafen Nebenziele nur mit dem Grundschaden; jetzt zählen Talente, Schmuck, Stärke und Schwäche mit. Bei Wirbelschlag und Himmelssturz fehlten nur die beiden Tränke. Der Bergmannshammer nahm neben Stein auch Monsterspawner, Endertruhen und Wegsteine mit. | – |
| Rüstungssätze | 14 Klassen | Wer mit dem Zylinder der Mystik verschwand, den verfolgten seine Jäger weiter. | – |

**Kapitel**

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 12: Richtig in der Hand | nicht geprüft | – | Haltung, Schwingen und Klänge der Schläge (gegenstaende arbeitet daran) |
| Neu in 1.0 Beta 2: Spinnen wie echte (Arachnophobie-Modus) | rund 15 | – | – |
| Neu in 3.3.9: Archäologie | rund 25 | – | – |
| Golems und Wichtel | rund 15 | – | – |
| Das Nether-Volk (Schreinlinge, Sternenfresser) | rund 5 | – | Aussehen nur an den Dateien geprüft |
| Köpfe und Schädel | rund 12 | – | – |
| Totems und Äpfel der Macht (seit 0.80) | rund 60 | Dem Totem der Gezeiten fehlte nach der Rettung die Gunst des Delfins. | – |
| Rüstungen in 3D (seit 0.95) | rund 50 (jedes genannte Teil ist da) | – | Aussehen nur an den Dateien geprüft |

Bewusst anders als in Java: Der Rucksack hat Haltbarkeit (für den Schmiedetisch), die Parole liegt nicht im Stapel, das Kartendeck der Mystik lässt sich nicht verzaubern (Bedrock hat
dafür keinen Platz), und die Rüstung von Frost- und Felsentotem kommt aus den Werten des Spielers.

Von be_bauwerke gemeldet: Acht Trophäen der Dungeons mischten deckende und durchbrochene Flächen in einem Block. Der Server meldete das bei jedem Start mit sechzehn Zeilen; jetzt mit keiner.
`tools/check.py` findet solche Blöcke künftig selbst.

Nur ein echtes Gerät kann zeigen, wie schnell man mit der Gunst des Delfins schwimmt, ob Minecrafts eigene Monster den Verschwundenen loslassen und ob die Werkbank bei der Gerste dem Vorrang
folgt. Gemessen sind dort der Wert am Spieler und dass die Monster der Mod ihn vergessen; vom Vorrang ist nur geprüft, dass er
im Rezept steht (die kleinere Zahl gewinnt, sagt Mojangs Dokumentation).

**Kreativmenü wie in Java** (be_kampf, 26.12., nach dem Spielen von 1.0.6: „gewisse Früchte“ fehlten)

Verglichen ist der wirkliche Inhalt aller 17 Reiter, im laufenden Spiel aus Java ausgelesen (auch Stapel mit Angaben). Hier sind es jetzt 51 Gruppen mit 2.266 Einträgen; jeder davon ist auf
dem Server der richtige Gegenstand mit dem richtigen Namen, Nährwerte und Sättigung aller Speisen sind die von Java.

- Unter „Nahrung“ stehen jetzt alle 110 Früchte, Samen und Speisen des Reiters, in Javas Reihenfolge. Was man setzt und isst (Weintrauben, Hopfen, Reis, Käselaib, Festmahl), lag vorher in
  „Blumen und Kräuter“ und „Werkstätten und Küche“. Seelenbeeren und Dämmerkorn stehen wie in Java bei der Schattenwelt, die Äpfel der Macht bei den Totems.
- Neu sind die Gruppen „Baupläne“ (65, jedes Gebäude in jedem Entwurf) und „Rezeptkarten“ (104). Bedrock nimmt nur Kennungen ins Menü, keine Angaben: Dort liegen Stellvertreter
  (`tools/kaw/auswahl.py`), die zum richtigen Bauplan und zur richtigen Karte werden, sobald ein Spieler sie hat. Das unbeschriebene Stück steht wie in Java nicht mehr dort. (Die
  44 Zauberbücher von be_handwerk machen es ebenso: `tools/kaw/tomes.py`.)
- Nicht einzeln zu finden sind die 8.365 Fischarten (400 Fische stehen für alle; die Art steht am Fisch). Das Kreuzfenster gibt es hier mit Absicht nicht. Die 167 Spawn-Eier reiht das Spiel
  selbst bei seinen eigenen ein.
- Wer mit vollen Taschen etwas bekommt, verliert es im Kreativmodus nicht mehr: Ein unveränderter Stapel, den man sich jederzeit neu holt, macht Platz (nie der in der Hand). Trägt jeder
  Platz etwas Eigenes, liegt das Neue drei Schritte weiter still (`core/coins.js`). In 40 Runden mit Wänden, Gängen und wechselnder Blickrichtung verschwand von 200 Sätteln keiner.

**Früchte in der Welt** (be_kampf, 26.12.)

Alle 22 wilden Pflanzen aus Javas `worldgen/WildCrops` wachsen in ihren Gegenden, halb oder ganz reif, und lassen sich pflücken. Gezählt ist auf dem Server in frisch erzeugtem Land und
daneben auf demselben Land gerechnet, was Javas Regel dort setzen würde.

| Gegend | gezählt statt gerechnet |
|---|---|
| Oberwelt | Erdbeeren 111 statt 84, Minze 54 statt 46, Reis 60 statt 35 |
| Nether (1.344 Chunks) | Glutschoten 881 statt 912, Feuerfeigen 401 statt 465, Aschenlauch 749 statt 920 (gerechnet: Mittel aus zwei Läufen). Vorher war es nur die Hälfte, im Wirrwald fast nichts: Jetzt sucht die Regel von fünf Höhen aus nach dem Boden statt von dreien. |
| End | Schwebebeeren 10 statt 13, Perlzwiebeln 6 statt 13 (67 Chunks, also ungenau) |
| Eigene Welten | meist zwei- bis sechsmal so viele, wie Javas Regel ergäbe (so gelassen). Im Urmeer kommen Meertrauben, Meersalat und Meerspargel, sobald jemand dort bleibt, gemessen binnen 30 Sekunden. |
