# Bedrock 1.0.13 – dieselben Wünsche wie Java 1.1 (Nacht auf den 28.12.2026, ab 1:10)

Java 1.1 ist seit 1:01 beim Nutzer. Jetzt bekommt das Bedrock-Addon genau dasselbe: „Es sollte 1zu1 die Mod nur in der Bedrock Version sein“. Seine Wünsche wörtlich: `/home/claude/werk/auftraege/JAVA_11_WUENSCHE.md` (oben), dazu 0:14 „Zudem sollen
alle Zauberstäbe zurück gesetzt werden und die sollen nur noch leveln wenn man mobs angreift. Das gibt dann aber 5xp beim Zauberstab und 20 beim Tod des mobs“ und 0:16 „Und beim Heilungszauber gibt xp beim heilen“.
**Maßstab ist der Java-Quelltext von heute** (`src/main/java/io/github/sirschrolli/kingdomsatwar`, abgekürzt J): gleiche Zahlen, gleiche Texte (de/en), gleiches Aussehen. Wo Bedrock etwas nicht kann, die nächstliegende Lösung für die Hand des Spielers.

Er spielt auf einer **PS5 mit Tastatur und Maus über einen Realm** (960 × 540 Punkte), seine Freunde auch mit Tastatur, einige am Handy, Tablet und PC. Bestehende Welten laufen weiter, keine Kennung verschwindet (`bedrock/tools/kaw/ids.json`), kein
gespeicherter Wert ändert seine Bedeutung.

## So arbeitet ihr
Alles wie in `/home/claude/werk/auftraege/ABEND_2712.md`, Abschnitte „So arbeitet ihr“ und „Regeln“ (bitte lesen). Neu:
- Grundpaket `/home/claude/werk/bau/grund` wird gegen 1:20 aus dem Hauptzweig neu gebaut (mit den neuen Bildern aus Java 1.1).
- Zuerst in eurem Zweig `git merge phase-1-grundprojekt` (Arbeitsbaum steht im Auftrag). Festschreiben nur dort, Betreff „Bedrock: …“, am Ende `[skip ci]`, dazu die beiden Fußzeilen. Ich hole laufend.
- Nach jeder Änderung an Scripts: `node --check` (tools/pruefe_js.sh in /home/claude/werk/tools). Im Spiel prüfen: eigene Probe in `bedrock/bp/scripts/tests` + `tools/bds_cloud.sh` (Mojangs Server in der Wolke; der Nutzer hat der EULA zugestimmt).
- **Testspieler sind nicht die echte Hand:** `playerInteractWithBlock/Entity` und `playerButtonInput` feuern sie nie; echte Geräte wiederholen eine gehaltene Benutzen-Taste alle 4 bis 5 Ticks. Dafür gibt es `core/press.js` (ein Druck, eine Wirkung),
  `core/menu.js` (`coming`: kein Fenster doppelt), `core/handy.js`. Neue Klicks an Blöcken und Wesen laufen darüber.
- **Texte:** de und en wie in Java (`src/generated/resources/assets/kingdomsatwar/lang/*.json` – viele Texte zieht der Bau selbst dort heraus, sieh nach, wie Nachbartexte es machen).
- Meldung an „main“ je fertigem Teil: Commit, was gemessen wurde. Offenes nach `/home/claude/werk/JAVA_NAECHSTE.md` oder `ABGLEICH.md` („mit Absicht anders“, Block „Seit 1.0.13“).
- **Zeit:** erster Teil bis 1:50, alles bis **3:00**. Danach Vollbau, Gesamtlauf, Umzug von 1.0.12, Auslieferung am Morgen.

## A. Jahreszeiten, Tauen, Spawner, Boote, Weglaterne (q-welt)
J `season/*`, `festival/*`, `rules/LitSpawners`, `urmeer/SinkingBoats`, `quest`-Bauwerke (Commit fea8bc87). In Bedrock `events/seasons.js`, `events/calendar.js`, `events/land.js`, `events/weather.js`, `events/contest`, Spawner der Mod, `worlds/*` (Urmeer).
32 Tage je Jahreszeit (Einstellung wie die übrigen im Spielleiter-Menü, 4 bis 120), bestehende Welt springt nicht (Tag 3 von 8 → Tag 12 von 32), Feste alle acht Tage wie bisher, Umfärben in sechs Tagen. Tauen: überall um die Spieler in etwa zehn Minuten,
alte Reste beim Laden der Gegend gleich weg – auf einem Realm sparsam (Zeit je Tick begrenzen!). Spawner auch bei Licht, soweit unsere Scripts oder Spawnregeln es bestimmen. Boote und Truhenboote im Urmeer sinken, der Inhalt treibt oben, neue lassen sich nicht setzen.

## B. Essen nur an den Kochstellen, „Einfache Küche“ (eigener Helfer)
J `kitchen/HomeCooking`, `HomeDish`, `Meal`, `mixin/RecipeManagerMixin`, `client/kitchen/*`, `gametest/Fix11KuecheGameTests`, `datagen/KitchenLang`. In Bedrock `craft/kitchen.js`, `craft/dishes.js`, `craft/games.js`, `craft/play.js`, `craft/larder.js`, Rezepte in den
Umwandlern unter `bedrock/tools/kaw`. Alle Rezepte, die Essen ergeben (Minecrafts eigene und unsere: Werkbank, Ofen, Räucherofen, Lagerfeuer, Seelenlagerfeuer), sind weg; dieselben 81 Gerichte gibt es an Küchenherd, Backofen und Schneidebrett: Rubrik zuoberst,
Menge 1 bis 64 (Suppen 16), ein kurzes Minispiel je Ladung, misslungen höchstens ein Viertel weg, meisterhaft ein Achtel mehr. Minecrafts Rezepte schaltet man ab, indem ein Rezept mit derselben Kennung ohne gültige Werkstation im Paket liegt (vorher in der
Wolke beweisen, dass das Paket ohne Fehler lädt und Brot/Steak wirklich nicht mehr gehen). Rezepte der Herde wie in Java 1.1. Hinweis über der Leiste, wenn jemand Essenszutaten in Werkbank oder Ofen legt, soweit Bedrock es meldet. Lagerfeuer-Schalter wie in Java.

## C. Fassschloss, Reparatur-Buch, Zauberstäbe, Blutmondsplitter (eigener Helfer)
J `lock/*`, `client/lock/*`, `mixin/BarrelBlockEntityMixin`, `enchant/CopyingRecipe`, `registry/Locks`, `datagen/LockLang`, `magic/StaffMastery`, `magic/Spell` (nature, lightning), `sky/BloodMoon.SHARD_CHANCE` 0.015. In Bedrock `magic/staff.js`, `hero/state.js`,
`events/bloodmoon.js`, `craft/table.js`, `craft/hoppers.js`, `craft/enchant.js`, `core/menu.js`.
- **Fassschloss** `kaw:barrel_lock` (gleiches Rezept) an Minecrafts Fass: PIN festlegen, jedes Öffnen fragt die PIN, fünf Fehler = 30 s Pause je Spieler, „Öffnen“ und „Schloss abnehmen“, Abbauen nur durch den, der es anbrachte (alles fällt heraus), sonst unzerstörbar
  (Explosion, Feuer, fremde Hand), Trichter und Trichterloren ziehen nichts heraus (Bedrock kann Trichter nicht belauschen: finde den sicheren Weg, etwa keine Trichter an verschlossenen Fässern dulden – niemals Inhalt verlieren!), Lager der Siedlung, Bürger, Plünderer, Kobolde
  lassen es in Ruhe. Das Zahlenfeld als Fenster im Stil der Mod, mit Tastatur-Ziffern nur, wenn Bedrock das hergibt; sonst Klicks. Ein kleines Schloss auf der Vorderseite (Bild `entity/barrel_lock.png` aus Java).
- **Reparatur verdoppeln:** `kaw:blank_enchanted_book` (8 Goldmünzen um ein Buch). Die Werkbank von Bedrock sieht Verzauberungen nicht: Baue den zweiten Schritt so, dass nichts Falsches verbraucht werden kann (z. B. leeres Buch benutzen → Fenster mit dem 3 × 3-Bild aus seinem
  Rezept, prüft Buch mit nur „Reparatur“ und sieben Erfahrungsfläschchen im Inventar, das alte Buch bleibt).
- **Zauberstäbe:** alle fangen einmal von vorn an (Zauber bleiben), 5 je Treffer auf einen Mob, 20 für seinen Tod (auch Flammen, Frost, Sturz danach), 5 je wirklich Geheiltem; nichts für Zaubern ins Leere, eigene Tiere, Spieler. Text im Tooltip, Meldung beim Zurücksetzen.

## D. Kobold, Mimik, Zähmen (eigener Helfer)
J `entity/creature/kobold/*` (`Kobold`, `KoboldBurrows`, `CavePace`), `entity/creature/mimic/MimicLairs`, `Mimic`, `Taming`, `gametest/Fix11WesenGameTests`. In Bedrock `mobs/beasts/kobold.js`, `mobs/beasts/burrows.js`, `companions/beasts/mimic.js`, `companions/pets.js`,
`companions/beasts/vanilla.js`, `companions/beasts/*`, Spawnregeln in den Umwandlern. Kobold rennt immer davon (7 Blöcke durch Fels, 16 mit freier Sicht, bis alle 20 weit fort sind, feste Fluchtrichtungen im Gang), taucht unter Höhe 60 im Mittel alle vier Minuten auf, Mimik alle
siebeneinhalb Minuten (nicht am Bett, nicht im Hellen, nicht im Blick, Gruppen teilen sich den Takt), jede zwölfte Truhe in Dungeons ohne Fluch. Zähmen für ALLE zähmbaren Tiere, auch Minecrafts eigene: Zahlen aus `Taming.java`, der Fortschritt am Tier gespeichert.
Minecrafts Tiere ohne Mojangs Dateien zu kopieren: das eigene Zähmen vor dem des Spiels abfangen (`beforeEvents.playerInteractWithEntity` abbrechen, Futter abziehen, Rauch/Herzen, am Ende `tameable.tame(player)`); Pferde und ihresgleichen über die Ritte (`tamemount`).

## E. Wegkompass, Bilder, Kreuze, Ansehen (q-drachenbild)
J `client/waystone/*`, `waystone/WaystoneCompass.north`, Commits be533517, bfd8df8c, b2f8bd72, 5717d93b, a5ce42e7, 2e42f402, d2fc57c8. Wegkompass: ohne Ziel nach Norden, Weltspawn als eigener Punkt, „Du blickst nach …“ (Fenster und Ding in der Hand, soweit Bedrock die Bilder
wechseln kann). Wappen des Spielers mit Krone statt Kreuz (Banner, Schilde, Grenzsteine, Soldaten), Baumfenster, acht statt sechs Strahlen, alle Bilder aus dem frischen Grundpaket gegen Java ansehen. Bilder und Fenster für B und C: Sprich dich mit den Helfern ab.
Danach das Aussehen des Rucksacks noch einmal im gebauten Paket ansehen (Klage des Nutzers 22:45: „Der Rucksack ist auch noch nicht perfekt“).
