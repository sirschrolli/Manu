# Abdeckung: Heldenstufe, Talentbaum, Anzeige, Zubehör, Rucksack, Regeln der Welt

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/held*.js`, der Absturz mit `kill -9` in `tests/lang/absturz_held.js`).

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Heldenstufe und Talente | fertig | Statt der Taste K: „Held“ in der Chronik, in jedem Fenster der Mod oder `/kingdomsatwar:held`. Der Baum ist ein Fenster mit Listen (Wege, Äste, Knoten) statt eines gezeichneten Sterns; was verborgen ist, bleibt es auch hier. Die Stufe steht über dem Kopf vor dem Namen, im Chat und in der Spielerliste geht das nicht. Angriffstempo kennt Bedrock nicht: Schwung und Kampfrausch machen die Hiebe um denselben Anteil härter. Weitgriff sammelt weiter ein, statt weiter abzubauen; Trittsicher steigt ganze Blöcke schon ab dem ersten Punkt; Tempo beim Abbauen gibt es nur in ganzen Stufen Eile, kleine Sprungwerte kommen als Ruck beim Absprung dazu. Leuchten ist ein „◆“ über dem Feind. |
| Herz- und Manakristalle | fertig | Wie viele man aufgenommen hat, steht im Fenster des Helden und beim Aufnehmen, nicht am Gegenstand. Herzen in Schichten samt Gift, Verdorren und Zahl daneben; goldene Herzen stehen als „+4“ dabei. Kein Blinken beim Treffer, keine Welle bei Regeneration, Frost färbt sie nicht (verrät das Spiel nicht). |
| Regeln: freigegebene Mods, ohne Koordinaten, hart | fertig | Eine Liste freigegebener Mods entfällt (ein Addon sieht andere Addons nicht). Felder: Was seit dem letzten Nachsehen von selbst wuchs, fällt zur Hälfte zurück, nie vor den Augen eines Spielers; Melonen und Kürbisse selbst, Tang, Bambus und Choruspflanzen wachsen wie bei Minecraft. Netherquarz, Nethergold und antiker Schutt sind so häufig wie bei Minecraft, alle anderen Erzadern halb so häufig (gemessen). Getränkte Pfeile wirken so lange wie bei Minecraft. |
| Art der Welt (Standard, Hardcore, Vampir) | fertig | In Java wählt man sie beim Anlegen der Welt; hier wird der Erste gefragt, der sie betritt. Hardcore: Nach dem Tod sieht man nur noch zu. |
| Neu in 1.0 Beta 11: Wünsche aus dem Test | fertig | Mein Teil: Todeszähler (Chat, Heldenleiste, Fenster, Punkteliste statt der Spielerliste), die Hälfte schläft, 60 neue Zubehörteile, Beginn mit Stufe 0. |
| Neu in 1.0 Beta 7: Richtig stark ab 800 | fertig |  |
| Neu in 1.0 Beta 6: Kampf und Manuel | fertig | Mein Teil: die Siegel des Baums. |
| Neu in 1.0 Beta 5: Wünsche aus dem Test | fertig | Mein Teil: 1.000 Heldenerfahrung für Spawner. |
| Neu in 1.0 Beta 4: Kleinode | fertig | Felsbrecher, Zauberecho, Spiegelbann und die anderen siebzehn wirken wie in Java; ihre Bilder sind Teilchen. |
| Neu in 1.0 Beta 3: Seltener und steiler | fertig | Mein Teil: der steilere Weg. |
| Neu in 3.9.1: Taste K – der Talentbaum | fertig | Siehe oben: keine Tasten. |
| Neu in 3.9.0: Der riesige Talentbaum | fertig | Alle Knoten – heute 379 mit Kleinoden und Legende –, zwanzig Kronen und ihre Aura (abschaltbar). |
| Neu in 3.8.0: Der große Talentbaum | fertig |  |
| Neu in 3.7.2: Der verborgene Talentbaum | fertig |  |
| Neu in 3.6.2: Der Talentbaum | fertig |  |

## Ohne eigenes Kapitel in der README

| Was | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Zubehör (elf Plätze, 107 Stücke Schmuck, dazu Kapuze, Wappenrock und Umhang) | fertig | Angelegt wird mit Benutzen (der Rucksack mit Schleichen + Benutzen) oder im Fenster „Zubehör“ – einer Liste, kein eigener Teil des Inventars. Zu sehen sind Rucksack, Kapuze, Wappenrock und Umhang, wie in Java. Der Verbündete vom Ring der Spiegelbilder ist eine gläserne Gestalt mit dem Namen in Spiegelschrift. |
| Rucksack und großer Rucksack | fertig | Ein Script kann kein Fenster mit Plätzen öffnen, das Spiel tut es nur bei einem Wesen unter dem Fadenkreuz. In der Hand liegt der Rucksack darum schon bereit (unsichtbar um die Augen seines Besitzers): Ein Rechtsklick öffnet ihn wie in Java. Der auf dem Rücken steht nach „Rucksack öffnen“ im Menü vor dem Spieler, antippen öffnet ihn, beim Schließen ist er wieder weg. Der Inhalt übersteht Tod, Ausloggen und Abstürze (dreimal mit `kill -9` geprüft), nichts geht verloren, nichts verdoppelt sich. |
| Streicheln | fertig | Schleichen und mit leerer Hand antippen oder schlagen; die Hand ist gezeichnet. |
