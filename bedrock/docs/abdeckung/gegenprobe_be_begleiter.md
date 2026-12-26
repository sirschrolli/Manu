# Gegenprobe: Drachen, Begleiter, Reittiere und Tiere (be_begleiter)

Geprüft von be_krieg am 25. und 26.12.: die Kapitel von `be_begleiter.md`, Satz für Satz gegen den Java-Quelltext und das Addon gehalten. Gezählt sind nachprüfbare Aussagen (Zahlen, Regeln,
Orte, Texte, Fortschritte), nicht das Aussehen. Was gefehlt hat, prüft jetzt `tests/gegenprobe_begleiter.js` (Drachen, Greif, Nachwuchs von zwanzig Tierarten); dazu liefen `begleiter_drachen`,
`begleiter_reiten`, `begleiter_tiere`, `begleiter_weide` und `begleiter_post` noch einmal, und `tests/lang/flugmessung.js` misst den Flug nach.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Drachen: Reiten und Fliegen | rund 45 | Wer im Flug die Welt verließ, stürzte beim Wiederkommen ab; jetzt holt ihn sein Drache ab. Wer hinten saß, konnte in der Luft hinausfallen. Durch ein Portal ging der Drache verloren; jetzt kommt er nach. Aus dem Buch der Begleiter rief man ihn an die falsche Stelle, wenn sein Land gerade ausgeladen wurde. Beim Aufsitzen stand eine nackte Kennung statt des Hinweises, wie man absteigt (zwanzig Reittiere, Sitze und Geschütze). | Aussteigen in der Luft geht absichtlich nicht (in Java schon). |
| Drachen: Odem und Kampf | rund 40 | In voller Fahrt flog man durch seine eigenen Flammen, und der Strahl ging hinter dem Ziel vorbei; jetzt nimmt er den Schwung mit und trifft, was der Reiter ansieht. Dicht vor einem Feind schlug der Reiter ins Leere, statt zu speien. Wer eine Spur zu früh klickt, speit jetzt, sobald der Drache Luft hat; vorher sagt ein Text, dass er noch Luft holt. Der Frost ließ niemanden erstarren. Der Biss ging über kleine Feinde hinweg. Über den Wolken (Höhe 320) brach der Odem ab. | – |
| Drachen: Wache, Krieg, Aufzucht | rund 55 | Er sah zu, wenn ein Schütze von fern auf seinen Herrn zielte; stand ein Feind unter seinem Hals, traf er ihn nicht (jetzt weicht er zurück); auf Kriegsflug blieb er am Rand des geladenen Landes stehen (jetzt reist ein kleines Stück Land mit); im Flug kam er nicht nach, wenn sein Herr davonzog. Junge Drachen brüllten so tief wie alte. | Befehle im Krieg überstehen keinen Neustart der Welt. Der eigene Drache greift nie Spieler an (in Java wehrt er sich). |
| Neu in 2.5.3: Greif zähmen | rund 45 | Zwei gefütterte Greife fanden nie zueinander; jetzt bekommen sie ein Junges. Ohne Eingabe hing er in der Luft; jetzt gleitet er langsam tiefer und landet. Von dem, den er gerade angreift, nahm er Futter. Rostgreife sind wieder 30 von 100. | – |
| Neu in 2.5.4: Rabe, Eule und Fuchs | rund 45 | In der Schneetaiga, im Hain und an verschneiten Stränden waren Eulen braun und Füchse rot; dort leben jetzt Schneeeule und Polarfuchs. | – |
| Neu in 3.4.4: Das Mammut | rund 35 | Dass es wieder losstürmen kann, sagte nichts; jetzt schnaubt es. | – |
| Neu in 3.4.5: Die Riesenschildkröte | rund 30 | Junge aus der Zucht rasten mit fast zwanzigfachem Tempo umher. An Land tat die Sprungtaste nichts, obwohl der Klang kam; jetzt gibt es auch dort einen kurzen Schub. Dass sie wieder bei Kräften ist, hört man jetzt wie in Java. | – |
| Neu in 3.4.7: Das Trüffelschwein | rund 35 | – | – |
| Neu in 3.4.8: Der Bluthund | rund 30 | – | – |
| Neu in 3.4.9: Die Brieftaube | rund 35 | – | – |
| Hof- und Weidetiere | rund 50 | – | Das Kaltblut ist größer, aber nicht stärker (Verhalten von Bedrock). |
| Wildtiere | rund 55 | Der Polarfuchs fehlte in Hain und Schneetaiga (siehe Rabe, Eule und Fuchs). | – |
| Tiere der Biome | rund 75 | – | – |
| Wassertiere | rund 45 | – | – |
| Golems und Wichtel | rund 25 | Frostwächter und Frostwühler gab es in der Schneetaiga und im Hain nicht. | Die Gestalt würfelt jedes Gerät selbst (steht in `gegenstaende.md`). |

## Wie sich der Drache fliegt (Tastatur und Maus, gemessen auf Mojangs Server)

| | Stufe 4 | Stufe 5 |
|---|---|---|
| vorwärts, Blöcke je Sekunde | 25,5 | 29,0 |
| 60° steigen / 60° stürzen | 20,0 / 35,9 | 22,8 / 40,9 |
| ducken (sinken) | 13 | 13 |
| seitwärts / rückwärts | 11,5 / 6,2 | 13,6 / 7 |

Ohne Eingabe steht er ohne Abdrift; eine Kurve um 90° dauert rund 20 Ticks; er landet in vollem Tempo und geht in den Galopp über. Die Leistung blieb dabei bei 20 Ticks je Sekunde.

Auf einem Realm kommt alles Bewegte einen Augenblick später auf dem Schirm an als Teilchen und Treffer. Darum rücken Flammen und Fahrtwind um drei Ticks seiner Fahrt zurück (`LAG` in `core/fx.js`),
und gezielt wird von dort, wo der Reiter sich gerade sieht. Gerechnet: Bei 25 Blöcken je Sekunde lag der Strahl vorher zwei bis neun Blöcke hinter dem Maul, jetzt acht bis neun davor wie im Stehen.

Nur ein echtes Gerät zeigt: das Steigen mit der Sprungtaste (ein simulierter Spieler löst es nicht aus), wie der Strahl in voller Fahrt aussieht und wie groß die Verzögerung wirklich ist. Dass jemand als
derselbe Spieler wiederkommt, ist nur über die Funktion geprüft, die dann läuft: Simulierte Spieler kommen immer als neue.
