# Gegenprobe: Krieg, Reiche und Belagerungen (be_krieg)

Geprüft von be_begleiter am 25. und 26.12.: die Kapitel von `be_krieg.md`, Satz für Satz gegen die README, den Java-Quelltext und das Addon gehalten. Gezählt sind nachprüfbare Aussagen
(Zahlen, Rezepte, Regeln, Orte), nicht das Aussehen. Dazu drei Fragen, die in keinem Kapitel stehen: Wie verhalten sich die Truppen im Gelände, was kostet eine Schlacht, und fühlt sich eine
Belagerung groß an? Was gefunden wurde, prüft jetzt `tests/gegenprobe_krieg.js`.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Ritter und Soldaten | rund 60 | War der Herr mehr als 24 Blöcke voraus und hatte keinen Boden unter den Füßen (er schwamm, kletterte, ritt), blieben seine Leute stehen; in Java laufen sie ihm nach. Ein Angriffsbefehl war nach 20 Sekunden ohne Sicht oder ab 64 Blöcken vergessen; jetzt gilt er, bis der Gegner fällt oder ein anderer Befehl kommt. Wer in einer Grube oder auf einem Baum festsaß, blieb dort. | – |
| Krieg der Königreiche | rund 40 | Etwa jede vierte Stammburg entstand nie (siehe unten). Die Schützen der Reiche schossen 18 und 24 statt 26 Blöcke weit, die Armbrust dafür zu schnell, und von den Mauern trafen sie kaum jemanden. Die Banner einer eroberten Burg wechselten nicht: Der Aufruf warf still einen Fehler. Heerhaufen liefen durch gebaute Stadtmauern hindurch, und sammelten sie sich auf einem Dach oder Mast, standen sie dort fest. | – |
| Belagerungswaffen | rund 60 | Der Ballistenbolzen fiel zweieinhalbmal so schnell wie in Java. Ein Rammbock mit Mannschaft blieb vor jedem Zweig stumm stehen. | – |
| Fahrzeuge: Belagerungsturm und Planwagen | rund 30 | Der Turm lenkt jetzt ebenso um Hindernisse herum. | – |
| Neu in 3.7.7: Verkleidung | rund 20 | – | – |
| Neu in 3.2.4: Kerker und Lösegeld | rund 30 | – | – |
| Neu in 3.2.0: Burgmodule | rund 20 | – (das Einrasten ist Zeile für Zeile wie in Java) | – |
| Neu in 3.1.3: Piraten | rund 20 | – | – |
| Neu in 3.0.6: Heerlager | rund 25 | – | – |
| Neu in 3.0.5: Ritterturniere | rund 35 | – | – |
| Neu in 3.0.4: Herrschen | rund 40 | – | – |
| Neu in 3.0.3: Reiche der Spieler | rund 20 | – | – |
| Neu in 3.0.2: Verhandeln | rund 30 | – | – |
| Neu in 3.0.1: Land und Grenzen | rund 35 | Die Sturmglocke neben einer Wache läutete nie (derselbe stille Fehler wie bei den Bannern). | – |
| Neu in 3.0.0: Viele Reiche | rund 45 | Reiche, deren Burg keinen Platz fand, waren nach jedem Neustart wieder da: ohne Burg, nicht zu erobern, aber mit Land und Heerhaufen. Der Weg zum Tor fehlte; jetzt führt einer hinaus, und das Vorfeld ist gerodet. | – |
| Neu in 2.5.2: Berittener Kampf | rund 25 | – | – |
| Neu in 2.5.1: Rossharnische | rund 10 | – | – |
| Neu in 2.5.0: Wurfwaffen | rund 25 | – | – |
| Neu in 2.3.2: Gesuchte Banditen | rund 25 | – | – |

## Fehlende Stammburgen

„In jeder Welt herrschen vier fremde Reiche, jedes mit Stammburg.“ Lag ein Sitz näher als etwa 15 bis 22 Blöcke am Rand eines 256er-Felds, war das Suchgebiet schmaler als die 77 Blöcke breite
Burg: Sie passte nicht hinein, und das Reich fiel aus. Gerechnet trifft das jede vierte Stammburg, also rund 70 % der Welten mindestens einmal. War eine Burg in ein anderes Feld gewandert,
merkte sie jeder Serverstart noch einmal vor. Beides ist behoben, und bestehende Welten heilen sich beim nächsten Start: Was fehlt, sucht sich ein freies Feld in der Nähe. Schon doppelt gebaute
Burgen bleiben stehen. Neue Stammburgen meiden außerdem Plätze mit einem See oder Steilhang vor dem Tor.

## Truppen im Gelände

Gemessen mit 16 Mann hinter einem Herrn, der in Schrittgeschwindigkeit einen begehbaren Weg geht (je 106 bis 150 Blöcke), vorher und nachher in derselben Welt an denselben
Stellen. Schlucht und Wald liefen nacheinander auf demselben Rechner, und nur die Kriegsskripte waren verschieden; Sumpf und Ebene stammen aus getrennten Läufen.

| Gelände | Wegsuchen | Abstand zum Herrn: Mitte / neun von zehn | nachgeholt (versetzt) |
|---|---|---|---|
| Felsenschlucht | 328 → 47 | 10,8 / 20,9 → 5,7 / 9,0 Blöcke | 13 → 0 |
| Wald | 214 → 27 | 11,2 / 15,4 → 8,1 / 11,6 | 3 → 4 |
| Mangrovensumpf | 308 → 84 | 10,6 / 17,5 → 9,1 / 16,4 | 12 → 5 |
| Ebene mit Fluss | 259 → 0 | 9,4 / 12,1 → 5,4 / 8,3 | 0 → 0 |

Früher suchte sich jeder Mann bei jedem Hindernis einen eigenen Weg. Jetzt geht das Gefolge in der Spur seines Herrn: Wo er durchkam, kommen auch sie durch. Einem Baum
oder Fels weichen sie seitlich aus, einen natürlichen Hang gehen sie Stufe für Stufe hinauf, und in Gassen, Gängen und Torwegen laufen sie zu zweit hintereinander, statt
draußen neben der Mauer her. Im Sumpf hängen sie weiterhin am weitesten zurück.

Traf das Gefolge unterwegs auf Gegner und ging der Herr weiter, blieb es dort und kämpfte (gemessen: bis zu 88 Blöcke hinter ihm; in Java gibt es dafür auch keine Grenze). Jetzt
lassen sie ab, sobald er weiterzieht und mehr als 30 Blöcke fort ist. Bleibt er stehen, kämpfen sie zu Ende, und ein Befehl anzugreifen geht immer vor.

Heerhaufen: Der Platz, an dem sich ein Haufen sammelt, wurde bisher nur auf festen, trockenen Boden geprüft (wie in Java). Lag dort ein Dach, ein Mast oder eine Felsnadel,
kam niemand herunter, und der ganze Haufen stand still. In der Welt der Proben, wo ringsum Meer ist, traf das seit dem 26.12. fast immer zu („Heerhaufen rückt nicht vor“).
Jetzt muss von dort ein Weg fortführen, und wer trotzdem oben landet, wird nach zehn Sekunden heruntergesetzt. Auf echtem Land nachgemessen (Wald, Ebene, Savanne, Schlucht,
je zwei Haufen zu sechst): Nach 40 Sekunden waren 39 von 48 am Banner, sechs noch unterwegs, drei tot. Schwer tun sie sich, wo sie erst durch eine Klamm müssen.

## Was eine Schlacht kostet

Gezählt sind Tausendstelsekunden je Tick (von 50), gemessen auf den Rechnern der Probenläufe, nicht auf einer PS5. Beide Fassungen liefen nacheinander auf demselben Rechner:

| Marsch, 16 im Gefolge, neues Land | Wegsuche | alle Skripte |
|---|---|---|
| Felsenschlucht | 2,88 → 0,36 | 8,78 → 6,17 |
| Wald | 1,50 → 0,35 | 7,29 → 6,37 |

Was bleibt, ist vor allem der Bau der Welt (rund 4,5 davon), weil dort zum ersten Mal jemand hinkommt. Vorher hatte be_bosse3 schon alle Aufträge zusammen auf fünf
Tausendstelsekunden je Tick begrenzt; davor lag allein die Wegsuche in derselben Schlucht bei 5,2.

Vor einem geschlossenen Tor suchte jeder für sich den Weg zu jedem Verteidiger, und eine Suche ohne Ergebnis ist die teuerste. Jetzt weiß es nach der ersten vergeblichen
Suche die ganze Seite, zwanzig Sekunden lang und je Teil der Burg: 39 statt 107 Suchen in 20 Sekunden, 0,4 statt 1,9 Tausendstelsekunden je Tick.

Eine Feldschlacht 20 gegen 20 kostete in vier Läufen auf verschiedenen Rechnern 1,4 bis 3,8; ob sie billiger geworden ist, lässt sich daraus nicht sagen. 20 Ticks je Sekunde
hielten alle.

Wie viele leben zugleich: Ein Spieler führt 32 Mann und je Kaserne acht mehr, eine Stammburg hat 28 Verteidiger, ein Heerhaufen kommt in Wellen zu neun, und neue Wellen warten, solange im
Umkreis von 72 Blöcken schon 40 Kämpfer leben. Am Tor einer Stammburg standen in der Messung rund 50 Kämpfer. Dazu kamen bisher Dinge, die niemand sieht oder braucht:

- Verschossene Pfeile lagen eine Minute herum. Jetzt sind die von Kriegern und Monstern nach acht Sekunden fort, und mehr als 32 stecken nie zugleich.
- Im Hof einer neu gebauten Burg lagen über siebzig Leuchtbeeren von Ranken, deren Bäume beim Roden verschwanden. Ranken gehen jetzt mit, und der Rest wird aufgeräumt.

## Fühlt sich eine Belagerung groß an?

Gemessen an der Stammburg Eisenmark: 28 Verteidiger, davor 20 Mann mit einem Rammbock; ihr Herr steht dabei, kämpft aber nicht selbst.

Vorher lagen 2 von 88 Stellen im Vorfeld unter Beschuss, der Rammbock blieb vor dem ersten Zweig stehen, und wer den Herrscher angreifen sollte, vergaß es vor dem
geschlossenen Tor. Fiel das Tor, geschah nichts Besonderes. Jetzt (gemessen am 26.12. gegen 4:30):

- Schützen auf den Mauern treten an die Brüstung und schießen hinunter; die Hälfte der Stellen vor dem Tor liegt unter Beschuss.
- Der Rammbock bahnt sich seinen Weg durch Laub und Gestrüpp und weicht Bäumen aus; in der Messung fiel das Tor nach 20 Sekunden.
- Dann ruft ein Horn, eine Überschrift sagt an, was geschah, acht Verteidiger werfen sich in die Lücke, und die eigenen Leute stürmen hindurch, zum Herrscher, der ihnen
  befohlen war. Nach 35 Sekunden standen 14 von 20 im Burghof.
- Bricht jemand die Mauer an anderer Stelle auf, gilt das ebenso.
- Kommt niemand hinein, sagen sie es ihrem Herrn, statt stumm vor dem Tor zu stehen.

Leicht ist es nicht: Ohne Hilfe ihres Herrn sind die 20 nach einer Minute gefallen, und die Burg hat noch 25 von 28 Leuten. Das ist gewollt.

Was „drinnen“ und „draußen“ heißt, wird an den Mauern gemessen, nicht am Kasten des Bauwerks: Der reicht auf der Torseite weiter hinaus. An allen zwanzig Entwürfen
nachgerechnet.
