# Gegenprobe: Handwerk, Küche und Angeln (geprüft von „gegenstaende“, 23.12.)

Verglichen wurde jede nachprüfbare Aussage der großen README mit Scripts, Tabellen und JSON des fertigen Pakets, bei Zweifel mit dem Java-Quelltext oder auf dem
Server. Was behoben ist, deckt die Probe `tests/gegenprobe.js` ab.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 10: Noch mehr Essen | 44 | – | – |
| Neu in 1.0 Beta 9: Die große Küche | 46 | Der Kobold zwickte je nach Rüstung und Härte 0,3 bis 2,3 statt genau ein halbes Herz; beim Anschleichen hörte ihn Sculk | – |
| Neu in 3.7.9: Lagerfeuer-Geschichten | 15 | – | – |
| Neu in 3.7.8: Der Angelwettbewerb | 14 | – | – |
| Neu in 3.7.6: Der Fallensteller | 26 | – | – |
| Neu in 3.7.5: Der Pfeilmacher | 17 | – (Spender schießen die eigenen Pfeile: auf dem Server gemessen) | – |
| Neu in 3.6.3: Verfluchte Gegenstände | 22 | Ruhelos: Wer die Taste festhielt, kam doch ins Bett, und im Zelt galt der Fluch gar nicht | – |
| Neu in 3.6.0: Die Runenschmiede | 26 | – | Ein beschriftetes Stück schimmert im Fach nicht und trägt dort keine farbige Marke: Seine Rune steht in der Beschreibung. |
| Neu in 3.2.14: Glasbläserei | 14 | – | – |
| Neu in 2.2.3: Schneiderei | 9 | Die drei Färberezepte der Werkbank fehlten, und die Farbe aus dem Kessel stand nicht in der Beschreibung (26.12., `tests/abgleich_rest.js`) | – |
| Neu in 2.2.2: Schmieden im Takt | 18 | – | – |
| Neu in 2.2.1: Räucherei und Vorrat | 27 | – | – |
| Neu in 2.2: Brauerei und Brennerei | 41 | – | – |
| Verzauberungen | 38 | Schärfe zählte auf starken Waffen doppelt; der Fluch der Schwere kam nirgends vor (jetzt manchmal auf verzauberter Rüstung aus Truhen); Bücher mit Verzauberungen der Mod vom Schreiber ließen sich nicht auftragen; die Zeilen „+8,5 Schaden durch Schärfe …“ und „stärker als gewohnt“ fehlten | Ritter und Monster tragen in Bedrock keine verzauberten Stücke – dafür gilt die Verstärkung nicht (entfällt) |
| Angeln (seit 0.79) | 47 | Fische aus Lava, die ihre Gestalt mit Wasserfischen teilen, verbrannten | – |
| Landwirtschaft und Nahrung | 12 | – | – |

Dazu gefunden, weil es an der Münze steht: „Benutzen: 9 in eine Silbermünze wechseln“ tat nichts – jetzt wechselt sie (`items/coins.js`).
