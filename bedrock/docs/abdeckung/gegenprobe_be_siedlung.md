# Gegenprobe: Siedlung, Dörfer, Handel (be_siedlung)

Geprüft von be_geschichte am 25.12.: alle Kapitel von `be_siedlung.md`, Satz für Satz gegen README, Java-Quelltext und Addon gehalten. Gezählt sind nachprüfbare Aussagen (Zahlen, Regeln,
Texte, Abläufe), nicht das Aussehen. Was gefehlt hat, prüft jetzt `tests/gegenprobe_siedlung.js`; Trichter prüft `tests/town_market.js`.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Neu in 1.0 Beta 17 (Teil Siedlung) | rund 35 | **Bewohner liefen vor Ungeheuern nicht weg**, sie arbeiteten weiter, bis sie getroffen wurden; jetzt wie in Java (bei der Arbeit ab 5, vor einem Kriecher ab 7,5 Blöcken oder wenn es auf sie zukommt; daheim erst, wenn es im Haus steht). **Der Baumeister nannte die falsch stehende Truhe nicht im Chat**, und für kostbare Blöcke gab es den Hinweis gar nicht; gesucht wird jetzt auch in der ganzen Siedlung statt nur 40 Blöcke weit. **Nach einem Neustart der Welt schwieg er bis zu Stunden**: Wann er zuletzt Bescheid gab, stand als Tickzahl im Speicher der Welt, und die beginnt jedes Mal bei null; auch „wartet“ blieb so hängen. **Eine Reparatur verlangte Baustoffe für das ganze Haus.** Alarm schlugen auch die Ziege, der Hund des Herrn und ein Aufständischer. Der Bergmann trug Stein ins Lager, wenn nur Metall fehlte. War die eigene Truhe wieder leer, wartete er trotzdem weiter auf Platz im Lager. Beim Entlassen ging verloren, was nicht mehr ins Lager passte. | – |
| Neu in 1.0 Beta 16 (Teil Siedlung) | rund 5 | – | – |
| Neu in 1.0 Beta 15: Die Siedlung arbeitet weiter | rund 15 | **Wer da war, als die Zeit sprang, bekam trotzdem Arbeit geschenkt** (Schlafen bei Gewitter am Tag, Zeitbefehl); jetzt zählt nur echte Abwesenheit. Der Holzfäller holte immer Eiche nach statt der Art, die bei seiner Hütte wächst. Wurde in der Abwesenheit abgerissen, lag der Inhalt der Truhen am Boden statt im Lager. | – |
| Neu in 1.0 Beta 14: Die Arbeit läuft wieder | rund 10 | – | – |
| Neu in 1.0 Beta 13: Bauen ohne Rätsel, Bewohner ohne Hänger | rund 30 | **Zwei Baustellen zählten dasselbe Lager doppelt**: Die zweite galt als versorgt, obwohl die erste alles braucht. In der Liste der Baustellen stand nicht, was fehlt, erst nach dem Antippen; jetzt gleich darunter, rot, wenn er schon wartet, sonst golden. Was schon richtig dasteht, zählte mit. **Der festgehaltene Rahmen konnte den Spieler beim Drehen oder beim Wechsel des Entwurfs umschließen**; jetzt rückt er vor ihn (alle Entwürfe, Richtungen, Drehungen und Abstände geprüft). Unter dem Blutmond schliefen die Bürger. | – |
| Neu in 3.2.12: Herberge | rund 30 | **Lehm- und Pfahldörfer hatten nie eine Herberge**, und im Norden stand ein Fachwerkhaus; jetzt in jeder Bauweise in ihren Baustoffen (`town/dress.js`). | – |
| Neu in 2.3.1: Kartentisch und Handelskarawane | rund 40 | Trichter: einer von der Seite legt Ladung nach, einer darunter leert die Kasse. | – |
| Neu in 2.3.0: Marktstand | rund 30 | Trichter, wie oben. | – |
| Die Dörfer der Umbrer (Teil Bewohner) | rund 10 | – | – |
| Dörfer und Dorfbewohner (Teil Bewohner) | rund 40 | **Im Schnee blieben Händler acht Sekunden an ihrem Stand hängen**: Wer auf einer Schneedecke steht, stößt sich unter einem zwei Blöcke hohen Dach den Kopf. Jetzt fegen sie den Schnee dort weg. | – |
| Münzen, Siedlung und Krönung | rund 50 | Nach dem Abriss einer Mine blieb der Schacht offen; jetzt wird er zugeschüttet, und in der Wüste liegt Sand statt Gras darüber. | – |
| Dragon Architect | rund 40 | Beim Aufstellen nannte der Chat die kostbaren Blöcke nicht. | – |
| Das Meervolk (Teil Bewohner) | rund 25 | – | – |
