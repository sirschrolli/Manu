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

**Spieltests:** `site_labyrinth_classic` (`gametest/DeepLairGameTests`, seit 3.2.1 so benannt: das alte Labyrinth – Asterion schläft
auf dem Lager, ein Hort, ein bis drei Truhen in Sackgassen, genug Hecke, das Tor mit Schädel und Endstäben, ein Weg vom Eingang zur
Arena von mindestens 50 Schritten – Breitensuche über die Gänge –, dann der Kampf daheim), `minotaur_wall_stun` (der Stiersturm gegen
eine Mauer betäubt ihn, der Ritter auf dem Weg wird getroffen) und in `gametest/MiniBossGameTests` je Kunst ein Test
(`miniboss_minotaur_charge`, `_whirl`, `_stomp`, `_roar`) sowie `miniboss_rules`. Vorführung: `labyrinth_boss`.

### Das große Heckenlabyrinth und sein Bann (3.2.1)

**Zwei Grundrisse** (`Labyrinth.Layout`): `CLASSIC` ist das Labyrinth von 3.1.1, `GRAND` das große – 17 × 17 Zellen (69 × 69
Blöcke, die Außenmauern bei ±34), die Mauern fünf Blöcke hoch (zwei Lagen Stein, drei Lagen Hecke; die Pfosten bis y = 4, darauf
Platte oder Laterne – 16 % statt 11 %), die Arena aus 5 × 5 Zellen (innen −9 … 9), zwölf Schleifen statt sieben, bis zu fünf Truhen
der Verirrten. Neue Bauteile tragen ihre Fassung im ersten Datenwert (`SitePiece.data(0) == 2`); ein Bauteil ohne Fassung – ein
Labyrinth, das in einer älteren Welt schon angelegt ist – baut weiter das alte, so passen halb erzeugte Labyrinthe zusammen.
`Kit.land` prüft für das große die halbe Breite 34, der Rasen (`Kit.pad`) hat den Halbmesser 1,4 × 34, das Bauteil reicht 20 Blöcke
über die Mauern hinaus.

**Nur im großen:** vier **Plätze** (`Maze.plazas`, eigener Zufall): je Viertel zwei mal zwei Zellen (im Westen und Norden ab Zelle
1 bis 3, im Osten und Süden ab Zelle 12 bis 14 – zur Außenmauer und zur Arena bleibt immer ein Gang), innen offen, ohne den Pfosten
in der Mitte; dort steht auf einem Statuensockel eine Statue (Ritter, König, Drache, Löwe), die zur Arena blickt, auf einem Ring aus
Steinziegeln, ringsum Rasen mit Blumen und in den Ecken blühende Azaleen. **Heckenbögen** (`Builder.arch`): über einem Fünftel der
offenen Durchgänge (nicht in der Arena, nicht innerhalb eines Platzes, nicht vor der Tür der Arena) bleiben die oberen zwei Lagen
Hecke stehen – darunter drei Blöcke frei, genug für Asterion (2,95 hoch). Vor dem Tor zwei **Löwen** auf Sockeln, ein längeres
Pflaster; in der Arena sechs zerbrochene Säulen (die zwei heilen mit Laterne), Spinnweben in den Ecken, das Lager bei z = 5, der
Hort bei z = 8.

**Der Bann** (`worldgen/site/LabyrinthWard`): `at(level, pos)` findet das Labyrinth über die Bauwerksverweise des Chunks
(`StructureManager.startsForStructure`), dazu von Hand gebaute für Tests und Vorführungen (`manual`, `forgetManual`). `Maze.guards`
ist das Labyrinth bis vier Blöcke vor der Außenmauer, sechs unter und sechs über den Mauern; `airspace` das ganze Bauteil
(waagrecht) in jeder Höhe; `onWalls` wer oben auf Mauern oder Pfosten steht. Wer im Kreativ- oder Zuschauermodus spielt, ist frei.

| Was | Wie |
|---|---|
| Abbauen | `BreakBlockEvent` abgebrochen (der Block bleibt beim Spieler stehen), außer Fackeln (`BaseTorchBlock`) |
| Bauen | `BlockEvent.EntityPlaceEvent` abgebrochen, außer Fackeln – um den Weg zu zeichnen |
| Eimer und Feuer | volle Eimer bis sieben Blöcke vor dem Bann (`RightClickItem`), Feuerzeug, Feuerkugel und Eimer an Blöcken im Bann (`RightClickBlock`) |
| Explosionen, Untiere | `ExplosionEvent.Detonate` nimmt alles im Bann aus der Liste, `LivingDestroyBlockEvent` (Verwüster, Wither …) abgebrochen |
| Enderperlen, Chorusfrüchte | `EntityTeleportEvent.EnderPearl` und `ItemConsumption` abgebrochen, wenn das Ziel im Bann liegt (hinaus geht es) |
| Schwingen | wer im Luftraum gleiten kann (`LivingEntity.canGlideUsing`), bekommt alle 10 Ticks (beim Gleiten alle 2) den Flugbann (`FlightBan.apply`, 40 Ticks); wer gerade gleitet, sinkt mit Sanftem Fall (10 Sekunden) |
| Mauern | wer oben auf einer Mauer steht, den setzt die Hecke an die freie Stelle der nächsten Zelle darunter (wer reitet, steigt dabei ab; das Raster ist bei jeder Drehung dasselbe) |

Jede Abweisung meldet sich über der Leiste (`message.kingdomsatwar.labyrinth.*`, je Spieler und Art höchstens alle drei Sekunden).

**Spieltests** (`gametest/LabyrinthGameTests`): `site_labyrinth` (auf dem eigenen Testplatz `test_maze`, 112 × 26 × 112 und leer:
Asterion schläft auf seinem Lager, ein Hort, ein bis fünf Truhen der Verirrten, mindestens 1500 Hecke, Schädel und Endstäbe über dem
Tor, sechs Statuen – zwei Löwen am Tor, je eine auf den vier Plätzen, die zur Arena blickt –, Heckenbögen, ein Weg zur Arena von
mindestens 90 Schritten, dann der Kampf daheim) und `labyrinth_ward` (an einem alten Labyrinth: die Mauer bleibt stehen, eine Fackel
lässt sich setzen und wieder aufheben, Bauen nur draußen, eine Explosion an der Mauer reißt nichts heraus, keine Enderperle in die
Arena, über dem Labyrinth endet das Gleiten mit Flugbann und Sanftem Fall, wer auf der Mauer steht, landet im Gang). Die Vorführung
`labyrinth_boss` sucht sich ab dem Samen 0x1AB7 den ersten mit einem langen Gang von Nord nach Süd (mindestens acht Zellen, im Süden
eine Mauer – `SiteSamples.labyrinthHall`) für den Stiersturm und zeigt dazu Bogen, Platz und den Bann (Spitzhacke, Elytren).

## Tiefe Kerker (3.1.2)

**Das Bauwerk** (`worldgen/site/DeepDungeon`, `SiteKind.DEEP_DUNGEON`): ein verfallener Hungerturm auf einem kleinen ebenen Platz
(`Kit.land`, Radius 5), darunter vier Ebenen – nur, wo das Gelände im Umkreis nicht tiefer als die erste Ebene abfällt, wo der Grund
der Welt weit genug weg ist und nicht im Reich des Sculk. Selten (`ModStructures`: Abstand 38 Chunks, mindestens 13), in Ebenen,
Wäldern, Taigas, auf Hügeln und in den Königsauen (`has_site/deep_dungeon`). Eigene Koordinaten: die Mitte des Turms bei 0, 0, 0
(y = 0 ist der erste freie Block im Turm), die Tür im Süden; `Kit.rotation` dreht das Ganze.

**Das Raster.** Jede Ebene ist ein Raster aus 7 × 7 Feldern (drei Blöcke Raum, eine Mauer: `line(i) = −14 + 4i`), der erste freie Block
der Ebene n liegt bei `FLOOR[n]` = −14, −23, −32, −41. Ein `Plan` beschreibt eine Ebene als Räume aus Feldern (`room(art, i0, j0, i1,
j1, höhe)`: Wachstube, Gänge, Zellen, Zisterne, Folterkammer …) und Verbindungen zwischen Nachbarfeldern (`Way.OPEN`: ganz offen,
`DOOR`: eine Tür in der Mitte, `BARS`: die Gitter einer Zelle mit einer eisernen Tür, meist offen, manchmal fehlt sie). Gebaut wird
in drei Schritten: erst die **Hülle** (`seal`: was in der ganzen Ebene Luft, Wasser, Lava, Sand oder Kies ist, wird Fels – so brechen
weder Höhlen noch Seen ein), dann die **Räume** (`carve`: Boden, Luft, Decke; jede Mauer so hoch wie ihr höchster Nachbarraum; die
Verbindungen), dann die **Wendeltreppen** (`shaft`: in einem Feld um einen Pfeiler herum, neun Stufen von Ebene zu Ebene, vierzehn vom
Turm hinab; `SHAFT_START` legt die oberste Stufe zur Tür der Kammer hin, `railing` zieht eine Brüstung um das Loch). Die Treppen liegen
abwechselnd in den Ecken (`SHAFTS`): Man muss jede Ebene durchqueren.

| Ebene | Stoffe, Licht | Räume | Gefahr | Truhe |
|---|---|---|---|---|
| 1 Wachstube | Steinziegel, Pflaster; Laternen | Wachstube (die Treppe vom Turm in der Mitte), Mannschaftsstube, Vorratskammer, zwei Zellengänge mit sieben Zellen | Spawner der Wiedergänger | `deep_dungeon_1` |
| 2 Verlies | bemooster Steinziegel; wenige Fackeln | Zellengang mit sieben Zellen, Zisterne (zwei Wasserrinnen, Planken, Pfeiler), Ostgang, vier weitere Zellen, Treppenkammer | Wiedergänger und Gerippe, zwei Stolperdrähte | `deep_dungeon_2` |
| 3 Folterkammer | Tiefenschieferziegel; Seelenlaternen, Kohlebecken | Folterkammer, Gebeinkammer, Kammer der Spinnen, Gänge mit fünf Zellen | Gerippe, Höhlenspinnen, zwei Stolperdrähte | `deep_dungeon_3` |
| 4 tiefstes Verlies | polierter Schwarzstein, Basalt; Lava, Seelenfeuer | Halle der Ketten (zwei Lavarinnen mit Brücke, Basaltpfeiler), zehn Zellen, Schatzkammer hinter Gittern | zwei Höhlentrolle (beim Bau gesetzt, bleiben), Gerippe | `deep_dungeon_vault` und `deep_dungeon_3` |

**Fallen** (`trap`): ein Stolperdraht quer über einen Gang an einer Stelle, wo beiderseits ein Mauerpfeiler steht; an den Enden die
Haken, in den Pfeilern darüber je ein Werfer (Beute `JUNGLE_TEMPLE_DISPENSER`: Pfeile), der über den Gang schießt – der Haken gibt
seinem Pfeiler Strom, der Werfer darüber feuert.

**Der Hungerturm** (`tower`): 7 × 7, die Mauern nach `ruin` verschieden hoch abgebrochen, Eckquader aus gemeißeltem Stein, ein Sockel
aus Stufen, vergitterte Schlitze, Efeu, die Tür im Süden mit gemeißeltem Schlussstein und offener Eisentür; drinnen das Treppenloch mit Brüstung;
ringsum Schutt, im Westen ein Galgen mit einem Käfig an der Kette.

**Die Ebenen im Bild** (`worldgen/site/DeepDungeonWatch`): Jede Sekunde wird für jeden Spieler geprüft, ob er in einem Tiefen Kerker
steht (`getStructureWithPieceAt`) und auf welcher Ebene (`DeepDungeon.level`: ab `FLOOR[n]` sechs Blöcke hoch). Betritt er eine neue,
kommt ihr Name als Titel („Das Verlies“, darunter „Zweite Ebene des Tiefen Kerkers“); auf den Treppen dazwischen bleibt die alte
gemerkt, erst wer den Kerker verlässt, sieht beim Wiederkommen alles neu. Auf der tiefsten Ebene: der Fortschritt
`adventure/deep_dungeon_bottom` („Bis auf den Grund“). Dazu `adventure/deep_dungeon` („Hinab in die Tiefe“, den Kerker finden).
`/kaw structure tiefer_kerker`.

**Spieltest** `site_deep_dungeon` (`gametest/DeepLairGameTests`, hoch über dem Testfeld gebaut und danach abgeräumt): die Truhen je
Ebene, die Spawner (zwei der Wiedergänger, drei der Gerippe, einer der Höhlenspinnen), vier Fallen mit je zwei Werfern und Haken, zwei
Höhlentrolle, die Erkennung der Ebenen, ein Weg zu Fuß (Breitensuche, ein Block hinauf, bis drei hinab) von der Tür des Turms über alle
Wendeltreppen bis in die Schatzkammer – und ein Schwein, das in den Stolperdraht des Verlieses läuft, löst Pfeile aus. Vorführung:
`tiefer_kerker`.

## Piraten (3.1.3)

Drei Bauwerke (`SiteKind.PIRATE_SHIP`, `PIRATE_BAY`, `TREASURE_ISLE`, alle `TOP_LAYER_MODIFICATION`), zwei Wesen und eine Karte, die
sie verbindet. Eigene Koordinaten überall: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt bei y = −1).

| Bauwerk | Wo (`has_site/…`) | Abstand (`ModStructures`) | Platz |
|---|---|---|---|
| **Piratenschiff** (`worldgen/site/PirateShip`) | Ozean, tiefer Ozean, lauwarmer und tiefer lauwarmer Ozean, warmer Ozean | 34 Chunks, mindestens 11 | `Kit.openWater(22, 9)`: im Umkreis von 22 Blöcken überall mindestens 9 tief |
| **Piratenbucht** (`PirateBay`) | Strand | 30 Chunks, mindestens 10 | `fits`: vorn (+z) für Steg und Schaluppe mindestens 3 tief, am Steg flacher Strand, hinten flaches Land ohne Wasser; vier Drehungen werden probiert |
| **Schatzinsel** (`TreasureIsle`) | Ozean, lauwarmer und warmer Ozean | 24 Chunks, mindestens 8 | `Kit.openWater(16, 4)` |

**Das Schiff**: eine Brigg, der Bug nach +z, von z = −15 (Heck) bis 17 (Bug). `half(z)` gibt die halbe Breite (am Heck schmal und
gerade, mittschiffs 4, zum Bug spitz), `bottom(x, z)` den Boden als spitzes V (zu Bug und Heck hin höher), `deck(z)` die Höhe des Decks:
Achterdeck (y = 5) über der Kajüte, Hauptdeck (y = 2), Vorderkastell (y = 3). Rumpf aus Schwarzeiche mit zwei hellen Barkhölzern, unter
Wasser Fichte; was im Rumpf Wasser war, wird Luft (der Laderaum ist trocken). Zwei Masten vom Kiel bis y = 24 und 20 mit Rahen, schwarze
Segel unter den Rahen (der Saum grau, die Mitte nach vorn gebläht), auf dem großen Untersegel der weiße Totenkopf (aus Wolle), im Großmast
der Mastkorb, obenauf das Banner mit dem Totenkopf. Kajüte (Koje, Kartentisch mit Kerzen, Regal, Fass, Truhe `pirate_ship_captain`,
Heckfenster), Achterdeck (das Steuerrad: ein Wagenrad an der Wand eines Pfostens; Treppen an beiden Seiten), Vorderkastell (Glocke
an einem kleinen Galgen), sechs Kanonen (polierter Basalt, darunter die Klappe), die Luke mit offener Treppe in den Laderaum (Fässer,
Kojen, Kohle, Heu, Laternen, Truhe `pirate_ship`), die Ankerkette, der Bugspriet mit vergoldeter Galionsfigur. An Bord sechs Piraten
(an Deck, auf dem Vorderkastell, am Steuer, im Laderaum), in der Kajüte der Kapitän.

**Die Bucht**: am Ufer ein Bohlenweg auf Pfählen (x von −16 bis 16), davon hinaus ein Steg mit breitem Kopf und Laternen, längsseits
die Schaluppe (Mast, Gaffelsegel aus geflickter weißer Wolle, Pinne, Fässer). Am Bohlenweg drei Häuser (`house`: Fußboden auf Pfählen,
Fichtenwände mit Eckbalken, Satteldach, Laternen an der Tür): die Schenke (Theke vor den Rumfässern, die Flagge der Mannschaft an der
Wand, Fässer als Tische mit brennenden Kerzen, Truhe `pirate_bay`), das Haus des Kapitäns (roter Teppich, Koje, Kartentisch, Regale,
Truhe `pirate_bay_captain`) und die Unterkunft der Mannschaft; am Ostende der Ausguck (Leiter, Plattform mit Kanone, Glocke, Flagge an
der Stange), am Strand Palmen (`Kit.palm`: ein gebogener Stamm, ein Stern aus hängenden Wedeln, Kokosnüsse) und ein Lagerfeuer.
Erst wird abgeräumt (Bäume, Gestrüpp, wo Häuser stehen auch das Gelände). Sechs Piraten (Wirt und Gast in der Schenke, auf dem Steg,
auf der Schaluppe, im Ausguck, in der Unterkunft) und der Kapitän in seinem Haus.

**Die Insel**: `reach(x, z)` misst, wie weit eine Stelle von der Mitte entfernt ist (Halbachsen 10 und 8, der Rand mit Rauschen
unregelmäßig), `surface` macht daraus die Höhe des Sands: zur Mitte zwei Blöcke über dem Wasser, rund um das X eben, jenseits des
Strands eine seichte Sandbank (bis zum 1,9-fachen). Sand bis hinab zum Grund, darunter Sandstein. Drei Palmen, Felsen, ein kieloben
gestrandetes Beiboot mit Gebeinen, Zuckerrohr am Wasser, dürres Gras (nicht auf dem X), zwei Ertrunkene im Seichten. Das X: neun Blöcke
roter Sand, darunter (`DEPTH` = 4) die Truhe `treasure_isle` zwischen Knochenblock und Schädel, auf Kies.

**Die Wesen** (`entity/pirate`): `PirateEntity` ist ein Bandit ohne Bogen (Nahkampf, wirft ab und zu ein Messer): 26 Leben, Rüstung 2,
Schaden 2, Entermesser in der Hand (fällt zu 4 %), drei Gesichter (`variant`: rotes Kopftuch mit Ringelhemd; Augenklappe und roter
Bart; blaues Kopftuch). Bekommt er einen neuen Feind, ruft er alle Piraten im Umkreis von 16 Blöcken herbei (`call`) – nur gegen
Nicht-Piraten. `PirateCaptainEntity`: 70 Leben, Rüstung 6, Schaden 4, standfest, einer von acht Namen (Rotbart, Einauge,
Haifischzahn, Pulverfass, Salzbart, Kielholer, Krummsäbel, Galgenstrick), roter Rock mit Goldborte, Dreispitz (`PirateModel`: Krone
und drei hochgeschlagene Krempen), die Rockschöße wehen. Sieht er zum ersten Mal einen Spieler, brüllt er seinen Ruf in den Chat
(„Alle Mann an Deck!“) und holt alle Piraten im Umkreis von 28 Blöcken; im Sterben ein letzter Ruf. Er verschwindet nie; nicht in
`c:bosses`. Erfahrung 10 und 30. In Schiff und Bucht kommen nachts Piraten dazu (Spawns des Bauwerks).

**Die Schatzkarte** (`ModChestLootProvider.pirateMap`): eine Schatzkarte (`BURIED_TREASURE_MAP`) mit eigenem Namen und rotem X, die
zur nächsten Schatzinsel führt (`ON_PIRATE_MAPS`; findet sich keine, fällt sie weg) – zu 50 % in der Truhe des Schiffskapitäns, zu
35 % in der des Kapitäns der Bucht und beim Kapitän selbst. **Das Entermesser** (`Adventures.CUTLASS`): Eisenstufe, 6 Schaden, Tempo
1,8, 300 Haltbarkeit; als Beute nur selten (Piraten 4 %, Kapitän 25 %, die Truhe der Insel). Seit 1.0 Beta 11 auch an der
Werkbank (`ModRecipeProvider`, Rezept `cutlass`: „  I“ / „GI “ / „S  “ – zwei Eisenbarren, ein Goldbarren, ein Stock).

**Fortschritte**: „Totenkopfflagge“, „Jo-ho-ho“, „X markiert die Stelle“ (die drei Bauwerke finden), „Kielgeholt“ (einen Kapitän
besiegen) und „Tote reden nicht“ (`PirateEvents`: wer die Truhe der Insel als Erster öffnet). `/kaw structure piratenschiff`,
`piratenbucht`, `schatzinsel`.

**Spieltests** (`gametest/PirateGameTests`, jeweils auf eigenem Wasser gebaut und danach abgeräumt): `site_pirate_ship` (Truhen,
Kapitän und sechs Piraten an Bord, der Laderaum trocken, Kanonen und Steuerrad, die Flagge, zu Fuß in den Laderaum und in die Kajüte),
`site_pirate_bay` (Truhen, Mannschaft, Mast, Leiter, Flagge, zu Fuß vom Steg zu beiden Truhen), `site_treasure_isle` (das X, die Truhe
vier Blöcke darunter, Palmen, Ertrunkene) und `pirate_crew` (Entermesser, Name des Kapitäns, der Ruf nach Hilfe – nicht gegen
Piraten). Vorführung: `piraten`.

## Die Spiegelwelt (3.2.2)

**Der alte Spiegel** (`block/mirror/MirrorBlock`, `registry/Mirrors`): ein Doppelblock wie eine Tür (`HALF`, `FACING`, `CRACKED`), das
Modell aus Rahmen, Glas und Rückwand (`datagen/MirrorModels`: unten Füße, Sockelbalken und Pfosten, oben Pfosten, Balken und Aufsatz;
das Glas sitzt bei x 4–12 und hat je Hälfte eine eigene Textur). Die Texturen (`tools/mirror_textures.py`): vergoldeter Rahmen mit
Fasen an Pfosten und Balken, das Glas silbrig-lavendel mit zwei Lichtstreifen und tief darin schwach eine Gestalt (mit Sprung: Risse
mit hellem Bruchrand), der Rückspiegel zeigt die Heimat (Himmel, Sonne, Wolke, Hügel, ein Baum). Ohne Sprung unzerstörbar
(`getDestroyProgress` 0, Explosionsfestigkeit 3 600 000, `PushReaction.IMMOVEABLE`, Drachen und Wither können ihm nichts), mit Sprung
abbaubar (aus der unteren Hälfte 2–4 Spiegelscherben); der Rückspiegel gibt nichts. **Spiegelglas** (vier Scherben) ist ein Baustein.

**Das Bauwerk** (`SiteKind.MIRROR`, `worldgen/site/MirrorSite`, `TOP_LAYER_MODIFICATION`): `has_site/mirror` (Wald, Blumenwald, Birken-
und alter Birkenwald, Dunkelwald, Blasser Garten, Kirschhain, Wiese, Ebene, Taiga, Königsauen), Abstand 192 Chunks, mindestens 86
(`spread(120, 40, …)`, fern von den Burgen der Reiche) – das seltenste Bauwerk; `Kit.land` mit Halbmesser 6 und höchstens 3
Höhenunterschied, `Kit.pad` 7,5 macht die Lichtung. Der Pavillon: bemooster Steinboden, sechs zerbrochene Säulen im Halbrund (Efeu,
Kerzen auf den Stümpfen), ein Stück Gebälk im Gras, der Spiegel bei (0, 0, −1) mit Blick nach Süden, Amethyste zu seinen Füßen, Blumen
ringsum. `/kaw structure spiegel`.

**Das Spiegelreich** (`mirror/MirrorRealm`): eine eigene, leere Dimension – feste Zeit, Himmel 0x8F8AD0, Dunst 0xB9B3E6 von 70 bis
300 Blöcken, Wolken 26 Blöcke unter dem Boden, keine Sonne und keine Sterne, Himmelslicht 15, Glitzern in der Luft, Betten verboten.
Für jeden Spiegel eine Insel bei x = Nummer × 512, y = 100. Was zu einer Insel gehört, steht im Anhang `mirror_worlds` an der
Oberwelt (`MirrorWorlds`): Nummer, Samen, der Spiegel, ob sie gebaut ist, welche Kammern erwacht sind, welche Spiegelbilder noch
stehen, ob das Tor offen und der Schatz gehoben ist, und für jeden Spieler, wohin er heimkehrt (vor den Spiegel, durch den er kam).

**Die Insel** (`mirror/MirrorHall`, gebaut beim ersten Hindurchgehen, im Test 0,2–1 Sekunde): `Island(seed)` gibt ihr die Gestalt –
der Rand `66 + 8 · (drei Sinuswellen mit zufälligen Phasen)`, Hügel aus weichem Rauschen (bis 3 hoch), zum Rand hin abfallend, eben
(`flat`) um Bauten, Wege und Sehenswertes; darunter reicht sie zur Mitte gut 30 Blöcke tief (ein umgekehrter Berg aus Kalzit, unten
Diorit und Tuff, Amethyst mit hängenden Kristallen). Oben blasses Moos über Erde, die Wege aus Kalzit, poliertem Diorit und Diorit.
Eigene Koordinaten: das Schatzhaus bei (0, 0, 0), der Ankunftsplatz bei (0, 50) mit dem Rückspiegel bei (0, 0, 53) (Ankunft bei
(0, 0, 49), Blick nach Norden), die Kammern West (−46, −2), Nord (0, −46) und Ost (46, −2) mit der Tür zur Mitte, ein Ringweg
(Halbmesser 26) mit Speichen zu den Türen, schmale Pfade zu Aussicht, Brücke und Grotte. Sehenswertes: der Teich (−26, 28), die
Säulenrunde (28, 28), die Kristallgrotte (−30, −30, Eingang im Osten, Truhe), drei Kristallfelsen, der Aussichtspunkt (im Nordosten
fünf Blöcke vor dem Rand, Truhe), die Brücke auf z = 18 nach Westen zur Splitterinsel (20 Blöcke jenseits des Rands, Truhe), fünf
weitere Splitterinseln, schwebende Splitter. Kammern und Schatzhaus (`pavilion`): neun mal neun Blöcke innen, zwischen Pfeilern (an den
Enden und in der Mitte jeder Wand) je drei Tafeln Spiegelglas, Glasdach, Perlmuttlicht an einer Kette, Säulen mit Endstäben an den
Ecken; manche Kammern achteckig (zufällig). Das Schatzhaus steht auf einer Terrasse mit vier Obelisken, das Tor (Spiegelglas) im
Süden, innen die Truhe auf dem Podest und auf einem Sockel an der Nordwand der Rückspiegel (über der Truhe zu sehen). Danach
(`grow`): Blasseichen (`TreeFeatures.PALE_OAK`, ohne Knarzherz) in Hainen – nur wo es nicht eben sein muss und das Hainrauschen
über 0,4 liegt – und auf den großen Splitterinseln, auf dem Moos Moosteppiche, weiße Blumen und Gras.

**Kammern und Tor** (`MirrorWorlds.onServerTick`, alle 10 Ticks): Wer – nicht im Kreativ- oder Zuschauermodus – eine Kammer betritt,
weckt sie (`awaken`): Für ihre Spiegelbilder wählt `MirrorImages.pick` Gegenstände aus dem Inventar (Hand, Inventar, andere Hand; jeden
Gegenstand nur einmal; nicht, was die übrigen lebenden Spiegelbilder der Insel führen; nach Gefahr: Angriffsschaden aus den
Eigenschaften, Bogen und Armbrust mindestens 6,5, dann Abnutzbares, dann der Rest; für die Nordkammer zuerst eine Fernwaffe; fehlt
etwas, leere Hände). Stirbt ein Spiegelbild (`imageGone`) und steht keines mehr, während alle drei Kammern erwacht sind, zerspringt das
Tor (`openGate`); ist ein Spiegelbild anders verschwunden, merkt es der Takt (erst wenn die Wesen der Insel geladen sind – sonst
öffnete ein Neubetreten das Tor). Unter y = 55 (45 unter dem Boden) fängt das Glas den Spieler auf und setzt ihn auf den Ankunftsplatz.
Wer die Schatztruhe öffnet (`RightClickBlock`), hat den Schatz gehoben (Fortschritt „Wer ist die Schönste im ganzen Land?“); dann
zerspringt beim Heimkehren (`leave` → `MirrorBlock.crack`) der alte Spiegel. Enderperlen und Chorusfrüchte tragen im Spiegelreich
nicht (`onPearl`, `onChorus`), das Bauverbot (`MageArena.forbidden`: bauen, abbauen, Eimer, Explosionen) gilt dort wie in der Sphäre.

**Die Spiegelbilder** (`mirror/MirrorImageEntity`): ein Ungeheuer mit der Gestalt des Spielers (`ResolvableProfile` wie die
Schaufensterpuppe), einer Abschrift seiner Rüstung und des einen Gegenstands (fällt nie), seiner Lebenskraft (mindestens 20), der
anderen Hand (`setLeftHanded`) und dem Namen in Spiegelschrift; es verschwindet nie. Ziele je nach Gegenstand: Bogen
(`RangedBowAttackGoal`), Armbrust (`RangedCrossbowAttackGoal`), Dreizack (wirft eine Abschrift, die man nicht aufheben kann), sonst
Nahkampf. `hurtServer`: Was die Unverwundbarkeit durchbricht (der Sturz ins Nichts), trifft; sonst nur ein Spieler, dessen Waffe
(`DamageSource.getWeaponItem` – bei Pfeilen der Bogen, aus dem sie kamen) derselbe Gegenstand ist (mit leeren Händen nur leere Hände);
alles andere prallt ab (Amethystklang, Glassplitter, höchstens alle 30 Ticks der Hinweis über der Leiste). Beim Tod zerspringt es
(Glas, Lichtfunken; 50 % eine Spiegelscherbe, Erfahrung 12). Gezeichnet (`MirrorImageRenderer`) mit der Haut des Spielers (schmal oder
breit), seiner Rüstung, dem Gegenstand in der Hand, silbrig-lavendel getönt und mit dem Glanz eines Spiegels (`armorCutoutNoCullGlint`).

**Beute**: `chests/site/mirror_treasure` – vom Ausdünnen der Truhen ausgenommen (`LeanLootModifier.EARNED`): Bronze, selten ein
Kristall, drei bis fünf Griffe Gold, Edelsteine, Smaragde, Diamanten, Amethyst, Spiegelscherben, Erfahrungsfläschchen, goldene Äpfel,
Netheritschrott; immer ein Buch mit 20–30 Stufen verzaubert, zu 60 % ein mit 15–25 Stufen verzaubertes Diamantschwert, eine
Diamantspitzhacke, ein Diamantharnisch oder ein Bogen, zu 12 % der Spiegelschild. `mirror_cache` (Grotte, Aussicht, Splitterinsel) ist
karg wie andere Truhen.

**Spieltests** (`gametest/MirrorGameTests`; der Testserver lädt nur die Grunddimensionen – `MirrorWorlds.standIn` lässt die Inseln
dann hoch über der Oberwelt entstehen, und dort zählen nur Spieler, die durch einen Spiegel kamen): `site_mirror` (der Pavillon: der
Spiegel heil und nach Süden, Platz davor, sechs Säulen, Kerzen, Blumen; heil nicht abbaubar, mit Sprung schon – und dann führt er
nirgendwohin), `mirror_image_rule` (Spiegelschrift, die andere Hand; nur dasselbe Schwert verwundet, nicht Stock, Diamantschwert,
leere Hände, Axt, Zauber, Feuer, Sturz – der Sturz ins Nichts schon; mit leeren Händen nur leere Hände; den Bogenschützen nur Pfeile aus
einem Bogen), `mirror_image_pick` (die gefährlichsten zuerst, jeden nur einmal, nicht was die anderen führen, die Fernwaffe zuerst,
leere Hände, wenn nichts mehr da ist), `mirror_hall` (jeder Spiegel seine eigene Insel, immer dieselbe; die Hauptinsel 110–160 Blöcke
breit, mit Splitterinseln höchstens gut 200, unter ihr nichts; Rückspiegel, Schatztruhe, drei kleine Truhen, Bäume, das Tor zu, das
Dach; zu Fuß – Schritte, Stufen hinauf, Abstürze bis drei – vom Ankunftsplatz in alle Kammern, die Grotte und an jede kleine Truhe, ins
Schatzhaus erst durch das offene Tor) und `mirror_journey` (der ganze Weg: hindurch, aus dem Nichts aufgefangen, drei Kammern mit
Schwert, Schwert und Schwert plus Schaufel, das Tor zerspringt mit dem letzten Bild, die Schatztruhe voll und mit Buch, der
Fortschritt, heim vor den Spiegel, der nun einen Sprung hat). Vorführung: `spiegel`.

## Geheimgänge (3.2.3)

**Mechanismen** (`block/secret`, `registry/Secrets`): Was sich öffnet, ist ein `SecretMechanism` (`opened`, `operate`, `counts`).
Das **Drehregal** (`SecretShelfBlock`) ist eine `DoorBlock` mit eigenem `BlockSetType` (nicht mit der Hand, nicht vom Windstoß,
Holzklänge): geschlossen ein voller Block, offen eine 4 Pixel dicke Tafel an der Seite, wohin eine offene Tür zeigte (`panel`: Angel
rechts → `facing.ccw`, sonst `facing.cw`); es zählt nur mit der unteren Hälfte, dazu Kolbenklang und das Rascheln eines gemeißelten
Regals. Modell (`datagen/SecretModels`): zu ein Säulenmodell (Bücherregal, Eichenbretter oben und unten), offen die Tafel, gedreht wie
die Form; als Gegenstand flach wie eine Tür (`item/secret_shelf`). **Geheimsteine** (`SecretStoneBlock`; Steinziegel, bemooste
Steinziegel, Tiefenschieferziegel, Ziegel; `OPEN`, `POWERED`): Zusammenhängende Steine (sechs Richtungen, höchstens 32, `group`)
bewegen sich gemeinsam; offen haben sie keine Form und ein leeres Modell, dazu Staub aus Teilchen des Mauerwerks, Kolben- und
Schleifsteinklang. Der **Stufenstein** (`StepStoneBlock`; `FACING` zum Spieler beim Setzen, `EXTENDED`, `WANTED`, `POWERED`): Eine
Treppe (`chain`) sind die Stufensteine derselben Wand und Richtung, die einander schräg, neben- oder übereinander berühren (höchstens
24). `WANTED` ist das Ziel; die Steine folgen nach der Höhe sortiert alle `DELAY` = 4 Ticks einer nach dem anderen – hinaus von unten,
hinein von oben (geplante Ticks: Sie brauchen tickende Chunks). Die Stufe (`SecretStepBlock`, eine Steinziegeltreppe ohne Gegenstand
und Beute) kommt nur in Ersetzbares, steigt zum Stufenstein schräg darüber an (`climb`) und nimmt Wasser mit; fällt der Stein, geht
seine Stufe mit. Redstone: das Drehregal wie eine Tür, Geheimtür und Treppe offen, solange einer ihrer Steine Strom hat. Keiner der
drei lässt sich vom Kolben schieben (`IMMOVEABLE`).

**Schalter** (`SecretSwitchBlock`, `PULLED`): Ein Rechtsklick (`pull`) neigt ihn für 20 Ticks und ruft `SecretMechanisms.trigger`: alle
Mechanismen im Würfel ±6 (`RADIUS`) – ist einer zu, gehen alle auf, sonst schließen alle. Öffnet ein Spieler damit etwas, erhält er
den Fortschritt `adventure/secret_passage` („Sesam, öffne dich!“). Die Wandleuchter (`SconceBlock`; Kerzenleuchter Licht 12,
Fackelhalter Licht 14) hängen wie eine Wandfackel und fallen ohne Wand, haben keine Kollision und reißt ein Kolben ab; die Modelle sind
nach Norden gebaut (Halt an der Südseite) und gezogen um die Wandachse geneigt (die Kerze um 22,5°, die Fackel von 22,5° auf 45°),
Flamme und Rauch an der Spitze. Das lockere Buch (`LooseBookBlock`) ist ein Bücherregal (Klang, Härte), dessen Buch in der oberen
Reihe 1,5 Pixel vorsteht und gezogen herauskippt. Texturen: `tools/secret_textures.py` (Eisen, das Buch, die flachen Gegenstände).

**In der Welt**: Im Alchemistenturm (`AlchemistTower.cellar`) steht das Regal mit dem lockeren Buch an der Nordwand des Labors
(−1, 1, −3), zwei Geheimsteine sind Bodenplatten (1, −1, −2 und −3); darunter ein Absatz und der Schacht mit vier Stufensteinen in
seiner Westwand (Blick nach Osten), hinab ins Gewölbe x −1–3, z −10 – −7, y −5 – −3 aus Tiefenschiefer. In der Raubritterburg
(`RobberCastle.vault`) hängt der Fackelhalter (6, 3, −4) links vom Kamin des Palas, rechts eine gewöhnliche Fackel; die Tür (5, 1–2,
−5) aus Geheimsteinen führt ins Gewölbe x 5–6, z −8 – −6. Beide Truhen: `chests/site/secret_cache` (Bronze, Gold, Smaragde, Edelstein,
Erfahrung, Enderperlen, Karte, goldene Karotten, Redstone, zu 40 % ein verzaubertes Buch), ausgedünnt wie andere Truhen.

**Spieltests** (`gametest/SecretGameTests`): `secret_shelf` (nicht mit der Hand, mit Kerzenleuchter und Redstone, dann die Tafel an der
Seite), `secret_stones` (zusammen auf, Redstone an einem genügt, ein einzelner für sich, der nächste Zug schließt), `secret_steps`
(Stufe für Stufe heraus, jede steigt an, ein abgebauter Stein nimmt seine Stufe mit, der nächste Zug holt die übrigen zurück),
`secret_switches` (ohne Mechanismus nichts, ohne Wand fällt der Leuchter, Licht, Klang, kein Kolben) und `secret_alchemist` (Buch,
Bodenplatten, Stufen mit Platz für den Kopf, unten Boden); dazu prüft `site_robber_castle` Fackelhalter, Tür und Versteck. Vorführung:
`geheim`.

## Kerker und Lösegeld (3.2.4)

**Ergeben** (`entity/soldier/BanditEntity`): Jeder Bandit trägt `captive` (synchronisiert: `FREE`, `SURRENDERED`, `BOUND`, `JAILED`).
Bringt ihn der Treffer eines Spielers (nicht `BYPASSES_INVULNERABILITY`) auf höchstens `WOUNDED` = 30 % seines Lebens und will er sich
ergeben (`yields`: einmal ausgewürfelt und gespeichert, `SURRENDERS` = 50 %), überlebt er mit mindestens 2 Leben und ergibt sich
(`surrender`): Waffen fort, Ziel vergessen, er kniet mit dem Blick zum Sieger (`yieldYaw`; `CaptiveGoal` mit `MOVE` hält ihn still),
bleibt bestehen, gibt keine Erfahrung und ist für niemanden ein Gegner (`setTarget`, `canBeSeenAsEnemy`, `LandWatch.intruder`). Nach
`SURRENDER_TICKS` = 2400 ohne Fesseln verschwindet er im Rauch. Der Hauptmann (`BanditCaptain.yields`) ergibt sich nur, wenn in
16 Blöcken kein freier Bandit (Piraten zählen nicht) mehr kämpft, und nie als Anführer einer Questreihe; dabei ruft er
(`bounty.kingdomsatwar.shout.surrender.N`). Piraten (`PirateEntity.yields`) nie. Wer einen Gefangenen erschlägt, verliert 2 Ansehen;
im Kerker hinterlässt er nichts.

**Fesseln und Kette** (`registry/Jails`): Fesseln an einem, der sich ergeben hat (`mobInteract`) → `bind`: `BOUND`,
`setLeashedTo(player)`, Kettenklang; beim Hauptmann einer gesuchten Bande `Bounties.captured` (`Gang.CAPTURED`: Stempel „GEFANGEN“,
auf dem Kartentisch „Hauptmann gefangen“). An die Leine nur gefesselt (`canBeLeashed`); losgelassen bleibt keine Leine liegen
(`dropLeash` → `removeLeash`), ein Klick ohne Leine nimmt ihn wieder an die Kette. Die Leine hängt am Halseisen (`getLeashOffset`:
0,88 der Augenhöhe, knapp vor der Brust) und wird als Kette gezeichnet (`client/renderer/ChainLeash`, für jeden Banditen mit
gefesselten Händen statt des Stricks): zwei gekreuzte Bänder mit dem Bild der Eisenkette (u 0–3 und 3–6 von 16, wie beim Kettenblock)
entlang einer durchhängenden Parabel aus 24 Stücken, geteilt an jeder Bildkante, das Licht wie beim Strick. Modell
(`SoldierModel.hands`): ergeben kniend (`kneel`) mit erhobenen Armen, gefesselt die Hände auf dem Rücken.

**Das Pult** (`bounty/Jail`, `block/jail/JailLedgerBlock`, das Buch zum Spieler): Ein Rechtsklick (`use`) gibt ab, wen der Spieler
gefesselt an der Kette führt (`LEAD_RANGE` 16), jeden auf die nächste freie Pritsche (`PrisonBunkBlock`, ein `SeatBlock` mit 9 Pixel
Sitzhöhe) im Quader ±`RANGE` 12 / ±`HEIGHT` 4 ums Pult: `imprison` setzt `JAILED`, merkt Pult und Zeit, nimmt die Kette ab und setzt
ihn (`SeatEntity.sit`); wer aufgestanden ist (neu geladen), setzt sich alle 20 Ticks wieder (`reseat`). Fehlt eine Pritsche, sagt es
eine Meldung. Danach das Kerkerbuch (`network/JailLedgerPayload` → `client/bounty/JailLedgerScreen`: höchstens sechs Gefangene, drei je
Seite; solange die rechte Seite frei ist, steht dort die Kerkerordnung). Entscheiden (`JailActionPayload`, nur mit `canDecide`: das Pult
steht, `REACH` 8): **Lösegeld** (`acceptRansom`) erst nach `OFFER_DELAY` = 24000 Ticks – 7 Bronze, ein Hauptmann 24, ein gesuchter
Hauptmann das Anderthalbfache seines Kopfgelds (dann `Bounties.settle`: der Steckbrief erledigt, kein Ansehen); **Ausliefern**
(`handOver`) – 4 Bronze und 1 Ansehen, ein Hauptmann 15 und 2, ein gesuchter wie mit dem Siegelring (`Bounties.pay`: Kopfgeld samt
Beute, Ansehen, Fortschritte). Danach verlässt er den Kerker im Rauch (`leave`). Erster Gefangener: Fortschritt `kingdoms/jailer`
(„Hinter Schloss und Riegel“). Texturen: `tools/jail_textures.py` (Buchseiten, Einband, Fesseln, das Kerkerbuch im Fenster).

**Der Bau** (`economy/town/JailDesigns`, `BuildingType.JAIL`, ab dem Dorf, 135 Bronze, im Stadtfenster nach der Taverne): x −6–6,
z −4–4 und vorn eine breite Stufe (z −5), Wände aus dunklen Steinziegeln mit hellen Ecken, Satteldach aus dunklen Schieferschindeln
(First entlang x, y 10), Kamin (−4, 6–12, 3). Über Wachstube und Gang offen bis unter den First (Zugbalken bei z −2, die Laterne über
dem Gang an einer Kette vom First); über den Zellen eine Bretterdecke – sonst wäre der Dachboden ein Raum, den `WalkCheck` nicht
erreicht. Pult (−4, 1, −2), dahinter der Stuhl; drei Zellen (Mitten x −4, 0, 4) hinter Gittern bei z 1 mit eiserner Tür, die
Pritsche hinten links (cx − 1, 1, 3), rechts der Kessel unter einer Kette, hinten ein vergittertes Fensterchen.

**Spieltests** (`gametest/JailGameTests`): `jail_surrender` (ein leichter Hieb nichts, der schwere: kniend, ohne Waffe, kein Gegner;
wer kämpft, fällt; ohne Spieler keiner; der Hauptmann erst allein; Piraten nie), `jail_shackles` (nur an einem, der sich ergab; an der
Kette; losgelassen keine Leine; ein Klick nimmt ihn wieder; ein Gefangener erschlagen kostet Ansehen), `jail_ledger` (drei Gefesselte,
zwei Pritschen; das Buch; Lösegeld erst nach einem Tag; Ausliefern; der Dritte kommt nach), `jail_captain` (gefesselt „gefangen“,
Kopfgeld und anderthalbfaches Lösegeld, die Bande danach erledigt) und `jail_build` (vollständig, Pult, drei Pritschen, geschlossene
Türen, ein Gefesselter sitzt danach in einer Zelle); dazu `town_blueprints` und `audit_town_*`. Vorführung: `kerker`.

## Dungeons (3.2.5)

**Der Eingang** (`SiteKind.DUNGEON`, `worldgen/site/DungeonSite`, `TOP_LAYER_MODIFICATION`): `has_site/dungeon` (Ebenen, Wiesen,
Wälder, Taigas, Schnee, Wüste, Tafelland, Savannen, Sümpfe, Strände, Königsauen), `spread(36, 12, LINEAR, …)` fern von den Burgen;
`Kit.land` mit Halbmesser 6 und höchstens 3 Höhenunterschied, `Kit.pad` 8. Die Art folgt der Gegend (`theme`): Grundtemperatur unter
0,2 Eis, Strand und Sümpfe das Versunkene, ab 1,5 die Schmiede, sonst die Gruft. Eigene Koordinaten: der Fuß des Schlunds bei (0, 0, 0)
mit Blick nach Süden. Der Hügel (`hill`): eine runde Kuppe (x −15–15, z −22 – −1) mit weichem Auf und Ab, in beide Richtungen auf
höchstens einen Block je Schritt geglättet, über dem Tor so hoch wie der Sturz; oben die Oberfläche der Art (Gras, Schnee, Sand,
Schwarzstein), hier und da Gestein, darunter bis zum festen Grund aufgefüllt. Das Tor: zwei Pfeiler (fünf hoch), Sturz mit
überkragenden Stufen und Schlussstein, Schwelle, Rückwand; dazwischen 3 × 5 `DungeonGateBlock` (`AXIS`, `THEME`); Flügelmauern
(x ±4–7) steigen mit dem Hang ab; der Weg drei breit mit ausgefranstem Rand; davor je Art Grabsteine, Magmarinnen, Eisstacheln oder
Prismarinsäulen. `/kaw structure dungeon`.

**Die Welten** (`dungeon/DungeonTheme`, `DungeonDimensions`): vier leere Dimensionen `kingdomsatwar:dungeon_<art>` ohne Himmel und
Himmelslicht, mit Decke wie der Nether; Dunst (Gruft 0x15151C von 10 bis 80 Blöcken, Schmiede 0x2A0D06, Eis 0x8FB6D6, Versunkenes
0x0C2A30), Teilchen (Staub, Asche und Glut, Schneeflocken, Schwebeteilchen), Umgebungslicht 0,06–0,12, Musik und Stimmung der Art.
Jeder Dungeon hat eine Nummer und liegt in der Welt seiner Art bei x = Nummer × 1024 (`DungeonRealm.SPACING`); die Felder sind 14
Blöcke (`CELL`), die Ebenen 14 Blöcke übereinander (`FLOOR_PITCH`), die oberste bei y 150 (`TOP_Y`); wer unter `VOID_Y` fällt, landet in
der Ankunft. Was zu welchem Schlund gehört, steht im Anhang `dungeon_worlds` an der Oberwelt (`DungeonWorlds`): Nummer, Samen, Art,
Schlund, wie viele Ebenen stehen, Fluch oder Segen, gefallene Wächter (je Ebene ein Bit), erwachte und zersprungene Spiegelkammern, der
Verräter und für jeden Spieler, wohin er heimkehrt.

**Hindurch** (`DungeonGateBlock.entityInside` → `DungeonWorlds.enter`): Der Samen des Dungeons kommt aus Weltsamen, Lage des Schlunds
und Dimension; beim ersten Mal entsteht der Dungeon (`create`, Fluch gewürfelt – mit Gruppenflüchen, wenn mehrere auf dem Server
spielen) und seine oberste Ebene. Der Spieler steht in der Ankunft, sieht den Namen (`DungeonNames`, je Art acht, aus dem Samen) und
darunter „Etwas liegt über diesem Ort …“; der Fluch wirkt (`DungeonBane.enter`). Nach jedem Durchgang 40 Ticks Ruhe (`cooling`),
damit niemand gleich wieder hindurchfällt. Heim (`leave`, `Dungeons.DUNGEON_EXIT` – das helle Tor in Ankunft und Schatzkammer): vor den
Schlund, durch den er kam (sonst Bett oder Weltspawn), die Beute gehört ihm (`DungeonLoot.claim`); „Kein Zurück“ und „Nur gemeinsam“
weisen am Tor ab (`refuse`: Nachricht und ein Stoß zurück).

**Der Grundriss** (`DungeonPlan.of(seed)`, gemerkt): `grid` 8–10, `floors` 3–5 und der Charakter – `branch` 0,45–0,85 (wie oft das Netz
am jüngsten Zweig weiterwächst), `loops` 0,04–0,18 (zweite Durchgänge), `fill` 0,56–0,68 (Anteil belegter Felder), `halls` 1–4 je Ebene,
Gewichte für Kammer, Wachraum, Fallenraum und Gang. Je Ebene (`floor`) wächst vom Eingang (oben die Ankunft am Nordrand, darunter der
Fuß der Treppe) ein Netz; die Halle des Wächters (zwei Felder, unten des Endgegners 2 × 2) liegt möglichst weit vom Eingang, das Feld
dahinter (Treppe oder Schatzkammer) auf der abgewandten Seite hinter einem Gitter (`Link.GATE`), der Zugang vom tiefsten angrenzenden
Feld (`Link.BOSS`). Sackgassen werden Schatzkammern, Schreine oder Fallen; Paare von Kammern und Wachräumen Hallen (`OPEN`), manches
Paar von Fallenräumen eine große Falle; auf sieben von zehn Ebenen eine Spiegelkammer abseits des Eingangs; höchstens zwei verborgene
Kammern je Ebene (`Link.SECRET`) in freien Feldern neben Kammern, Hallen oder Wachräumen; die Spielarten der Einrichtung reihum.

**Der Bau** (`DungeonBuilder.buildFloor`): Ebene für Ebene – die oberste beim ersten Hineingehen, jede weitere, wenn der Wächter
darüber fällt (`guardianFallen`), im Spiel ohne merkliches Stocken. Erst jeder Raum als Kasten aus dem Stein des Dungeons
(`DungeonStyle`: je Art drei Bauweisen, Mauern aus mehreren Sorten desselben Steins nach festem Zufall aus der Lage, Boden mit
Einfassung, Gesims, Wandpfeiler, Höhe je Raumart), dann die Durchgänge (Bögen, die Tore der Hallen, die Gitter `gateBars`, Geheimtüren
aus Geheimsteinen mit einem Kerzenleuchter daneben, wo keiner passt ein Drehregal), die Wendeltreppe von der Ebene darüber und zuletzt
die Einrichtung (`DungeonFurnisher`: je Art vier Kammern, drei Wachräume, drei Hallen, Schatzkammer mit verschlossener Schatztruhe,
Schrein, verborgene Kammer, Spiegelkammer, Wächterhalle mit Podest vor dem Gitter, Endgegnerhalle mit Säulenring, Schatzkammer mit drei
Truhen und dem Tor zurück; Möbel in den Ecken der Felder, das Kreuz durch die Mitte bleibt frei). Gegner (`mobType`, Zeichen
`MOB_TAG`) je Art; Wächter (`guardianType`, je Ebene ein anderer aus vier, der Samen mischt; +10 % Leben und +5 % Schaden je Ebene),
Endgegner (`bossType`: Gruftkönig, Runenwächter, Trollvater, Geisterkapitän; +60 % Leben, +25 % Schaden), alle mit `BOSS_TAG` und
`FLOOR_TAG<Ebene>`. Stirbt ein Wächter (`onDeath`) oder verschwindet er anders, hebt sich sein Gitter (Klang, Bruchteilchen), die
nächste Ebene entsteht, und alle im Dungeon lesen „Der Weg hinab zur Ebene N ist frei“; der Endgegner öffnet die Schatzkammer.

**Spiegelkammern** (`DungeonWorlds.awaken`, `shatter`): Wer eintritt, dem treten Spiegelbilder (`MirrorImageEntity`, die Regeln der
Spiegelwelt: nur derselbe Gegenstand verwundet) aus den Spiegeln an den Mauern; steht keines mehr, zerspringt der große Spiegel (drei
Schritte vor einer Mauer, Spiegelglas), dahinter in einer Nische die Truhe (`dungeon_secret`).

**Fallen** (`DungeonTraps`, `block/dungeon`: `DungeonSpikesBlock` mit `EXTENDED`, `DungeonDartTrapBlock` und `DungeonVentBlock` je Art,
dazu die Bröckelplatten): Wo sie liegen, folgt allein aus dem Grundriss (`layout`, je Raum gemerkt); der Takt läuft, solange ein Spieler
in der Nähe ist (auch für Zuschauer), jeder Raum je Tick nur einmal. Stachelfeld: schräg wandernde Streifen; Pfeilgalerie: alle 40
Ticks reihum aus den Fratzen (`DART_PERIOD`), die Druckplatte in der Mitte löst eine Salve aus; Düsenfeld: zwei Gruppen im Wechsel alle
80 Ticks (`VENT_PERIOD`), vorher Rauch; Abgrund: Platten brechen 12 Ticks nach dem Betreten weg (`CRUMBLE_DELAY`) und kommen nach 160
wieder (`CRUMBLE_BACK`) – unter einem Wesen nie; im Gang ein Stachelfeld an der Kreuzung. Die Wächterrüstung und Fallengespür fragen
`SpoilsEvents.trapFactor`; Fallenfinder-Amulett und Seelenglöckchen lassen die Fallen ringsum aufleuchten (Farben je Falle, nur für den
Träger).

**Fluch und Segen** (`DungeonBane`: 41 Flüche, 17 Segen, 14 Flüche und 5 Segen für Gruppen): `roll(seed, group)` mischt den Samen
(zweimal xor-shift-multiply) und nimmt mit drei Vierteln einen Fluch. `enter`, `leave` und `tick` je Spieler (Attribute mit dem
Modifikator `DungeonBane.MODIFIER`, Wirkungen; wer draußen ins Spiel kommt, verliert den grauen Schleier, `onLogin`), dazu `DungeonBaneEvents` (Schaden, Heilung,
Hunger, Essen, Tränke, Gegner beim Erscheinen, Verzauberungen über `GetEnchantmentLevelEvent`, Truhenmonster und Schatztruhen),
`DungeonShifts` (Bröckelnder Boden, Steinschlag mit `FallingBlockEntity`, Versiegelte Hallen – Gitter in den Bögen, bis kein Gegner im
Raum steht –, Wandernde Mauern – Mauern in Durchgängen, nur wo alles erreichbar bleibt; alles liest sich aus der Welt und übersteht einen
Neustart), `DungeonHaunts` (Trugbilder, der Verfolger – unverwundbar, nach einer halben Minute auf der Spur –, Doppelgänger in den
Hallen, der Kobold mit den langen Fingern, das Irrlicht zum Endgegner), `DungeonMap` (Kartograph: eine Karte je Ebene, Räume nach Art
gefärbt, die Wächterhalle mit rotem Kreuz, verborgene Kammern nicht; bleibt beim Hinausgehen zurück) und `DungeonGroupBanes` (nur mit
mindestens zwei Spielern im Dungeon, `party`). Im Spiel des Spielers (`ModAttachments.DUNGEON_BANE`, `client/dungeon/DungeonClient`):
Fremde Gesichter (keine Namensschilder), Dichter Nebel (Sichtweite 9, mit Talisman 18), Flackernde Lichter (schwarzer Nebel im Takt
`blackout`, aus der Spielzeit, für alle gleich, mit Zischen), der Graue Schleier als Bildeffekt (`post_effect/grey_veil`, mit Talisman
`grey_veil_half`). Der Talisman der Wahrheit nennt den Fluch im Tooltip und halbiert Flüche (`SpoilsEvents.weaken`).

**Sterben** (`DungeonLoot`): Beute aus den Truhen trägt `Dungeons.DUNGEON_LOOT` (Tooltip in Dunkelrot); beim Tod im Dungeon (`settle`)
ist sie fort, vom Mitgebrachten die Hälfte (Stapel halbiert, Einzelstücke je zur Hälfte ausgelost; „Gnade“: nichts davon; Grabesruhe:
bleibt), der Rest kommt nach dem Wiedererscheinen vor dem Schlund ins Gepäck; im Dungeon fällt nichts zu Boden. Bauverbot wie in der
Sphäre (`MageArena.forbidden`), keine Elytren (`stopFallFlying`), keine Enderperlen und Chorusfrüchte (`onPearl`, `onChorus`).

**Beute** (`registry/DungeonSpoils`, `dungeon/spoils`, Texturen `tools/dungeon_spoils_textures.py`, Relief `tools/relief_models.py`):
Truhen `chests/site/dungeon_room` (karg), `dungeon_treasure`, `dungeon_secret`, `dungeon_vault` (vom Ausdünnen ausgenommen,
`LeanLootModifier.EARNED`) und `dungeon_locked` (nur mit dem Gewölbeschlüssel, `LockedChestBlock`); Waffen (Gruftklinge,
`FrostSpearItem` als `ThrowingWeaponItem`, `TideAnchorItem` mit Kette), Wächterrüstung (`WARDEN_ARMOR`), Zubehör
(`Accessory.TRAP_FINDER_AMULET`, `MIRROR_RING`, `TRUTH_TALISMAN`; `dungeon()`), Schriftrolle (`READ_TICKS` 40), Gewölbeschlüssel,
Seelenglöckchen (`RADIUS` 16, `GLOW_TICKS` 200, `COOLDOWN` 600), Trophäen (`DungeonTrophyBlock` mit `DungeonTrophyBlockEntity`; den
Gegner im Kleinen zeichnet `client/dungeon/DungeonTrophyRenderer` als Wesen ohne Welt), Schätze (`TreasureBlock`; der Händler kauft sie
für 45, 70 und 110 Bronze) und die Bücher der Tiefe (`DungeonEnchantments`, Tag `loot/dungeon`, nie am Zaubertisch und beim Händler).
Wächter und Endgegner lassen einen Gewölbeschlüssel fallen, die Endgegner der untersten Ebene ihre Trophäe (`SpoilsEvents.onDrops`,
nur nach einem Spieler). Fortschritte: `adventure/dungeon` („Hinab ins Dunkel“), `adventure/dungeon_loot` („Mit heiler Haut“) und
`adventure/dungeon_boss` („Herr des Dungeons“).

**Spieltests** (`gametest/DungeonGameTests`; der Testserver lädt nur die Grunddimensionen – `DungeonWorlds.standIn` lässt die Dungeons
dann hoch über der Oberwelt entstehen, jeder Test mit eigener Nummer ab 300): `dungeon_plan` (60 Samen: drei bis fünf Ebenen, je
eine Wächterhalle mit Gitter, die Treppe mit ihrem Fuß darunter, unten Endgegner und Schatzkammer, jeder Raum erreichbar, derselbe
Samen derselbe Dungeon; drei von vier ein Fluch, die für Gruppen nur, wenn mehrere spielen), `dungeon_death` (Beute fort, ein Stapel
des Mitgebrachten halbiert, Grabesruhe bleibt, das Gepäck danach leer; unter der Gnade bleibt alles), `dungeon_spoils_only_here`
(keine Rezepte, Bücher der Tiefe nie am Zaubertisch oder beim Händler), `dungeon_journey` (hinein, Segen, Fortschritt, der Wächter
fällt, das Gitter hebt sich, heim mit der Beute), `dungeon_bane_walls` (versiegelte Hallen und wandernde Mauern – alles bleibt
erreichbar), `dungeon_bane_ground` (bröckelnder Boden, Steinschlag), `dungeon_bane_chests` (Truhenmonster, Schatztruhen),
`dungeon_bane_build` (falsche Türen, Heilquellen, Trugbilder), `dungeon_bane_haunts` (Irrlicht, Kartograph, tote Magie,
Doppelgänger), `dungeon_bane_pursuer` (der Verfolger) und
`site_dungeon` (alle vier Eingänge: der Schlund der richtigen Art, Pfeiler und Sturz, Platz davor, der Hügel höher als das Tor, nichts
schwebt). Vorführungen: `dungeon` (Räume, Fallen, Wächter aller vier Arten), `dungeon_tor` (die Eingänge), `dungeon_beute` und
`dungeon_flueche`.

## Dungeon-Räume (3.2.6)

**Gigantisch** (`DungeonRealm`): Raster bis `DungeonPlan.MAX_GRID` 20 Felder, bis `MAX_FLOORS` 7 Ebenen, die Ebenen 24 Blöcke
übereinander (`FLOOR_PITCH`), die oberste bei y 224 (`TOP_Y`), `VOID_Y` darunter; kleinere Raster füllen den Platz von der
Nordwestecke aus. Räume sind bis 17 Blöcke hoch (`Room.height`, aus der Form).

**Bauformen** (`DungeonShape`, im Samen gewählt, mit eigener Größe und Tiefe): `NET` (das wachsende Netz; ab 16 Feldern auch Hallen
aus 2 × 2), `LABYRINTH` (Zweige fast immer am jüngsten Ende, kaum Rundwege, siebzig von hundert Räumen Gänge), `RING` (vorgegebene Halle
`COURT` in der Mitte, Ring außen herum, `growRing`), `TOWER` (7–9 Felder, 5–7 Ebenen, `ATRIUM` in der Mitte), `CAVES` (eine wolkige
Fläche aus Zellautomat-Runden, darin das Netz, viele Rundwege, große Grotten), `PALACE` (Achse vom Eingang zur Wächterhalle,
`palaceLair`; die Westhälfte wächst, die Osthälfte entsteht gespiegelt – erst die Felder, dann die Durchgänge; was die Spiegelung
abschneidet, hängt Runde um Runde wieder an, sonst fällt es weg; Achsenhallen `axisHalls`), `CITADEL` (Ringe aus Mauern um den
Bergfried `KEEP`, Bereiche `Frame.region` – Rundwege nur innerhalb, wenige Tore), `ISLANDS` (jedes zweite Feld eine Insel, dazwischen
Brücken, keine Gänge und keine verborgenen Kammern). Gemeinsam: `Frame` (gesperrte Felder, vorgefertigte Hallen), Halle des Wächters
und Feld dahinter, Rundwege, `connectLair`, Raumarten, Spiegelkammer, Hallen (`mergeHalls`), Geheimkammern, `variants`.

**Raumformen** (`DungeonForms.Form`, gebaut von `DungeonFormBuilder.shell` und `after`): Höhe, `center` (die Form nimmt die Mitte
für sich) und `upper` (obere Etage). Kammern (`CHAMBERS`): `BOX`, `LOW`, `TALL`, `CROSS_VAULT`, `BARREL_VAULT`, `BEAMS`, `COLUMNS`,
`ARCADE`, `GALLERY`, `MEZZANINE`, `TOWER`, `SUNKEN`, `DAIS`, `COLLAPSED`; Hallen (`HALLS`): `HALL_PILLARS`, `HALL_GALLERIES`,
`HALL_NAVE`, `HALL_CRYPT`; vorgegeben: `COURT`, `ATRIUM`, `KEEP`; Höhlen: `CAVE`, `CAVERN`, `TUNNEL`; Gänge (`CORRIDORS`):
`CORRIDOR`, `CORRIDOR_WIDE`, `CORRIDOR_STEPS`, `CORRIDOR_RUBBLE`, `CORRIDOR_CHASM`; zwischen Inseln `BRIDGE` (erst alle Stege, dann
die Brüstung, nur wo kein Steg ist). Welche Formen eine Raumart haben kann: `forms(kind, shape, cells)`. Die Abmachung mit der
Einrichtung: Ecken (2–4, 10–12) für Möbel, das Kreuz durch die Mitte (6–8) bis vier hoch frei, Formen an Wänden, unter der Decke oder ab
vier über dem Boden. Obere Etagen haben eine Leiter an der stillen Wand (fünf Schritte aus der Ecke, davor frei) und eine Truhe
(`upperChest`); Senken und Stufengänge Stufen statt Kanten.

**Varianten** (`DungeonForms.variants`, `variant(room, theme)`): Art / Form / Einrichtung / Dungeonart (nur Kammern; Fallenräume mit
ihren vier Fallen, die vorgegebenen Hallen und Grotten mit ihrer festen Einrichtung) – 672.

**Bau im Hintergrund** (`DungeonWorlds.Progress`: Fassung `layout`, gebaute und erwachte Räume als Bitfelder, gesperrte Fallgitter):
`DungeonBuilder` baut Raum für Raum in Breitensuche vom Eingang (`order`), jeder Raum mit eigenem Bauhelfer (Raum ± 7 Blöcke), ein
später gebauter Nachbar schneidet seine Durchgänge wieder frei. Beim Betreten `buildStart` (die ersten `START_ROOMS` = 8 gleich), dann
`schedule` → `onBuildTick`: 12 ms je Tick (`BUDGET`), die Dungeons reihum, je Dungeon die Ebenen der Reihe nach; wessen Chunks noch
nicht geladen sind, dessen Chunks werden angefordert (`TicketType.PORTAL`) und es geht mit dem nächsten Raum weiter (`LOOKAHEAD` 12).
Gegner (`DungeonFurnisher.populate`) erst, wenn ein Spieler auf der Ebene höchstens zwei Felder entfernt ist (`awakenAround`); die
Wächter stehen von Anfang an. Fällt das Fallgitter eines Wächters, entsteht die Ebene darunter schon im Hintergrund; fällt er, steht
ihr Anfang sofort.

**Eingesperrt** (`lockTick`, `lock`, `unlock`): Steht ein Spieler (Überleben, lebendig) in der Halle des Wächters, der noch lebt,
fallen Gitter in das große Tor (`DungeonBuilder.bossDoorBars`) – nicht, solange jemand darin steht. Lebt niemand mehr darin, heben sie
sich, und der Wächter bekommt sein ganzes Leben zurück; nach dem Sieg (`guardianFallen`) heben sie sich mit dem Gitter zur Treppe.

**Keine Flügel** (`wings`): im Dungeon ein Modifikator `kingdomsatwar:dungeon_no_wings` (−1, `ADD_MULTIPLIED_TOTAL`) auf
`NeoForgeMod.GLIDING_FLIGHT` – Elytren und Schwingen öffnen sich nicht; draußen fort.

**Inseln im Abgrund** (`abyss`): Wer zwischen den Inseln fällt (unter die Ebene, nicht in einen Raum darunter), landet am Eingang der
Ebene (oben in der Ankunft), mit 3 Herzen Schaden. **Alte Dungeons** (`outdated`, `renew`): Ein Dungeon ohne Fortschritt (aus 3.2.5)
entsteht beim nächsten Betreten neu (neue Nummer, gemischter Samen); wer in einem alten oder verschwundenen steht, wird hinausgebracht
(`evict`). **Karte** (`DungeonMap`): über 256 Blöcken Maßstab 2 (vier Blöcke je Punkt, `coarse`: Durchgänge vor Mauern vor Boden).

Tests (`DungeonRoomGameTests`): `dungeon_room_variants` (über 400 Varianten möglich, und in 160 Dungeons kommen alle vor),
`dungeon_shapes_walk` (je Bauform ein Dungeon, mit `WalkCheck` abgegangen: jeder Raum vor dem Wächter, jede Truhe oben; der Abgrund),
`dungeon_lock_in` (Fallgitter fällt, hebt sich – Wächter heil –, fällt wieder und hebt sich nach dem Sieg; keine Flügel drinnen, wohl
draußen) und `dungeon_background_build` (Ankunft sofort, Rest im Hintergrund, Gegner erst in der Nähe); `dungeon_plan` prüft jetzt
Bauform, Größe, Höhen und Formen. Vorführung: `dungeon_raeume` (je Bauform der Grundriss als Karte, die neuen Räume, das Fallgitter).

## Dungeon-Beute (3.2.7)

**Etage für Etage** (`datagen/DungeonChestLoot`): Die fünf Tabellen der Dungeontruhen (`dungeon_room`, `_treasure`, `_secret`,
`_locked`, `_vault`) haben ihre Grundpools wie bisher und dazu je Ebene k (1–6) Pools, die nur ab dieser Ebene gezogen werden
(`perFloor`) – an der Truhe auf Ebene f also f solcher Pools: Münzen, ein Hort (`hoard(k)`: Gold, Smaragde, Erfahrung, Edelsteine,
Amethyst; bis k 2 Eisen, Redstone, Lapis; ab k 2 Diamanten, ab 3 goldene Äpfel, ab 4 Goldblöcke, ab 5 Netheritschrott), verzauberte
Ausrüstung (`gear(k)`: bis k 2 Eisen, k 3–4 gemischt, ab 5 Diamant; Stufen 5 + 4k bis 12 + 5k, höchstens 39), Bücher (`book(k)`),
Bücher der Tiefe (`depthBook`, Tag `loot/dungeon_common` – alle außer der Grabesruhe), Kristalle, die großen Stücke (`majorSpoils`:
Wächterrüstung, Seelenglöckchen, Fallenfinder-Amulett). Die Bedingung dafür ist eigen: `kingdomsatwar:dungeon_depth`
(`loot/DungeonDepthCondition`, `min_floor`, `theme`) – die Ebene aus der Höhe der Truhe (`DungeonRealm.floorOf`), die Art aus der Welt
(auf dem Testserver aus dem Dungeon an dieser Stelle). Die Kargheit (`LeanLootModifier`) ist in den Dungeons je Ebene um
`DEPTH_MILDNESS` (ein Zehntel) milder.

**Die Beute der Dungeonarten** (`DungeonSpoils.themed`): je Art ein Pool (Waffen Gewicht 3, Kleinod 2) mit der Bedingung
`dungeon_depth{theme}` – Gruft: Gruftklinge, Grabsichel, Ring der Totenwache; Schmiede: Glutkernhammer, Essenherz; Eis: Frostspeer,
Raureifbogen, Frostherz; Versunkenes: Gezeitenanker, Gezeitendolch, Tiefenperle. In den Kammern ab Ebene 3 selten, in Schatzkammern,
verborgenen Kammern und verschlossenen Truhen je Ebene etwas öfter, hinter dem Endgegner am häufigsten. Die Stücke:
`GraveSickleItem` (Komponente `kingdomsatwar:harvested_souls` 0–5; `SpoilsEvents.onKill` fängt die Seele, `release`: 3 Schaden je
Seele an jedem `Enemy` im Umkreis 6, je Seele ein halbes Herz Heilung, 2 s Ruhe), `EmberHammerItem` (Brand 4 s; `CriticalHitEvent` →
`slam`, im selben Tick `wave`: 5 Schaden, Brand, Rückstoß im Umkreis 3,5), `RimeBowItem` (Pfeile mit dem Zeichen
`kingdomsatwar.rime_arrow`; der Treffer ruft `FrostSpearItem.chill`), `TideDaggerItem` (von hinten ×1,75 – Blick des Ziels und
Richtung zum Angreifer –, im Wasser oder Regen +3); Zubehör `DEATHWATCH_RING` (Untote ×⅔), `FORGE_HEART`, `FROST_HEART` (beide
`SpoilsEvents.retaliate`; das Frostherz setzt alle zehn Ticks das Erfrieren zurück), `ABYSS_PEARL` (im Wasser Meereskraft).
`DepthCompassItem`: alle zehn Ticks der `lodestone_tracker` – solange der Wächter der Ebene lebt, das große Tor (`bossDoor`), danach
die Treppe, zuunterst die Schatzkammer; außerhalb kein Ziel (die Nadel dreht sich).

**Sehr selten** (seit 3.2.7): Grabesruhe (`graveRest`, nur über `HolderSet.direct`), Ring der Spiegelbilder und Talisman der Wahrheit
liegen in eigenen Pools – nie auf den Ebenen 0 und 1, die Grabesruhe ab Ebene 2 (verschlossene Truhen), 3 (verborgene Kammern) und 4
(Schatzkammern), der Talisman erst ab Ebene 4 (in den Kammern gar nicht).

**Beute bleibt Beute** (seit 3.2.7, `DungeonLoot`): `claim` (lebend hinaus) schließt erst ein offenes Fenster (ein Rucksack schreibt
zurück, Werkbank und Maus leeren sich ins Gepäck) und nimmt dann das Zeichen von allem im Inventar, an der Maus, im Feld des Inventars
und am Leib (`WornAccessories`) – mit `unmark` auch aus dem Inhalt (`container` und `bundle_contents`, verschachtelt bis vier Ebenen).
`settle` (Tod) wirft mit `purge` die Beute aus den Behältern (was Grabesruhe trägt, bleibt), nimmt gezeichnete Ringe und Ketten vom
Leib und leert auch den Rucksack auf dem Rücken von Beute (das Übrige fällt wie sonst). Wer auf anderem Weg aus einer Dungeonwelt
kommt (`PlayerChangedDimensionEvent`), dem gehört die Beute ebenso. Neue Münzen aus gezeichneten (`CoinItem.loot`) sind gezeichnet;
was im Feld des Inventars oder an der Werkbank aus Beute entsteht, auch (`mixin/CraftingMenuMixin` an `slotChangedCraftingGrid`,
`DungeonLoot.crafted` – schon bevor man es nimmt, also auch Stapel für Stapel mit Umschalt-Klick).

**Nur Spieler** (seit 3.2.7, `DungeonFollowers`): Wer reitet, kommt nicht durch den Schlund (`DungeonGateBlock`, „Steig ab“).
`leaveShoulders` lässt die Papageien vor dem Schlund von der Schulter (`mixin/ServerPlayerShoulderAccess`). Einmal in der Sekunde sieht
`sweep` in den Dungeonwelten nach, wer einem Spieler gehört (`OwnableEntity` mit Herrn: Begleiter, Ritter und Soldaten, Haustiere,
gezähmte Reittiere, Drachen; die Waffenhilfe eines Reichs) und in den Gängen eines Dungeons steht: Er wartet vor dem Schlund, wo sein
Herr herkam (sonst vor dem Schlund selbst), der Herr bekommt eine Nachricht.

Tests (`DungeonLootGameTests`): `dungeon_loot_floors` (der mittlere Wert jeder Truhenart steigt von Ebene 0 über 2 und 4 bis 6; unten
verzauberter Diamant und Netheritschrott, oben nie), `dungeon_loot_rare` (oben nie, unten selten; der gewöhnliche Topf ohne
Grabesruhe), `dungeon_loot_themes` (jede Art findet all ihre Stücke und nie die einer anderen; kein Rezept),
`dungeon_spoils_themed` (was die neuen Stücke tun, der Kompass), `dungeon_loot_carried` (Rucksack, Bündel, Kiste im Rucksack auf dem
Rücken, Ring: hinaus ohne Zeichen, Tod ohne Beute, mit allem Mitgebrachten), `dungeon_loot_exchange` (Münzen wechseln, Goldblöcke im
Feld des Inventars mit Umschalt-Klick – aus Beute wird Beute, aus Eigenem Eigenes) und `dungeon_only_players` (im Boot kein
Durchkommen, zu Fuß hinein, der Papagei bleibt draußen, ein gezähmter Schneeleopard im Dungeon wartet bald vor dem Schlund).
Vorführung: `halten` mit den neuen Waffen, `dungeon_beute` (die Waffenkammer der vier Dungeonarten).

## Manuel der Dungeon Master (3.2.8)

**Mehrere Flüche je Dungeon** (`DungeonBane`, `DungeonWorlds.Dungeon`): Zum Fluch (`bane`) kommt die Stufe `Mastery(level, extra,
manuel)` – `extra` sind die Ids der Flüche und Segen, die Manuel dazuwürfelt; `banes()` ist die ganze Liste, `has(bane)` fragt danach
(Bauen, Fallen, Gegner, Truhen, Gruppen, Client: alles läuft jetzt über `has`). `DungeonBane.rollExtra` würfelt mit gut gemischtem
Samen (`RandomSupport.mixStafford13`) wie gewöhnlich drei von vier einen Fluch – nie doppelt, nie einer, der einem geltenden
widerspricht (`clashes`: Ewige Nacht mit Katzenaugen, Lichtträger und Flackernden Lichtern; Gläserne Knochen mit Federfall; Dünne
Haut mit Eisenhaut …), Flüche für Gruppen nur, wenn mehrere spielen. Was ein Spieler gerade trägt, merkt sich sein Anhang als Liste von Ids.

**Die Stufen** (`DungeonMastery`, höchstens `MAX` 3): `extraBanes` 0/1/2/2; ab Stufe 2 `toughen` – jeder Gegner, den
`DungeonFurnisher.create` weckt, bekommt den Modifikator `dungeon_mastery` (+50 %, `ADD_MULTIPLIED_TOTAL`) und volles Leben;
Heldenerfahrung ×1/1,25/1,5/2 (`HeroLevel.award` → `scaleExperience`, nach der Stelle des Spielers); Beute (`LeanLootModifier.mastery`)
je Stufe 40 % weitere Würfe derselben Dungeontabelle (die `needed`-Pools nicht), und die Kargheit je Stufe um `MILDNESS` (0,08) milder.

**Am Schlund** (`entity/dungeon/DungeonMasterEntity`, Modus `GATE`): `DungeonSite.manuel` stellt ihn beim Bauen des Eingangs davor,
`DungeonGateBlock.randomTick` → `DungeonMasterTable.ensure` vor ältere und selbst gesetzte Schlunde (der unterste Block, kein Dungeon
dahinter, nicht schon Stufe 3, die Wesen der Chunks im Umkreis von 16 geladen – `areEntitiesLoaded` – und dort kein Manuel). Er steht
`spotBefore` (drei vor dem Tor auf der offenen Seite, zwei zur Seite), ist unverwundbar, bleibt im Umkreis von acht Blöcken und geht,
sobald ein Dungeon dahinter steht, Stufe 3 gewählt ist oder der Schlund fehlt; hütet ein zweiter denselben Schlund, geht leise der mit
der größeren UUID (Test `dungeon_master_single`). Rechtsklick: `OpenDungeonMasterPayload` → `DungeonMasterScreen` („Manuels Spieltisch“, `textures/gui/dungeon_master.png`
aus `tools/dungeon_master_textures.py`); Klick auf eine Karte (Tasten 0–3, Stufe 3 zweimal) → `DungeonMasterChoicePayload` →
`DungeonMasterTable.choose` (Modus, Abstand ≤ 10, Stufe 0–3; steht der Dungeon schon: „Zu spät“). Die Wahl liegt in
`DungeonWorlds.choices` (`Choice(level, gate, stage)`, gilt im Umkreis von sechs Blöcken des Tors) und wird beim `create` verbraucht.
Beim Hineingehen steht die Stufe unter dem Namen (`title.kingdomsatwar.dungeon.mastery.N`).

**Am Ende** (`DungeonMastery.endgame`, von `guardianFallen`, wenn der letzte Wächter fällt): Auf Stufe 3 und solange `manuel` 0 ist,
steht er in der Mitte der Halle des Endgegners (`hall`), Modus `WAITING`, Stand `WAITING`. Rechtsklick → `challenge`: Modus `BOSS`
(verwundbar, Bossleiste `boss.kingdomsatwar.dungeon_master`), Stand `FIGHTING`; ohne Gegner nach `GIVE_UP` (30 s) heilt er sich und
wartet wieder in der Halle. Tod → Stand `BEATEN`, Fortschritt `adventure/dungeon_master` für alle im Umkreis von 40, Beute
(`entities/dungeon_master`): Manuels Würfel immer, 3–6 Goldmünzen, 1–3 Edelsteine, `hearts(1)`.

**Der Kampf**: 2.600 Leben (`BossHealth`, `PartyBoss`), Rüstung 20 und Härte 8, Rückstoß 95 %, Nahkampf 14; Phasen bei 60 % (Lachen;
dazu Schirm und Fluch) und 25 % (Natürliche Zwanzig: zwölf Sekunden Raserei – Schaden ×1,25, Würfel mindestens 10, halbe Pausen).
Künste (`choose` nach Abstand und Phase, nie zweimal dieselbe): `DIE` (`MasterDieEntity`: im Bogen, springt zweimal auf oder bleibt an
einem Spieler hängen, zeigt 1–20 als Namen; nach 16 Ticks platzt er im Umkreis 1,8 + 0,12·Zahl mit 3 + 0,55·Zahl Schaden – gemessen bis
zum nächsten Punkt des Getroffenen –, 20: kritisch, Umkreis 5, 18 Schaden, Feuer; 1: Patzer, Manuel drei Sekunden ×1,5 verwundbar),
`TRAPS` (drei bzw. vier Linien durch das Ziel, 1,5 s rote Warnung, dann Stacheln, 11), `ENCOUNTER` (zwei bzw. drei Gegner der
Dungeonart, `DungeonFurnisher.monster`, höchstens sechs mit `kaw_manuel_summon`), `CURSE` (zehn Sekunden: Langsamkeit II, Schwäche II,
Dunkelheit, Hunger III, Abbaulähmung II oder Übelkeit), `SLAM` (Warnscheibe, dann ein Bebenring bis 7,5 – nur wer am Boden steht,
12), `MOVE` (hinter das Ziel), `SCREEN` (sechs Sekunden: von vorn prallen Geschosse ab, Hiebe zu 30 %; alle 32 Ticks ein Würfel),
`NAT20`, `MELEE`, `LAUGH`. Getroffen wird, wer `hittable` ist: Spieler (nicht Kreativ oder Zuschauer) und Lebewesen, die keine Mobs sind.

**Aussehen** (`tools/entitygen/models/dungeon_master.py`, `master_die.py`): Knochen `body`, `chest`, `head` mit `hat`/`hat_mid`/
`hat_tip`, `collar`, `cape`, `robe`, Arme mit `book` links, `die` (schwebt, zwei verdrehte Quader), `screen` mit `screen_left`/
`screen_right` (nur im Kampf: klappt aus dem Boden hoch). `DungeonMasterModel` gibt jeder Kunst ihre Haltung, `DungeonMasterRenderer`
das Leuchten (unter der Natürlichen Zwanzig golden) und den Namen außerhalb des Kampfs; `MasterDieRenderer` dreht über den
Pose-Stapel. Bossleiste: Stil `dungeon_master` (`tools/bossbar_textures.py`, `deco_dungeon_master`).

**Manuels Würfel** (`dungeon/spoils/MasterDieItem`): 1 – Langsamkeit und Schwäche (10 s); 2–9 – Tempo, Eile oder Sprungkraft (60 s),
Nachtsicht (120 s); 10–19 – Stärke, Widerstand, Absorption (45 s), Tempo II (45 s), Regeneration (15 s); 20 – Stärke II und Widerstand
(30 s), Regeneration II (10 s). Abklingzeit fünf Minuten.

Tests (`DungeonMasterGameTests`): `dungeon_master_banes` (Extras ohne Doppelte, Widersprüche und Gruppenflüche allein; drei von vier
ein Fluch; Ids hin und zurück), `dungeon_master_choice` (einer vor dem Schlund, unverwundbar; falsche Stufe abgelehnt; Stufe 2 gemerkt
und beim Entstehen verbraucht; er geht und kommt nicht wieder), `dungeon_master_max_stage` (Stufe 3: fort, nicht wieder; der Dungeon
mit zwei Extras), `dungeon_master_stages` (Leben, Erfahrung, Extras je Stufe), `dungeon_master_endgame` (er wartet in der Halle, einmal;
angesprochen der Kampf; nach dem Lachen verwundbar; besiegt: Würfel, Fortschritt, nicht wieder) und `dungeon_master_die` (der Würfel
fliegt, zeigt eine Zahl, platzt und trifft; der Gegenstand). Vorführung: `manuel`, `halten` (Manuels Würfel).

## Dungeonhändler und Dungeonkarten (3.2.9)

**Der Händler** (`entity/villager/DungeonTrader`, `PathfinderMob` mit `CoinTrader`): Gesicht (`DATA_VARIANT`, drei; das letzte eine
Frau), Name mit Titel (`entity.kingdomsatwar.dungeon_trader.titled[_female]`, violett), Platz `home` (Umkreis 1; weiter als vier Blöcke
fort: alle zwei Sekunden zurück), Seelenlaterne in der Hand (fällt nicht), unverwundbar außer gegen `BYPASSES_INVULNERABILITY`, nicht
schiebbar, verschwindet nie. Handel wie beim fahrenden Händler: `Trading.open`, Handelsgrenze und Pause in Echtzeit, Rabatt nur durch
Ansehen (`Trading.discount` gibt Reichsrabatt und Kriegsaufschlag nur `VillagerEntity`); Vampire weist er ab. Angebote
(`DungeonTrader.offers`, Bronze; seit 3.3.3 das Doppelte): Karte `DungeonMaps.OFFER` 324, Gewölbeschlüssel 648, Schriftrolle der
Heimkehr 486, Seelenglöckchen 648, Kompass der Tiefe 1620 (20 Gold), Fallenfinder-Amulett 972. Aussehen: `DungeonTraderRenderer` (Bürgermodell mit `HOOD | ROBE | QUIVER |
POUCH`), Häute `dungeon_trader_1..3` aus `tools/generate_villagers.py` (`dungeon_trader`), Spawn-Ei aus `tools/items_eggs.py`.

**Die Stände** (`dungeon/DungeonTraders`): alle drei Sekunden je Spieler (kein Zuschauer) die Dörfer im Umkreis von 80
(`VillageLocator.within`, keine Vampirdörfer) → `settle(level, center)`. Gemerkt je Dorf (Schlüssel: Startchunk) in der Oberwelt
(`ModAttachments.DUNGEON_TRADERS`, `Stand(home, facing, stall)`). Beim ersten Mal `place`: Ring 5–13 um die Mitte, Höhe ±2, Blick zur
Mitte; `fits` – Hinter- und Thekenreihe je drei breit auf festem, ebenem Boden (kein Laub, keine Flüssigkeit, kein Ackerland; im ersten
Durchgang auch kein Pfad, Kies, Grobes Erdreich), darüber vier frei, die Kundenreihe frei über festem Boden, keine Tür im Umkreis, hinter
dem Händler Luft; unter allen, die passen, der schönste (`openness`: vor der Kundenreihe fünf breit und drei tief eben und frei, je +1;
Stämme und Laub ringsum je −0,5; je Ring −0,4); sonst ein Platz ohne Stand. `build`: Fass – Schwarzeichen-Platte – Fass, darauf
Schädel, drei violette Kerzen, Seelenlaterne; zwei Pfosten (zwei Zäune hoch) mit je einer Seelenlaterne obenauf, darauf das Sonnensegel
schwarz-violett (y + 3, der Kopf des Händlers ganz darunter), Vordach aus Platten. Der Händler
selbst erst, wenn die Wesen der Chunks ringsum geladen sind (`areEntitiesLoaded`), und nur, wenn im Umkreis von 12 keiner steht.

**Die Karten** (`dungeon/DungeonMaps`): `findNearestMapStructure` auf `kingdomsatwar:dungeon` mit Vermerk (jede Karte ein anderer
Eingang), höchstens acht Versuche: der Eingang (`SitePiece` im Startchunk: Ursprung, Art aus `data(0)`) darf keinen Dungeon im Umkreis
von 12 haben (`DungeonWorlds.enteredNear`). Die Karte: `MapItem.create` (Maßstab 2, mittig auf dem Eingang), Biomvorschau, Zeichen
`Dungeons.GATE_MARK` (`MapDecorationType` `kingdomsatwar:dungeon_gate`, im Rahmen sichtbar; Bild `textures/map/decorations/
dungeon_gate.png` aus `tools/dungeon_trader_textures.py`), Name `item.kingdomsatwar.map.dungeon.<art>`, Zeile darunter. Ohne Ziel:
`message.kingdomsatwar.trade.no_dungeon`, kein Handel.

Tests (`DungeonTraderGameTests`): `dungeon_trader_wares` (sechs Angebote, die Karte zuerst, jedes mindestens zwei Gold; ein Schlüssel
wirklich gekauft, Wechselgeld; ohne Geld kein Kauf), `dungeon_trader_map` (je Art: gefüllte Karte, Name, Zeichen genau am Eingang) und
`dungeon_trader_stand` (Stand am Rand, Blick zur Mitte, Theke und Segel; einer je Dorf; nach dem Tod ein neuer am selben Platz; fortgeschoben
zurück hinter die Theke). Vorführung: `haendler` (ein echtes Dorf der Welt).

## Neue Flüche (3.2.10)

**Die Liste** (`DungeonBane`): 49 Flüche für jeden (Block „seit 3.2.10“ vor den Segen) und 13 für Gruppen (`(true, true)`, nach
`ONLY_TOGETHER`). `roll(seed, group, theme)` und `rollExtra(…, theme)` fragen `fits(theme)` (Knochenhände nur in der Gruft),
`clashes` hält Paare fern, die einander aufheben oder zusammen zu viel wären (Bleiches Blut mit Dünnem Blut, Staubige Kehle mit Kein
Sprint und Satt, Stumpfe Klingen und Rostige Rüstung mit Unzerbrechlich, Wut der Wächter mit Untoten Wächtern, Abgründe mit Gläsernen
Knochen, Flut mit Versiegelten Hallen, Sanduhr mit Einsturz, Zusammengekettet mit der Unsichtbaren Kette …). `under(player, bane)`
liest den Anhang des Spielers (Ids durch Komma). Ändert sich die Liste im Dungeon (wechselnder Fluch), räumt `tick` erst alles
Alte ab (`clear`, auch `JUMP_STRENGTH`) und setzt dann neu an. **Wechselnde Flüche**: `DungeonWorlds.Dungeon.banes()` hängt je
Zeitabschnitt (`DungeonCurses.epoch()`: Zeit der Oberwelt / `SHIFT` 12.000, zehn Minuten) einen Fluch aus `shifting(seed, epoch,
taken, theme)` an – nur aus `shiftable()`, also keiner, der am Bau, am Beginn oder an der Uhr hängt (Horde, Schlamm, Abgründe,
Falltüren, Hebel, Ranken, Flut, Totenpriester, Sanduhr, Zeitschleife …).

**Was am Spieler wirkt** (`dungeon/DungeonCurses`, `@EventBusSubscriber`; `tick` alle zehn Ticks über `DungeonBane.tick`):
Fiebertraum (1 : 240 Übelkeit, sieben Sekunden), Staubige Kehle (Sprinten 0,2 Erschöpfung je Block dazu), Kein Sprint, Zäher Schlamm
(auf `MUD` Tempo −45 %), Verlöschende Fackeln (`TorchBlock` im Umkreis von 6 gemerkt, nach `TORCH_LIFE` 1.200 Ticks Luft mit Rauch),
Schatten im Rücken (1 : 90: ein Gegner der Dungeonart – `ModEntities`, weil die Mod Vanilla-Mobs beim Betreten ersetzt – ohne KI,
unverwundbar, stumm, 2,3 Blöcke hinter dem Spieler; zerfließt, sobald er angesehen wird, nach 30 Ticks oder getroffen),
Knochenhände (beim Gehen 1 : 60: Tempo und Sprungkraft −100 % für 50 Ticks, Knochenstaub), Verfluchtes Gold (jede Minute zwei
Schaden durch Magie, wenn Gold aus den Truhen – Pfad mit „gold“ und Beutemarke – im Inventar liegt), Sanduhr (`HOURGLASS_TICKS`
54.000; Warnungen bei 10/5/1 Minuten, dann `DungeonLoot.forfeit` und `DungeonWorlds.escape`), Flut. Ereignisse: Bleiches Blut
(`LivingHealEvent` halb, wenn mehr als ein Leben auf einmal kommt oder Regeneration wirkt – das Heilen aus der Sättigung bleibt), Pestbeulen (Treffer von Untoten: Gift fünf Sekunden), Sterblichkeit
(`LivingUseTotemEvent` abgebrochen), Feiger Arm (`CriticalHitEvent`), Glücklose Hand (jeder fünfte Schlag abgebrochen), Ermüdung
(0,6 Erschöpfung je Schlag), Stumpfe Klingen (+2 Abnutzung je Treffer und Pfeil), Rückschlag (25 % als Dornenschaden), Rostige
Rüstung, Brüchige Schätze (ab sechs Schaden zu 25 % ein Stück Dungeonbeute zerbröselt), Geisterlicht (`MobEffectEvent.Applicable`:
kein Leuchten), Leerer Magen (halbe Nahrung und Sättigung nach `Finish`), Saure Tränke (jeder zweite: Heilung wird Schaden und umgekehrt, jede andere
Wirkung eine zufällige aus `SOUR` – was schadet, höchstens zehn Sekunden), Stumme Glocken (Seelenglöckchen, Drachen-, Gezeiten- und Ziegenhorn: Benutzen abgebrochen).
Verfluchte Ringe: `WornAccessories.cursed` – `wears` falsch, `apply` mit leeren Summen (beim Betreten und Verlassen neu angelegt).
Versiegtes Mana: `Mana` lädt nicht nach. Verblasste Runen: `DungeonBaneEvents.gatherDeadMagic` mit halber Stufe. Trügerische Zeichen:
`SpoilsEvents` setzt dazu Marken aus `fakeTraps` an Stellen ohne Falle.

**Gegner** (`DungeonCurses`, `DungeonFurnisher`): Rachsucht (`LivingDeathEvent`: alle Dungeongegner im Umkreis von 10 bekommen Stärke
und Tempo, mit jedem Tod eine Stufe mehr – Stärke bis III, Tempo bis II), Untote Wächter (der Wächter einer Ebene außer der letzten steht einmal mit halbem Leben wieder auf, Marke
`RISEN`), Totenpriester (`priest` in `populate`: zwei von drei Kammern, Wachräumen und Hallen mit Gegnern; Skelett der Dungeonart mit
violetter Lederkappe 0x3A1F52 und Seelenfackel, Marke `PRIEST_TAG`, +50 % Leben; alle 40 Ticks heilt er Dungeongegner im Umkreis von
8 um drei, mit einem Strahl aus Seelenfeuer), Gepanzerte Feinde (`armor`: Skelette und Zombies in Eisen ohne Fallchance, sonst
+10 Rüstung), Wut der Wächter (+100 % Leben), Lebendige Fässer (jedes dritte Fass – `DungeonBaneEvents.mimic(pos)` – beißt beim Öffnen; ebenso jeder
dritte Topf beim Zerschlagen), Verschlossene Treppe (`guardianFallen` hebt das Gitter erst ohne Gegner auf der Ebene – `DungeonGroupCurses.foesOnFloor`;
sonst leuchten sie auf; jeder Tod fragt mit `DungeonWorlds.recheckStairs` nach).

**Was der Bau anders macht** (`DungeonFurnisher.curses(room)`, nach dem Einrichten): Zäher Schlamm (gewöhnliche Räume, Id durch 3
teilbar: Schlammflecken), Abgründe (Gänge mit gerader Id: ein 2×2-Loch acht tief, ein Sims an der Seite, unten Leiter und Spinnweben),
Falltüren (Gänge mit ungerader Id, Kammern und Wachräume mit Id % 3 = 1: eine Grube – zwei Stufen hinab, Stacheln, zwei Stufen hinauf,
darüber eiserne Falltüren; `onPlayerTick` klappt alle verbundenen unter den Füßen auf), Dornenranken (jeder dritte Bogen: Moos und
Beerensträucher zu beiden Seiten), Vertauschte Hebel (`leverRoom`: eine Nische mit eiserner Tür und Truhe, daneben ein Hebel;
`lever()` öffnet die Tür des nächsten Hebelraums im Kreis). Verhexte Türen: beim Gang durch jeden dritten Bogen (`hexed`) in einen
zufälligen gebauten Raum der Ebene (dann 30 Sekunden Ruhe). Flut (`Flood`): in jedem dritten gewöhnlichen Raum (nicht auf den Inseln)
fallen Gitter in die Bögen, nach drei Sekunden Wasser bis y0, nach sieben bis y0 + 1, nach 37 fließt es ab und die Gitter heben sich.
Rückweg versperrt: `DungeonWorlds.leave` lässt erst gehen, wenn der erste Wächter fiel.

**Truhen und Beute**: Hungrige Truhen (erst Essbares in der Hand, Marke `FED`), Blutpreis (zwei Leben, `PAID`; unter 2,5 Leben
verweigert), Mageres Erbe (`onOpenLast`: Stapel halbiert, `MEAGER`), Katzengold (`DungeonWorlds.exit`: vor `claim` wird jeder zweite
Goldbarren aus der Beute Kupfer), Gieriger Tod (`DungeonLoot.settle(…, greedy)`: es bleibt nur, was das Grab des Rastens hält).

**Für Gruppen** (`dungeon/DungeonGroupCurses`, `tick` mit der ganzen Gruppe; unter zwei Spielern ruhen die Rollen): Rollen aus den
sortierten UUIDs mit `mixStafford13` (der Auserwählte je Ebene, Schlüsselträger, Lastesel, stark und schwach je Ebene). Geteiltes Leid
(Gift und Langsamkeit als Umgebungswirkung auf Gefährten im Umkreis von 4, Feuer mit Pause), Der Auserwählte und Lastesel (Truhen in
`onUseBlock`; Lastesel −12 % Tempo), Schlüsselträger (Türen, Falltüren, Tore, Hebel, Knöpfe), Spiegelbande (in der ersten Halle je Dungeon
für jeden ein `MirrorImageEntity`), Neidische Truhen (Marke `kaw_envied`; die anderen trifft ein zufälliger kurzer Fluch), Gemeinsame
Schleife (Spuren; alle 2.400 Ticks alle zugleich zurück), Seelenpfand (`onDeath` → `DungeonLoot.forfeit` für alle), Zusammengekettet
(Paare; über 6 Blöcke Zug, über 16 Sprung; eine Kette aus grauem Staub), Getrennte Wege (`arrive`: wer zu Gefährten stößt, landet woanders),
Ungleiche Kräfte (±30 % Angriffsschaden), Gemeinsame Heimkehr (`homecoming`: die Schriftrolle wirkt nur, wenn keiner weiter als zehn
Blöcke fort ist, und nimmt dann alle mit). Im Client (`client/dungeon/DungeonCurseClient`): Falsche Richtung (Geräusche gespiegelt um
den Spieler – ein `SoundInstance`, das an das echte weiterreicht), Blindes Vertrauen (`RenderGuiLayerEvent.Pre` für Herzen und
Hunger), Kein Sprint (Taste hoch, kein Sprinten), Misstrauen (1 : 1.800 je Tick: ein Zombie, der nur im Client steht, folgt
einem Gefährten 80–120 Ticks lang, dessen Spielerfigur solange verborgen).

Namen und Texte: `datagen/DungeonCurseLang` (en/de). Tests (`DungeonCurseGameTests`): `dungeon_curse_body` (Bleiches Blut,
Pestbeulen, Sterblichkeit, Feiger Arm, Glücklose Hand, Stumpfe Klingen, Rückschlag, Rostige Rüstung, Geisterlicht, Stumme Glocken,
Verfluchte Ringe – draußen wirkt das Zubehör wieder –, Kein Sprint), `dungeon_curse_loot` (hungrige Truhe, Blutpreis, mageres Erbe,
lebendiges Fass, Katzengold, verfluchtes Gold, brüchige Schätze, gieriger Tod, Sanduhr), `dungeon_curse_build` (Schlamm, Abgrund mit
Leiter, Ranken, Falltüren, Hebel und Türen – ein Hebel öffnet eine fremde Tür –, Totenpriester, Eisen, Wut der Wächter; die Falltür
klappt weg), `dungeon_curse_foes` (Rückweg, Rachsucht, untoter Wächter, verschlossene Treppe, wechselnde Flüche, Flut) und
`dungeon_curse_group` (der Auserwählte, geteiltes Leid, ungleiche Kräfte, gemeinsame Heimkehr, die Kette, das Seelenpfand).
Vorführung: `fluche`.

## Dungeon-Monster (3.2.11)

**Die Grundlage** (`entity/dungeon/monster/DungeonMonster`): ein `Monster` mit bis zu drei Künsten (`Skill`: Name, Abklingzeit,
Mindest- und Höchstabstand, Ausholen, Nachspiel, freie Sicht nötig, bleibt stehen, `Action`). `customServerAiStep` zählt die
Abklingzeiten herunter (zu Beginn je Kunst eine zufällige Weile), beginnt die erste passende Kunst (`ready` fragt die Art), sendet
`EVENT_SKILL + i` an den Client, hält während einer stehenden Kunst still und sieht das Ziel an, wirkt nach dem Ausholen (`Action`)
und ruft danach jeden Tick `channel` (Frostatem, Einigeln). Der gewöhnliche Hieb sendet `EVENT_ATTACK`; `onMeleeHit` hängt Wirkungen
an. Ziele: Spieler und Soldaten; `foe` (Spieler außer Kreativ und Zuschauer, Soldaten und das eigene Ziel) für alles im Umkreis.
`KeepDistanceGoal` hält Schützen und Zauberer auf Abstand, `floats()` aus lässt Aal und Krake tauchen. Ein synchroner Zustand
(`DATA_STATE`): klettert an der Wand (Kriecher, Spinne), eigener Zustand (`flag`: eingeigelt, hinter dem Schild). `force(i, ziel)`
für Tests und Vorführung.

**Die sechzehn** (Leben; Künste – Abklingzeit in Ticks):

| Gegner | Leben | Künste und Eigenheiten |
|---|---|---|
| Grabwächter | 40, Rüstung 8 | Schildstoß (100: 4 Schaden, stößt weg, Langsamkeit II und Übelkeit), Grabesruf (260: Knochenhände im Umkreis 4 halten fest – Langsamkeit VII, 34 Ticks); Geschosse innerhalb von 70° vorn prallen am Grabstein ab |
| Gruftkriecher | 22 | `WallClimberNavigation`, klettert; Ansprung (80, 3–8 Blöcke, Berührung +2); Biss: Hunger II |
| Knochenrufer | 26 | Abstand 6–12; Knochensplitter (50, drei im Fächer, je 4), Gebeine rufen (420, höchstens zwei Gerippe mit Steinschwert, Marke `kaw_bone_summon`, ohne Beute und Erfahrung), Blinzeln (140, unter 3,5 Blöcken 6–9 fort) |
| Klagegeist | 24 | fliegt, kreist eng ums Ziel; Klageschrei (220: Umkreis 10, Finsternis, Langsamkeit II, Schwäche), Lebensentzug (50: 4 Schaden, heilt 4); durchscheinend |
| Schlackengolem | 70, Rüstung 10 | feuerfest; Hammerfaust (120: Glutwelle 4,5 Blöcke – wer am Boden steht, 8 Schaden, hochgeschleudert, brennt), Glutbrocken (160, 6–14 Blöcke, im Bogen, 6); Fäuste setzen in Brand |
| Funkenkobold | 14 | feuerfest, Abstand 4–10; Funke (30, setzt 3 s in Brand), Rückzugssprung (60) |
| Hammerknecht | 50 | feuerfest; Rüstungsbrecher (100: 11 Schaden, jede Rüstung −25 Haltbarkeit, stößt weg, setzt in Brand); geschulterter Hammer |
| Rußschwinge | 16 | fliegt, feuerfest, kreist über dem Ziel und beißt; Sturzflug (70: 5 Schaden, Blindheit, Brand) |
| Frostgeist | 24, Rüstung 4 | fliegt, hält etwa sechs Blöcke Abstand; Eissplitter (45: drei im Fächer, verlangsamen und lassen frieren), Frostatem (160: Kegel von 32° und 5 Blöcken, alle drei Ticks 1,5 Frostschaden, Langsamkeit, Frieren) |
| Eisspinne | 24, Rüstung 3 | klettert, Netze halten sie nicht; Frostnetz (100: ein `WEB`-Geschoss – hält fest, ein Netz bleibt drei Sekunden); Biss verlangsamt und lässt frieren |
| Raureifwolf | 20 | im Rudel (`DungeonFurnisher.pack`: zu jedem ein, zwei weitere); Heulen (300, nur im Rudel oder verwundet: Wölfe im Umkreis 12 Tempo und Stärke, 8 s), Ansprung (70, 3–7 Blöcke); Biss lässt frieren |
| Frostpanzer | 45, Rüstung 14 | Stachelhagel (110: fünf Eisstacheln im Fächer, je 3), Einigeln (200, nur wenn es gerade getroffen wurde: 66 Ticks lang ein Viertel Schaden, Angreifer im Nahkampf stechen sich – 2 und Langsamkeit –, dann Frostschlag 3,5 Blöcke: 5, Langsamkeit, Frieren, stößt weg) |
| Muschelkrieger | 32, Rüstung 6 | atmet unter Wasser; Sturmstoß (90, 2,5–5 Blöcke: Ausfall, +1), Muschelschild (160, gegen Bogen und Armbrust ab 5 Blöcken oder unter halbem Leben: 40 Ticks – Geschosse von vorn prallen ab, Schläge halb), Korallenspeer (100, 6–16 Blöcke, 6) |
| Tiefenaal | 22 | `AmphibiousPathNavigation`, `SmoothSwimmingMoveControl`, taucht; Stromschlag (120: Umkreis 3,5, 5 Schaden – im Wasser 10 –, Langsamkeit II), Vorschnellen (60, 2,5–6 Blöcke) |
| Korallengolem | 55, Rüstung 8 | atmet unter Wasser; Korallenhagel (70: drei Splitter im Fächer, je 4), Flutwelle (140: Umkreis 3,5, 6 Schaden, wirft zurück) |
| Schlickkrake | 20 | amphibisch wie der Aal, Abstand 3–7; Tinte (70: blendet), Griff (120, bis 7,5 Blöcke: 3 Schaden, zieht heran, Langsamkeit II) |

Neue Geschossarten in `MonsterShot` (hinten angehängt): `BONE`, `SPARK`, `FROST`, `CORAL`, `INK`. Kennzeichen: die der Gruft
`undead`, die Eisspinne `arthropod`, Aal, Krake und Muschelkrieger `aquatic`, die Fliegenden `fall_damage_immune`, die des Eises
`freeze_immune_entity_types` – keiner in `c:bosses`.

**In den Dungeons** (`DungeonFurnisher.monster`): je Art aus 100 gewürfelt – Gruft: Wiedergänger 25, Gerippe 15, Grabwächter 12,
Gruftkriecher 20, Knochenrufer 14, Klagegeist 14; Schmiede: Witherskelett 22, Lohe 10, Magmawürfel 8, Schlackengolem 8,
Funkenkobold 22, Hammerknecht 12, Rußschwinge 18; Eis: Eiswanderer 25, Höhlentroll 5, Frostgeist 17, Eisspinne 22, Raureifwolf 15,
Frostpanzer 16; Versunken: Ertrunkener 22, Sumpfskelett 13, Muschelkrieger 22, Tiefenaal 18, Korallengolem 8, Schlickkrake 17.

**Champions** (`dungeon/DungeonChampions`): je Raum mit Gegnern (`mobs`) mit `roomChance(ebene)` = 10 % + 2 % je Ebene (höchstens
20 %) einer – nie ein Trugbild, nie Wächter, Endgegner, Schütze oder Totenpriester. `crown`: Marken `kaw_champion`,
`kaw_champion_theme_<art>`, `kaw_champion_floor_<n>`; Leben ×2,5, Schaden ×1,5 (`ADD_MULTIPLIED_TOTAL`), +0,5 Rückstoßfestigkeit,
+4 Rüstung, goldener Name „… (Champion)“. Aura (`EntityTickEvent.Post`, alle vier Ticks): zwei Funken der Art kreisen (Seelenfeuer,
Flamme, Schneeflocke, Leuchtfunke) und ein Endstab-Schimmer. Besiegt ihn ein Spieler (`LivingDropsEvent`): eine Ziehung aus
`DUNGEON_ROOM` (ab der dritten Ebene `DUNGEON_TREASURE`) und 2–5 Goldmünzen; Erfahrung ×3 (vor dem Teilen in der Gruppe); beim Tod
Totem-Funken, ein Ton und eine Meldung in der Aktionsleiste.

**Bild** (`client/renderer/dungeon/monster`): `DungeonMonsterRenderer` mit Leucht-Textur (`<art>_glow.png`, `RenderTypes.eyes`) und
Maßstab (Eisspinne und Frostpanzer ×1,3, Aal ×1,2); je Art ein Modell mit Lauf, Hieb und Künsten (`DungeonMonsterRenderState`:
`attack`, `skills[3]`, `drift`, `flag` und `flagBlend` geglättet, `climbing`). Geometrie und Texturen aus `tools/entitygen/models`
(je Art eine Datei, `DUNGEON_MONSTERS` in `tools/generate_entities.py`), Spawn-Eier aus `tools/items_eggs.py` (`registry/DungeonMonsters`).
Namen: `datagen/DungeonMonsterLang`, Beute: `ModEntityLootProvider.dungeonMonsters`.

Tests (`DungeonMonsterGameTests`): `dungeon_monster_kinds` (alle sechzehn: Leben, Künste, Beutetabelle, nicht in `c:bosses`; jede
Kunst einmal ausgelöst), `dungeon_monster_effects` (Grabstein-Schild vorn und hinten, Einigeln und Frostschlag, Gebeine rufen,
Rüstungsbrecher, Heulen, Griff, Stromschlag, Hammerfaust) und `dungeon_monster_champion` (Werte, Herkunft, Beute, Häufigkeit, die
Mischung je Dungeonart). Vorführung: `dungeon_gegner` (mit `-Dkingdomsatwar.gegner=forge,ice` nur einzelne Arten).

## Die Herberge und ihre Reisenden (3.2.12)

**Das Haus** (seit 3.2.6): in drei von fünf Dörfern (`VillagePlanner`, nicht unter Vampiren; `worldgen/village/VillageInn`, 17 × 11)
und als Bau der Siedlung (`BuildingType.INN`, Stufe Dorf; `economy/town/InnDesigns`): unten die Schankstube mit dem **Gästebuch**
(`registry/Inns.INN_REGISTER`, `block/inn/InnRegisterBlock`), oben vier Gästezimmer. Gästebetten sind alle Betten bis 12 Blöcke um
das Gästebuch (senkrecht 4), nach Höhe, z und x nummeriert (`Inn.beds`).

**Zimmer** (`inn/Inn`): Rechtsklick aufs Gästebuch – das erste freie Gästebett (frei: niemand liegt darin, kein Spieler hat es gemietet,
kein Reisender hat es sich genommen) für 6 Bronze bis zum nächsten Morgen (`Room` am Spieler, `ModAttachments.INN_ROOM`), dazu der
**Zimmerschlüssel** mit der Nummer (`RoomKeyItem`); grüne Funken zeigen das Bett. Wer schon ein Zimmer hat, sieht es noch einmal und
zahlt nicht. In einem Gästebett schläft nur, wer es gemietet hat (`CanPlayerSleepEvent`). Wer die Nacht darin durchschläft
(`PlayerWakeUpEvent`), wacht **ausgeruht** auf (`ModEffects.WELL_RESTED`, 24 000 Ticks: heilt ohne die Bremse der Härte, +25 %
Erfahrung); das Zimmer ist dann frei, der Schlüssel weg.

**Die Reisenden** (`inn/TravelerEntity`, `Inns.TRAVELER`, 0,6 × 1,95): Pilger, Kaufmann oder Söldner, je drei Gesichter (das dritte
eine Frau), Name aus `TownNames.citizen`, Titel „Pilger Konrad“ (`entity.kingdomsatwar.traveler.<art>.titled[_female]`). Tageslauf:
abends in der Schankstube beim Gästebuch (`InnGoal`, 7 Blöcke), von 12 500 bis 23 500 im eigenen Gästebett (`SleepGoal`; wer den
Weg nicht findet, steht ungesehen davor), am Morgen nach dem Aufbruchszeitpunkt (`departure`) die Straße hinunter und fort
(`LeaveGoal`, verschwindet ungesehen). Der Söldner hat 30 Leben und Rüstung 6, die anderen 20.

**Einkehr** (`inn/Travelers`): Jedes Gästebuch ist ein Merkpunkt (`Inns.INN_POI`, im Register der Zelte). Gesetzte bekommen ihn von
selbst; die aus der Weltentstehung und aus älteren Welten beim Laden ihres Chunks (`index`: nur Abschnitte, deren Palette ein
Gästebuch enthalten kann). Alle 100 Ticks zwischen 11 000 und 21 000 schaut jede Herberge bis 64 Blöcke um einen Spieler (kein
Zuschauer) nach Gästen (`arrive`; nicht, wenn die Spielregel `spawn_mobs` aus ist), einmal je Abend (`INN_ARRIVALS` an der Oberwelt: Gästebuch → Tag): wie viele, wird gewürfelt
(keiner 10 %, einer 35 %, zwei 35 %, drei 20 %), höchstens so viele, wie Gästebetten frei sind, und höchstens drei im Haus; möglichst
verschiedene Arten. Bis 12 400 tauchen sie 16–30 Blöcke vom Gästebuch auf festem Grund unter freiem Himmel auf (am liebsten auf einem
Weg), danach in der Schankstube – beides nur, wo kein Spieler hinsieht (sonst ein neuer Versuch beim nächsten Mal). Jeder nimmt sich
ein freies Gästebett und zieht am nächsten Morgen weiter (600–2400 Ticks nach Tagesbeginn).

**Neuigkeiten** (`inn/TravelerNews`, beim ersten Gespräch gesucht, dann gemerkt; nur in der Oberwelt, Reichweite 3000 Blöcke):
der Pilger von einem Bauwerk, Heiligtum, Dungeon oder Wunder (drei Orte werden versucht), der Kaufmann von einem der drei nächsten
Reiche (erobert, Krieg mit dir, Fürst gefallen, Tribut, Bündnis, Handelsvertrag, sonst Stärke und Schwäche oder der Herrscher), der
Söldner von der nächsten Bande mit Kopfgeld (sonst einem Räuberlager oder einer Raubritterburg). Richtung und Entfernung umsonst; gegen
Münzen die **Karte mit dem roten X** (`RUMOR_MAP`, 30 Bronze, beim Kaufmann 40; `Maps.explorerMap`).

**Laden** (`VillageTrades.innTraveler`): Pilger – Brot, Kerzen, Fackeln, Heiltrank, Wegzehrung; Kaufmann – fünf seltene Waren aus
vierzehn, ein Zauberbuch, kauft Diamanten und Gold; Söldner – Pfeile, Verbände, Schild, verzaubertes Eisenschwert, kauft Eisen.
**Anheuern** (`HIRE_OFFER`, nur der Söldner, 27 Bronze): einen Tag lang (`SERVICE`) folgt er seinem Herrn (weiter als 24 Blöcke:
gleich neben ihm), trägt ein Eisenschwert, nimmt sich vor, wer den Herrn bedroht oder angreift oder wen der Herr angreift (nie
Spieler, Bewohner, zahme Tiere oder Creeper), und die Schläge seines Herrn treffen ihn nicht; danach verabschiedet er sich und zieht
weiter.

**Bild** (`client/renderer/TravelerRenderer`): das Menschen-Modell der Bürger mit Zusatzteilen je Art (Pilger: Krempe, Hut, Kutte,
Tasche; Kaufmann: Barett, Feder, Kutte, Beutel; Söldner: Krempe, Hut, Beutel); Texturen aus `tools/generate_travelers.py`, das Spawn-Ei
aus `tools/items_eggs.py`. Texte: `datagen/InnLang`.

Tests (`InnGameTests`): `inn_rooms` (das erste freie Bett, Schlüssel und Preis, belegte Betten, voll ist voll, ausgeruht),
`inn_traveler_arrival` (zwei verschiedene Arten mit eigenem Bett, einmal je Abend, höchstens drei, Weiterziehen gibt das Bett frei),
`inn_traveler_index` (Merkpunkte beim Aufstellen, Nachtragen beim Laden, Abbauen) und `inn_traveler_trade` (Karte mit dem roten X,
Anheuern, Dienstende, der Pilger lässt sich nicht anheuern). Vorführung: `herberge`.

## Zuschauen und Einsturz (3.2.13)

**Zuschauen** (`dungeon/DungeonWatch`): Wer in einem Dungeon fällt (kein Zuschauer, der Dungeon steht noch), während andere darin
sind, bekommt die **Wahl**: Noch vor dem Todesbildschirm erfährt sein Client davon (`DungeonWatchOfferPayload`), und unter
„Wiederbeleben“ steht der Knopf **„Den Gefährten zusehen“** (`client/dungeon/DungeonWatchClient`; das Hauptmenü rückt eine Zeile
tiefer; wie die anderen erst nach einer Sekunde zu drücken). Wer ihn drückt, sagt es dem Server (`DungeonWatchChoicePayload`) und
wird wiederbelebt; wer „Wiederbeleben“ drückt, wird einfach wiederbelebt. Nach dem Wiederbeleben mit dieser Wahl
(`PlayerRespawnEvent`, einen Tick später) wird er **Zuschauer** und hängt an einem von ihnen (`setCamera` – das versetzt ihn auch in
die Dungeonwelt); ist inzwischen niemand mehr darin, sagt es ihm der Chat. Wem man zusehen kann: jedem, der in diesem Dungeon lebt und
kein Zuschauer ist. Wer zusieht, steht am Spieler (`ModAttachments.DUNGEON_WATCH`: Dungeon und Spielart von vorher – übersteht
Abmelden und Neustart).

- **Kein Umherfliegen:** Jeden Tick prüft der Server, ob er noch an einem von ihnen hängt und auch bei ihm ist (gleiche Welt, höchstens
  8 Blöcke); sonst hängt er ihn neu an. Alle halbe Sekunde sagt er dem Client noch einmal, an wem er hängt (falls der Client den
  anderen beim ersten Mal noch nicht kannte). Das Menü der Zuschauer (Zifferntasten, Mausrad – mit ihm könnte man sich anderswohin
  versetzen) schließt der Client sofort wieder.
- **Schleichen** wechselt zum Nächsten: zu Beginn jedes Server-Ticks, bevor Minecraft ihn beim Schleichen loslassen würde (die Taste
  gilt danach als losgelassen – einmal drücken, einmal wechseln). **Springen** (ein neuer Druck) bringt ihn heim.
- **Ende:** Ist niemand mehr darin (alle gefallen oder draußen) oder stürzt der Dungeon ein, ist das Zusehen vorbei – ebenso, wenn
  jemand seine Spielart ändert. Er bekommt die Spielart von vorher zurück (im Hardcore-Modus bleibt er Zuschauer) und steht vor dem
  Schlund, durch den er kam (`DungeonWorlds.sendHome`: der gemerkte Rückweg, sonst das eigene Bett oder der Weltspawn); der Rückweg ist
  dann vergessen.

**Im Bild** (`client/dungeon/DungeonWatchClient`, `WatchedHands`): oben „Du siehst Brunhild zu“ mit seinen zehn Herzen, unten die
Tasten für den Nächsten und die Heimkehr. Minecraft zeichnet Zuschauern keine Hände; wer zusieht, sieht aber die **Hände dessen, dem
er zusieht**: Nach dem eigenen Zustand für das Bild (`LevelExtractorWatchMixin`) kommen dessen Arm in seiner Haut, die Dinge in seinen
Händen (mit Karte, Bogen, Armbrust, Essen, Schild), sein Ausholen, sein Nachschwingen beim Umsehen und das Senken und Heben beim
Wechseln hinein; nur dann gilt man beim Zeichnen der Hände nicht als Zuschauer (`GameRendererWatchMixin`). Brennt er, brennt es auch
vor den eigenen Augen. Die Schnur seiner Angel setzt an der Spitze seiner Rute an, wie er sie sieht (`RodTip`); als Fledermaus hat er
auch für den Zuschauer keine Hände.

**Einsturz und Sanduhr** (`dungeon/DungeonCollapse`): Die beiden Flüche geben seit 3.2.13 dem ganzen Dungeon eine Frist (vorher jedem
Spieler seine eigene): Seine **Uhr** (`Progress.clock`) läuft, solange jemand darin ist (nicht im Kreativmodus; Zuschauer zählen
nicht) – beim **Einsturz** 30 Minuten (36 000 Ticks), bei der **Sanduhr** 45 (54 000) –, und wird jede Minute gemerkt. Warnungen
über der Schnellleiste: bei der Sanduhr bei zehn, fünf und einer Minute (Sand rinnt), beim Einsturz in jeder der letzten fünf (es
bebt, die Kamera wackelt). In der letzten Minute bebt es immer stärker, Staub rieselt (Kies, bei der Sanduhr Sand); beim Einsturz
lösen sich Steine aus der Decke (erst einzelne, ein paar Schritte entfernt – mit Staub vorher als Warnung –, in den letzten drei
Sekunden ringsum, dazu Donnern).

**Bezwungen:** Fällt der Endgegner (`DungeonWorlds.guardianFallen`, letzte Ebene), steht der Dungeon noch **zehn Minuten** (bis 3.3.2
fünf; `DungeonCollapse.conquered`, `Progress.doom` = Spielzeit der Oberwelt + `CONQUERED_TICKS` = 12000; ein zweiter Sieg verlängert
nichts) – nach der Uhr der Welt, ob jemand darin ist oder nicht: Alle zwei Sekunden prüft der Server jeden Dungeon, auch die leeren.
Wer darin ist, hört es im Chat („… In zehn Minuten stürzt der Dungeon ein.“) und wird gewarnt wie beim Einsturz (in den letzten fünf
Minuten jede Minute, in der letzten Beben, Staub und Steine). Hinaus geht es am schnellsten durch den hellen Schlund in der
Schatzkammer. Ein Dungeon, der vor 3.2.13 bezwungen wurde, bekommt seine zehn Minuten beim nächsten Besuch.

Ist eine Frist um (die erste von beiden, wenn ein Dungeon zwei hat), **stürzt der Dungeon ein** (`Progress.ruin`, Bits: 1
eingestürzt, 2 der Schlund verschüttet, 4 die Sanduhr hat ihn geschlossen):

- Wer noch darin ist, wird **begraben** – Schaden `ModDamageTypes.DUNGEON_COLLAPSE` („… wurde vom einstürzenden Dungeon
  begraben“): durch Rüstung, Schild, Verzauberungen, Widerstand und Totem; auch Schutzengel und Kameradenhilfe helfen nicht. Wer es
  doch überlebt, steht draußen.
- Nur bei der **Sanduhr** stehen alle draußen vor dem Schlund – die Beute des Dungeons bleibt zurück (`DungeonLoot.forfeit`), was
  sie mitbrachten, nicht.
- Wer im Kreativmodus ist, steht nur draußen. Wer beim Einsturz abgemeldet war und zurückkommt, den erwischt es genauso.

Danach ist der Dungeon **nicht mehr spielbar**: Sein **Schlund wird verschüttet** – Geröll in der Art des Dungeons (Gruft:
Bruchstein, bemooster Bruchstein, rissige Steinziegel, Kies, Tiefenschiefer; Schmiede: Schwarzstein, Basalt …; Eis: Packeis, Schnee …;
Versunken: Prismarin, Sand …) füllt das Tor, mit Staub und Donner. Ist seine Gegend beim Einsturz nicht geladen, geschieht es, sobald
sie es ist; wer an einen noch offenen Schlund eines eingestürzten Dungeons tritt, wird zurückgewiesen. Manuel stellt sich vor keinen
verschütteten Schlund.

Texte: `datagen/DungeonLang`, `DungeonCurseLang`. Tests (`DungeonCollapseGameTests`): `dungeon_collapse` (die Uhr läuft mit, im
Kreativmodus nicht; der Einsturz begräbt durch Widerstand V hindurch, der Schlund ist verschüttet, wer zusah, steht wieder draußen,
wer jetzt kommt, kommt nicht hinein), `dungeon_collapse_hourglass` (hinaus vor den Schlund, ohne die Dungeonbeute, mit dem
Mitgebrachten; verschüttet), `dungeon_collapse_conquered` (nach dem Sieg zehn Minuten, ein zweiter verlängert nichts; dann begraben,
auch der leere Dungeon stürzt ein, beide Schlünde verschüttet) und `dungeon_watch` („Wiederbeleben“ – kein Zusehen; „Den Gefährten
zusehen“ – zusehen, Schleichen wechselt, fällt der eine, sieht man dem anderen zu, geht der Letzte hinaus, steht man vor dem Schlund,
in der Spielart von vorher, der Rückweg vergessen). Vorführung: `einsturz`.
