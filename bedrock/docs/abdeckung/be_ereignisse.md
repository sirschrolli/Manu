# Abdeckung: Himmel, Jahreszeiten, Wetter, Vampire, Geister, Wahrsagerin, Expedition

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/ereignisse_*.js`, `tests/lang/ereignisse_*.js`).

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Neu in 3.7.4: Waldbrand | fertig | Die Blitze sind gezeichnet (echte zündeten auch Häuser an). Höchstens 220 Flammen zugleich. |
| Neu in 3.7.3: Seltene Sternbilder | fertig |  |
| Neu in 3.7.1: Vulkanausbruch | fertig |  |
| Neu in 3.7.0: Sonnenfinsternis | fertig | Das Licht der Welt kann ein Addon nicht dämpfen: In der dunklen Minute steht die Uhr der Welt auf Mitternacht, danach geht sie dort weiter, wo sie wäre. |
| Neu in 3.6.4: Sternbilder | fertig | Die Sternkarte ist eine bebilderte Liste statt eines gezeichneten Himmels. Durch das Fernrohr rücken die Sterne zusammen, damit ein ganzes Sternbild hineinpasst (in Java weitet sich dafür der Blick). Alles am Himmel wandert mit dem Spieler (`core/drift.js`, `tests/himmel.js`). |
| Neu in 3.6.1: Die Wahrsagerin | fertig | Die drei Karten liegen als Knöpfe im Fenster, die gezogene dreht sich groß auf dem Bildschirm um. Das Buch der Karten liest man, indem man das Pult antippt. |
| Neu in 3.5.2: Die Wilde Jagd | fertig |  |
| Neu in 3.3.11: Das Geisterdorf | fertig | Läutet Redstone die Glocke, verrät Bedrock das nicht. Die Geister hören sie trotzdem, wenn ein Hebel, ein Knopf, eine Druckplatte, ein Stolperdraht oder ein Zielblock im Umkreis von 16 Blöcken sie auslöst – nicht aber, wenn eine Schaltung ganz von selbst läutet. |
| Neu in 3.3.10: Die verschollene Expedition | fertig | Ein Addon kann keine Karte mit einem Kreuz zeichnen: Das entzifferte Blatt zeigt, solange man es hält, einen Stern auf der Ortungsleiste und Richtung und Entfernung. In den Lagern liegen Decken statt Feldbetten. |
| Neu in 3.3.8: Sandstürme und wandernde Dünen | fertig | Wen ein Monster jagt, verrät Bedrock nicht: Verirrt ist, wer weiter als acht Blöcke vom nächsten Spieler weg ist. (Im Schneesturm verirrt sich wie in Java niemand; nur der Yeti ist dort schneller.) |
| Neu in 2.4.3: Dorffeste | fertig | Die Leckerei gibt es auch an jedem Mast. |
| Neu in 2.4.2: Sternschnuppen und Meteoriten | fertig |  |
| Neu in 2.4.1: Jahreszeiten | fertig | Die Farbe von Gras und Laub kann ein Addon zur Laufzeit nicht ändern: Dafür fallen im Herbst rote, orange und goldene Blätter, im Frühling Blüten. Im Winter schneit eigener Schnee, im Herbst in der Taiga Schneeregen. Seit 1.0.13 wie Java 1.1: 32 Tage je Jahreszeit (`events/calendar.js`, Regler im Spielleiter-Menü), und es taut überall um die Spieler (`events/thaw.js`) – so weit, wie das Land läuft: Auf einem Realm sieht man den Schnee in der Ferne noch, bis man auf etwa vier Chunks heran ist. |
| Neu in 2.4.0: Blutmond | fertig | Dass die Monster die Hälfte weiter wittern, regelt ein Script (`mobs/scent.js`). |
| Neu in 2.3.3: Vampire im Sarg | fertig | Ein schlafender wilder Vampir ist solange kein Wesen, sondern im Sarg vermerkt (er kann nicht verschwinden). |
| Neu in 2.3.0: Marktstand und Blutpfad | teils | Der Blutpfad ist fertig (in der Chronik unter „Vampir“). Der Marktstand gehört zur Siedlung. |
| Neu in 2.2.4: Vampire behalten ihre Heldenkraft | fertig | Was Tag, Nacht und Blut gerade ausmachen, steht in der Chronik unter „Vampir“. Die Aufträge der Gildenherolde gehören zur Geschichte. |
| Neu in 2.1.1: Fledermausgestalt | fertig | Einen Spieler schrumpfen oder fliegen lassen kann ein Addon nicht: Er sitzt unsichtbar auf der Fledermaus. Verwandeln durch zweimal Springen oder in der Chronik statt mit einer Taste. Statt halbem Leben zählt jeder Treffer doppelt. |
| Neu in 2.1: Kinder der Nacht | fertig | Vampirdörfer und Handel mit ihren Bewohnern: Bauwerke und Siedlung. |
