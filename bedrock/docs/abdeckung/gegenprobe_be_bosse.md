# Gegenprobe: Drachen, Nyxar, Erzmagier, Kampfwelten und das Gerüst der Bosse (be_bosse)

Geprüft von be_bosse2 in der Nacht vom 25. auf den 26.12.: die Kapitel von `be_bosse.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten, dazu der zweite Film des Nutzers
(72 Sekunden Kampf gegen Anni). Gezählt sind nachprüfbare Aussagen, getrennt nach Sätzen und Angaben in Tabellen, zusammen 465. Was sich rechnen lässt, wurde gerechnet, ohne das Spiel: die
Zorntabelle (34 Bosse) und die Phasentabelle der README, die 114 Angriffe der sieben Drachen (Name, Dauer, Ruhe, Phase, Ort) und 51 Beutetabellen gegen Java. Was gefehlt hat, prüft jetzt
`tests/gegenprobe_bosse.js`. „Bossrush“ aus dem Auftrag gibt es weder in der README noch in der Java-Mod.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Die Drachen-Bosse | 17 Sätze, 18 Angaben | Beim Drehen auf der Stelle glitten die Beine, statt zu treten; der Schwanz drehte starr mit, statt nachzuschwingen; bei einem Treffer zuckte der Drache nicht. Sein Glühen war immer gleich; jetzt pulsiert es wie in Java, heller und schneller, je wütender er ist, flammt vor dem Odem auf und erlischt im Tod (`tools/kaw/glut.py`; nachgerechnet, Werte gleich). | Sonnenstrahl 62 statt 68 Ticks, Eiszapfen und Samenregen zwei Ticks länger, Nyxars Schattenklauen 102 statt 84. |
| Nyxar und die Schattenzitadelle | 14 Sätze | – | – |
| Die Nester | 7 Sätze, 12 Angaben | – | – |
| Neue Angriffe der Bosse | 10 Sätze | – | – |
| Der Zorn der Bosse | 14 Sätze, 120 Angaben | Wer einen Boss unter halber Kraft verließ und wiederkam, erlebte den Ausbruch noch einmal; jetzt ist er gleich im Zorn. Der Zornruf der sechs Erzmagier war stumm (der Klang hieß falsch). Neu gegenüber Java: Während der Vernichtung steht laufend da, ob die Deckung hält. | – |
| Die Bossleisten | 19 Sätze, 26 Angaben | – (be_bosse hat sie in derselben Nacht neu gebaut; geprüft sind Texte, Phasen und Zuordnung, nicht das Aussehen) | be_bosse |
| Die Himmelswacht der Bosse | 31 Sätze, 59 Angaben | Zwei Bosse der Tabelle hielten keine: der Aschenkönig (Wither) und der Sternenfresser (Enderdrache). Die Zugabe des Treffers fehlte oder war falsch bei Anni („Fliegen ist auf diesem Server nicht erlaubt.“), Stundenwächter, Kuno, Steinhüter, Seelenhirte, Sternenweberin und Meerhexe. Das Siegel war der allgemeine Zauberkreis statt der durchgestrichenen Schwinge und steckte unter niedrigen Decken im Stein. Der Bannpfeil ist jetzt als Lanze aus Licht zu sehen. | – |
| Die Erzmagier und ihre Türme | 24 Sätze, 40 Angaben | „Die Sicht bleibt frei“ galt nicht: Einschläge und stehende Zauber deckten nah an der Kamera das ganze Bild zu. Der meditierende Magier raunte seine Formeln nicht. | – |
| Die Arkane Sphäre | 13 Sätze | Mitgezogene Soldaten stürzten in die Tiefe; jetzt trägt der Rand auch sie zurück, wie die Spieler. | – |
| Die Kampfdimensionen der großen Bosse | 41 Sätze | dasselbe | – |
| Beute (Tabellen in mehreren Kapiteln) | 51 Tabellen | Beim ersten Sieg über rund 40 Bosse und Mini-Bosse wurde der Herzkristall zweimal gewürfelt (44 statt 25 Prozent), bei Malleus fiel der Netheritsplitter sicher. Ursache: `loot.py` hielt „von einem Spieler besiegt“ für „erster Sieg“. | – |

Der zweite Film, soweit er den Kampf zeigt:

| Zeit | Was unschön, unklar oder schlechter als in Java war | jetzt |
|---|---|---|
| 23, 28, 46, 51 s | Anni ist unter Schlägen eine rote Wand. Bedrocks Rot deckt ihn fast ganz zu und lag auch auf den Leuchtschichten; in Java ist es ein Hauch. | Je Treffer, der Leben kostet, läuft ein kurzer warmer Schein über den Boss, höchstens gut zweimal in der Sekunde; dazwischen behält er seine Farben. Die sieben Drachen bekommen gar keinen und zucken, wie in Java. |
| 41,6–43 s | Vier Zehntel des Bilds rosa: Annis versetztes Abbild steht in der Kamera. | Seine Abbilder erscheinen erst ab sechs Blöcken Abstand, Klone ab gut zwei. |
| 43,6–45,6 s | „Rückruck!“ setzt den Spieler in Annis Bauch. | Steht Anni auf der Marke, springt er vorher zur Seite (gemessen: 6,5 Blöcke). Der rote Ring liegt genau, wo der Hammer landet (höchstens 0,1 Blöcke daneben); stand der Spieler weit weg, lag er bis zu acht Blöcke daneben. |
| 63–65 s | Die Klone sind flache Farbflächen ohne Gesicht. | Annis eigenes Bild, zur Hälfte gefärbt, leicht durchscheinend, mit Licht und Schatten. |
| ganzer Film | Leiste „Unbekannt“, Titel mitten im Bild, Randschleier in groben Stufen, Boss zu nah vor der Kamera | bei be_bosse, dort nur gemeldet |

Nebenbei gefunden: Annis Bildzeilen trafen manchmal doppelt, obwohl man sich duckte: Wen die rote hochwarf, den erwischte die blaue noch in der Luft (gemessen 1,39 Blöcke hoch; nach den
Zahlen auch in Java so). Jetzt verschont sie ihn, bis er wieder steht. Das kalte Feuer von Seelenhirte, Gruftkönig, Nekromant und Sandpharao nahm das orange Flammenbild und färbte es, heraus kam Olivbraun; jetzt sind es blaue und grüne Flammen
(`boss/core/fx.js`). Und Teilbauten auf ein fertiges Paket (nur Probefassungen) legten Annis zweites Bild verschoben auf das Modell.

Grenzen: Ein simulierter Spieler zeigt kein Bild. Schein, Zucken, Glühen, Schwanz, Siegel, Lanze, Flammen und Klone sind gerechnet und gezeichnet, aber auf keinem Gerät gesehen. Beim Wither verrät das
Spiel nicht, wen er jagt; er wacht darum, sobald ein Kämpfer in seiner Reichweite von 40 Blöcken ist.
