# Abdeckung: Monster, Kampfstile, besondere Wesen, Erscheinen

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft. Meine Proben: `tests/monster.js` (Kampfstile, Temperamente), `tests/besondere.js` (jede eigene Kunst
trifft, wenn man stehen bleibt, und geht daneben, wenn man ausweicht), `tests/besondere_mehr.js` (Meerestiere, Beute, Kobolde, Irrlicht, friedliches Spiel) und `tests/erscheinen.js`.
Aussehen und Bewegungen am Bildschirm prüft der Server nicht: Das zeigt erst ein echtes Gerät.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Kampfstile der Monster (seit 1.14) | fertig | Alle 43 Künste, sechs Temperamente. Wen ein Wesen gerade jagt, verrät Bedrock nicht: Das Script nimmt den, den es sieht und dem es sich zuwendet, oder wer es schlug. Ein Zäher hat vier Punkte Rüstung mehr, aber keine größere Standfestigkeit. Auch die Feuerbälle aus dem Ghast-Fächer lassen sich zurückschlagen, wie die gewöhnlichen. |
| Neu in 1.0 Beta 8: Ein Angriff, viele Arten | fertig | Das Wurfnetz liegt als Spinnweben um einen herum (drei Sekunden). |
| Neu in 1.0 Beta 5: Wünsche aus dem Test | fertig | Nichts davon ist von mir: Spawner, Klingen und Wölfe bauen und prüfen Held, Ausrüstung und Begleiter. |
| Neu in 1.0 Beta 2: Spinnen wie echte | fertig | Nur das Aussehen (nicht von mir geprüft). „Mooslinge“ gilt für alle, die mitspielen, statt für jeden einzeln. |
| Monster | fertig | Untote und Nachtwesen behalten ihre Kennung von Minecraft (Eier, Befehle und Spawner bleiben gültig) und tragen die Gestalten der Mod. Leben der Verstärkten in Viererschritten. Ansteckung und Heilung der Dorfbewohner: `town/infection.js`, Probe `tests/ansteckung.js`. Seit 1.0.13 rufen Spawner auch bei Licht (`mobs/cages.js`, Probe `tests/spawner.js`): Schweigt der des Spiels, weil es ihm zu hell ist, ruft das Script an seiner Stelle. Wer im Käfig sitzt, verrät das Spiel nicht; das Script lernt es, sobald einer im Dunkeln kommt, und rät sonst nach dem Bauwerk. Anders als in Java zählt dabei niemand, der im Kreativmodus spielt. |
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

## Abgleich mit der Java-Mod, Zahl für Zahl (26.12.)

| Was | vorher | jetzt |
|---|---|---|
| Härte aller Feinde (`mobs/hardness.js`; Probe „Härte aller Feinde“ in `tests/monster.js`: jede Art, Leben und Hieb) | Nur wer einen Kampfstil hat, bekam das doppelte Leben; siebzehn Arten nicht (Tiefenhüter 500 statt 1000, beide Riffwächter, Windgeist, Schreinling, Plagegeist, Silberling, Leermilbe, Vampir, Nachtschwinge, Kobold, Geisterreiter und -hund, Rankling, Sternspinnling, Mondmotte, Seraphling) | Alle doppelt, auch die, die schon in der Welt sind. Ein Anführer 2,3-fach, unter dem Blutmond +40 % vom Grundwert (beides addiert wie in Java); im Dungeon behält er seinen Zuschlag |
| Rüstung der Wesen (`mobs/armor.js`) | 54 Arten: fester Abschlag von 2,8 % je Punkt, das machte sie 5 bis 9 % zäher; Sternenfresser und Seraphling hatten keine | Javas Formel, Treffer für Treffer: Schwache Hiebe hält sie besser ab als starke. Vom Höhlentroll (sechs Punkte) kommen von zwei Schaden 1,6 an, von zehn 9,5 |
| Odem des Frostgeists, Panzer der Frostschildkröte, Funken des Zahnradrollers | 2,25-mal so hart wie in Java | In Java nennt dieser Schaden niemanden, darum wächst er weder mit „Schwer“ noch mit der Härte: 1,5, 5 und 4 |
| Rußschwinge | biss nie: Sie kreiste immer drei Blöcke entfernt | kreist mal enger, mal weiter und beißt, wenn sie nahe kommt (4, wie in Java), dazu der Sturzflug (5) |
| Moorschnapper, Mammut, Riesenschildkröte | Moorschnapper und Mammut trugen ihre Rüstung doppelt (fester Abschlag und Formel); bei der Schildkröte kam die Rüstung vor dem Panzer | wie in Java: Im Panzer kommt beim Moorschnapper ein gutes Drittel durch, von acht Schaden bleiben 1,84 |
| Räuberhauptmann, Piratenkapitän | galten als Bosse: 80 und 70 Leben, kein Kampfstil | Feinde wie ihre Leute: 160 und 140 Leben, Hiebe × 1,5, Kampfstil, Witterung 48; sie verschwinden weiter nicht von selbst |
| Wilder Jäger, Enderdrache, Aschenkönig | wie im Spiel | Bosse der Härte: +15 % Schaden, heilen sich in Ruhe zwei Hundertstel je Sekunde; Jäger 275 Leben, der Drache nimmt vier Fünftel des Schadens (wie 250 Leben). Der Aschenkönig behält Bedrocks 600 Leben (Java 375) |
| Spiegelbilder und Schatten des Spielers | so viel Leben wie er | doppelt so viel, wie jeder Feind; auch der Verbündete vom Ring der Spiegelbilder |
| Wer wo erscheint (`tools/kaw/spawns.py`, `GAME`) | In den acht eigenen Biomen galten die Regeln von Minecraft: Kühe im Nebelmoor, keine Frösche und Moorgebeine; keine Wüstenzombies und Dörrgerippe in den Aschefeldern, keine Wölfe im Urhain, Eiswanderer auf den Frostgipfeln, Haie und zwanzigmal so viele Ertrunkene an der Korallenküste | Art und Gewicht wie in Java, verglichen für alle Biome der Oberwelt. Nutztiere überall in den Rudeln der Mod (vier statt zwei bis drei), Pferde und Schweine auf der Bergwiese, nachts Monster auf Eisebenen und an Flüssen, Wüste, Sümpfe und Eisebenen mit Javas Anteilen; Lindwürmer auch am Tag |
| Alter Birkenwald | trug nicht das Merkmal der Oberwelt: keine Fledermäuse, Kobolde, Mimik – und keins unserer Erze, keine Herz- und Manakristalle | wie jeder andere Wald (gilt für neu erkundetes Land) |
| Witterung der Monster von Minecraft (`mobs/scent.js`, `tests/witterung.js`) | 10 bis 25 Blöcke | wie in Java 24 bis 48: Wer einen Spieler von weitem sieht, geht ihm entgegen, bis er ihn selbst bemerkt. Wen der Blutmond stark machte, der sieht noch einmal um die Hälfte seines Grundwerts weiter. (Ihr Verhalten gehört dem Spiel; nicht für Schleime, Schwimmer und Flieger.) |
| Dorfbewohner aus dem Ei oder auf Befehl | blieb Minecrafts | einer von uns, im selben Beruf, mit seinem Namen (`town/infection.js`, `tests/java_gleich.js`) |
| Wildbret, Würste, gegrilltes Fischfilet | nahmen Wolf und Katze nicht | heilen sie und gewinnen Katzen. Paaren lassen sie sich nur mit Minecrafts Futter: Das entscheidet das Spiel |
| Eisbär, Ozelot, Pilzkuh | hießen wie bei Minecraft | Bär, Wildkatze, Hausrind |

### Wie viele Ungeheuer in einer Nacht (`mobs/lamplight.js`, `tests/lampenlicht.js`)

Gezählt wie in Java (`werk/dorfnacht`): „Schwer“, ein Spieler schwebt zwölf Blöcke über dem Boden, Uhr 11 500 bis 27 000 (10 750 Ticks). „Zugleich“ gilt tief in der Nacht, beides bis 44 Blöcke.

| Ort | Java: zugleich / erschienen | Bedrock vorher | Bedrock jetzt |
|---|---|---|---|
| Ebene, unter freiem Himmel | 2 bis 7, im Mittel 4,5 / 12 und 12 | 8 bis 12, im Mittel 10 / 49 | 2 bis 7, im Mittel 5 / 19 |
| Wald, alles zusammen (Boden, Dächer, Höhlen darunter) | 3 bis 8 / 20 | 18 bis 28, im Mittel 25 / 105 | 9 bis 15, im Mittel 12 / 27 |
| davon in Java auf dem Waldboden | Wald 2 bis 4, dunkler Wald 3 bis 9 | | mehr als 5 kommen nicht dazu |
| Höhle, 16 bis 24 Blöcke unter null | nachts 0 bis 6, am Tag 3 bis 9 / 27 und 34 | 14 bis 17, im Mittel 16 / 85 | 4 bis 9, im Mittel 7 / 24 |
| Dorf, unter Dächern erschienen (Fachwerk- und Lehmdorf, je eine Nacht) | 2 und 4 | 14 und 59 | 2 und 3 |
| Dorf, unter freiem Himmel zugleich | 1,4 | 2,4 | 1,7 |

In diesen zwei Nächten fehlte morgens kein Bewohner und keine Wache; ein Eisenwächter von zweien fiel (in Java zwei von acht). Vorher zählte be_geschichte (`tests/lang/dorf_nacht.js`).

Der Grund: Alles, was ein Dach oder Laub über sich hat, zählt in Bedrock als Untergrund und hat einen eigenen, doppelt so großen Vorrat, den das Spiel nah an den Spieler setzt und jede Sekunde auffüllt.
Jetzt hat jeder Spieler drei Guthaben (im Freien und unter Bäumen, unter Dächern, in der Tiefe). Sie wachsen mit der Zeit und mit jedem Schritt in neues Land; ist eines leer, geht der Neue im selben Tick wieder.
Das trifft je Spieler etwa jede zweite Sekunde einen (894 in neun Minuten bei drei Spielern) und kostet dann knapp eine Millisekunde; dafür leben um ihn halb so viele. Der Schein einer Lampe hält sie jetzt überall fern, nicht mehr nur in den Dörfern (Java: Blocklicht null).
Was Ereignisse, Orte und Bosse rufen, trägt das Schlagwort `kaw_called` und zählt nicht.

Fallen für Ungeheuer („Farmen“): Steht ein Spieler zwei Minuten am selben Fleck und wollen alle nur noch in einer engen finsteren Kammer erscheinen, weil ringsum alles hell ist, rückt dort alle drei Sekunden
einer nach, höchstens sieben zugleich. Eine Kammer mit 196 finsteren Feldern, alle fünf Sekunden geerntet, gibt in der Minute: Java 7 und 10 auf Höhe 250, 11 und 20 am Boden; Bedrock ohne jede Begrenzung 12;
mit ihr nach den ersten zwei Minuten 4, 6 und 9 in drei Läufen – abgewiesen wurde dabei fast niemand (0, 4 und 8), mehr schickt das Spiel dort nicht. Nachts gilt es nur ab Höhe 160 (am Boden kämen sie in Java draußen im dunklen Land), und nie, wo im Umkreis von 40 Blöcken Dorfbewohner oder Bürger leben.

Bleibt anders, weil es dem Spiel gehört: Rudelgrößen der Monster (Javas „vier“ sind vier Versuche, daraus werden ein bis drei), Fische, Ertrunkene, Delfine in den offenen Meeren, die Gewichte im Nether,
Lamas in der Savanne, Pandas und Papageien am Dschungelrand, Bedrocks eigene Arten. Leuchttintenfische erscheinen nicht mehr in unseren Dungeons.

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
| Kurz nach einem Treffer (`damageCooldownTime`) | `LivingEntity.hurtServer`, `DragonBossEntity.damageBoss`, `group/Combos` | Zehn Ticks lang zählt vom nächsten Treffer nur, was über den letzten hinausgeht. Neben Soldaten, Begleitern und Flammen galt der Hieb eines Spielers hier trotzdem ganz. An den sieben Drachen dagegen zählt in Java jeder Treffer, auch die eines ganzen Heeres auf einmal; hier verschluckte das Spiel fast alle. Beides jetzt wie dort, auch für Pfeile der Soldaten (`core/combat.js`, `tests/abgleich1_fenster.js`). Unter Freunden zählt seit dem 27.12. genau wie dort der Hieb ganz, mit dem die Kombo wechselt (höchstens alle vier Ticks einer), jeder andere nur mit seinem Überschuss: Von zwanzig Hieben zu zweit zählen 15, von vierzig zu viert 19, in Java ebenso (`tests/mehrspieler_kampf.js`). |
| Schlagtempo | `attack_speed` | Bedrock kennt kein Ausholen: Ein schnelles Schwert trifft bis zu zweimal statt 1,6-mal in der Sekunde. Nur schwere Waffen haben ihre Pause (so gewollt, wie bei den Schwertern von Minecraft in Bedrock). Dafür zählt ihr voller Schaden aus Java; leichte Waffen schlagen einen Punkt härter zu als dort, die gewöhnlichen Äxte zwei schwächer (67 Waffen, `tools/kaw/items.py`, `combat`). |
