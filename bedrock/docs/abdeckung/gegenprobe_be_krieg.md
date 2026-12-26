# Gegenprobe: Krieg, Reiche und Belagerungen (be_krieg)

Geprüft von be_begleiter am 25. und 26.12.: die Kapitel von `be_krieg.md`, Satz für Satz gegen die README, den Java-Quelltext und das Addon gehalten. Gezählt sind nachprüfbare Aussagen
(Zahlen, Rezepte, Regeln, Orte), nicht das Aussehen. Dazu drei Fragen, die in keinem Kapitel stehen: Wie verhalten sich die Truppen im Gelände, was kostet eine Schlacht, und fühlt sich eine
Belagerung groß an? Was gefunden wurde, prüft jetzt `tests/gegenprobe_krieg.js`.

| Kapitel | geprüfte Aussagen | gefunden und behoben | offen (bei wem) |
|---|---|---|---|
| Ritter und Soldaten | rund 60 | War der Herr mehr als 24 Blöcke voraus und hatte keinen Boden unter den Füßen (er schwamm, kletterte, ritt), blieben seine Leute stehen; in Java laufen sie ihm nach. Ein Angriffsbefehl war nach 20 Sekunden ohne Sicht oder ab 64 Blöcken vergessen; jetzt gilt er, bis der Gegner fällt oder ein anderer Befehl kommt. | – |
| Krieg der Königreiche | rund 40 | Etwa jede vierte Stammburg entstand nie (siehe unten). Die Schützen der Reiche schossen 18 und 24 statt 26 Blöcke weit, die Armbrust dafür zu schnell. Die Banner einer eroberten Burg wechselten nicht: Der Aufruf warf still einen Fehler. | – |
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
