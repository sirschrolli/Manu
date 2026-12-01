# Abenteuer (3.1) – Technik

Der Meilenstein 3.1 bringt Abenteuer abseits von Krieg und Siedlung: Questreihen beim Gildenherold, danach das Labyrinth mit
dem Minotaurus, tiefe Kerker und Piraten. Die Schritte stehen in [FAHRPLAN.md](FAHRPLAN.md). Grundsatz wie überall: schwer und
karg – Abenteuer bringen Geschichten und Wege, nicht Schätze im Überfluss.

## Questreihen (3.1.0)

**Die Reihen** (`quest/QuestChain`, ein Enum): Kennung, Stufe wie bei den Aufträgen (1 von Anfang an, 2 ab Heldenstufe 15,
3 ab 40), ein Bild für die Karte, der Lohn am Ende (Bronze, Heldenerfahrung, Ansehen, bei den Meistern obendrein ein
Schmuckstück) und die Kapitel. Ein Kapitel (`QuestChain.Chapter`) hat eine Art (`Kind`) und seinen eigenen kleinen Lohn:

| Art | Verlangt | Erfüllt |
|---|---|---|
| `SITE` | eine Spur finden | auf 10 Blöcke heran (`FOUND`, jede Sekunde geprüft), sobald die Spur steht |
| `GANG` | eine Bande stellen | ihr Hauptmann ist gefallen (Bande `BROKEN` oder fort) – gleich, wer ihn besiegt hat |
| `BRING` | etwas zum Gildenherold bringen | „Abgeben“ an der Tafel nimmt die Waren aus dem Inventar |
| `HUNT` | Wesen erlegen (`QuestTarget`, wie ein Jagdauftrag) | der Zähler ist voll (Anzeige über der Leiste) |
| `SLAY` | einen bestimmten Gegner bezwingen | er fällt, und man ist bis 48 Blöcke weit (`SLAY_REACH`) – das zählt für jeden dort |
| `REPORT` | zum Gildenherold zurückkehren | „Abgeben“ an der Tafel |

**Der Stand** (`quest/ChainLog`, Anhang `QUEST_CHAINS` am Spieler, bleibt beim Tod): die laufende Reihe, ihr Kapitel, der Zähler,
das Ziel (`Optional<BlockPos>`), die Nummer der Bande und die geschafften Reihen. `end(true)` trägt die Reihe als geschafft ein,
`end(false)` (Aufgeben) nicht – dann kann man sie neu beginnen. Eine Reihe zur Zeit.

**Der Ablauf** (`quest/QuestChains`): `start` prüft Stufe, Zustand (`LOCKED`, `OPEN`, `ACTIVE`, `BUSY`, `DONE`) und beginnt das erste
Kapitel; `begin` bestimmt das Ziel vom Herold oder vom Ziel des vorigen Kapitels aus und erzählt das Kapitel im Chat (Kopfzeile, Text,
Ziel mit Richtung und Entfernung aus `Bounties.direction`); `complete` zahlt den Lohn des Kapitels, meldet es und beginnt das nächste
oder `finish` – Münzen, Heldenerfahrung, Ansehen, bei den Meistern ein zufälliges Schmuckstück (keine Reliquie), Fortschritte
`kingdoms/quest_chain` und `kingdoms/quest_chains` (alle). Die Aktionen kommen über die Tafel (`Quests.act`: 10 Beginnen,
11 Abgeben, 12 Aufgeben).

- **Spur** (`SITE`): ein Platz 300 bis 500 Blöcke weit auf Land (`Bounties.findCamp`, sonst geradeaus nach Osten), vorgemerkt in
  `quest/QuestSites` (Anhang `QUEST_SITES` an der Oberwelt: Ort und Zufallszahl). Gebaut wird sie erst, wenn ein Spieler bis
  96 Blöcke herankommt und die Chunks laufen (`onLevelTick`, alle 40 Ticks) – vorher gilt sie als „wartend“ und zählt nicht.
  `quest/AmbushSite` baut den umgestürzten Wagen auf einem ebenen Platz (`Hideout.find`, Bäume fällen, `Hideout.clear`): Bretter
  als Wagenboden, Falltüren als Seitenbretter, Deichsel aus Zaun, zwei Räder an der Wand des Wagens und eins flach im Gras, die
  Plane aus Teppich, Fässer, Stoffballen, Heu, eine Laterne, eine Kiste mit Brot, Faden, Papier und Weizen; Wagenspuren aus
  Trampelpfad von Westen.
- **Bande** (`GANG`): eine neue `Gang` 150 bis 300 Blöcke hinter der Spur, ihr Angebot heißt `chain:<Spieler>:<Reihe>` – so steht sie
  auf keiner Steckbrieftafel. Ihr Lager entsteht wie bei den Steckbriefen (`Bounties.materialize`), und ihr Hauptmann
  (`BanditCaptain`) lässt statt des Siegelrings die **Schatulle der Karawane** fallen (`QuestChains.questGang`). Gibt man die Reihe
  auf, wird die Bande geschlossen (`CLOSED`) und zieht ab.
- **Gegner** (`SLAY`): Der Herold nennt das nächste Bauwerk, in dem er haust (`findNearestMapStructure` mit Suchradius 24:
  Gruft, Zwergenhalle, Brutgrotte) – findet er keins, sagt er, dass er es nicht genau weiß.

**Die Tafel** (`client/quest/QuestScreen`): zwei Reiter im Band („Aufträge“, „Questreihen“). `QuestBoardPayload` trägt dazu
`ChainLog.View` – den Stand, die Heldenstufe, wie viele der verlangten Waren man bei sich hat und den Namen des Hauptmanns.
Links die Karten (Zustand, Kapitelpunkte, Lohn), rechts die gewählte Reihe: Vorgeschichte (drei Zeilen), Kapitelliste mit ✔/▶/·,
der Zielkasten mit Leiste oder Richtung und die Knöpfe Beginnen, Abgeben und ✘ (Aufgeben mit zweitem Klick). Lange Titel werden mit
„…“ gekürzt – gemessen in ihrer eigenen Schrift (fett ist breiter).

**Das Wagenrad** (`block/WagonWheelBlock`, ein `FaceAttachedHorizontalDirectionalBlock` wie ein Knopf: Boden, Wand, Decke; die Form
mit `Shapes.rotateAttachFace`). Das Modell (`datagen/AdventureModels`) liegt flach: acht Felgen, jede um k · 45° um die Mitte gedreht,
mit eisernem Reif außen, vier Stäbe als acht Speichen, die Nabe mit Kappe; die Zustände drehen es wie einen Knopf. Gegenstände:
`registry/Adventures` (Rad, Schatulle).

**Spieltests** (`gametest/ChainGameTests`): `chain_caravan` (die ganze Karawane bis zum Lohn), `chain_captain` (der Hauptmann trägt die
Schatulle), `chain_crypt` (gesperrt bis Stufe 15, die Totenwache zählt nur Untote, ein fremder Gegner zählt nicht, der Gruftkönig, der Bericht,
der Lohn), `chain_abandon` (eine Reihe zur Zeit, Aufgeben und Neubeginn) und `chain_site` (die Spur steht mit Wagen, drei Rädern und
Kiste). Vorführung: `questreihen`.

## Labyrinth und Minotaurus (3.1.1)

**Das Bauwerk** (`worldgen/site/Labyrinth`, `SiteKind.LABYRINTH`, an der Oberfläche): 45 × 45 Blöcke auf freiem Land (`Kit.land`
mit halber Breite 22), selten (`ModStructures`: Abstand 36 Chunks, mindestens 12), in Ebenen, Sonnenblumenebenen, Wiesen, Savannen,
Wäldern, Birkenwäldern und Königsauen (Biom-Tag `has_site/labyrinth`). Eigene Koordinaten: die Mitte der Arena bei 0, 0, 0, y = 0
ist der erste freie Block, das Tor liegt im Süden (+z); `Kit.rotation` dreht das Ganze.

**Der Irrgarten** (`Labyrinth.Maze`): 11 × 11 Zellen im Abstand 4 (drei Blöcke Gang, ein Block Mauer; die Mauerlinien bei
−22, −18 … 22). Aus dem Samen des Bauwerks – in jedem Chunk gleich, denn jedes Stück baut nur, was in seinem Chunk liegt: eine
Tiefensuche mit Rückweg vom Eingang (Zelle 5, 10) durch alle Zellen außer der Arena (die mittleren 3 × 3), dann sieben zusätzliche
Durchbrüche außerhalb der Arena (Schleifen: mehr als ein Weg), die Arena innen offen, ihre Tür im Norden (Zelle 5, 3 → 5, 4).
`wallX`/`wallZ` sagen, wo eine Mauer steht, `deadEnd` und `exit` finden die Sackgassen (genau ein Ausgang, nicht der Eingang).

**Der Bau** (`Labyrinth.Builder`): `Kit.pad` (Gras auf Erde, Radius 32), der Boden der Gänge in weichen Flecken (`Kit.smooth`:
bemoostes und altes Pflaster, Kies, grobe Erde, Gras), jede Mauer mit Fundament, zwei Lagen Steinziegel (`Kit.weathered`: bemoost,
rissig) und zwei Lagen dauerhafter Hecke (Eiche, Azalee, selten blühend; oben fehlt hier und da ein Block), an jeder Kreuzung ein
Pfosten mit Platte, selten mit Laterne. Das Tor: zwei Pfosten bis y = 4 mit Laternen, ein Sturz aus Platten, darauf ein
Skelettschädel zwischen zwei waagerechten Endstäben (die Hörner), davor Pflaster. Die Arena (innen −5 … 5): Boden aus grober Erde,
Kies und Sand mit Pflasterrand, vier zerbrochene Säulen mit einem abgefallenen Stück, das Strohlager (Heu im Boden, Ballen am Rand),
Knochenblöcke und Schädel, der Hort an der Südmauer (`chests/site/labyrinth`). In den Sackgassen (`deadEnds`): an der Rückwand
höchstens drei Truhen (`chests/site/labyrinth_lost`) mit einem Schädel daneben, sonst Knochen und Schädel, oft Spinnweben in den
oberen Ecken.

**Asterion, der Minotaurus** (`entity/miniboss/MinotaurEntity`, ein `MiniBoss` mit `MiniBossCore` wie die Mini-Bosse aus 1.15):
230 Leben, Rüstung 8, Härte 2, Angriff 13 (der Hieb mit der Labrys von oben, `EVENT_CHOP`), Rückstoßfestigkeit 0,9, Schritthöhe
1,1; in Rage Tempo 0,31 statt 0,27. `DeepLair.boss` setzt ihn schlafend auf sein Lager (Blick nach Norden, zur Tür). Erfahrung 120,
nicht in `c:bosses`. Seine Haltung (`DATA_POSE`, ein Byte) zeigt der Client: `POSE_PAW`, `POSE_CHARGE`, `POSE_STUN`, `POSE_RAISE`,
`POSE_WHIRL`, `POSE_REAR`, `POSE_SLAM`, `POSE_ROAR`.

| Kunst | Ablauf |
|---|---|
| `charge` (Stiersturm) | 5 bis 22 Blöcke, am Boden, Sicht: 26 Ticks scharren (bis Tick 16 folgt die Richtung dem Ziel, dann steht sie fest); die rote Spur (`DustParticleOptions`, fest dichter und größer) läuft bis zum ersten festen Block in Hüft- oder Kopfhöhe. Dann bis 30 Ticks geradeaus (0,82 Blöcke je Tick): jeder Gegner einmal 15 Schaden und weit fort. `horizontalCollision` heißt Aufprall – Splitter, Krachen, 60 Ticks `POSE_STUN` mit Sternen, solange nimmt er 1,5-fachen Schaden (`STUN_FACTOR`) |
| `whirl` (Labryswirbel) | unter 5 Blöcken: 12 Ticks die Axt hoch, dann 40 Ticks Wirbel – alle 8 Ticks trifft er jeden bis 3,4 Blöcke neu (8 Schaden), er stapft auf das Ziel zu; danach kurz schwindlig |
| `stomp` (Hufschlag) | unter 7 Blöcken, am Boden: Warnkreis (`SpellFxEntity.Kind.CIRCLE`, 7 Blöcke) für 20 Ticks, dann Bebenring (`SHOCKWAVE`): 9 Schaden und Langsamkeit, nur wer am Boden steht |
| `roar` (Gebrüll, nur in Rage) | Kopf in den Nacken, bei Tick 10 der Schrei (`ECHO`): Langsamkeit II und Schwäche für 5 Sekunden bis 10 Blöcke, alle werden zurückgestoßen |

**Gestalt** (`tools/entitygen/models/minotaur.py` → `client/model/geom/MinotaurGeometry`, Textur 256 × 256 mit doppelter Auflösung):
Hüfte, vorgebeugter Rumpf mit Höcker, Stierkopf mit Ohren und Hörnern aus drei Gliedern, Arme mit Unterarmen, die Labrys am rechten
Unterarm, Beine mit Schienbein und Huf, ein Schwanz mit Quaste; Fell, hellere Brust, Lendentuch, Gürtel mit Bronzeschnalle. Die
Augen glühen (`minotaur_glow`). `MinotaurRenderer`: schwerer Gang, Atmen, Schwanz, Hieb, die Schlafhaltung (Kopf auf der Brust)
und die acht Haltungen; im Wirbel dreht sich das ganze Modell (`spin`). Eigene Bossleiste „minotaur“ (`tools/bossbar_textures.py`).

**Die Labrys** (`registry/Adventures.LABRYS`, seltene Beute: 35 % – nur er trägt sie): eine Axt über `Item.Properties.axe` (Material
`LABRYS_MATERIAL`: 820 Haltbarkeit, wie Eisen abbauen; Angriffsschaden 12, Tempo 0,75; Schilde fünf Sekunden lahm), im Tag
`minecraft:axes`. Im Inventar ein eigenes Bild (`tools/adventure_textures.py`), in der Hand ein eigenes Modell
(`tools/toolset_models.py` → `datagen/ToolsetShapes.LABRYS`, `labrys_in_hand`): Knauf, Lederwicklung, Schaft aus Esche, Bronzering,
zwei gestufte Klingen.

**Beute:** `entities/minotaur` (Leder, Knochen, Kupfer, Gold, selten ein Edelstein, die Labrys, ein Herzkristall selten),
`chests/site/labyrinth` (der Hort), `chests/site/labyrinth_lost` (die Verirrten). Fortschritte: `adventure/labyrinth` („Verirrt“)
und `bosses/minotaur` („Ariadnes Faden“). `/kaw structure labyrinth`, `/kaw boss minotaurus`.

**Spieltests:** `site_labyrinth` (`gametest/DeepLairGameTests`: Asterion schläft auf dem Lager, ein Hort, ein bis drei Truhen in
Sackgassen, genug Hecke, das Tor mit Schädel und Endstäben, ein Weg vom Eingang zur Arena von mindestens 50 Schritten – Breitensuche
über die Gänge –, dann der Kampf daheim), `minotaur_wall_stun` (der Stiersturm gegen eine Mauer betäubt ihn, der Ritter auf dem Weg
wird getroffen) und in `gametest/MiniBossGameTests` je Kunst ein Test (`miniboss_minotaur_charge`, `_whirl`, `_stomp`, `_roar`) sowie
`miniboss_rules`. Vorführung: `labyrinth_boss`.
