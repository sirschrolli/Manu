# Abdeckung: Monster, Kampfstile, besondere Wesen, Erscheinen

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft. Meine Proben: `tests/monster.js` (Kampfstile, Temperamente), `tests/besondere.js` (jede eigene Kunst
trifft, wenn man stehen bleibt, und geht daneben, wenn man ausweicht), `tests/besondere_mehr.js` (Meerestiere, Beute, Kobolde, Irrlicht, friedliches Spiel) und `tests/erscheinen.js`.
Aussehen und Bewegungen am Bildschirm prüft der Server nicht: Das zeigt erst ein echtes Gerät.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Kampfstile der Monster (seit 1.14) | fertig | Alle 43 Künste, sechs Temperamente. Wen ein Wesen gerade jagt, verrät Bedrock nicht: Das Script nimmt den, den es sieht und dem es sich zuwendet, oder wer es schlug. Ein Zäher hat statt Rüstung und Standfestigkeit einen Abschlag auf den Schaden. Auch die Feuerbälle aus dem Ghast-Fächer lassen sich zurückschlagen, wie die gewöhnlichen. |
| Neu in 1.0 Beta 8: Ein Angriff, viele Arten | fertig | Das Wurfnetz liegt als Spinnweben um einen herum (drei Sekunden). |
| Neu in 1.0 Beta 5: Wünsche aus dem Test | fertig | Nichts davon ist von mir: Spawner, Klingen und Wölfe bauen und prüfen Held, Ausrüstung und Begleiter. |
| Neu in 1.0 Beta 2: Spinnen wie echte | fertig | Nur das Aussehen (nicht von mir geprüft). „Mooslinge“ gilt für alle, die mitspielen, statt für jeden einzeln. |
| Monster | fertig | Untote und Nachtwesen behalten ihre Kennung von Minecraft (Eier, Befehle und Spawner bleiben gültig) und tragen die Gestalten der Mod. Leben der Verstärkten in Viererschritten. Ansteckung und Heilung der Dorfbewohner: `town/infection.js`, Probe `tests/ansteckung.js`. |
| Das Nether-Volk | fertig | Kampfstile und Härte; das Aussehen von Schreinling und Sternenfresser steht bei den Gegenständen. |
| Seltene Wesen und der fahrende Händler | fertig | Nur das Aussehen (nicht von mir geprüft); der Handel gegen Münzen steht bei der Siedlung. In den Dörfern von Minecraft, die sich in Bedrock nicht abschalten lassen, bleiben dessen Dorfbewohner, wie sie sind; nur wer geheilt wird, wird einer von unseren. |
| Wilde Kreaturen | fertig |  |
| Neu in 3.4.6: Die Zentauren | fertig | Ein Anführer reitet hin und wieder weit hinaus, die anderen galoppieren ihm nach. Wer führt, steht nicht am Wesen: Es ist der Älteste des Trupps. |
| Neu in 3.4.3: Der Yeti | fertig | Der Schneesturm steht bei den Ereignissen. |
| Neu in 3.4.2: Die Kobolde | fertig | Risse im Block zeigt Bedrock nur beim eigenen Graben: Es stiebt und klopft stattdessen. |
| Neu in 3.4.1: Die Mimik | fertig | Gebaut und geprüft von den Begleitern. |
| Neu in 3.4.0: Der Basilisk | fertig |  |
| Neu in 3.2.11: Dungeon-Monster | fertig | Alle 24 Monster mit 47 Künsten. Gerufene Gebeine zerfallen, statt zu sterben. |
| Das lebendige Meer (nur die Wesen) | fertig | Hai, Anglerfisch, Quallen, Mantarochen, Riesenkrabbe. Delfingunst gibt es in Bedrock nicht: Neben einem Mantarochen schwimmt man schneller. |
| Das Feenreich, Die Leere, Schattenwelt, Abgrund (nur die Wesen) | fertig | Eigene Welten bevölkert ein Script (Bedrock kennt dort keine Biome) nach denselben Listen und Obergrenzen. Das Feen-Irrlicht führt zur nächsten Ruinentruhe, die noch niemand geöffnet hat; steht keine in der Nähe, zum nächsten Bauwerk. Der Sternenrochen gleitet ohne „vorwärts“ nicht von selbst weiter. Im End erscheinen die Wesen der eigenen Biome auf allen äußeren Inseln. |

## Nur in Bedrock: Bronze, Titan, Rubin, Saphir (24./25.12.)

| Was | Wo | geprüft |
|---|---|---|
| Bronze (6 Waffen und Werkzeuge, Haltbarkeit 200, Rüstung 12 Punkte, Rang Stein) und Titan (6, Haltbarkeit 900, 17 Punkte, je Teil +3 % Tempo, voller Satz: Stürze halb so schlimm) | `tools/kaw/dazu_kampf.py` | `tests/edles.js`: Schaden je Hieb, Abbau, Werte des Satzes, Sturz |
| Rubinklinge: Treffer setzen 3 s in Brand; Glutstoß 6 Schaden bis 5 Blöcke, 8 s Pause | `gear/gems.js` | Schaden, Brand, Rückstoß, Pause, Abnutzung |
| Saphirspeer: 4 Mana je Treffer; Wasserschild fängt 6 Schaden, 15 s Pause | `gear/gems.js` | Mana, Schild, Bruch, Pause |
| Rubin-/Saphirring, Rubin-/Saphiramulett, Runenarmreif, Drachenzahnkette | `dazu_kampf.py` (JEWELS), `hero/worn.js` (MEANS) | jeder Wert, Schaden an einem Drachen |
| Symbole, 3D-Formen, Rüstung am Körper mit Busch, Finnen und Schulterplatten | `dazu_kampf_art.py`, `dazu_kampf_form.py`, `armor.py` | `anprobe.py --pruefen`, `haltung.py --pruefen`, `formelprobe.py` (400 von 400 Dateien gelesen) |
| Rezepte, Reparatur, Schmiedegüte, Reiter, 212 Truhen, 5 Händler, Erfolge | `dazu_kampf.py`, `town.py`, `progress.py` | gebautes Paket, `tests/fortschritte.js`, `tests/craft_gear.js` |

## Gegenprobe der Spielerseite (25.12., Java-Quelltext gegen Bedrock-Script gelesen)

Waffenkammer, Verzauberungen, Pfeile, Fallen und Rüstungssätze stehen in `gegenprobe_be_magie.md`, `gegenprobe_be_handwerk.md` und `gegenprobe_be_dungeon.md`; hier nur, was dort fehlte.

| Was | verglichen | gefunden |
|---|---|---|
| Schwerthieb | `Player.doSweepAttack`, `canPerformAction(SWORD_SWEEP)` | Den Rundschlag gab es nur mit Schwungschaden. Jetzt schwingt jeder volle Schwerthieb im Stehen weiter: ein Punkt für Ungeheuer daneben, Bogen und Klang; Hellebarde, Großschwert, Kriegshammer und Dolche nicht. Tiere, Endermen und Schweinezombies bleiben verschont (besser als in Java). |
| Totem der Schatten | `relic/Totems.onVisibility` | „Feinde bemerken dich erst aus halber Entfernung“ fehlte; gilt jetzt für die Monster der Mod, die von Minecraft lassen sich darin nicht ändern. |
| Kombo, Reiterhieb, eingelegte Lanze, Wurfwaffen, Runen, Waffenkraft, harte Regeln | `group/Combos`, `knight/*`, `rune/RuneEffects`, `rules/WeaponPower`, `rules/HardCombat` | Zahlen und Bedingungen gleich |
| Schlagtempo | `attack_speed` | Bedrock kennt kein Ausholen: Ein schnelles Schwert trifft bis zu zweimal statt 1,6-mal in der Sekunde. Nur schwere Waffen haben ihre Pause (so gewollt, wie bei den Schwertern von Minecraft in Bedrock). Dafür zählt ihr voller Schaden aus Java; leichte Waffen schlagen einen Punkt härter zu als dort, die gewöhnlichen Äxte zwei schwächer (67 Waffen, `tools/kaw/items.py`, `combat`). |
