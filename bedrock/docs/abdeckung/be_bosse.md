# Abdeckung: Drachen, Nyxar, Erzmagier, Kampfwelten und was alle Bosse gemeinsam haben

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/bossgeruest.js`, `drachen1.js`, `drachen2.js`, `nyxar.js`, `magier.js`, `turm.js`, `nester.js`, `kampfwelt.js`,
`leistung_bosse.js`). Wie etwas auf dem Bildschirm aussieht (Leisten, Warnanzeige, Gesten, Teilchen), zeigt erst ein echtes Gerät; hier ist es gezeichnet und nachgerechnet.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Die Drachen-Bosse | fertig | Der Siegelsplitter liegt auf dem Ei, statt darüber zu schweben (Gegenstände fallen immer). Biss und Odem aus dem Flug treffen, wer am Boden auf ihrer Bahn steht; in Java gehen sie dort über die Köpfe. Die Trefferkästen von Thalassas Schwanz bleiben gerade, auch wenn er sich krümmt. |
| Nyxar und die Schattenzitadelle | fertig |  |
| Die Nester | fertig | Den Bau und das Land ringsum setzt der Baumeister der Welt; ein eigenes Biom kann Bedrock dort nicht einrichten, Farben und Klänge der Gegend kommen vom Script. |
| Neue Angriffe der Bosse | fertig | Drachen, Nyxar und Magier hier, die der anderen Bosse bei be_bosse2 und be_bosse3. |
| Der Zorn der Bosse (seit 1.14) | fertig |  |
| Ansagen am Boden (Java zeigt sie nur bei einem Teil der Angriffe) | fertig, reicher als in Java | Kreis, Fächer, Bahn und Welle sind gemalt und haben einen dunklen Saum: lesbar auf Schnee, Sand und Quarz. Drei Ticks vor dem Treffer sind sie voll (so lange braucht der Weg über einen Realm), und wer dann schon hinausläuft, wird verschont. Anders als in Java: Druckwellen laufen und lassen sich überspringen, dem Eisgefängnis kann man davonlaufen, eine Säule hält Voltarions Kettenblitz auf, Glaciaras Eiswirbel beginnt neben dem Ziel, Fulgors Blitz schlägt dort ein, wo er sich angesagt hat. `trial` druckt je Boss, wie früh jede Kunst zu sehen ist. |
| Freie Sicht im Kampf | neu | Funken nah an der Kamera werden kleiner, Odem und Strahlen verblassen eine Armlänge vor dem, den sie treffen. Große Bosse und Doppelgänger halten Abstand (`tests/bossabstand.js`); wie lange ein Körper trotzdem im Bild steht, misst `tools/kampf_schau.py … nah …`. |
| Das erste Erwachen eines großen Bosses | neu | Wer ihn zum ersten Mal weckt, sieht es in einer Kamerafahrt; Ducken bricht sie ab, danach kommt sie nie wieder. Ob sie ruckfrei läuft, zeigt erst ein Gerät. |
| Die Bossleisten (seit 0.94) | fertig, reicher als in Java | Alle 61: Auftritt (sie senkt sich herab und lädt sich auf), strömende Füllung, helle Spur nach einem Treffer, Aufblitzen, Heilschimmer, zerspringende Edelsteine, Glanz, Schweben je Phase, Aura in der letzten; dazu, was Java nicht hat: Zeichen für Schild und Zorn, Name in eigener Zierschrift, Abgang, bis zu drei Leisten zugleich. Das Beben der ganzen Leiste bei einem Treffer ist hier ein Zucken des Bildnisses. Bewegt wird sie von `clip`-Bewegungen des Geräts; liefen die nicht, spränge die Füllung fünfmal je Sekunde. |
| Große Titel beim Erwachen und bei neuen Gestalten | fertig, reicher als in Java | Statt des gewöhnlichen Titels eine gemalte Karte: Name in Zierschrift in der Farbe des Bosses, Zierstrich mit Edelstein, Beiname. |
| Die Himmelswacht der Bosse (seit 0.82) | fertig | Der Bannpfeil zieht als Lichtspur, er ist kein eigenes Wesen. In der Todesmeldung des Spiels steht der Boss, der Satz „vom Himmel geholt“ kommt als zweite Zeile. Die Warnanzeige (Winkel, Zeichen, Worte, Richtungspfeil in sechzehn Schritten, Entfernung, Glimmen vom Rand) ist gemalt wie in Java. |
| Die Erzmagier und ihre Türme | fertig | Statt Hexagramm und Henkelkreuz tragen Kreise und Leisten andere Zeichen (keine religiösen Zeichen). Isoldes Eisklingen kreisen als Funken. |
| Die Arkane Sphäre | fertig | Auch ein Magier, den man mit dem Ei ruft, zieht in die Sphäre. |
| Die Kampfdimensionen der großen Bosse | fertig | Welten, Hineinziehen, Heimkehr, Verlust und Nachzügler hier; die Bosse darin bei be_bosse2. |
