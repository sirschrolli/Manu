# Gegenprobe: Klänge, Musik, Stimmen, Nebel (be_klaenge)

Geprüft von gegenstaende am 26.12.: die Kapitel von `be_klaenge.md` gegen den Java-Quelltext und das Addon gehalten. Was sich zählen lässt, ist gezählt: 925 Klänge, die Java irgendwo
abspielt, einzeln auf ihre Stelle im Addon; alle Kampfthemen; Dunst über und unter Wasser aller 69 Biome. Gehört hat es hier niemand. Was gefehlt hat, prüft jetzt
`tests/gegenprobe_klaenge.js`.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 4.0.11: Musik der Kämpfe | rund 20, dazu 57 Zuordnungen Boss → Thema | Kuno von Rabenfels und der Stundenwächter spielten „Ungeheuer“ statt „Schwert und Schild“. Der Wilde Jäger und der Herrscher eines Reichs hatten gar keine Kampfmusik. Den Siegesklang hörte auch, wer dabei selbst fiel. | Der Herrscher eines Reichs hat in Java eine Bossleiste, im Addon nicht (be_bosse, be_krieg). |
| Neu in 4.0.10: Musik der Welten | rund 20 | Im End legte sich unser Stück über die Musik des Enderdrachen; jetzt schweigt es, solange einer in der Nähe lebt, und beginnt kurz nach seinem Tod. | – |
| Neu in 4.0.9 bis 4.0.2: Eigene Stimmen | rund 120, dazu 925 Klänge nach Fundstelle | Der Nachtwidder blökte nicht, ehe er losstürmt oder aufstampft; jetzt mit Tonhöhe und Scharren wie in Java. Weltenbosse, Mini-Bosse, Tiere und Menschen: jeder Laut am richtigen Wesen, bei den Stichproben auch Lautstärke und Höhe gleich. | – |
| Neu in 4.0.1: Natürlichere Klänge, 4.0.0: Ein Maß für alle Klänge | dieselben Dateien wie in Java | – | – |
| Klänge der Welt | rund 40 Regeln (Dach, Regen, Höhe, Wasser, Tageszeit, Sturm, Regler) | – | – |
| Nebel, Himmels- und Wasserfarben | 69 Biome | Der Dunst stimmt überall genau. | In Schattenwelt, Leere, Feenreich, Urmeer und Abgrund haben Himmel und Wasser nur die Farbe der Hauptgegend: Eine Welt hat in Bedrock ein einziges Biom. Der Dunst wechselt je Gegend. |

Nebenbei gefunden, weil es dieselbe Prüfung war: Unsere 25 Speere, Lanzen und Stoßwaffen nannten für Hieb, Fehlschlag und Anlauf Ereignisse aus Minecrafts `sounds.json`. Im
Gegenstandsformat ab 1.26.50 gelten nur Klänge aus `sound_definitions.json` – sie nennen jetzt welche, die in beiden Listen stehen. Unsere Prüfer (`klangnamen.py`, `pruefe_geraet.py`)
kannten noch die alte Regel und verlangten das Falsche; beide sind umgestellt. Neu, das gab es in Java nicht: Hämmer, Sensen und Dolche klingen nach ihrer Art (`tools/kaw/blows.py`).

Nachtrag vom selben Tag, aus einem zweiten Abgleich mit Java (`tests/klangabgleich.js`, `tests/abgleich_rest.js`):

- Der Steinhüter brüllt jetzt, ehe er mit dem Hammer zuschlägt, Kristalle aus dem Boden treibt oder den Käfig schließt, und der Käfig bricht mit einem dumpfen Schlag hervor. Er, der
  Stundenwächter, der Seelenhirte, die Meerhexe, die Sternenweberin und Quetzara schlafen mit ihrem eigenen Laut wieder ein.
- Wirft ein Spieler Speer, Beil, Messer, Bola, Netz oder Eisbrocken, hört man den Wurf, je Waffe einen anderen.
- Taube, Eule und Rabe rufen leise, wenn sie aus der Hand fressen. Der Bluthund hechelt zwischen dem Bellen und winselt schwer verletzt; Mammut und Urelch haben einen Laut im Zorn und
  einen beim Fressen; die Riesenschildkröte klingt im Panzer anders. Diese vier spielt das Gerät selbst (`rp/sounds.json`), ein Server kann sie nicht prüfen.
