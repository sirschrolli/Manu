# Gegenprobe: Siedlung, Dörfer, Handel (be_siedlung)

Geprüft von be_geschichte am 25. und 26.12.: alle Kapitel von `be_siedlung.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten. Gezählt sind nachprüfbare Aussagen (Zahlen, Regeln,
Texte, Abläufe), nicht das Aussehen. Was gefehlt hat, prüft jetzt `tests/gegenprobe_siedlung.js`; Trichter prüft `tests/town_market.js`.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 17 (Teil Siedlung) | rund 35 | **Bewohner liefen vor Ungeheuern nicht weg**, sie arbeiteten weiter, bis sie getroffen wurden; jetzt wie in Java (bei der Arbeit ab 5, vor einem Kriecher ab 7,5 Blöcken oder wenn es auf sie zukommt; daheim erst, wenn es im Haus steht). **Der Baumeister nannte die falsch stehende Truhe nicht im Chat**, und für kostbare Blöcke gab es den Hinweis gar nicht; gesucht wird jetzt auch in der ganzen Siedlung statt nur 40 Blöcke weit. **Nach einem Neustart der Welt schwieg er bis zu Stunden**: Wann er zuletzt Bescheid gab, stand als Tickzahl im Speicher der Welt, und die beginnt jedes Mal bei null; auch „wartet“ blieb so hängen. **Eine Reparatur verlangte Baustoffe für das ganze Haus.** Alarm schlugen auch die Ziege, der Hund des Herrn und ein Aufständischer. Der Bergmann trug Stein ins Lager, wenn nur Metall fehlte. War die eigene Truhe wieder leer, wartete er trotzdem weiter auf Platz im Lager. Beim Entlassen ging verloren, was nicht mehr ins Lager passte. **Bei einer Sonnenfinsternis ging die ganze Siedlung mitten am Tag zu Bett**, denn die Uhr der Welt steht dann eine Minute auf Mitternacht; jetzt gilt die wahre Zeit. | – |
| Neu in 1.0 Beta 16 (Teil Siedlung) | rund 5 | – | – |
| Neu in 1.0 Beta 15: Die Siedlung arbeitet weiter | rund 15 | **Wer da war, als die Zeit sprang, bekam trotzdem Arbeit geschenkt** (Schlafen bei Gewitter am Tag, Zeitbefehl); jetzt zählt nur echte Abwesenheit. Der Holzfäller holte immer Eiche nach statt der Art, die bei seiner Hütte wächst. Wurde in der Abwesenheit abgerissen, lag der Inhalt der Truhen am Boden statt im Lager. | – |
| Neu in 1.0 Beta 14: Die Arbeit läuft wieder | rund 10 | **Der Server konnte abstürzen**: Fällte jemand (ein zweiter Holzfäller, der Spieler) denselben Stamm, trug der Holzfäller „Luft“ in der Tasche heim, und beim Einlagern lief eine Schleife ohne Ende; nach zehn Sekunden beendet das Spiel dann die Welt. | – |
| Neu in 1.0 Beta 13: Bauen ohne Rätsel, Bewohner ohne Hänger | rund 30 | **Zwei Baustellen zählten dasselbe Lager doppelt**: Die zweite galt als versorgt, obwohl die erste alles braucht. In der Liste der Baustellen stand nicht, was fehlt, erst nach dem Antippen; jetzt gleich darunter, rot, wenn er schon wartet, sonst golden. Was schon richtig dasteht, zählte mit. **Der festgehaltene Rahmen konnte den Spieler beim Drehen oder beim Wechsel des Entwurfs umschließen**; jetzt rückt er vor ihn (alle Entwürfe, Richtungen, Drehungen und Abstände geprüft). Unter dem Blutmond schliefen die Bürger. **Am Hang kam mancher nie zu Fuß in sein Haus** und wurde jeden Abend versetzt; jetzt legt er Stufen vor die Tür, wie es die Dörfer schon konnten – auch vor Felder, Minen und Werkstätten. Möbel (Fass, Werkbank, Ofen) galten als Stehplatz. | – |
| Neu in 3.2.12: Herberge | rund 30 | **Lehm- und Pfahldörfer hatten nie eine Herberge**, und im Norden stand ein Fachwerkhaus; jetzt in jeder Bauweise in ihren Baustoffen (`town/dress.js`). | – |
| Neu in 2.3.1: Kartentisch und Handelskarawane | rund 40 | Trichter: einer von der Seite legt Ladung nach, einer darunter leert die Kasse. | – |
| Neu in 2.3.0: Marktstand | rund 30 | Trichter, wie oben. | – |
| Die Dörfer der Umbrer (Teil Bewohner) | rund 10 | – | – |
| Dörfer und Dorfbewohner (Teil Bewohner) | rund 40 | **Im Schnee blieben Händler acht Sekunden an ihrem Stand hängen**: Wer auf einer Schneedecke steht, stößt sich unter einem zwei Blöcke hohen Dach den Kopf. Jetzt fegen sie den Schnee dort weg. Unter einem Dach aus Treppen oder unter Bäumen galt „freier Himmel“: Bei Regen suchten sie dort weiter Schutz. | – |
| Münzen, Siedlung und Krönung | rund 50 | **Im Wasser ließ sich bauen**: „Hier ist zu viel Wasser“ kam nie, die Häuser standen auf dem Seegrund, und ihre Leute hingen fest; jetzt wird es abgelehnt wie in Java (mehr als ein Sechstel der Fläche unter zwei Lagen Wasser). **Der Bauhof der Welt konnte ein Räuberlager auf die Felder stellen**, denn für ihn ist Ackerboden gewachsenes Land; jetzt bleibt eine Siedlung samt 16 Blöcken Rand frei. Nach dem Abriss einer Mine blieb der Schacht offen; jetzt wird er zugeschüttet, und in der Wüste liegt Sand statt Gras darüber. | – |
| Dragon Architect | rund 40 | Beim Aufstellen nannte der Chat die kostbaren Blöcke nicht. | – |
| Das Meervolk (Teil Bewohner) | rund 25 | – | – |

## Die alten Beschwerden, nachgemessen

Drei Spieltage mit fünfzehn Leuten in dreizehn Häusern auf hügeligem Land, vierfach gerafft (`tests/lang/siedlung_tage.js`), dazu jeder Entwurf einmal zwei Blöcke über
dem Boden und einmal zwei Blöcke tief im Hang (`tests/lang/haus_am_hang.js`, 162 Wege zu Bett, Werkbank und Truhe, alle zu Fuß). Die drei Tage liefen seit den
ersten Behebungen zehnmal; kein Lauf gleicht dem andern, darum stehen hier alle.

| Beschwerde aus der Java-Zeit | gemessen |
|---|---|
| Arbeiter arbeiten zuverlässig | an jedem Vormittag arbeitet jeder, der eine Werkstatt oder eine Baustelle hat (Holzfäller ohne Bäume in der Nähe sagen das und warten, bis einer nachgewachsen ist) |
| Niemand hängt an Kanten | in sieben Läufen kein einziges Mal acht Sekunden Stillstand, in dreien je einmal der Baumeister: zweimal auf seinem Gerüst, einmal beim Räumen auf einem Baumstamm mitten im Laub. Auf dem Gerüst wurde ihm so spät geholfen, weil nach jeder neuen Wegsuche das Zählen von vorn anfing; wer festgehalten wird, kommt jetzt nach 5 statt 16 Sekunden weiter (99 statt 330 Ticks, Probe `walk_fest` in `tests/walk_kanten.js`). Auf Stämme stellt er sich nicht mehr. Auf holprigem Land (`tests/lang/kanten_oft.js`) 913 Wege mit der eigenen Warteschlange, keiner hängt |
| Nachts ins Bett, notfalls versetzen | jede Nacht alle im eigenen Bett. In vier Läufen musste drei Tage lang niemand versetzt werden, in den anderen sechs ein- bis zwölfmal, zusammen 22-mal (vor der Gegenprobe 8 bis 22-mal je Lauf). In einem davon hingen Äste über den neuen Stufen vor der Haustür, daran stößt sich jeder den Kopf: Sie kommen jetzt weg (`tests/town_steps.js`). Wo Stufen nicht reichen, treten die Leute einen Pfad; Mauern, Hecken und Gräben bleiben dabei stehen (`tests/town_trail.js`). Der Baumeister baut sich noch immer gelegentlich im Rohbau ein und wird dann hinausgesetzt |
| Felder werden nicht zertrampelt | Ackerboden 228 Blöcke vorher und nachher, alle vier Entwürfe eigens geprüft |
| Türen und Zauntore gehen auf | jeder kommt durch; nachts steht kein Tor offen |
| Ein Bauprojekt nach dem andern, der Baumeister sagt, was fehlt | zwei Häuser nacheinander fertig; Lager und Hinweise prüft `tests/gegenprobe_siedlung.js` |
| Bei Abwesenheit wird nachgeholt | `tests/town_catchup.js` |
| Der Rahmen steht vor dem Spieler | alle Entwürfe, Richtungen, Drehungen und Abstände |
