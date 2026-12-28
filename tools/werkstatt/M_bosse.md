# M_bosse – Unterschiede Java / Bedrock: Bosse, Minibosse, Arenen, Dungeons, Tempel (28.12.2026)

Je Zeile: was er sähe · Java · Bedrock · Stand. „Im Zweig“ heißt: umgebaut in `agent/m-bosse`, Probe steht noch aus.
Zahlen, Zeiten, Reichweiten, Texte und Klänge der verglichenen Bosse stimmen überein; die Unterschiede stecken fast alle im Bild.

## Bei jedem Boss (Zorn unter halbem Leben)
| Nr | Was er sieht | Java | Bedrock | Stand |
|---|---|---|---|---|
| 1 | **Risse im Boden** laufen in Java als gezackte dunkle Spalten mit glühendem Kern vom Boss weg; hier waren es nur Funken und ein Lichtband | `entity/boss/Fury` (`lines`, `sectors`), `SpellFxRenderer` FISSURE | `boss/core/fury.js`, `core/shapes.js`, `kaw/spells.py` | im Zweig |
| 2 | **Schwarzes Loch** (Sog): dunkler Kern mit Lichtring und Wirbel über dem Boss; hier nur kreisende Funken | `Fury.pull`, VORTEX | dieselben | im Zweig |
| 3 | **Vier Strahlen** drehen sich in Java ruckfrei; hier wurden sie alle paar Ticks neu gezeichnet und ruckten | `Fury.beams`, BEAM | dieselben | im Zweig |
| 4 | **Jede Bebenwelle ohne weißen Kern** (nur blasser Schein): Eine Bauregel hatte die zweite durchsichtige Lage entfernt | SHOCKWAVE | `kaw/spells.py` (`beben_kern`) | im Zweig |
| 5 | Pfeilregen (Element Stahl) ohne Pfeilstriche und ohne Einschlagklang | `Fury.rain` | `boss/core/fury.js` | im Zweig |
| 6 | Zornexplosion ohne den Schallring des Tiefenhüters | `Fury` NOVA_BLAST, SONIC_BOOM | `boss/core/fury.js` | im Zweig |

## Einzelne Bosse
| Nr | Was er sieht oder hört | Java | Bedrock | Stand |
|---|---|---|---|---|
| 7 | Pyrrhon, Flammensicheln: in Java eine glühende Lichtklinge, hier Reihen von Feuerkugeln; Klang und Trefferkante wichen ab | `FireAttacks` CRESCENT | `dragons/pyrrhon.js`, Form „sichel“ | im Zweig |
| 8 | Pyrrhon, Magmaspalten: Warnung in Java durchgehende glühende Linien, hier kaum sichtbare Punkte | `FireAttacks.MagmaFissures` | `dragons/pyrrhon.js` | im Zweig |
| 9 | Pyrrhon, Feuerwirbel: in Java dicht aus kleinen Flammen mit Rauch oben, hier wenige große Feuerkugeln | `FireAttacks.FireTornado` | `dragons/pyrrhon.js` | im Zweig |
| 10 | Asteria und Schrolli, Mondsicheln: Lichtklinge statt Streifen aus Punkten; Schrollis Klinge war grob gestuft | CRESCENT | `welten/common.js`, `welten/schrolli_licht.js` | im Zweig |
| 11 | Risse bei Steinwächterin, Seelenhirte, Zerschlagenem König, Schrolli (neun Künste), Zyklop, Troll-Vater, Gruftkönig und den Reichsbossen: nur Rissflecken | FISSURE | je Boss | im Zweig |
| 12 | Strudel bei Phasmor, Asteria, Meerhexe, Seelenhirte und den Reichsbossen: nur flache Wirbelbilder | VORTEX | je Boss | im Zweig |
| 13 | Schwarze Löcher (Asteria, Schrolli) verbiegen in Java Pfeile und schlucken sie; hier flogen sie gerade hindurch | `AsteriaEntity`, `SchrolliAttacks` | `welten/common.js` `swallow` | im Zweig. Geworfene Dreizacke lasse ich in Ruhe: Java gibt sie als Gegenstand zurück, das kann Bedrock nicht |
| 14 | Stundenwächter hob im Sterben die Arme; in Java sinkt er auf die Knie, die Zeiger fallen, er sackt vornüber | `HourWardenModel` | `kaw/entity_deaths.py`, `hueter/warden.js` | im Zweig |
| 15 | Anni blieb im Sterben in Ruhehaltung; in Java bricht er zusammen, einzelne Glieder springen | `AnniTrollModel` DEATH | `kaw/entity_deaths.py` | im Zweig |
| 16 | Brutmutter rollte sterbend nicht auf den Rücken, Mottenkönigin kippte nicht | `WildSpiderRenderer`, Standard des Spiels | `kaw/entity_deaths.py`, `kaw/hueter_poses.py` | im Zweig |
| 17 | Ventors Aufschlag erklang 28 Ticks vor dem Sturz des Standbilds | `VentorEntity.tickDeath` (52) | `hueter/ventor.js` | im Zweig |
| 18 | Sordins Schallstoß ist in Java eine Reihe der Schallringe des Tiefenhüters, hier ein Lichtstreifen; im Sterben spielte er hier Akkorde, in Java schweigt er | `SordinEntity` SONIC_BOOM, `tickDeath` | `hueter/sordin.js`, `core/fx.js` `boom` | im Zweig |
| 19 | Steinwächterin: Der Panzer klirrte bei Treffern nicht, Käfig ohne Kristallklang; Wurzelgriff der Verdantis ohne grollende Erde; Würfel ohne Klacken | `StoneKeeperEntity`, `NatureAttacks`, `MasterDie` | `keeper.js`, `verdantis.js`, `manuel.js`, `classic.js` | im Zweig |

| 20 | **Flammen aller Bosse und Drachen**: Java nimmt meist die kleine Flammenzunge des Spiels (111 Stellen), hier flogen überall große Feuerkugeln | `ParticleTypes.FLAME` | `core/fx.js`, `kaw/bossart.py` (Bild „lick“) | im Zweig |
| 21 | **Erzmagier**: Siegel unter den Füßen, zwei Runenringe und Schleier beim Schild, Isoldes sechs Eisklingen fehlten oder waren nur Funken | `MageRenderer` | `kaw/mages.py` `mantle`, `boss/mages/common.js` | im Zweig. Das Siegel ohne den Stern der Java-Fassung (keine Zeichen dieser Art) |
| 22 | Noctuas Kokon riss lautlos auf: Wolle, Eierschale und 20 Wölkchen fehlten | `MothQueenEntity` COCOON | `welten/lairs.js` `tear` | im Zweig |
| 23 | Sanduhr des einstürzenden Dungeons zählte in Zehnerschritten; in Java jede Sekunde | `DungeonCollapse` | `dungeon/collapse.js` | im Zweig (sie wackelt jetzt auch, von m-anzeige) |

## Geprüft und gleich
- Jede Kunst jedes Bosses ist da (28 Angriffslisten nebeneinander gelegt), ebenso die Kampfmusik je Boss, der Siegesklang, die 139 Flüche und Segen, Papageien und geworfene Waffen bei der Heimkehr aus der Arena.
- Dungeons: Räume, Gänge, Treppen, Fallen und Einrichtung werden aus dem Java-Quelltext übersetzt (`kaw/dungeon.py`), samt der Kopffreiheit der Wendeltreppe aus 1.1. Mimiken in jeder zwölften Truhe sind da (`dungeon/curses/chests.js`).
- Sterbezeiten aller Hüter und Weltenbosse stimmen auf den Tick.

## Noch zu vergleichen
Filme gegen Java-Bilder: Phasmor, Sordin, Ignara, Nyxar, Mystik, Glutschmied, Meerhexe, Seelenhirte, Sternweberin, Stundenwächter, Anni, Schrolli, Raubritter, Labyrinth, Kraken, Nekromant, Minibosse; Dungeons (Flüche, Händler, Beute, Sanduhr).

## Werkzeuge
- `bedrock/tools/gestalten_schau.py` (neu) zeichnet die Zauberformen aus dem gebauten Paket.
- `tests/lib/film.js` und `tools/kampf_schau.py` zeigen jetzt auch die Zauberformen; vorher standen dort braune Zacken.
