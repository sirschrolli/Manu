# Abdeckung: Drachen, Begleiter, Reittiere, Nutz- und Wildtiere, Brieftauben

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/begleiter_*.js`). Wie es sich auf einem echten Bildschirm anfühlt (Kamera im Flug, Knöpfe am Handy), kann nur
ein Gerät zeigen.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Drachen | fertig | Fliegen mit 25 bis 29 Blöcken je Sekunde, im Sturzflug schneller. Odem im Sattel durch Zuschlagen (statt Taste R); am Handy speit er von selbst, sobald sein Reiter einen Feind ansieht. Sinken: nach unten schauen oder ducken; absteigen nur am Boden. Am Handy ist ein Tipp auf ein Wesen für das Spiel ein Schlag: Beim eigenen Drachen (und jedem eigenen Tier) gilt er als Antippen – aufsitzen, füttern, Befehl. (Ebenso spricht ein Tipp ohne Waffe Bürger, Händler und eigene Soldaten an.) Neu: Das Ei sagt beim Hinlegen und Antippen, ob es dort brütet; nach dem Schlüpfen und bei jeder neuen Stufe erfährt man, was der Drache jetzt kann; das Buch der Gefährten zeigt jeden Drachen und ruft ihn herbei. |
| Stirbt ein Gefährte (`tests/gefaehrten_tod.js`) | fertig | Sein Herr liest eine Zeile wie in Java, mit Namen, Ursache und Töter, in den Sätzen des Spiels („Feuerdrache wurde von Schattenpirscher erschlagen“). Bedrock schickte sie bei zahmen Wesen selbst, nannte aber jedes Wesen der Mod „Unbekannt“; darum fällt der tödliche Treffer einen Tick später noch einmal, solange die Todesmeldungen aus sind (`companions/farewell.js`). Bei 29 Arten im Netz des Servers gezählt: immer genau eine Zeile. Auch Kriegsross, Mammut und Urhirsch melden sich (in Java nicht, in Bedrock tun es alle Reittiere); Soldaten und Bürger wie in Java nicht. Ein eben geschlüpfter Drache hat wie dort sechzehn Leben und keine Schonzeit: Neben einem Schattenpirscher, der seinen Herrn jagt, fällt er beim zweiten Hieb. |
| Neu in 2.5.3: Greif zähmen | fertig | Wie beim Drachen steigt man erst am Boden ab (in Java auch in der Luft). |
| Neu in 2.5.4: Neue Begleiter – Rabe, Eule und Fuchs | fertig | Der Rabe zeigt Feinde mit einem schwebenden Zeichen, das man durch Wände sieht (der leuchtende Umriss von Java fehlt Bedrock). |
| Neu in 3.4.4: Das Mammut | fertig | Der Ansturm liegt wie in Java auf der Sprungtaste; einen Sprungbalken dafür gibt es nicht. |
| Neu in 3.4.5: Die Riesenschildkröte | fertig |  |
| Neu in 3.4.7: Das Trüffelschwein | fertig |  |
| Neu in 3.4.8: Der Bluthund | fertig |  |
| Neu in 3.4.9: Die Brieftaube | fertig | Bündel kann sie nicht tragen (Bedrock stürzt ab, wenn ein Addon hineingreift). Dafür kann man auf leeres Papier gleich schreiben und zu jedem Brief bis zu 16 Stück eines Gegenstands legen. Zusätzlich fliegt sie auch zum eigenen Bett und in die eigene Stadt. |
| Hof- und Weidetiere | fertig | Pferde, Esel, Maultiere und Hasen behalten das Verhalten von Bedrock und tragen unsere Gestalten; das Kaltblut ist größer, aber nicht stärker als andere Pferde. |
| Wildtiere | fertig | Wolf, Katze, Papagei, Biene, Fledermaus, Gürteltier, Kamel, Lama und Panda behalten das Verhalten von Bedrock und tragen unsere Gestalten; welche Art es ist, richtet sich nach Bedrocks Spielart oder dem Land. |
| Tiere der Biome (seit 0.85) | fertig | Schwärme und Schmetterlinge, die gerade niemand sieht, rechnen seltener (Handy). |
| Wassertiere | fertig | Verhalten von Bedrock, Gestalten der Mod: Kugelfisch in drei Stufen, Rifffische in zwei Formen und zwölf Mustern mit den Farben des Spiels. |
| Golems und Wichtel | fertig | siehe gegenstaende.md |
