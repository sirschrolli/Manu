# M_geschichte – Abgleich Java/Bedrock: erste Stunden, Geschichte, was in der Welt geschieht

Je Zeile: was er sähe · Java-Datei · Bedrock-Datei · Stand.

## Absprachen
- m-fenster (a35fccbe5f42f70d1): Die **Chronik als Buch** baue ich (tools/kaw/book_ui.py, Kennzeichen „§i§0“ bis „§i§9“). Tarot, Rätselkarte und (seit 20 Uhr) das Fortschrittsfenster ebenso. Auftragstafel und die übrigen Fenster macht m-fenster.
- m-anzeige (a91dabb490b972c2c): Ich ändere in tools/kaw/anzeigen.py `chapter()`, `message()`, `headline()`, `gaze()` und die Untertitel des Erzählers; alles andere dort macht m-anzeige. Schalter `large(player)` kommt von ihm in core/screen.js.

## Funde
1. **Chronik ist eine kleine Liste statt eines aufgeschlagenen Buchs** (rotes Leder, links Verzeichnis mit Haken/Pfeil/Schloss und Siegelzeichen, rechts Ziele und Erzählung) · client/story/ChronicleScreen.java · story/chronicle.js, neu story/book.js und tools/kaw/book_ui.py · behoben (549f5ebf; Probe 15 von 15, Bild nachgerechnet, nicht am Gerät gesehen; unter dem Finger bleiben die Listen)
2. **Kapitelkarte:** In Java steht der Erzähler schräg IN der Karte zwischen Titel und Ziel, „K A P I T E L  I“ zwischen zwei Zierlinien, die Karte bleibt, bis er fertig ist; bei uns lief sein Text unten über der Schnellleiste, die Karte ging nach 10 s weg, und alles war am Fernseher halb so groß · client/story/ChapterCardOverlay.java · story/narrator.js, tools/kaw/anzeigen.py · behoben (7b6f9ab7; am Server geprüft, dazu Bilder; auch große Titel, Erzähler ohne Karte, Fernrohr, Zusehen, Warteraum und Intro sind am Fernseher jetzt so groß wie in Java)
3. **Fortschritte im Chat:** Java nennt jeden Fortschritt der sechs älteren Reiter allen im Chat („X hat den Fortschritt [Petri Heil] erzielt“); bei uns nur Ziele und Herausforderungen, mit anderem Wortlaut – dafür die Herausforderungen der acht großen Reiter, die Java nicht nennt · data/…/advancement/*.json, advancement/Collector.java · progress/engine.js · behoben (7b6f9ab7; der Wortlaut für Herausforderungen stammt nicht aus einem Java-Bild)
4. **Kärtchen „Fortschritt erzielt!“:** Bei den älteren Reitern stand der Name des Reiters statt „Fortschritt erzielt!“; das „1/6“ der Sammelkärtchen fehlte · client/advancement/CollectionToast.java · progress/toast.js · behoben (7b6f9ab7)
5. **Siegelbruch** (Höhepunkt der Geschichte): In Java sechs feste Lichtsäulen, Strahlen zu einer wachsenden Lichtkugel mit Strahlenkranz, Blitz, Druckwelle über 70 Blöcke, Säule aus Schatten; bei uns nur Reihen aus Teilchen · client/story/SealBreakRenderer.java, world/SealCircle.java · story/seal.js, neu story/seal_light.js · behoben (549f5ebf; läuft am Server ohne Fehler durch, sein Licht hat noch niemand gesehen)
6. Acht Titel und Beschreibungen heißen anders als in Java, weil dort zwei Fortschritte gleich heißen („Vom Himmel gefallen“, „Spieglein, Spieglein“, „Ruhe in Frieden“, „Halali“, „Feinschmecker“) · mit Absicht so gelassen
7. **Tuch der Wahrsagerin:** In Java liegen drei Karten auf Samt, die gezogene deckt sich auf (Schein, Name, Prophezeiung, Wirkung), die anderen dunkeln ab; bei uns drei Karten in einer Liste und eine große Karte mitten im Bild · client/fortune/TarotScreen.java · events/fortune.js, neu tools/kaw/tarot_ui.py · behoben (fdc10013; Probe 7 von 7, Bild nachgerechnet)
8. **Herbst:** In Java färben sich Gras und Laub orange; das geht hier nicht, und Blöcke tauschen wir nicht aus. Statt dessen mehr orange Blätter um die Spieler, Windstöße, die Laub vom Boden heben, und ein goldener Dunst je nach Teil der Jahreszeit · season/Seasons.java · events/seasons.js, rp/fogs/ereignis_autumn_*.json · gemildert (fdc10013; Probe 8 von 8, höchstens 94 Blätter je Sekunde; wie es aussieht, hat noch niemand gesehen)
9. **Blatt der Rätselkarte:** In Java ein vergilbtes Blatt mit Windrose, Siegel, abgehakten Hinweisen und dem Stempel „Gehoben“; bei uns ein gewöhnliches Listenfenster · client/riddle/RiddleScreen.java · story/riddle.js, neu tools/kaw/riddle_ui.py · in Arbeit (gebaut, Probe läuft)
10. **Fenster der Fortschritte:** In Java Rahmen mit vierzehn Reitern, darin der Baum aus Bildern im goldenen oder grauen Rahmen, Kärtchen unter der Maus; bei uns eine Textliste · client/advancement/AdvancementWindow.java, advancement/AdvancementLayout.java · progress/menu.js, neu progress/window.js, progress/tree.js und tools/kaw/feats_ui.py · in Arbeit (geschrieben, Bau wartet; mit m-fenster abgesprochen)
11. **Bilder von Blöcken in Fenstern und Kärtchen:** Erze zeigten nur ihre Adern oder nur das Gestein, Schild und Banner ein weißes Quadrat; in Java stehen Blöcke schräg von oben da · – · tools/kaw/pictures.py · in Arbeit (45 Blöcke neu gezeichnet; die von Minecraft bleiben flach, ihre Bilder liegen hier nicht vor)
12. **Name über dem Wegstein:** In Java schwebt er über dem Stein, den man ansieht; bei uns stand er über der Schnellleiste, mit dem Kompass in der Hand gar nicht · client/waystone/WaystoneRenderer.java · story/waystones.js · in Arbeit (gebaut, Probe läuft)
13. **Erzähler beim Vulkan:** „… Jetzt hat er etwas zu sagen. Lauf!“ kam erst beim Ausbruch, in Java schon beim Grollen, 20 Sekunden vorher · volcano/Volcanoes.java · events/volcano.js · in Arbeit (gebaut, Probe läuft)
14. **Schatzkarten** zeigen in Java das Land als Karte in der Hand · – · finds/maps.js, town/landmap.js · macht m-siedlung (8fbaf452)

## Geprüft und gleich
- Fortschritte: alle 2307 der Java-Mod sind da (dazu 38 eigene für das Neue in Bedrock), Rahmen und Beschreibungen gleich (Vergleich per Skript).
- Aufträge: Vorlagen, Mengen, Lohn, Stufen, Texte.
- Jahreszeiten: Kalender, Felder, Titel, Schnee. Gras und Laub kann ein Addon zur Laufzeit nicht umfärben (auch in 1.26.70 nicht: Farben der Biome stehen fest, die Schnittstelle kennt kein Umschreiben).
- Welten- und Kampfmusik: gleiche Stücke, gleiche Anlässe.
- Vulkan: Zeiten, Lavabomben, Asche, Rauch, Töne, Beben (bis auf Nr. 13).
- Wegsteine: acht Plätze, Wege, Meldungen, Fenster mit Zifferblatt, Nadel in der Hand (bis auf Nr. 12).
- Auftragsreihen: Kapitel, Lohn, Meldungen im Chat, Töne (die Fanfare am Ende hat Bedrock nicht, dort klingt ein Stufenaufstieg).
