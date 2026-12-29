# Burg und Garten (3.2) – Technik

Der Meilenstein 3.2 macht aus der eigenen Siedlung eine Burg: zuerst die Burgmodule – Türme, Mauern und ein Torhaus als
Bausteine –, danach Gärten und Statuen, die Spiegelwelt, Geheimgänge, Kerker und Lösegeld, die Herberge und die Glasbläserei. Die Schritte stehen
in [FAHRPLAN.md](FAHRPLAN.md). Grundsatz wie überall: lieber wenige Teile, die schön sind und von selbst zusammenpassen, als
viele, die man mühsam ausrichten muss.

## Burgmodule (3.2.0)

**Der Burgplan** (`BuildingType.CASTLE`, ab dem Dorf; 81 Bronze, also ein Gold je Baustein, mit Rabatt nach Ansehen) ist eine
Gebäudeart wie jede andere – Baustelle, Baumeister, Baustoffe aus dem Lager –, nur sind seine „Entwürfe“ keine Varianten, sondern
fünf **Bausteine** (`CastleDesigns`, in dieser Reihenfolge):

| Nr. | Baustein | Maße | Inhalt |
|---|---|---|---|
| 0 | Eckiger Mauerturm | 7 × 7, Zinnen auf 13, Fahne bis 15 | Eckquader und Gesimse aus dunklem Stein, Schießscharten (Eisengitter) unten und oben, innen eine Leiter vom Boden bis zur Plattform, Bretterboden in Wehrganghöhe, Laternen, Fässer |
| 1 | Runder Mauerturm | Kreis mit Halbmesser 3,5, Kegeldach bis 17, Fahne bis 19 | wie der eckige, oben ein Dachboden unter dem Kegel aus Schieferschindeln (Treppen, an den Schrägen äußere Ecken), Fahne auf der Spitze |
| 2 | Mauer mit Schießscharten | 17 × 4, Wehrgang auf 7 | Sockel aus Feldstein, Gesims, Zinnen außen, Brüstung innen, vier Schießscharten, zwei Standlaternen auf dem Wehrgang |
| 3 | Mauer mit Treppe | 17 × 5 | dieselbe Mauer, innen eine Treppe vom Boden zum Wehrgang (ausgefüllt, kein Loch darunter), oben eine Lücke in der Brüstung |
| 4 | Torhaus | 17 × 7 (Torbau 9 × 7) | Torweg 3 breit und 5 hoch mit Pflaster, Gewände und Sturz aus dunklem Stein mit Schlussstein, Fallgitter oben im Torweg, innen zwei offene Torflügel; darüber die Torstube (Bleiglas zum Hof, Scharten zum Feld, Türen zu beiden Wehrgängen, Winde, Fass, Laterne an der Kette), eine Leiter aus dem Torweg hinauf, ein Satteldach aus Schiefer, außen ein rotes Banner über dem Tor |

Alle Bausteine haben vorn (−z) ihre Innenseite und hinten (+z) die Feldseite mit den Zinnen. Der Wehrgang liegt überall auf
derselben Höhe (`WALK` = 6, man steht auf 7), und die Türme haben in dieser Höhe in der Mitte jeder Seite eine **Burgtür** – so läuft
der Wehrgang durch die Türme hindurch rundum. Unten hat jeder Turm eine Tür zur Vorderseite; die Böden liegen auf −1 (der Sockel
auf 0), damit man ohne Stufe hineingeht.

**Das Raster** (`CastleGrid`): Um das Stadtbanner liegt ein Gitter mit `PITCH` = 24 Blöcken. Türme stehen auf den Kreuzungen,
Mauern und Torhäuser auf den Kanten dazwischen – zwischen zwei Türmen (7 breit) bleiben genau 17 Blöcke, so lang wie eine Mauer.
`snap(design, at, anchor, level, viewerX, viewerZ)` sucht zur angeklickten Stelle die nächste passende: für Türme die nächste
Kreuzung (`Math.round` je Achse), für Mauern und Tore die nächste Kantenmitte (entlang x bei i·24 + 12, j·24 oder entlang z bei
i·24, j·24 + 12; die nähere gewinnt). Die Drehung ergibt sich aus der Lage (`inward`): Die Vorderseite zeigt über die längere Achse
zum Banner – Mauern und Tore kehren also die Treppe und die Torflügel nach innen und die Zinnen nach außen. **Ecktürme** (gleich weit
nach beiden Seiten) tragen an beiden Innenseiten Mauern; ihre Pforte geht deshalb nach draußen (`j > 0` Süden, sonst Norden). Nur wo
das Banner selbst auf der Linie liegt (ein Turm auf der Mitte, eine Kante durch das Banner), entscheidet die Seite, von der man
schaut.

**Eine Höhe für alle.** `CastleGrid.level(town)` ist die Höhe des ersten Bausteins (eines fertigen oder einer Baustelle); jeder
weitere rastet auf dieser Höhe ein, und das Fundament (`foundation`) reicht bis zum Boden. So passen die Wehrgänge auch an einem
Hang aufeinander. Der Burgplan trägt dafür einen **Stempel** (`CastleGrid.Stamp` als Datenkomponente `CASTLE_GRID`: Banner und
Höhe), damit die Vorschau im Client dasselbe Raster kennt; nach jedem Aufstellen wird der Stempel des restlichen Stapels erneuert.

**Aufstellen** (`TownManager.placeProject`): Ein Burgbaustein rastet erst ein, dann wird geprüft (`check` mit `castle`): Es reicht,
dass die **Mitte** im Gebiet der Siedlung liegt (Mauern stehen am Rand und dürfen hinausragen); Burgbausteine dürfen einander
**berühren** (`Town.overlaps(box, true)` nimmt zwischen zwei Burgbausteinen die Kiste ohne den Abstand von einem Block), alles
andere hält wie immer einen Block Abstand. Gelände (nicht zu steil, kein Wasser) und die Zahl der Baustellen (drei) gelten wie
bei jedem Bau.

**In der Hand** (`BlueprintItem`): Der Burgplan aus dem Stadtfenster beginnt mit dem eckigen Turm (`castle(town, 0)`).
**Schleichen + Rechtsklick** wählt den nächsten Baustein (statt den Plan zu drehen – das tut das Raster) und meldet ihn über der
Leiste; der Name des Plans und sein Tooltip zeigen den gewählten („Baustein: Torhaus (5 von 5)“, „Rastet im Raster um das
Stadtbanner ein“). Nach dem Aufstellen bleibt der Rest des Stapels beim gewählten Baustein. Die **Vorschau** (`ArchitectClient`)
rechnet mit dem Stempel dasselbe `snap` wie der Server: goldener Rahmen, der Name des Bausteins darüber, der grüne Pfeil zum Eingang.

**Im Stadtfenster** steht der Burgplan als eigene Karte unter „Bauen“ (der Tooltip: „5 Bausteine – Schleichen + Rechtsklick wechselt
zwischen ihnen“, die größten Maße und die Spanne der Baustoffe); Baustellen heißen nach ihrem Baustein.

**Tests:** `castle_grid` (das Einrasten: Kreuzungen, Kanten, Drehungen, Ecktürme, die Höhe) und `castle_ring` (ein ganzer Ring aus
16 Bausteinen um eine Siedlung, jeder schief daneben angeklickt, einer drei Blöcke zu hoch: Alles rastet ein und steht auf einer
Höhe, nichts überschneidet sich; ein Haus an der Mauer und ein zweiter Turm auf derselben Kreuzung werden abgewiesen, eine Mauer
weit draußen auch; die Zinnen zeigen nach außen; der Wehrgang ist vom Fuß der Treppe aus rundum begehbar, durch alle Türme und die
Torstube bis hinauf auf Plattform und Dachboden; durch das Tor kommt man hinein und hinaus). `town_blueprints` prüft wie bei jedem Bau, dass jeder Baustein vollständig,
zusammenhängend und begehbar ist. Vorführung: `burg`.

## Gärten und Statuen (3.2.1)

**Die Seiten im Reiter Bauen** (`BuildingType.page()`, `TownScreen.selectBuildPage`): Seite 0 „Siedlung“ (alle Häuser wie bisher),
Seite 1 „Burg und Garten“ (der Burgplan und die drei Gärten). Oben im Reiter zwei Knöpfe; die Karten jeder Seite stehen in ihrer
eigenen Reihenfolge.

**Die Gärten** (`GardenDesigns`, je ein Entwurf): `HERB_GARDEN` (ab dem Weiler, 27 Bronze = 3 Silber; 13 × 13: niedrige bemooste
Mauer mit Laternen an den Ecken, Kieswege über Kreuz, vier Beete mit Kräutern und Blumen, in der Mitte ein Wasserbecken, hinten
eine Bank), `ROSE_GARDEN` (ab dem Dorf, 54 Bronze; 13 × 13: niedrige Hecke, vorn ein Rosenbogen als Eingang, Rosensträucher,
Pfingstrosen und Tulpen, ein gepflasterter Weg um den Löwenbrunnen – ein Becken aus Steinziegeln, das stille Wasser in einer
Ebene rings um den Sockel, damit nichts überläuft, auf dem Sockel der Löwe –, zwei Bänke) und `HEDGE_GARDEN` (ab dem Marktflecken, 81 Bronze;
15 × 15: mannshohe Hecke mit Durchlass, Kieswege über Kreuz, vier Parterres aus niedrigem Buchs und Blumen, Formschnitt an den
Wegen, die Ritterstatue in der Mitte). Keine Betten, keine Arbeit; Pflanzen, Laub, Erde und Wasser kosten nichts
(`Material.AZALEA_LEAVES` ist frei), der Rest ist vor allem Stein. Laub in Gärten ist dauerhaft (`LeavesBlock.PERSISTENT`).
`Blueprint.apply` setzt Rosenbögen als Ganzes und zu jeder unteren Hälfte eines hohen Schmucks die obere; `WalkCheck` lässt
zwischen den Pfosten eines Rosenbogens hindurch.

**Die Blöcke** (`registry/Gardens`, Modelle in `datagen/GardenModels`): der **Statuensockel** (ein Vollblock mit Fuß und Deckplatte);
vier **Statuen** (`TallDecorBlock`, zwei Hälften wie eine Tür: die untere trägt das ganze Modell, die obere hält nur den Platz frei;
die Vorderseite zum Spieler; steht auf festem Grund und fällt als Ganzes, im Kreativmodus ohne Rückgabe), gezeichnet auf glattem
weißem Quarz (auf dem rauschigen Kalzit verschwämmen die Formen); der **Rosenbogen** (`RoseArchBlock`, drei Teile übereinander,
nur der Fuß gibt ihn zurück; man geht zwischen den Pfosten hindurch); **Formschnitt** (`GardenDecorBlock` für die Kugel,
`TallDecorBlock` für Kegel und Etagen) im Tontopf, das Laub mit der Moosblock-Textur und geschichtet statt ineinander gesteckt (durch
Laub sähe man die inneren Flächen). Rezepte: fünf Kalzit um Eisenschwert, Goldbarren, Drachenschuppe oder Goldklumpen; sechs glatte
Steinstufen um Steinziegel; Laub, Rosenstrauch und Schwarzeichenzäune; Laub und Blumentopf (dazu ein Stock für die Etagen).

**Im großen Heckenlabyrinth** (`worldgen/site/Labyrinth`, siehe [ABENTEUER.md](ABENTEUER.md)) stehen die Statuen auf den vier Plätzen
und als Löwen vor dem Tor.

**Spieltests** (`gametest/GardenGameTests`): `garden_decor` (vier Statuen auf vier Sockeln – die obere Hälfte kommt von selbst, sie
fallen als Ganzes und geben eine Statue zurück; der Rosenbogen lässt hindurch; Formschnitt auch auf einem Trampelpfad; die
Baustoffe) und `garden_build` (die drei Gärten nebeneinander: Nach einer Weile steht noch alles, die Hecken welken nicht, das Wasser
bleibt im Becken, der Löwe auf seinem Sockel); `town_blueprints` prüft auch die Gärten in allen Drehungen. Vorführung: `garten`.

## Glasbläserei (3.2.14)

**Das Buntglasfenster** (`glass/StainedWindowBlock`, ein Block für alles): eine dünne Scheibe mitten im Block, gerade wie eine
Glasscheibe ohne Anschlüsse; `AXIS` (X oder Z – quer zum Blick gesetzt), `PATTERN` (`WindowPattern`, zwölf Muster: Rosette, Lilie,
Kreuz, Wappen, Stern, Sonne, Mond, Krone, Drache, Schwert, Rauten, Rahmen), `GROUND` und `FIGURE` (je eine der 16 `DyeColor`) und
`WATERLOGGED` – 12 288 Zustände, dafür kein Blockobjekt: Die Farben stehen im Zustand, und das Spiel tönt die Scheibe ohne weiteres.
Gedreht dreht sich die Scheibe (`rotate` tauscht die Achse), zwei Fenster derselben Flucht verbergen die Kante zwischen sich
(`skipRendering`), Licht und Himmel gehen hindurch wie bei Glas; abgebaut fällt das Fenster mit Muster und Farben (`copy_state`),
Mittelklick nimmt genau dieses Fenster.

**Das Modell** (`datagen/GlassworksModels`): drei Schichten in einer Ebene (z = 8, beide Seiten ungespiegelt) – das Grundglas mit
Farbe 0, das Motiv mit Farbe 1, darüber Blei, Gold und Klarglas ungetönt; die Pixel der drei Schichten decken sich nie, so ist die
Reihenfolge beim Zeichnen egal. Ringsum eine schmale Bleikante. Je Muster ein Modell, für die Achse Z um 90° gedreht. Die Farben
kommen aus `GlassClient` (`BlockTintSource` für `GROUND` und `FIGURE`, `DyeColor.getTextureDiffuseColor`). Der Gegenstand
(`StainedWindowItem`) trägt Muster und Farben als `block_state`; sein Modell wählt das Muster über `select` auf die Eigenschaft
`pattern` und tönt die drei flachen Schichten mit `kingdomsatwar:window_dye` (`WindowDyeTint`, Grund oder Motiv). Der Name nennt das
Muster („Rosettenfenster“), darunter die Farben; im Kreativ-Tab „Bauen“ je Muster ein Fenster in seinen Farben.

**Die Bilder** (`tools/glass_textures.py`): Jedes Muster ist eine Zeichenkarte aus 16 × 16 Zeichen (`#` Blei, `.` Grundglas,
`o` Motiv, `y` Gold, `w` Klarglas), außen immer Blei; die Formen wurden als Umrisse gezeichnet und das Blei um jedes Stück daraus
gewonnen. Die getönten Schichten sind grau und halb durchsichtig (am Blei etwas dunkler, an der Lichtkante heller, hier und da ein
Bläschen), das Blei wie beim Bleiglas der Siedlung oben und links im Licht. Dasselbe Werkzeug zeichnet die Kante, die Glut, das
Fensterchen und den Ruß des Tischs, die Glasmacherpfeife und das Fenster des Tischs (`--preview` zeigt alle Muster in sechs
Farbpaaren und als Wand).

**Der Glasbläsertisch** (`glass/GlassBenchBlock`, `GlassBenchMenu`, `client/glass/GlassBenchScreen`): unten ein Ofen aus Ziegeln mit
glühendem Maul (die Glut leuchtet mit voller Helligkeit, der Tisch selbst mit 9), darauf eine Platte aus Fichte mit der
Glasmacherpfeife und ihrem glühenden Posten, zwei Glastafeln, hinten ein Gestell mit einem fertigen Fensterchen und der Schornstein;
im Ofenmaul kleine Flammen, aus dem Schornstein Rauch, ab und zu knistert es. Im Fenster: oben die Scheiben (Glasscheibe oder
Bleiglasscheibe), darunter zwei Farbstoffe (links Grund, rechts Motiv), in der Mitte zwölf Knöpfe – jeder zeigt sein Muster in den
Farben, die bereitliegen (`clickMenuButton`, gewählt wird über eine `DataSlot`) –, rechts bis zu vier Fenster
(`GlassBenchMenu.BATCH`). Jedes Fenster kostet eine Scheibe, jedes Nehmen je einen Farbstoff; Umschalt-Klick nimmt, solange die
Zutaten reichen, und berechnet nur, was ins Inventar passte. Leere Plätze zeigen ein Schattenbild und sagen, was hineingehört.
Rezepte: Glasmacherpfeife (zwei Eisenbarren schräg über einem Stock), Glasbläsertisch (Glasscheibe, Pfeife, Glasscheibe; Ziegel, Ofen,
Ziegel; drei Bretter). Fortschritt: „Licht durch Farbe“ (`kingdoms/glassblower`).

**Die Glashütte und der Glasbläser** (`BuildingType.GLASSWORKS`, `WorkDesigns.glassworks`, `Profession.GLASSBLOWER`): ab dem Dorf,
135 Bronze, ein Bett, ein Arbeitsplatz. Eine Halle aus Ziegeln (9 × 8) über einem Steinsockel, offen bis unters rote Ziegeldach mit
Giebeln vorn und hinten; hinten links der Glasofen (eine Kuppel aus Ziegeln mit Lagerfeuer, das Ofenloch nach vorn, der Schornstein
aus der Kuppel übers Dach), davor der Glasbläsertisch und der Wasserkessel, rechts Fässer mit farbigem Glas, Tisch und Stuhl, hinten
Bett und Truhe; in den Wänden Fenster in allen zwölf Mustern, über dem Tor die Sonne, im Giebel vorn Stern, hinten Krone. Der
Glasbläser (72 Bronze, drei Gesichter aus `tools/generate_citizens.py`: Leinenhemd mit aufgekrempelten Ärmeln, kobaltblaues
Halstuch, Leinenkappe, Lederschürze in hellem Ocker) steht am Tisch (`ShopJob`, Anker `bench`): Er hält die Pfeife, dreht und bläst,
und am Tisch stieben Flammen; im Aufstand schwingt er die glühende Pfeife. Er verkauft Fenster (Rosette, Lilie, Kreuz, Drache, Rauten,
Rahmen), Glas, Scheiben, Bleiglasscheiben, Flaschen und seinen Tisch und kauft Sand, roten Sand und Farbstoffe. Neun Berufe passen im
Stadtfenster nur mit etwas flacheren Karten (im Reiter Anheuern fünf Reihen, im Reiter Bauen vier Reihen, sobald eine Seite mehr
als fünfzehn Karten hat).

**Buntglas in den Dorfkapellen** (`VillageLandmarks.chapelGlass`): das Chorfenster hinter dem Altar (Rauten, Kreuz, Rosette) und das
Turmfenster (Lilie, Stern) in den Farben des Dorfs – Fachwerk Blau und Rot, nordisch Himmelblau und Weiß, Lehm Gelb und Orange,
Pfahlbau Grün und Hellgrün, die Gruftkapelle des Vampirdorfs Purpur und Rot.

**Spieltests** (`gametest/GlassGameTests`): `glass_bench` (ohne Muster, aus Glasblöcken oder mit Redstone kein Fenster; Bleiglas geht;
vier Lilienfenster Rot auf Blau, Nehmen kostet vier Scheiben und je einen Farbstoff, die letzten zwei Scheiben werden zwei Fenster,
Umschalt-Klick verbraucht den Rest; ein Farbstoff aus dem Inventar geht in den Grund), `glass_window` (gesetzt mit Muster und Farben,
quer zum Blick, gedreht gedreht, Mittelklick, abgebaut mit Muster und Farben, alle Muster im Kreativ-Tab) und `glass_glassworks`
(Arbeitsplatz und Handel des Glasbläsers, ein Bett, Tisch und Feuer an ihren Plätzen, alle zwölf Muster in den Wänden);
`town_blueprints` prüft auch die Glashütte. Vorführung: `glas`.

## Fallentempel und Wiederbelebungsschrein (3.3.0)

**Der Fallentempel** (`worldgen/site/TrapTemple`, eine Stätte der Wüste, `SiteKind.TRAP_TEMPLE`, Abstand 40/12): oben die
Stufenpyramide, Torbau und Allee, unter der Erde (`W = -8`) Vorhalle, Pfeilgang, Grubengang, Pendelhalle, Vorraum, Schatzkammer und
Fluchtgang. Die Fallen (`temple/`): `TrapPlateBlock` (löst beim Betreten `TempleTraps.spring` aus: Pfeilwände und Felsenfallen im
Umkreis 6, und gibt Redstone-Signal), `DartWallBlock` (zwei Giftpfeile, nicht aufzuheben), `BrittleTileBlock` (intakt → knirscht →
fällt, nach zehn Sekunden wieder da), `BoulderTrapBlock` mit `RollingBoulderEntity` (2,8 Blöcke, beschleunigt, bergab schneller,
zerschellt an Mauern, Schaden 4 + 40 × Tempo), `PendulumBlock` mit `PendulumBlockEntity` (Takt 56 Ticks, gezeichnet vom
`PendulumRenderer`), `SymbolStoneBlock` (sechs Zeichen, die Lösung aus der Lage), `TempleDoorBlock` (drei mal vier Teile, sinkt
Reihe für Reihe), `IdolBlock` (wer es nimmt: `TempleTraps.idolTaken` – Rätseltür zu, Ausgangstüren auf, die Felsen los). Spieltests
`temple_*` (Platte, Pendel, Rätsel, Bröckelplatte, Felsen, die ganze Stätte mit Idol und Flucht). Vorführung: `falle`.

**Der Wiederbelebungsschrein** (`block/dungeon/ReviveShrineBlock`, `Dungeons.REVIVE_SHRINE`): eingerichtet vom `DungeonFurnisher` in
der Ankunft (mitten auf dem Muster im Boden) und in jedem Fuß einer Wendeltreppe (an einer Mauer ohne Durchgang, sonst in einer
Ecke). `ReviveShrineBlock.activate` ruft `DungeonWatch.revive`: Wer in diesem Dungeon zusieht (nicht im Hardcore-Modus), kommt auf
einen freien Platz vor dem Schrein, in seiner Spielart, mit halber Gesundheit; danach `LIT = false`. Was man beim Tod hatte, merkt
`DungeonWatch.onDeathRemember` (vor der Abrechnung von `DungeonLoot`) im Anhang `dungeon_fallen` (übersteht den Tod) – der Schrein
gibt alles zurück, Gepäck Platz für Platz und Erfahrung; wer „Wiederbeleben“ wählt oder zu sehen aufhört, verliert das Bild. Wer in
einem Dungeon gestorben ist, kommt nicht wieder hinein, solange noch andere darin sind (`DungeonWatch.barred`, geprüft in
`DungeonWorlds.enter`). Spieltest `dungeon_shrine`. Vorführung: `schrein`.

## Neue Räume im Dungeon (3.3.1)

**Im Plan** (`DungeonPlan.specials`, mit eigenem Zufall – am übrigen Plan ändert sich nichts): Nach jeder Ebene werden schlichte
Kammern (ein Feld, eine Form aus `DungeonForms.SMALL` ohne etwas in der Mitte) zu besonderen Räumen – oben eine, darunter je zwei,
reihum `DARK`, `LIBRARY`, `ALTAR`, `WELL` (`DungeonPlan.SPECIAL`) von einem Anfang, den der Samen bestimmt. Eingerichtet vom
`DungeonFurnisher` (`darkRoom`, `deepLibrary`, `altarRoom`, `wellRoom`); die Dunkelkammer ohne Laternen und ohne Fackeln an den
Pfeilern (`DungeonBuilder.pilasters`), mit drei bis vier Gegnern. **Dunkelheit:** `DungeonRooms` gibt jedem darin alle zehn Ticks
Dunkelheit (beim Betreten ein Hinweis). **Bibliothek:** das Drehregal (`Secrets.SECRET_SHELF`) vorn im Bücherschrank und das lockere
Buch (`Secrets.LOOSE_BOOK`) an der Mauer daneben, höchstens sechs Blöcke entfernt (`SecretMechanisms.RADIUS`). **Opferaltar**
(`block/dungeon/SacrificeAltarBlock`): `offer` – Blut (drei Herzen, nur mit mehr als dreieinhalb übrig), Gold, großes Opfer; Segen
drei Minuten; `LIT = false` danach. **Wunschbrunnen** (`block/dungeon/WishingWellBlock`): `wish` – eine Münze (`CoinItem`), Wurf
0–99 plus 10 (Silber) oder 20 (Gold): unter 8 Zorn (ein Ertrunkener), unter 38 nichts, unter 63 Segen, unter 85 Heilung, sonst ein
Geschenk; `WISHES` 3 → 0. Spieltests `dungeon_special_*` (Plan, Altar, Brunnen, Bibliothek, Dunkelkammer). Vorführung: `raeume`.

## Händler, Pirscher und Ränge (3.3.2)

**Der Goblin-Händler** (`entity/dungeon/GoblinTrader`, ein `AbstractVillager` mit `CoinTrader`; Modell und Bild aus
`tools/entitygen/models/goblin_trader.py`, `GoblinTraderRenderer` mit leuchtender Laterne und Augen): Der `DungeonFurnisher` baut am
Fuß der Treppe der Ebenen 1 und 3 (`goblinFloor`) in der Ecke gegenüber dem Wiederbelebungsschrein einen Tresen aus Fässern
(`goblinStall`) und setzt den Goblin beim Erwachen des Raums dahinter (`goblin`, ohne das Zeichen der Gegner). Angebote:
`GoblinTrader.offers(floor, seed)`; unverwundbar außer im Kreativmodus und durch die Leere. **Der Schattenpirscher**
(`entity/shadow/ShadeStalkerEntity`) kommt dazu (`DungeonFurnisher.stalker`): in jeder Dunkelkammer einer, ab Ebene 2 in jeder zehnten
Kammer oder jedem zehnten Wachraum. **Dungeonränge** (`dungeon/DungeonRanks`, Anhang `dungeon_rank`, allen zugeschickt):
`DungeonWorlds.guardianFallen` ruft `DungeonRanks.fallen` (Wächter 2, Endgegner 6 + 2 je Stufe des Dungeon Masters, für alle darin und
die Zuschauer); Ränge ab 4/12/25/45/75/120 Punkten; der Titel per `TabListNameFormat` immer, per `NameFormat` in den Dungeonwelten.
**Der Wunschbrunnen**: halb Segen (Trank, Heilung, Geschenk), halb Fluch (Schwäche, Langsamkeit, Gift, Hunger, Finsternis; jeder vierte
Fluch der Zorn). **Bossleisten** (`entity/boss/BossBars`): Die Bosse melden ihre Leiste mit `BossBars.seen` statt `addPlayer` an; zweimal
je Sekunde `sync` – wer nicht in derselben Welt, nicht innerhalb von 64 Blöcken (40 senkrecht) oder nicht am Leben ist, verliert sie;
ist der Boss fort, verschwindet sie allen. **Rüstungen:** `ModEquipment.DURABILITY_FACTOR` = 2 – jeder Rüstungswerkstoff der Mod
(alle entstehen in `ModEquipment.armor`, auch über `material`) hält doppelt so lange. **Die Sanduhr am Bildschirmrand**
(`network/DungeonClockPayload`, `client/dungeon/HourglassHud`): `DungeonCollapse.tick` schickt alle zehn Ticks jedem darin und jedem,
der gerade zusieht, die Frist, die zuerst abläuft (nicht, solange alle darin im Kreativmodus sind) – Rest und Gesamtdauer in Ticks und die Art (0 Sanduhr: goldener Sand,
1 Einsturz: grauer Staub, 2 die Minuten nach dem Sieg – seit 3.3.3 zehn –: roter Sand). Die Ebene `dungeon_hourglass` (über der Schnellleiste) malt
daraus eine Sanduhr aus 12 × 22 Bildpunkten rechts in der Mitte, rechnet zwischen zwei Nachrichten selbst weiter (ein Tick = 50 ms) und
verschwindet zwei Sekunden nach der letzten (`DungeonCollapse.clock` sagt, was sie zeigt). **Stärkere Wächter:** `DungeonFurnisher`
`GUARDIAN_HEALTH` 0,25 + `GUARDIAN_HEALTH_PER_FLOOR` 0,125 je Ebene, `GUARDIAN_DAMAGE` 0,15 + `GUARDIAN_DAMAGE_PER_FLOOR` 0,075;
der Endgegner `BOSS_HEALTH` 1,0 und `BOSS_DAMAGE` 0,4 (alles als Anteil unter `DEPTH_MODIFIER`; bis 3.3.1 0,1/0,05 je Ebene und
0,6/0,25). **Hinein immer, hinaus nicht:** Ist das Fallgitter einer Wächterhalle gefallen, ruft `lockTick` alle zehn Ticks
`DungeonWorlds.admit` – wer draußen höchstens 1,7 Blöcke vor dem Gitter in dessen Breite steht, kommt anderthalb Schritte hinein (die
Halle liegt auf der Seite, auf der `DungeonRealm.room` sie findet). Spieltests `dungeon_special_rank`, `dungeon_special_goblin` (auch
die Stärke der Wächter), `dungeon_special_clock`, `dungeon_lock_in` (auch einer, der zu spät kommt), `boss_bar_range`. Vorführung:
`tiefe`.

## Das Sandgrab, Treibsand und der Bann der Wüste (3.3.3)

**Die Dungeonart** `DungeonTheme.TOMB` (Ordinalzahl 4, Welt `kingdomsatwar:dungeon_tomb`; `DungeonDimensions`: Nebel 0x2A1E10, rieselnder
Sand und Asche, Wüstenmusik): `DungeonSite` wählt sie in Wüsten und Tafelbergen (Schlund `dungeon_gate_tomb` aus `tools/dungeon_textures.py`,
das Tor mit `tomb(b)`: Obelisken, Laternen, Krüge, blaues Band, Stümpfe). `DungeonStyle` baut drei Weisen (0 Sandsteingrab, 1 Rotsandgruft,
2 Pharaonenhalle); `DungeonFurnisher` richtet die Kammern ein (0 `burialChamber`, 1 `graveGoods`, 2 `canopicHall`, 3 `embalming`,
4 `hieroglyphGallery`, 5 `library`, 6 `scarabPit`, 7 `offeringRoom`, danach `sandDrifts`); Gegner `r < 28` Mumie, `< 42` Dörrgebein,
`< 72` Skarabäus (als Schwarm, `pack` mit `Scarab.SWARM`), `< 90` Sandgeist, sonst Grabwächter; Wächter je Ebene Schakalwächter,
Minotaurus, Schakalwächter, Brutmutter, Endgegner der Sandpharao. **Die Gegner:** `entity/dungeon/monster/Scarab` (Sprung, Schwarm,
Hungerbiss) und `SandWraith` (Sandstoß: Blindheit 3 s und Rückstoß bis 7 Blöcke, Auflösen und hinter dem Ziel erscheinen); die
Endgegner `entity/miniboss/TombBossEntity` (Grundlage: `DATA_SPECIAL`, Schwung) mit `JackalWardenEntity` (Größe 1,3; `RealmArts`
Blink `shadow_leap`, Summon `scarabs`, Nova `judgement`, Vortex `sandstorm` in Rage) und `SandPharaohEntity` (Größe 1,5; Barrage
`sand_pillars`, Bind `curse` mit Verdorren, Summon `servants` (Mumien), Rift `desert_rift`, Vortex `sandstorm` in Rage); Modelle aus
`tools/entitygen/models/jackal_warden.py` und `sand_pharaoh.py`, Leisten `gui/boss_bar/jackal_warden.png` und `sand_pharaoh.png`
(`tools/bossbar_textures.py`, `deco_tomb`), Trophäe `sand_pharaoh_trophy`. **Die Beute** (`DungeonSpoils.themed(TOMB)`): der Chepesch
`khopesh` (Werkstoff `KHOPESH_MATERIAL`, Schaden 1 + 3,5 + 3, Tempo −2,5, `SWEEPING_DAMAGE_RATIO` + 0,5 als eigener Modifikator,
`Weapon(1, 5 s)` legt Schilde lahm wie eine Axt, in `ItemTags.SWORDS`) und das Skarabäus-Amulett `Accessory.SCARAB_AMULET` (+2 Leben;
`SpoilsEvents.onEffect` verwehrt Blindheit, außer sie kommt von einem Wächter, Endgegner oder Boss; `SpoilsEvents.rebirth` bei höchstens
4 Leben nach einem Treffer: Regeneration II 100 Ticks, Absorption I 200 Ticks, dann `SCARAB_PAUSE` 2400 Ticks); Bilder in
`tools/dungeon_spoils_textures.py` (`khopesh` entlang einer Leitlinie, `scarab_amulet`), plastisch per `tools/relief_models.py`.

**Treibsand** (`block/QuicksandBlock`, `TempleGear.QUICKSAND`, Bild `block/quicksand` mit 16 Bildern aus `tools/quicksand_textures.py`):
Kollision leer für Lebewesen (außer Zuschauern), sonst ein ganzer Block (Gegenstände, Pfeile, fallende Blöcke liegen obenauf; Pfadsuche
und `isInWall` sehen einen festen Block); `entityInside` bremst mit `makeStuckInBlock` (seitwärts `DRAG` 0,32, senkrecht 0,07 in
Bewegung, 0,2 im Stehen, 0,12 beim Springen mit einem Zug von 0,32 nach oben – das wirkt dort, wo die Bewegung gerechnet wird, beim
eigenen Spieler also im Spiel); steckt das Auge im Block, Schaden 1 der Art `kingdomsatwar:quicksand` (durch Rüstung und Schild, kein
Rückstoß; „… wurde vom Treibsand verschluckt“); `isViewBlocking` zeigt dann innen den Sand; Monster sehen `PathType.POWDER_SNOW`.
Rezept: 4 Sand + Wassereimer → 4. Im Sandgrab: die Skarabäengrube (zwei tief), der Abgrund unter den Bröckelplatten (`pit`, statt
Stacheln) und die Spalte unter dem Steg (`chasmCorridor`); im Fallentempel (`TrapTemple.quicksand`): x −12 … −10, z −5 … −3 am Anfang
des Pfeilgangs und die Böden beider Abgründe der Pendelhalle (je zwei tief, zusammen `QUICKSAND_BLOCKS` = 198).

**Der Bann der Wüste** (`worldgen/site/DesertWard`, wie `LabyrinthWard`): `guards` – in der ganzen Welt des Sandgrabs (auf dem
Testserver nur im Bereich eines Sandgrabs) und im Bauteil eines Fallentempels (`startsForStructure`, von Hand gebaute über `manual`);
dort brechen `BreakBlockEvent` und `EntityPlaceEvent` ab (Fackeln ausgenommen), Feuerzeug, Feuerkugeln und volle Eimer wirken nicht,
`ExplosionEvent.Detonate` lässt die Blöcke stehen, `LivingDestroyBlockEvent` bricht ab; im Sandgrab weiß es schon der eigene Client
(`BreakSpeed`), sonst springt der Block nach dem Abbauen zurück. Kreativ- und Zuschauermodus bleiben frei.

**Außerdem:** `DungeonCollapse.CONQUERED_TICKS` = 12000 (zehn Minuten); `DungeonTrader`-Preise verdoppelt, `COMPASS_PRICE` 1620
(20 Gold). Spieltests `dungeon_spoils_tomb` (Chepesch, Amulett), `temple_quicksand`, `temple_ward`, `temple_site` (zählt den Treibsand),
`dungeon_loot_themes` (eigene Beute des Sandgrabs), `miniboss_jackal_*`, `miniboss_pharaoh_*`, `dungeon_monster_*`. Vorführung:
`sandgrab`.

## Das Spinnennest (3.3.4)

**Die Dungeonart** `DungeonTheme.NEST` (Ordinalzahl 5, Welt `kingdomsatwar:dungeon_nest`; `DungeonDimensions`: Nebel 0x12160E, weiße
Asche und Sporen, Wasser 0x4A6A3A, Tropfsteinmusik; `AmbienceProfiles`: Tropfen, Flüstern, Rascheln, knarrendes Holz): `DungeonSite`
wählt sie im dunklen Wald, im Blassen Garten und in allen Dschungeln (`#is_jungle`; nach Eis, Küste/Sumpf und Wüste, vor der Schmiede);
der Schlund `dungeon_gate_nest` (Moderdunkel mit sinkenden Seidenfäden, `tools/dungeon_textures.py`), das Tor mit `nest(b)`:
Lehmziegel, Rahmen aus Schwarzeiche, Bögen aus Mangrovenwurzeln, Netze, hängende Kokons, leere Gelege, ein liegender Kokon, Knochen und
Schädel. `DungeonStyle` baut drei Weisen (0 Wurzelnest: gestampfter Lehm, Lehmziegel, Wurzelerde; 1 Seidengrotte: Tuff, Seide,
Kalzit, Decke aus Seide; 2 verlassener Stollen: Tiefenschiefer, Balken aus Schwarzeiche); `DungeonFurnisher` richtet die Kammern ein
(0 `eggChamber`, 1 `cocoonHall`, 2 `larder`, 3 `webVault`, 4 `bonePit`, 5 `silkChamber`, 6 `rootChamber`, 7 `lostCamp`, danach
`nestWebs`); die Grubenfalle hat Netze statt Stacheln, die Düse sprüht Fäden (Langsamkeit IV 3 s, Gift 2 s, 1 Schaden); Gegner `r < 22`
Spinne, `< 38` Höhlenspinne, `< 66` Spinnling (als Schwarm, `pack` mit `Spiderling.SWARM`), `< 90` Weberin, sonst Wiedergänger; Wächter
je Ebene Spinnenritter, Brutmutter, Spinnenritter, Minotaurus, Endgegner die Spinnenkönigin; die Galerieschützen sind Weberinnen.
**Die Gegner:** `entity/dungeon/monster/Spiderling` (6 Leben, Tempo 0,36, Schaden 2; Kletterer; `pounce`, `brood`; jeder dritte Biss
Gift 2 s; der Schwarm hilft sich) und `WebWeaver` (22 Leben; hält 4 bis 10 Blöcke Abstand; `web_spit` als `MonsterShot.Kind.WEB`,
`web_trap`: Netze rings um das Ziel als `TemporaryBlocks`, `TRAP_TICKS` 80; ihr Schlag verlangsamt), beide giftfest und im Netz frei,
in `#arthropod`. **Die Endgegner** (`entity/miniboss/NestBossEntity` auf `TombBossEntity`: im Netz frei, giftfest, Fäden in der Luft,
solange wach): `SpiderKnightEntity` (190 Leben, Größe 1,25, Tempo 0,29, in Rage 0,33; `RealmArts` Blink `rappel` mit Gift, Bind
`web_throw` mit `SpellFxEntity.Kind.WEB` – ein Kokon um das Ziel –, Nova `venom_thrust`, Summon `brood` (Spinnlinge), Vortex
`silk_storm` in Rage; sein Schlag vergiftet) und `SpiderQueenEntity` (200 Leben, Größe 1,8; Barrage `venom_fountains`, Bind
`web_prison`, Summon `brood`, Vortex `silk_pull`, Nova `poison_cloud` in Rage; ihr Biss Gift II 4 s, in Rage dazu Schwäche); Modelle aus
`tools/entitygen/models/spiderling.py`, `web_weaver.py`, `spider_knight.py`, `spider_queen.py` und `web_cocoon.py` (der Kokon der
Zauber), bewegt in `NestSpiderModel`, `SpiderKnightModel` und `SpiderQueenModel`; Leisten `gui/boss_bar/spider_knight.png` und
`spider_queen.png` (`deco_web`), Trophäe `spider_queen_trophy`. **Die Blöcke** (`registry/NestGear`): `silk_block` (wie Wolle, in
`#wool`; Rezept 9 Fäden, zurück 9), `spider_eggs` (`nest/SpiderEggsBlock`: braucht festen Boden; lauscht alle `LISTEN` 10 Ticks, ob ein
Spieler im Überlebens- oder Abenteuermodus bis `REACH` 3 herankommt – auch beim Berühren und Abbauen –, dann `hatch`: 2 bis 3
Spinnlinge mit dem Spieler als Ziel, der Block wird `hatched`; auf Friedlich nichts; Beute: mit Behutsamkeit ungeschlüpft sich selbst,
sonst 1 bis 2 Fäden) und `silk_cocoon` (`nest/CocoonBlock`: `hanging` unter einem festen Block oder Netz, sonst liegend längs `axis`;
ohne Behutsamkeit mit 1/6 eine Höhlenspinne; Beute: ein, zwei Dinge aus Fäden, Knochen, Leder, Pfeilen, Eisen- und Goldkörnern,
Silbermünzen, selten ein Smaragd; Rezept zwei Seidenblöcke und ein Knochen); Bilder aus `tools/nest_textures.py`, Modelle in
`datagen/NestModels` (die Eier greifen genau die Kacheln des Eierbilds). **Die Beute** (`DungeonSpoils.themed(NEST)`): der Giftzahn
`venom_fang` (`VenomFangItem`, Werkstoff `DAGGER_MATERIAL` wie der Gezeitendolch; `hurtEnemy` Gift `POISON_TICKS` 80,
`getAttackDamageBonus` + `VENOM_BONUS` 2 gegen Vergiftete; in `ItemTags.SWORDS`) und der Ring der Weberin `Accessory.WEAVER_RING`
(`SAFE_FALL` + 4; `mixin/WebBlockMixin` bricht `WebBlock.entityInside` für seine Träger ab; `SpoilsEvents.onEffect` verwehrt Gift,
außer es kommt von einem Wächter, Endgegner oder Boss); Bilder in `tools/dungeon_spoils_textures.py`, plastisch per
`tools/relief_models.py`. Spieltests `nest_eggs`, `nest_cocoon`, `nest_weaver`, `dungeon_spoils_nest`, `miniboss_spider_*`,
`dungeon_monster_*`, `site_dungeon`. Vorführung: `spinnennest`.

## Die Pilzhöhlen (3.3.5)

**Die Dungeonart** `DungeonTheme.FUNGAL` (Ordinalzahl 6, Welt `kingdomsatwar:dungeon_fungal`; `DungeonDimensions`: Nebel 0x101A1C,
Sporenblüten-Staub und weiße Asche, Wasser 0x3A6A6A, die Musik der üppigen Höhlen; `AmbienceProfiles`: Tropfen, Glitzern, knarrendes
Holz, tiefes Stöhnen): `DungeonSite` wählt sie auf Pilzinseln und in beiden alten Riesentaigas (nach dem Spinnennest, vor der Schmiede;
die Pilzinseln stehen dafür neu in `#has_site/dungeon`); der Schlund `dungeon_gate_fungal` (violettgraues Myzel mit aufsteigenden
türkisen Sporen, `tools/dungeon_textures.py`), das Tor mit `fungal(b)`: ein roter und ein brauner Riesenpilz, Leuchtkappen, Boviste,
Moos und ein Hexenring aus Pilzen. `DungeonStyle` baut drei Weisen (0 Myzelgrotte: Stein und bemooster Bruchstein, Böden aus Myzel,
Podsol und grober Erde, Bögen aus braunem Pilzblock; 1 Moosgrotte: Tuff, Moos und Basalt, Bögen aus Pilzlicht, Seelenlaternen;
2 Pilzruine: bemooste Steinziegel, Böden mit Myzel, Bögen aus rotem Pilzblock; Säulen und Balken immer aus Pilzstiel);
`DungeonFurnisher` richtet die Kammern ein (0 `giantGrove`, 1 `sporeChamber`, 2 `glowGrotto`, 3 `witchKitchen`, 4 `mushroomFarm`,
5 `mossPool`, 6 `myceliumVeil`, 7 `lostForager`, danach `fungalGrowth`); auf dem Grund der Grubenfalle liegen Boviste, die Düse sprüht
Sporen (Übelkeit 6 s, Langsamkeit II 2,5 s, 1 Schaden); Gegner `r < 32` Sporenbovist, `< 58` Schreitpilz, `< 74` Sumpfskelett, `< 88`
Schleim, sonst Zombie; Wächter je Ebene Pilzkoloss, Trollvater, Pilzkoloss, Minotaurus, Endgegnerin die Myzelmutter; die
Galerieschützen sind Sumpfskelette. Als Licht dienen die Leuchtkappen des Hains (`ModBlocks.GLOWCAP`).
**Die Gegner:** `entity/dungeon/monster/SporePuffer` (18 Leben, Tempo 0,22, Schaden 2; `spore_cloud`: `SporePuffer.spores` legt eine
`AreaEffectCloud` mit `CLOUD_RADIUS` 3 für 5 s – Übelkeit 7 s, Gift 2 s –; `spore_burst`: 3 Schaden, Stoß, Blindheit 1,5 s; stirbt er,
eine kleine Wolke) und `ShroomWalker` (30 Leben, Rüstung 4, Schaden 5; `cap_slam` vor ihm im Umkreis `SLAM_RADIUS` 2,8: 6 Schaden,
Langsamkeit II 2,5 s; `root_grab` auf 3 bis 11 Blöcke: 3 Schaden, Langsamkeit V 2,5 s; heilt alle 40 Ticks 1 auf Myzel, Moos, Podsol,
Wurzelerde und grober Erde), beide fest gegen Gift und Übelkeit. **Die Endgegner** (`entity/miniboss/FungalBossEntity` auf
`TombBossEntity`: fest gegen Gift und Übelkeit, Sporenstaub, solange wach): `FungalColossusEntity` (210 Leben, Größe 1,5, Rüstung 10,
Schaden 12, Tempo 0,25, in Rage 0,29; `RealmArts` Nova `spore_stomp` mit Übelkeit, Barrage `spore_bloom` mit Gift, Rift `root_rift`
mit Langsamkeit, Summon `puffers` (Sporenboviste), Vortex `spore_storm` in Rage; sein Schlag macht übel, in Rage auch langsam) und
`MyceliumMotherEntity` (220 Leben, Größe 1,6; Rift `mycel_rift`, Barrage `glow_bloom` mit Gift II, Bind `thread_cocoon` mit
`SpellFxEntity.Kind.WEB`, Summon `brood` (Schreitpilze), Nova `spore_nova` in Rage; ihr Schlag Gift II 4 s, in Rage dazu Schwäche);
Modelle aus `tools/entitygen/models/spore_puffer.py`, `shroom_walker.py`, `fungal_colossus.py` und `mycelium_mother.py`, bewegt in
`SporePufferModel` (bläht sich mit `xScale`/`yScale`/`zScale` auf), `ShroomWalkerModel`, `client/renderer/fungal/FungalColossusModel`
und `MyceliumMotherModel`; Leisten `gui/boss_bar/fungal_colossus.png` und `mycelium_mother.png` (`deco_fungal`), Trophäe
`mycelium_mother_trophy`. **Der Block** (`registry/FungalGear`): `puffball` (`fungal/PuffballBlock`: braucht festen Boden;
`stepOn`, `attack`, `onProjectileHit` und `fallOn` lösen `puff` aus – Übelkeit `NAUSEA_TICKS` 140 und Langsamkeit 3 s für jeden in
`REACH` 3, dann `puffed`, bis er nach `REGROW_TICKS` 240 nachwächst; `fallOn` dämpft den Sturz auf ein Fünftel wie Heu; Beute: mit
Behutsamkeit sich selbst, sonst höchstens ein brauner Pilz); Bilder aus `tools/fungal_textures.py`, Modelle in `datagen/FungalModels`.
**Die Beute** (`DungeonSpoils.themed(FUNGAL)`): die Sporenkeule `spore_club` (`SporeClubItem`, Werkstoff `DAGGER_MATERIAL`, + 4,5 und
− 3,0: 8 Schaden, langsam; `hurtEnemy` Schwäche `WEAKNESS_TICKS` 80, fällt das Ziel, `bloom`: `HEAL_SELF` 3 für den Träger, `HEAL_ALLIES`
2 für Spieler in `HEAL_RADIUS` 6; in `ItemTags.SWORDS`) und das Myzelamulett `Accessory.MYCEL_AMULET` (`MAX_HEALTH` + 2;
`SpoilsEvents.onEffect` verwehrt Übelkeit, außer sie kommt von einem Wächter, Endgegner oder Boss; `SpoilsEvents.rooted` – am Boden
auf Erde, Moos oder Myzel – heilt alle `MYCEL_TICKS` 40 um `MYCEL_HEAL` 1); Bilder in `tools/dungeon_spoils_textures.py`, plastisch per
`tools/relief_models.py`. Spieltests `fungal_puffball`, `fungal_puffer`, `fungal_walker`, `dungeon_spoils_fungal`,
`miniboss_colossus_*`, `miniboss_mother_*`, `dungeon_monster_*`. Vorführung: `pilzhoehlen`.

## Das Uhrwerk (3.3.6)

**Die Dungeonart** `DungeonTheme.CLOCKWORK` (Welt `kingdomsatwar:dungeon_clockwork`; `DungeonDimensions`: Nebel 0x221A10 von 9 bis 76,
warmes Licht 0xFFD08A, weiße Asche und Funken, Wasser 0x4A7A8A, die Musik der steinigen Gipfel; `AmbienceProfiles`: Erdgrollen,
Dampfzischen, Steinmahlen, Funken, Tropfen): `DungeonSite` wählt sie auf Gipfeln, Bergwiesen und den drei windigen Hügeln (vor der
Schmiede; die vier stehen dafür neu in `#has_site/dungeon`); der Schlund `dungeon_gate_clockwork` (glühendes Messing mit bläulich
weißen Funken, `tools/dungeon_textures.py`), das Tor mit `clockwork(b)`: zwei Zahnräder, elf Blöcke hoch, hochkant vor den
Flügelmauern (Kranz aus Kupfer mit zwölf Zähnen, Speichen und Ring aus Uhrbronze, Nabe aus Uhrwerk), zwei Schlote aus Kupfer mit
Signalfeuern, Laternen auf Bronzepfosten. `DungeonStyle` baut drei Weisen (0 Bronzewerk: Tiefenschiefer mit Uhrbronze und Uhrwerk,
Säulen aus Uhrbronze, Schlusssteine und Kapitelle aus Uhrwerk; 1 Kupferstollen: verwittertes und oxidiertes Kupfer, Steinziegel, Säulen aus
oxidiertem Kupfer; 2 Uhrensaal: Kalzit, Zifferblatt, Diorit und Quarz, Säulen aus entrindeter Dunkeleiche, Gesimse aus Uhrbronze);
`DungeonFurnisher` richtet die Kammern ein (0 `gearChamber`, 1 `pendulumHall`, 2 `clockRoom` – das Zifferblatt mit Nabe und zwei
Blitzableitern als Zeigern –, 3 `clockWorkshop`, 4 `steamChamber`, 5 `bellChamber`, 6 `musicBox`, 7 `partsStore`, danach
`clockworkTouches`); in der Grubenfalle glühen Lagerfeuer zwischen Kupfergittern, die Düse bläst Dampf (2 Schaden, Schwäche 3 s, ein
Stoß nach oben), auf dem Grund der Spalten liegen Sprungfedern; Gegner `r < 34` Aufziehsoldat, `< 60` Zahnradroller, `< 75` Skelett,
`< 88` Funkenkobold, sonst Zombie; Wächter je Ebene Messingwächter, Kettenfürst, Messingwächter, Minotaurus, Endgegner der Uhrmacher;
in den Ecken seiner Halle Standuhren, Zahnradsäulen mit Kupferlaternen, Bronzeplatten und Feuerschalen.
**Die Gegner:** `entity/dungeon/monster/ClockworkSoldier` (28 Leben, Rüstung 6, Schaden 5; `spring_lunge` auf 2,5 bis 7 Blöcke: ein
Satz, der beim ersten Kontakt Schaden + 2 macht; `gear_spin` im Umkreis `SPIN_RADIUS` 2,6: 5 Schaden und Stoß; `run_down`: `flag` für
`RUN_DOWN_TICKS` 56, dabei `RUN_DOWN_DAMAGE` 1,5-facher Schaden) und `GearRoller` (22 Leben, Rüstung 8, Schaden 4; `roll_charge` auf 3,5
bis 12 Blöcke: rollt `ROLL_TICKS` 22 geradeaus, trifft jeden einmal mit 6, stoppt an Wänden und ist dann langsam; `spark_burst` in
`SPARK_RADIUS` 3: 4 Blitzschaden und Langsamkeit III 2 s), beide fest gegen Gift. **Die Endgegner**
(`entity/miniboss/ClockworkBossEntity` auf `TombBossEntity`: fest gegen Gift und Übelkeit, Dampf, solange wach):
`BrassSentinelEntity` (210 Leben, Größe 1,4, Rüstung 12/3, Schaden 12, Tempo 0,24, in Rage 0,28; `RealmArts` Nova `steam_burst`, Rift
`saw_rift` mit `SpellFxEntity.Kind.COG`, Barrage `steam_vents` mit Säulen, Summon `rollers`, Vortex `magnet_pull` in Rage) und
`ClockmakerEntity` (220 Leben, Größe 1,5, Rüstung 10/2, Schaden 10, Tempo 0,27, in Rage 0,31; Blink `time_skip`, Bind `time_stop` mit
`Kind.BUBBLE`, Barrage `cog_rain` mit `Kind.COG` – das Zahnrad fällt `COG_FALL` 4 Ticks vor dem Einschlag aus `param` Blöcken Höhe –,
Summon `automatons`, Nova `midnight_toll` in Rage; sein Schlag Langsamkeit 2 s, in Rage dazu Schwäche); das Zahnrad zeichnet
`SpellFxRenderer.cog` (eine Scheibe mit zwölf Zähnen und Kranz, `cog.png` und `cog_rim.png` aus `tools/clockwork_textures.py`). Modelle
aus `tools/entitygen/models/clockwork_soldier.py`, `gear_roller.py`, `brass_sentinel.py` und `clockmaker.py` (gemeinsam
`clockwork_common.py`), bewegt in `ClockworkSoldierModel` (der Schlüssel dreht sich ruckweise), `GearRollerModel`,
`client/renderer/clockwork/BrassSentinelModel` (Zeiger auf dem Zifferblatt) und `ClockmakerModel` (der Zeiger seiner Uhr läuft
rückwärts, die Messingarme greifen); Leisten `gui/boss_bar/brass_sentinel.png` und `clockmaker.png` (`deco_clockwork`), Trophäe
`clockmaker_trophy`. **Der Block** (`registry/ClockworkGear`): `spring_plate` (`clockwork/SpringPlateBlock`: braucht festen Boden;
`stepOn` schleudert mit `LAUNCH` 0,92 hinauf und `FORWARD` 0,55 voran – nicht, wer schleicht, fliegt oder zuschaut, und keinen Mini-Boss
–, dann `SPRUNG` für `RELOAD_TICKS` 12; `fallOn` ohne Fallschaden; Rezept: drei Kupferbarren über Eisen, Schleim, Eisen, zwei Stück);
Bilder aus `tools/clockwork_textures.py`, Modelle in `datagen/ClockworkModels`. **Die Beute** (`DungeonSpoils.themed(CLOCKWORK)`): der
Aufziehschlüssel `wind_key` (`WindKeyItem`, Werkstoff `BRASS_MATERIAL`, + 3,5 und − 2,6: 7,5 Schaden; das Bauteil `DungeonSpoils.WIND`
zählt die Treffer, `getAttackDamageBonus` gibt beim `WINDS`. Treffer `BONUS` 6, `hurtEnemy` stößt dann fort und gibt Langsamkeit III
`SLOW_TICKS` 40; in `ItemTags.SWORDS`) und die Taschenuhr `Accessory.POCKET_WATCH` (Gürtel, `MOVEMENT_SPEED` + 4 %; trifft den Träger
ein Wesen, `SpoilsEvents.stopTime`: Langsamkeit V für `WATCH_TICKS` 40 an allen Feinden in `WATCH_RADIUS` 5 – Wächter, Endgegner und
Bosse Langsamkeit II –, dann `WATCH_PAUSE` 600); Bilder in `tools/dungeon_spoils_textures.py`, plastisch per `tools/relief_models.py`.
Spieltests `clockwork_spring_plate`, `clockwork_soldier`, `clockwork_roller`, `dungeon_spoils_clockwork`, `miniboss_sentinel_*`,
`miniboss_clockmaker_*`, `dungeon_monster_*`. Vorführung: `uhrwerk`.

## Treibsand in freier Natur (3.3.7)

**Das Feature** `worldgen/overworld/feature/QuicksandFeature` (Typ `kingdomsatwar:quicksand`; `sink`, `rim`, `floor`, `skull_chance`):
eine bis drei ineinanderliegende Ellipsen um den Ursprung (höchstens `REACH` 6 Blöcke), je nach Abstand zur Mitte `DEPTH` 3, zwei oder
ein Block tief, bündig mit dem Gelände (eine Stufe höher wird abgetragen, höchstens ein Drittel der Fläche); darunter `floor`, wo kein
fester Boden ist. Es entsteht nur auf trockenem, ebenem Boden (`Kit.ground`), nie im Wasser und nicht, wenn ein Bauteil irgendeines
Bauwerks näher als `STRUCTURE_MARGIN` 8 Blöcke liegt (`nearStructure` liest wie `VillageClearing` nur Chunks, die schon bereitstehen);
am Rand zu 16 % `rim` (wo er wachsen kann), zu `skull_chance` ein Skelettschädel. In `OverworldFeatures` (Schritt
`LOCAL_MODIFICATIONS`, mit dem Dorfabstand aller Felsen und Teiche): `standard/desert/quicksand` (Treibsand, verdorrter Busch,
Sandstein, 30 %, `rare(10)`) und `standard/swamp/quagmire` (Morast, Farn, Schlamm, 20 %, `rare(8)`) über `StandardBiomes` für Wüste,
Sumpf und Mangrovensumpf, `mist_moor/quagmire` (Morast, Farn, Torf, 25 %, `rare(5)`) im Nebelmoor. **Die Blöcke:**
`block/QuicksandBlock` bekommt eine eigene Todesart je Block (`ModDamageTypes.QUAGMIRE` „… versank im Morast“, wie der Treibsand durch
Rüstung und Schild, ohne Rückstoß), seine Partikel und Geräusche nimmt er vom Block selbst, und `animateTick` lässt hin und wieder ein
Korn von der freien Fläche springen; `TempleGear.QUAGMIRE` (`quagmire`: Schlammgeräusche, mit der Schaufel, gibt sich selbst; Rezept
vier Schlamm und ein Eimer Wasser zu vier). Bild `block/quagmire` (16 Bilder: nasser Glanz und zwei Blasen) in
`tools/quicksand_textures.py`. Spieltests `quicksand_wild` (alle drei Features: bündig, höchstens drei tief, fester Grund, nicht im
Wasser), `quicksand_quagmire`, dazu `overworld_features` und `standard_biomes`. Vorführung: `treibsand`.

## Sandstürme und wandernde Dünen (3.3.8)

**Der Sturm** `world/sandstorm/Sandstorm`: Es stürmt, wo es in der Oberwelt regnet (`level.isRaining()`), die Stelle im Freien liegt
(höchstens drei unter `MOTION_BLOCKING`) und ihr Biom im Merkmal `kingdomsatwar:has_sandstorms` steht (Wüste, die drei Tafelberge). Der
Wind (`wind(time)`) bläst jeden Tag aus einer anderen Richtung, über den Tag sanft gedreht – Server und Client rechnen ihn gleich aus der
Uhr. Einmal je Sekunde (solange es regnet und zwei Minuten danach) die Wesen bis 48 Blöcke um jeden Spieler (`lose`): im Sturm ein
flüchtiger Abzug `kingdomsatwar:sandstorm` von −75 % auf `FOLLOW_RANGE`, das Ziel fort, wenn es weiter als `LOSE_SIGHT` 8 Blöcke ist, und
Tiere und Monster ohne Ziel (nicht zahm, nicht an der Leine, kein Reiter) laufen zu einem Drittel ein Stück mit dem Wind; `c:bosses`,
`PartyBoss` und alles ab 80 Leben bleibt unberührt, draußen wird der Abzug wieder entfernt. **Auf dem Bildschirm**
`client/sandstorm/SandstormClient`: Stärke aus Regen × Anteil der Sturmbiome an neun Proben um die Kamera × Himmelslicht, ohne Tiefe
unter der Oberfläche, weich nachgeführt; `RenderFog` blendet harmonisch auf die Sicht (Böen `gust`: 10 bis 22 Blöcke, im Gewitter ein
Viertel weniger; auch `skyEnd`/`cloudEnd`), `ComputeFogColor` auf Ocker bzw. rötlich (Tafelberge), so hell wie der Dunst gerade ist;
Partikel `sand_grain` (helle Körner, schnell) und `sand_cloud` (Schwaden, mal heller, mal dunkler) aus `SandParticle`, vor allem dort,
wohin man blickt, nur im Freien; in `BiomeAmbience` heult `wind_gale` mit. Bilder `particle/sand_grain_*`, `sand_cloud_*` aus
`tools/sandstorm_textures.py`. **Die Dünenruine** `worldgen/site/DuneRuin` (`SiteKind.DUNE_RUIN`, nur Wüste, Feld 22 Chunks, Abstand 10):
`Kit.land` (Umkreis 13, höchstens 4 Höhenunterschied), `Kit.pad` 10,5; Bauweise und Zustand stehen in `data` (0 Säulenhalle, 1 Gehöft,
2 Obelisk, 3 Zisterne; 1 = zugedeckt, beim Erzeugen halb und halb); je eine Truhe `chests/site/dune_ruin` und Krüge
`dune_ruin_pot`; gewöhnlicher Sand in den Winkeln (`drifts`), verdorrte Büsche und trockenes Gras (`decorate`). `cover(b, wind)`: eine
Sicheldüne (Kamm 2,5 hinter der Mitte, Luv 14, Lee 6 steil, Flanken 13,5, Hörner 5, Höhe 7,2, verwehte Ränder) aus
`TempleGear.DRIFT_SAND` – füllt nur Luft, Pflanzen und Kakteen von unten nach oben, über dem Platz deckt die unterste Lage auch
Öffnungen zu, sonst schwebt nichts; `uncover` nimmt allen Flugsand fort; `covered` zählt ihn um die Mitte. Der **Flugsand**
(`block/DriftSandBlock`, Sand in allem: dasselbe Modell, gibt Sand, kein Gegenstand, in `supports_dry_vegetation`, `supports_cactus`,
`camel_sand_step_sound_blocks`, `triggers_ambient_desert_sand_block_sounds`). **Wandernde Dünen** `world/sandstorm/DuneShift`: Wechselt
das Regenflag von an auf aus, suchen sich um jeden Spieler (8 Chunks) die Starts der Dünenruinen in geladenen Chunks; ganz geladen,
wird eine zugedeckte zu 65 % frei, eine freie zu 45 % zugedeckt (nicht, wenn ein Spieler darin steht), mit dem Wind des Sturms; was im
Flugsand stünde, steht danach obenauf. Spieltests `dune_ruins` (alle Bauweisen: eine Truhe, Krüge, behauene Steine; zudecken ohne
Schweben, Truhe bleibt; freilegen stellt die Ruine wieder her; zugedeckt gebaut ragt die Spitze des Obelisken heraus), `dune_shift`
(der Sturm legt sich zweimal: zu, frei; über einen Spieler weht keine Düne), `sandstorm_lost`. Vorführung: `sandsturm`.

## Archäologie (3.3.9)

**Die Ausgrabung** `worldgen/site/DigSite` (`SiteKind.DIG_SITE`, Merkmal `kingdomsatwar:has_site/dig_site`: Ebene, Sonnenblumenebene,
Bergwiese, Savanne, Savannenhochebene, Wüste, Tafelberge, Königsauen; Feld 34 Chunks, Abstand 11): `Kit.land` (Umkreis 13, höchstens
3 Höhenunterschied), `Kit.pad` 13,5; der Boden steht in `data[0]` (0 Gras, 1 Sand – Wüste, 2 roter Sand – Tafelberge) und bestimmt
Schichten, Abraum und Steine. Der Schnitt reicht von x −6 bis 4 und z −4 bis 3 (im Süden eine Stufe einen tief, die Treppe im Westen),
der Grund liegt bei `FLOOR` −4: ein Mosaik 5 × 5 (Stern aus glasierter Keramik, die Südostecke unter Erde), die Grundmauer, ein
Säulenfuß, zwei Krüge (`dune_ruin_pot`) und ein Grab. Die zwölf Fundstellen `FINDS` (verdächtiger Kies bzw. Sand über
`Kit.brushable`, jede von der Grube aus zu erreichen) tragen `archaeology/dig_site`, die zwei Stellen `RARE_A`/`RARE_B`
`archaeology/dig_site_rare`. Ringsum Geländer mit Laternen, das Zelt (Wollstufen, Feldbett, Fass `chests/site/dig_site_camp`), der
Abraumhaufen mit dem Sieb, das Lagerfeuer und der Feldtisch unter einem Sonnendach mit dem Archäologen (`DESK`). `nearestOther` sucht
die nächste andere Grabung (`findNearestMapStructure`, Bekanntes übersprungen, nicht näher als 48 Blöcke). **Die Funde**
`registry/Archaeology`: `ancient_coin`, `clay_tablet` (sechs Tafeln: der Titel per `set_name` als `item_name`, die Zeilen per `set_lore`
`replace_all`; Texte `item.kingdomsatwar.clay_tablet.<n>` und `lore.kingdomsatwar.clay_tablet.<n>.<1–3>`), `crown_circlet`,
`crown_spike`, `crown_gem`, `crown_lily`, dazu die Krone `ancient_crown` und die Statuette `statuette` als `block/RelicBlock` (nach der
Blickrichtung, nur auf festem Grund). Die Krone ist `EQUIPPABLE` am Kopf ohne Rüstungsbild: Auf dem Kopf zeigt sie das Modell
`item/ancient_crown_worn` (dieselben Teile wie aufgestellt, um den Scheitel gelegt), im Inventar das Bild, sonst das plastische Bild;
das Rezept fügt die vier Bruchstücke formlos zusammen. Die Beute: gewöhnlich etwa jedes zwölfte Mal ein Bruchstück und jedes achte Mal
eine Tontafel, an den zwei besonderen Stellen zu 40 % ein Bruchstück; in der Dünenruine (`DuneRuin.relics`, drei Stellen)
`archaeology/dune_ruin`. **Der Archäologe** `entity/villager/Archaeologist` (Händler gegen Münzen wie der Dungeonhändler, unverwundbar,
bleibt; drei Gesichter, das letzte eine Frau; sein Platz ist der Feldtisch, weiter als 10 Blöcke fort wird er zurückgeholt):
`dig_map` (81) über `Trading.special` und `DigSite.nearestOther` zur Karte mit dem roten X (`item.kingdomsatwar.map.dig_site`), Pinsel
18; er kauft die alte Münze für 6, die Tontafel für 18, die Statuette für 81. Bilder `tools/archaeology_textures.py` (Gegenstände,
`block/archaeology/*`), Hauttexturen `tools/generate_villagers.py` (`archaeologist_1..3`), Spawn-Ei `tools/items_eggs.py`, plastische
Modelle `tools/relief_models.py`. Erfolge `adventure/dig_site`, `adventure/clay_tablet`, `adventure/ancient_crown`. Spieltests
`dig_site` (drei Böden: Fundstellen, der Archäologe am Feldtisch und zurück, Fass, Krüge, offener Schnitt, Mosaik; die Dünenruine mit
drei Stellen), `dig_site_finds` (Anteile der Funde, alle sechs Tafeln mit Titel und Zeilen, Pinseln), `dig_site_crown` (Rezept, Kopf,
Aufstellen), `dig_site_archaeologist` (Angebote, Verkauf einer Tontafel). Vorführung: `ausgrabung`.

## Die verschollene Expedition (3.3.10)

**Das Basislager** `worldgen/site/ExpeditionCamp` (`SiteKind.EXPEDITION`, Merkmal `kingdomsatwar:has_site/expedition`: Wald,
Birkenwald, Taiga, die alten Taigas, Ebene, Bergwiese, verschneite Ebene, Königsauen; Feld 44 Chunks, Abstand 14): `Kit.land` (Umkreis
11, höchstens 3 Höhenunterschied), die Lagerstufe in `data[0]` (1 Basislager, 2 Regen, 3 Eile, 4 das letzte), dazu Ursprung und Samen
der Spur (`data[1..5]`). Gebaut wird in Lagerkoordinaten (y 0 der erste freie Block über dem Boden; `area()` ±11, −2..6), der Boden
richtet sich nach dem Gelände (`top`/`fill`): auf Gras, Podsol und Erde gibt es ausgetretenen Boden (`trample`: Trampelpfad und grobe
Erde in weichen Flecken nach `Kit.smooth`), Schlamm (`mud`), Pfützen (`puddle`: ein Block Wasser im Boden über Schlamm, ringsum fester
Grund) und Moos auf dem Felsen. Zelte (`tent`): Satteldach aus Wollstufen, First aus Wolle, ein grünes Band in der Mitte, hinten zu;
`torn` lässt Stücke fehlen. Die Flagge ist ein stehendes Banner mit Weltkugel und Rand (`BannerPatternLayers`). Das letzte Lager
(`boulder`): ein Ellipsoid (Halbachsen 6,5, 5,5 und 4), das mit der Höhe nach vorn rückt (`inRock`, der Überhang), mit Rauschen am
Rand, darunter bis zum Boden gefüllt, oben bemoost; die Höhlung 5 × 3 × 4 mit grober Erde und Kies. Truhen: erst die Gegenstände hinein (das Kartenblatt
in der Mitte, das Tagebuch daneben), dann `setLootTable` – `chests/site/expedition` (Vorräte, Werkzeug, Karte, Fernrohr) in den
ersten drei Lagern, `chests/site/expedition_last` im letzten (genau eines der vier Bruchstücke der Krone, Gold, Edelsteine, alte
Münzen, Kristalle über `crystals`; `LeanLootModifier.EARNED`). Das Tagebuch `diary(stage)`: ein beschriebenes Buch (Autor Aldric
Weißdorn) mit `book.kingdomsatwar.expedition.<n>.page<k>` und dem Namen `.title` (`PAGES` 2, 2, 2, 3); im Basislager liegt es auf dem
Lesepult. **Die Spur** `world/expedition/ExpeditionTrails` (Level-Anhang `expedition_trails`): `plan` legt vom Basislager aus drei
weitere Lager, je 170 bis 230 Blöcke weiter (Richtung aus dem Samen, je Etappe bis 30° schwankend; liegt das Ziel im Wasser – Meer,
Fluss, Strand, Sumpf –, dreht die Expedition in Schritten von 25° ab, zuletzt auf kürzerer Etappe; am Ziel der ebenste trockene Grund
bis 8 Blöcke daneben, Höhen aus `getBaseHeight`), alles ohne geladene Chunks und immer gleich. `register` nimmt die
Spur auf, `decipher` gibt die Karte zum nächsten Lager (`Maps.explorerMap` mit `MapDecorationTypes.RED_X`, Name
`item.kingdomsatwar.map.expedition.<n>`). Jede Sekunde baut `onLevelTick` die Lager, deren Gelände (±24 Blöcke) geladen ist, auf den
gewachsenen Boden (`ground`: ohne Bäume, Gras und Schnee) mit `build` (Samen `seed * 31 + index`), und vergibt den Erfolg
`adventure/last_diary`, wer dem letzten Lager auf 8 Blöcke nahekommt. **Das Kartenblatt** `registry/Expeditions` (`expedition_note`,
Bauteil `expedition_leg`: Ursprung, Samen, Etappe; `ExpeditionNoteItem`: Rechtsklick in der Oberwelt verwandelt das Blatt in die
Karte, sonst „verblasst“). Texte `datagen/ExpeditionLang` (Blatt, Karten, Grab, vier Teile des Tagebuchs), Bild
`tools/expedition_textures.py`. Erfolge `adventure/expedition` (das Basislager finden), `adventure/last_diary`. Spieltests
`expedition_camps` (alle vier Lager: genau eine Truhe mit der richtigen Beute, Kartenblatt und Tagebuch am rechten Ort, das Schild am
Grab, die Zelte), `expedition_trail` (Planung gleich und in der Weite, die Karte mit dem roten X am zweiten Lager, das Lager entsteht,
sobald sein Gelände geladen ist), `expedition_loot` (immer genau ein Bruchstück, keins in den Vorräten, Kristalle selten). Vorführung:
`expedition`.

## Das Geisterdorf (3.3.11)

**Das Dorf** `worldgen/site/GhostVillage` (`SiteKind.GHOST_VILLAGE`, Merkmal `kingdomsatwar:has_site/ghost_village`: dunkler Wald,
Bleicher Garten, alter Birkenwald, Wald, Taiga, alte Fichtentaiga, Ebene, Nebelmoor; Feld 40 Chunks, Abstand 13): `Kit.land` (Umkreis
18, höchstens 5 Höhenunterschied), `Kit.pad` 23,5; (0, 0) ist der Brunnen. Der Boden: altes Pflaster um den Brunnen (Bruchstein,
bemooster Bruchstein, Kies), Wege zu den Türen (`onPath`: Strecken, je ein Block breit), grobe Erde und Moos nach `Kit.smooth`. Der
Brunnen fünf Blöcke tief mit Wasser über Schlamm, darüber zwei Pfosten, ein halbes Dach und eine Kette. Die Häuser (`house`):
Grund aus bemoostem Bruchstein, `Kit.timber` (Fichtenbretter zwischen Balken aus Schwarzeiche), Fensterlöcher alle drei Blöcke,
zufällige Löcher, die Tür als Loch, Satteldach aus Schwarzeiche (Traufe auf Höhe 3) mit eingesunkener Seite (`collapse`),
`Kit.crumble`, Spinnweben: das Haus des Schultheißen (Tisch, Stuhl, Bett, Truhe), die Backstube (Räucherofen in Ziegeln, Schornstein
durchs Dach, Heu, Fass, Tisch), das Wohnhaus (zwei Betten, Truhe, Blumentopf). Die Schmiede offen nach vorn mit Pultdach aus
Stufen (nach hinten ansteigend, mit Löchern), Amboss (beschädigt), Hochofen, Schleifstein, Löschtrog, Kette. Die Kapelle (x −4..4,
z −19..−8) aus Steinziegeln (bemoost nach Rauschen), Tür mit Rundbogen, hohe Fenster, ein Kreuzfenster im Norden, Schieferdach
(`gableAlongZ`) in der Mitte eingestürzt (Trümmer am Boden), Bänke (`Kit.chair`, Blick zum Altar), der Altar mit kalten Kerzen und
einer Wither-Rose im Topf, der Opferstock (`chests/site/ghost_chapel`). Der Glockenstuhl (`BELL`, x 7, y 3, z −8): zwei Pfosten,
Balken, Brett, die Glocke an der Decke (vom Boden zu läuten). Der Friedhof mit lückenhaftem Zaun, vier Grabsteinen (Mauern), Gräbern
aus grober und durchwurzelter Erde, Kerzen und einem toten Baum. Das Schild „Nebelgrund – verlassen –“ (`sign.kingdomsatwar.ghost_village.*`).
Truhen und Fass in den Häusern: `chests/site/ghost_village` (Kerzen, Faden, Knochen, Papier, ein Buch, Weizen, Flaschen,
Eisenklümpchen, Kürbiskerne, selten eine Uhr oder ein Namensschild, ein paar Münzen). **Die Geister** `entity/ghost/VillageGhost`
(`registry/Ghosts`: `village_ghost`, Spawn-Ei): `role` 0..4 (Schultheiß, Bäckerin, Schmied, Kind, Pfarrer) und `home` aus
`GhostVillage.HOMES`; unverwundbar, bleibt, ohne Schwerkraft und Zusammenstoß (`noPhysics`), ohne Schritt. `night()` (draußen
dunkel; für Tests und Vorführungen `forceNight`) bestimmt `DATA_SHOWN`: bei Tag unsichtbar, nicht zu greifen, still an seinem Platz;
nachts schwebt er um ihn (2,2 Blöcke, durch Wände), sieht Spieler an, und kommt einer auf 5 Blöcke heran (alle Minute wieder,
ansprechen geht immer), erzählt er (`begin`): drei Sätze `ghost.kingdomsatwar.<rolle>.<1–3>` im Abstand von 70 Ticks an alle in 16
Blöcken (`ghost.kingdomsatwar.says`, ein Seelenseufzer dazu). Wer am Ende in Hörweite ist, hat ihn gehört (`world/ghost/GhostStories`:
Spieler-Anhang `ghost_stories`, Bit je Geist, bleibt nach dem Tod; alle fünf: Erfolg `adventure/ghost_stories`). **Die Glocke**
`world/ghost/GhostBell`: Läutet eine Glocke (Spieler, Pfeil – `VanillaGameEvent` `BLOCK_CHANGE` an einer `BellBlock`), hören sie alle
Geister in 48 Blöcken, für die es Nacht ist; hat einer der Spieler ringsum alle fünf gehört, nimmt jeder Abschied (`farewell`: das
Lebewohl `.farewell`, 70 Ticks Aufstieg und Verblassen mit Seelenfunken, dann 12 Erfahrung und fort), alle ringsum bekommen
`adventure/ghost_rest`; sonst sagt der Pfarrer `ghost.kingdomsatwar.not_yet`. **Das Bild** `client/renderer/GhostRenderer`:
Menschen-Modell der Bürger mit den Teilen je Rolle (Mütze mit Feder, hohe Mütze und Schürze, Lederschürze, Gugel, Gewand),
`entityTranslucent`, Tönung Blauweiß mit Deckkraft 170 (beim Abschied bis 0), Licht 15, kein Schatten, eine Handbreit über dem Boden,
sacht auf und ab, das Kind auf 0,62 verkleinert; Texturen `tools/ghost_textures.py` (die Maler der Dorfbewohner, dann Blauweiß nach
Helligkeit, hohle Augen mit hellem Funken, von den Knien und am Saum abwärts verblassend), Spawn-Ei `tools/items_eggs.py`. Texte
`datagen/GhostLang`, Ort `geisterdorf`. Erfolge `adventure/ghost_village` (finden), `adventure/ghost_stories`, `adventure/ghost_rest`.
Spieltests `ghost_village` (fünf Geister mit allen Rollen und Plätzen, die Glocke, Beute in Häusern und Kapelle, das Schild),
`ghost_story` (bei Tag unsichtbar und still, nachts zu sehen; erzählt dem, der herankommt; danach gilt er als gehört), `ghost_bell`
(weit fort von den anderen Tests: zu früh geläutet bleiben sie, danach nehmen sie Abschied und vergehen, der Erfolg). Vorführung:
`geisterdorf`.

## Der Basilisk (3.4.0)

**Das Wesen** `entity/creature/basilisk/Basilisk` (`registry/Legends`: `basilisk`, Monster, 1,5 × 1,2; 70 Leben, Biss 7, Rüstung 6,
Rückstoßfestigkeit 0,7, Schritthöhe 1; 30 Erfahrung; Spawn-Ei): Ziele sind Spieler (und wer ihn verletzt). Die Phasen (`DATA_PHASE`):
`CALM`, `REARING` (20 Ticks: steht still, Zischen `entity.basilisk.rear`), `STARING` (60 Ticks), `STONE` (110 Ticks); nach dem
Starren ruht der Blick 140–220 Ticks, nach dem Stein 100–160. Beim Starren (`stare`) wirkt der Blick auf jeden Spieler und auf sein
Ziel in 18 Blöcken, im Kegel vor ihm (Skalarprodukt ≥ 0,45) und in Sicht, ausgehend von `eyes()` (vorn am Kopf, 1,0 bzw. aufgerichtet
1,3 hoch): `StoneGaze.gaze` legt je Tick einen Punkt Stein auf, zwei, wenn ein Spieler ihm in die Augen sieht (`looksInto`,
Skalarprodukt > 0,93). Die Spur (`TrailParticleOption`, Farbe `GAZE_COLOR`) und ein Schimmer aus Staub enden 1,3 bis 1,6 Blöcke vor
dem Opfer und gehen an alle Spieler außer dem Opfer selbst (`show`). Hält ein Spieler den Schild ihm entgegen (`mirrors`:
`isBlocking`, Blick zu ihm > 0,7), wirft er den Blick zurück (`reflect`): `mirrored` zählt je Tick 1 (Spiegelschild der Rüstkammer
2), alle zehn ein Schildklang und ein Punkt Abnutzung (nicht am Spiegelschild); bei `MIRROR_TICKS` (20) `petrify` – Phase `STONE`,
Erfolg `adventure/basilisk_mirror` für den Schildträger. Die anderen sehen den Blick hin und zurück (Spuren und Staub in
`MIRROR_COLOR`), der Schildträger nur ein Funkeln vor seinem Gesicht (`WAX_OFF`). Als Stein (`isStone`) ist er reglos (`isImmobile`,
kein Blick, kein Biss), nimmt `BRITTLE` (1,33) fachen Schaden, und nach Ablauf springt der Stein auf (`crumble`, Schutt). Spawnregel
`checkBasiliskSpawnRules`: unter y = 40, ohne Himmel, jeder vierte Versuch, kein anderer Basilisk in 64 Blöcken (Merkmal
`kingdomsatwar:has_basilisks`: Tropfsteinhöhlen; `add_basilisk_spawns`, Gewicht 4). Beute `entities/basilisk`: immer das Auge, 1–3
Knochen; Münzen (`drops_coins`). **Der Blick** `StoneGaze`: Anhänge `STONE_GAZE` (0–100, gespeichert, an den Spieler selbst
übertragen), `STONE_GAZE_AT` (letzter Blick), `STONE_FROZEN` (Merkzeichen für eingefrorene Wesen). Ab 25/50/75 der Zustand
`petrifying` I–III (je Stufe −15 % Gehen, −12 % Schlagtempo); bei 100 `petrified` (`StoneGaze.Petrified`: Gehen, Fliegen, Sprung
−100 %, Rückstoßfestigkeit +1; Spieler 50 Ticks, andere 80, Wesen ohne KI mit `STONE_FROZEN`), dazu kein Schlag, kein Benutzen,
`LivingIncomingDamageEvent` hält `SHELL` (ein Viertel) ab. 40 Ticks nach dem letzten Blick bröckelt alle drei Ticks ein Punkt.
Milch hilft nicht: Der Stein steckt im Anhang, die Stufe kommt im nächsten Tick wieder (und als Stein benutzt man nichts). Gefeit: Kreativ und Zuschauer, Bosse (`Hardness.isBoss`, `BossParty`),
Basilisken, Steinbilder. **Die Steinbilder** `StoneStatue` (`stone_statue`, 0,6 × 1,95): ohne KI, fest (`canBeCollidedWith`), nicht
zu schieben, gegen alles gefeit außer dem direkten Schlag eines Spielers – dann zerfällt es zu Schutt (`entity.basilisk.crumble`).
`statuePose` (verteidigend, gestürzt, fliehend, sich verbergend, entsetzt) und `look` (Wanderer, Jäger, Gelehrter, Archäologin,
Schäferin; Texturen `textures/entity/statue/stone_statue_<look>.png` aus `tools/statue_textures.py`, nach Helligkeit in Stein
umgefärbt). Bild `client/renderer/StatueRenderer`: Menschen-Modell der Bürger mit den Teilen der Gestalt, Haltung je Pose, starr.
**Das Auge** `BasiliskEyeItem` (drei Nutzungen, selten): `StoneGaze.glare(level, user, 12, 0.8, 70)` – Feinde (`Enemy`) im Kegel,
in Sicht, nicht gefeit – werden 70 Ticks zu Stein; 200 Ticks Pause; Klang `item.basilisk_eye.glare`; in der Hand plastisch
(`tools/relief_models.py`, „Rundes“: aufrecht in fremder Hand, aus eigener Sicht klein und ganz im Bild). **Das Bild**
`client/model/creature/BasiliskModel` (Geometrie `tools/entitygen/models/basilisk.py`, 128 × 128, Texturen `basilisk`,
`basilisk_glow`, `basilisk_stone`): Kreuzgang, wiegender Leib, schlängelnder Schwanz, Kopf folgt dem Blick; aufgerichtet (`spread`,
weich nachgeführt) gespreizte Kragen (zitternd), offenes Maul, gestellte Krone; Biss mit vorschnellendem Hals.
`BasiliskRenderer`: leuchtende Augen (`EyesLayer`, beim Starren doppelt), als Stein die Steintextur ohne Leuchten und eingefroren.
**Im Client** `client/basilisk/BasiliskClient`: die Steinkruste `textures/misc/stone_gaze.png` (Ebene über `CAMERA_OVERLAYS`, weich
nachgeführt, je mehr Stein desto weiter herein; ganz versteinert ein grauer Schleier), die Maus wird träge (`CalculatePlayerTurnEvent`,
bis drei Fünftel langsamer, als Stein gar nicht). **Der Brunnen** `worldgen/site/BasiliskWell` (`SiteKind.BASILISK_WELL`, Merkmal
`has_site/basilisk_well`: Ebene, Sonnenblumenebene, Bergwiese, Savanne, Savannenhochebene, Wüste, Tafelberge, bewaldete Tafelberge,
Königsauen; Feld 42 Chunks, Abstand 14): `Kit.land` (Umkreis 12, Höhenunterschied 4), `Kit.pad` 11,5 (in Sandgegenden Sandstein);
verdorrtes Land bis 12,5 Blöcke (grobe Erde, Erde, Kies, tote Büsche), Pflaster aus Steinziegeln (bemoost, rissig) mit Lücken, der
Brunnen (Brüstung, zwei Pfosten aus Schwarzeiche, Dach, Kette), der Schacht 3 × 3 hinab mit Leiter an der Nordwand, drei Stücke der
Hofmauer, ein toter Baum, das Schild (`sign.kingdomsatwar.basilisk_well.*`). Die Zisterne (x −8..8, z −1..16, Boden y = −16, Decke
y = −10; ringsum fest): unter dem Schacht das Becken, eine Rinne nach Süden, Pfeiler mit Bögen (z 3, 8, 13), Boden aus Ziegeln,
Kies, Bruchstein und Moos, Glimmflechten, Seelenlaternen, Tropfsteine, Spinnweben; im Süden das Nest (Schutt, Kies, Knochen,
Schädel) mit dem Hort (`chests/site/basilisk_hoard`: Münzen und selten ein Kristall, beschädigtes Eisenzeug, Gold, Smaragde,
Edelsteine, Kompass, Brot, Knochen, Pfeile, Laterne, Buch); zwei Steinbilder oben, fünf in der Zisterne, der Basilisk am Nest
(`LAIR`). Texte `datagen/BasiliskLang`, Ort `basiliskenbrunnen`. Erfolge `adventure/basilisk_well` (finden), `adventure/basilisk_mirror`,
`adventure/basilisk` (besiegen). Klänge `tools/audio/creature_sounds.py` (Rasseln, Zischen, Biss, Schritte, Stein schließt sich und
springt auf, das Auge). Spieltests `basilisk_gaze` (aufrichten, starren, der Stein wächst, in die Augen gesehen ganz zu Stein, er
bleibt beim Starren stehen), `basilisk_mirror` (Schild: er wird zu Stein, der Spieler nicht, der Schild nutzt sich ab, der Erfolg,
spröde, der Stein springt wieder auf), `basilisk_stone` (als Stein kein Schritt, kein Sprung, kein Schlag, ein Viertel weniger
Schaden, danach frei), `basilisk_fade` (Stufe II bei 60, der Stein bröckelt, Wesen ohne KI und wieder mit), `basilisk_eye` (nur
vorn, Abnutzung, drei Nutzungen, Pause), `basilisk_statue` (Haltung und Gestalt, fest, gefeit, ein Schlag – Schutt),
`basilisk_well` (der Bau mit Basilisk, Steinbildern, Hort und Schild). Vorführung: `basilisk`.

## Die Mimik (3.4.1)

**Das Wesen** `entity/creature/mimic/Mimic` (`registry/Legends`: `mimic`, Kategorie Monster, 0,875 × 0,875 wie eine Truhe – erwacht
1,05 hoch, `getDefaultDimensions` nach `DATA_DISGUISED`; Spawn-Ei) ist ein `TamableAnimal` (kein Futter, keine Jungen; im Frieden
verschwinden die wilden in `aiStep`, die zahmen bleiben – darum kein `notInPeaceful`): 40 Leben, Biss 6, Rüstung 6, Tempo 0,3,
Rückstoßfestigkeit 0,5, 12 Erfahrung. **Als Truhe** (`DATA_DISGUISED`, Vorgabe): `isImmobile` (keine Gedanken), `canBeCollidedWith`
(fest wie ein Block), nicht zu schieben, kein Laut; `settle()` stellt sie in die Mitte ihres Blocks, nach einer der vier Seiten, Deckel
zu (beim Erscheinen in `finalizeSpawn`, ohne Ziel nach `REST_TICKS` = 160, zahm auf Befehl). **Ihr Platz** (seit 1.1.6, `home` und
`homeYaw`): wo die Truhe stand, die sie war (`lie`). `rest`: Ohne Ziel geht sie zu Fuß dorthin und setzt sich erst dort (eine aus dem Ei hat
keinen Platz und setzt sich, wo sie ist); findet sie in `STRAY_TICKS` = 200 nicht hin, steht sie dort, sobald niemand sie und den Platz sieht
(`MimicLairs.noticed`); ist er verbaut, nimmt sie den nächsten freien in drei Blöcken. Durch Portale geht sie nicht. `lurk`: ein Spieler (nicht Kreativ oder
Zuschauer) näher als 1,9 Blöcke und auf gleicher Höhe, `LURE_TICKS` = 40 lang → `wake()` (Truhe auf, Brüllen) und `snap` (Biss aus dem
Stand, Meldung `message.kingdomsatwar.dungeon.mimic`); ebenso ein Rechtsklick ohne Gold und jeder Treffer. `betray`: alle 220–480 Ticks,
wenn jemand in zehn Blöcken ist, `EVENT_PEEK` (der Deckel hebt sich auf 0,08 – die Zungenspitze schaut heraus) und `entity.mimic.creak`;
wer den Talisman der Wahrheit trägt (`SpoilsEvents.truth`), dem schickt sie alle 25 Ticks roten Staub an die Fuge (nur ihm). **Erwacht**:
`MeleeAttackGoal`, Ziel Spieler (`NearestAttackableTargetGoal`, nur wild und nicht beim Kauen), `HurtByTargetGoal`. **Gold**
(`Items.GOLD_INGOT`, Rechtsklick): ein Barren, 60 Ticks Ruhe (`calm`: kein Biss, kein Lauern), `EVENT_MUNCH` (Deckel kaut, Wachsfunken)
und `entity.mimic.munch`; wild mit `TAME_CHANCE` (1 zu 3) zahm (`EventHooks.onAnimalTame`, Herzen, Erfolg `adventure/mimic_tame`,
`message.kingdomsatwar.mimic.tamed` und `.hint`), zahm heilt er 8. **Zahm**: `FollowOwnerGoal` (8 / 2,5 Blöcke), `OwnerHurtByTargetGoal`,
`OwnerHurtTargetGoal`, `Companions.wantsToAttack`, Herumstreifen; der Herr öffnet sie (`ChestMenu.threeRows` über `pack`, 27 Plätze,
`DATA_OPEN` – der Deckel steht offen, solange einer hineinsieht), Schleichen und Rechtsklick: `setOrderedToSit` und `settle` (zurück:
`wake`); ein Fremder, der hineingreift, wird gebissen (danach setzt sie sich nach 40 Ticks wieder hin). **Beute**: wild `entities/mimic`
(3–8 Goldkörner, 2–5 Silbermünzen, ein Goldbarren zur Hälfte, ein Edelstein zu einem Fünftel); `belly` (die Beutetafel einer
verfluchten Truhe mit ihrem Samen) wird stattdessen als Truhenbeute gewürfelt (Ort, der Sieger mit seinem Glück); zahm nur `pack`.
Gespeichert: `Disguised`, `Belly`, `BellySeed`, `Pack`, `Home`, `HomeYaw`. **Wo** (seit 1.1.4): von selbst nirgends (`checkMimicSpawnRules` lässt nur Spawner
zu). `MimicLairs` sieht alle zwei Sekunden die Truhen in drei Chunks um jeden Spieler durch und macht aus jeder vierten vollen (`chosen`,
nach Ort und Welt; bis 1.1.5 jede achte) eine Mimik (`Mimic.lie`: gleiche Stelle, gleiche Seite, Beutetafel und Samen im Bauch) – nur in den
Bauteilen eines Bauwerks (nicht in Dörfern, Burgen, Drachen- und Bosshorten, seit 1.1.6 auch nicht in dem, was selbst eine Höhle ist: `honest`,
`CAVES`, ein zerfallenes Portal ohne Himmelslicht), nicht aus der Truhe einer Spawnerkammer (`SIMPLE_DUNGEON`), nur aus einer einzelnen,
trockenen, die aufginge, keine zweite in 16 Blöcken (bis 1.1.5: 24), nie vor jemandes Augen oder näher als acht Blöcke. Im Frieden steht an
ihrem Platz wieder die Truhe (`restore`), gezähmt liegt ihre Beute im `pack` (`unpack`). **Alte Welten** (seit 1.1.6): Die Mimiken, die von 1.1
bis 1.1.3 in Höhlen erschienen, sind dort gespeichert. `MimicLairs.onJoin` lässt sie beim Laden nicht mehr hinein (`leftover`: wild, aus keiner
Truhe, nicht `isPersistenceRequired`, nicht benannt, nicht festgehalten; aus Ei, Befehl oder Werfer bleibt eine darum jetzt für immer). Die aus
1.1.4 und 1.1.5 kennen ihren Platz nicht (`adopt`): Im Bauwerk oder Dungeon ist es der, an dem sie stehen; in einer Grotte werden sie wieder die
Truhe; außerhalb jedes Bauwerks sind sie jemandem nachgerannt und verschwinden. **Der Fluch** `dungeon/DungeonBaneEvents.chest`:
Truhenmonster lässt die volle Truhe (jede dritte nach `mimic(pos)`) nicht mehr nur zubeißen – `Mimic.rise` nimmt ihr Beutetafel und
Samen, leert und entfernt sie, setzt die Mimik nach derselben Seite an ihre Stelle (bleibt, `setPersistenceRequired`), weckt sie und
lässt sie zuschnappen; Text `dungeon.kingdomsatwar.bane.mimics` „Jede dritte Truhe ist eine Mimik.“ (Truhen, die vor 3.4.1 schon gebissen
haben, bleiben zahm). Ohne den Fluch trifft es jede sechste (`stray`; von 1.1 bis 1.1.5 jede zwölfte). **Das Bild** `client/renderer/creature/MimicRenderer`: Die Truhe ist `ChestModel` von Minecraft (`ModelLayers.CHEST`)
mit dem Sprite `Sheets.CHEST_REGULAR` (zu Weihnachten `CHEST_CHRISTMAS`, wie `ChestRenderer.xmasTextures`), als Ebene `ChestShell` in
der Lage des Leibs (`body`, Modellraum → Truhe: `translate(-0,5, 1,5, 0,5)`, 180° um X), mit derselben Deckelöffnung und dem
Treffer-Aufleuchten; Schatten nach den Beinen (als Truhe keiner); die Augen leuchten (`EyesLayer`, nur bei offenem Deckel).
`client/model/creature/MimicModel` (Geometrie `tools/entitygen/models/mimic.py`, 128 × 64: Zahnfleisch und untere Zähne, Zunge in drei
Gliedern, unter dem Deckel Gaumen, obere Zähne und Augen, vier Beine): der Leib hebt sich um `LIFT` (5 Pixel) mal Beine, wippt und
schaukelt beim Rennen, die Beine wachsen (`yScale`) und trippeln im Kreuzgang, der Deckel (`lid.xRot = -lid · π/2`, wie die Truhe), die
Zunge nur bei offenem Deckel, schlackernd. Als geschlossene Truhe wird vom Modell nichts gezeichnet, im Spalt nur die Zunge; die Zähne
(Knochen `teeth` und `lid_teeth`) stehen seit 1.1.4 knapp hinter den Wänden der Truhe, vorher schimmerten sie durch. Im Client (`Mimic.tick`): Beine 0→1 (0,14 je Tick), Deckel je nach Lage – Biss 1,15 und zu,
offenes Inneres 1, als Truhe 0 (Spalt 0,08), Kauen, auf der Jagd ein Schnappen im Takt, sonst angelehnt. Texte `datagen/MimicLang`,
Klänge `tools/audio/creature_sounds.py` (Gurgeln, Zuschnappen, Brüllen, Schmerz, Tod, Trippeln, Gold kauen, Knarren), Spawn-Ei
`tools/items_eggs.py`. Erfolge `adventure/mimic` (besiegen), `adventure/mimic_tame`. Spieltests `mimic_disguise` (erscheint als Truhe,
ausgerichtet, fest; wer neben ihr steht, den beißt sie nach zwei Sekunden), `mimic_bite` (Rechtsklick ohne Gold: Biss, wach, kein
Öffnen), `mimic_rest` (ohne Ziel wieder Truhe, ausgerichtet), `mimic_tame` (Gold statt Biss, zahm, Erfolg, ihr Herr sieht hinein, wartet
als Truhe, beißt Fremde), `mimic_loot` (aus der Truhe eine Mimik mit deren Beute, die sie im Tod hergibt; die zahme nur ihr Inneres);
dazu `dungeon_bane_chests` (die verfluchte Truhe wird zur Mimik mit der Beute), `fix114_mimic_chest`, `fix114_mimic_places`,
`fix116_mimic_leftover` (alte beim Laden fort, hingestellte, benannte, zahme und die aus einer Truhe bleiben), `fix116_mimic_home` (zu Fuß zurück,
eingesperrt ungesehen, verbaut daneben), `fix116_mimic_stray` (aus 1.1.4: Bauwerk, Grotte, Höhle), `fix116_mimic_caves`. Vorführung: `mimik`.

## Die Kobolde (3.4.2)

**Das Wesen** `entity/creature/kobold/Kobold` (`registry/Legends`: `kobold`, Kategorie Monster, 0,5 × 0,85, Augenhöhe 0,62,
`notInPeaceful`; Spawn-Ei) ist ein `Monster` ohne Angriff: 14 Leben, Tempo 0,28, 5 Erfahrung. Ziele: Schwimmen, `PanicGoal` (1,5),
`AvoidEntityGoal` vor Spielern (10 Blöcke, 1,15 / 1,45, nicht Kreativ oder Zuschauer), sobald er sie `shuns` – nach einem Diebstahl oder
Schlag (`fleeTicks`, `FLEE_TICKS` = 100) jeden, sonst den, der ihn aus weniger als sechs Blöcken ansieht –, `PickpocketGoal`, `RaidGoal`,
Herumstreifen, Umsehen. Stehlen darf er nur, wenn `mayThieve`: keine Pause (`stealCooldown`), keine Flucht, Platz im Sack und
`EventHooks.canEntityGrief` (die Spielregel `mobGriefing`). **Der Sack** ist ein `SimpleContainer(9)` mit höchstens `SACK_LIMIT` = 32
Stück (`stash`: was nicht hineinpasst, fällt herunter); `sackChanged` meldet über `DATA_LOOT` die Menge (die Größe des Sacks im Bild) und
über `DATA_TORCH` die erste Fackel darin (`TORCH_FIRE`, `TORCH_SOUL`, `TORCH_COPPER` – die trägt er in der Hand). Gespeichert als `Sack`;
mit Beute `requiresCustomPersistence`. **Raub** (`RaidGoal`): `findPrize` sucht in ±8 Blöcken (Höhe −2 … +3) Fackeln (Merkmal
`kingdomsatwar:kobold_torches`: Fackel, Seelen- und Kupferfackel samt Wandfackeln) und Erz (`#c:ores`) mit einer freien Seite (nicht das
unter seinen Füßen) und nimmt von den drei nächsten das erste, an das er herankommt (`canReach`: waagerecht unter 1,7, Höhe −1,2 … +2,6 –
eine Fackel höher als drei Blöcke über dem Boden nicht) oder zu dem ein Weg führt (der letzte Knoten höchstens einen Block daneben); nach
400 Ticks gibt er auf. Eine Fackel nimmt er sofort (`takeTorch`: Block weg, `GameEvent.BLOCK_DESTROY`, in den Sack, `EVENT_SNATCH`), am
Erz hackt er `DIG_TICKS` = 50 lang (`DATA_DIGGING`, `EVENT_HIT` je Schlag, `destroyBlockProgress` 0–9, Klang), dann `mineOre`:
`Block.getDrops` ohne Werkzeug in den Sack, `LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK`, an der Stelle Stein, Tiefenschiefer
(`#c:ores_in_ground/deepslate`) oder Netherrack (`#c:ores_in_ground/netherrack`). **Taschendiebstahl** (`PickpocketGoal`): der nächste
Spieler in 16 Blöcken, den er bestehlen kann (`canRob`: nicht Kreativ oder Zuschauer, mit etwas aus `kingdomsatwar:kobold_loot` im
Inventar – die drei Fackeln, `#minecraft:coals`, `#c:raw_materials`, `#c:ores`), höchstens 600 Ticks und 24 Blöcke weit; dabei
`DATA_PROWLING` (geduckt, kein Laut, keine Schritte). `isWatchedBy` (Blickrichtung mal Richtung zu ihm über 0,5 und freie Sicht) hält ihn
an („Ochs am Berg“); näher als 1,6 Blöcke `rob`: aus einem zufälligen Platz 2–6 Fackeln oder 1–3 Stück, seit 1.0 Beta 9 ohne Meldung –
er zwickt (`kingdomsatwar:kobold_pinch`, genau `PINCH` = 1 Leben, durch Rüstung und Schild, ohne Rückstoß und ohne Schwierigkeitszuschlag)
und lacht dreckig (`entity.kobold.cackle`); Flucht, 300–600 Ticks Pause. **Schläge**: jeder Treffer setzt `fleeTicks`,
einer von einem Spieler zur Hälfte `spill` (ein halbes Häufchen fällt heraus); im Tod `dropCustomDeathLoot` mit dem ganzen Sack, dazu
`entities/kobold` (0–3 Goldkörner, eine Silbermünze zu einem Viertel). Spawnregel `checkKoboldSpawnRules`: höchstens y = 40, ohne
Himmel, jeder zweite Versuch, weniger als drei in 48 Blöcken, sonst wie ein Monster (aus Spawnern nur wie ein Monster); Merkmal
`kingdomsatwar:has_kobolds` = `#minecraft:is_overworld`, `add_kobold_spawns` (Gewicht 10, zu ein bis zwei). **Das Bild**
`client/renderer/creature/KoboldRenderer` (auf 0,8 verkleinert, Schatten 0,3, `EyesLayer` mit `kobold_glow.png`; `Anim.follow` glättet
Sack, Schleichen, Hacken und Tragen), `client/model/creature/KoboldModel` (Geometrie `tools/entitygen/models/kobold.py`, 48 Quader,
128 × 64 bei doppelter Auflösung: Kittel mit ausgefranstem Saum, Strick, Kragen, Beutel, Arschleder und Riemen, Kopf mit Stupsnase,
Fledermausohren aus drei Stufen, Mütze in drei Gliedern mit Glöckchen, Arme und Beine in je zwei Gliedern mit Krallen, Sack, Schwanz mit
Quaste; die Hacke zweimal – `pick` in der rechten Hand nur beim Hacken, sonst `pick_belt` im Gürtel): Gehen, Schleichen (geduckt, Arme
und Ohren vor), Tragen (der linke Arm seitlich angewinkelt), Hacken (Arm hoch, Schlag im Takt von `EVENT_HIT`), Zugreifen
(`EVENT_SNATCH`: der rechte Arm schnellt vor), Sack nach der Menge (Breite 0,55 + 0,5 · Füllung, Höhe und Tiefe 0,5 + 0,55 · Füllung),
Mütze, Ohren und Schwanz wippen. Die **Fackel** (`torch` am linken Unterarm, drei Flammen `torch_fire`, `torch_soul`, `torch_copper`, nach
`DATA_TORCH` sichtbar, flackernd über `yScale`) steht immer aufrecht: Ihre Drehung ist die Umkehrung der Kette Leib · Arm · Unterarm
(`Quaternionf.rotationZYX(…).rotateZYX(…)`, dann `conjugate().getEulerAnglesZYX`). Texte `datagen/KoboldLang`, Klänge
`tools/audio/creature_sounds.py` (Brabbeln, Kichern, Zugreifen, Schmerz, Tod, Trippeln, Hacken), Spawn-Ei `tools/items_eggs.py`. Erfolg
`adventure/kobold` („Haltet den Dieb!“: einen Kobold erwischen). Spieltests `kobold_torch` (die Fackel am Boden holt er sich und trägt
sie, die hoch oben nicht), `kobold_ore` (Eisenerz wird Stein, Tiefenschiefer-Eisenerz Tiefenschiefer, das rohe Eisen ist im Sack),
`kobold_pickpocket` (wer ihm den Rücken kehrt, dem stiehlt er etwas, dann flieht er), `kobold_watch` (solange man ihn ansieht, stiehlt er
nicht; kaum schaut man weg, greift er zu), `kobold_loot` (im Tod fällt der Sack heraus; ohne Beute darf er verschwinden, mit nicht).
Vorführung: `kobold`.

**Jede Art von Dungeon** (`command/KawPlaces`): `DUNGEONS` hält zu jedem `DungeonTheme` einen Ort `dungeon_<art>` (`dungeonId`: `gruft`,
`schmiede`, `eisgewoelbe`, `versunkener_tempel`, `sandgrab`, `spinnennest`, `pilzhoehle`, `uhrwerk`; Namen in `datagen/PlaceLang`) auf dem
Bauwerk der Dungeoneingänge. `/locate` kennt keine Art, darum sucht `dungeonOf` selbst: Die Eingänge liegen im Raster von
`random_spread` (Abstand 58 Chunks), also geht die Suche Ring um Ring (bis `DUNGEON_RINGS` = 30) über die Zellen um den Spieler; je Zelle
`RandomSpreadStructurePlacement.getPotentialStructureChunk` und `isStructureChunk` (die Sperrzone um die Königsburgen), dann das Biom an
der Oberfläche in der Mitte des Chunks (`NestLocator.surfaceBiome` mit dem Klimasampler der Welt – billig, ohne Chunk): Passt es nicht
zu den Biomen des Bauwerks oder gibt `DungeonSite.theme` (jetzt öffentlich) eine andere Art, geht es weiter. Erst für die übrigen
(höchstens `DUNGEON_CHECKS` = 24) erzeugt `start` den Anfang des Bauwerks und liest die Art aus dem ersten `SitePiece` (`data(0)`) – das
Biom am Tor kann vom Biom in der Chunkmitte abweichen. Der nächste Treffer im ersten Ring mit einem Treffer gewinnt; das Ziel ist die
Mitte seines Umrisses, `tp` bringt einen wie bei `dungeon` vor das Tor. Spieltest `kaw_dungeon_kinds` (jede Art hat ihren Ort in der
Oberwelt auf dem Bauwerk der Eingänge und kommt in einem seiner Biome vor).

## Der Yeti (3.4.3)

**Das Wesen** `entity/creature/yeti/Yeti` (`registry/Legends`: `yeti`, Kategorie Monster, 1,4 × 2,45, Augenhöhe 2,05, `notInPeaceful`;
Spawn-Ei) ist ein `Monster`: 60 Leben, Tempo 0,26, Angriff 8, Rückstoß 1,2, Rüstung 4, Rückstoßfestigkeit 0,6, Spürweite 32, Stufen
bis 1, 25 Erfahrung. Ziele: Schwimmen, `RoarGoal`, `ThrowGoal`, `MeleeAttackGoal` (1,2), Herumstreifen, Umsehen; Ziel Spieler (nur in
Sicht), Soldaten, wer ihn trifft. **Brüllen** (`RoarGoal`): wen er als Ziel hat und noch nicht gewarnt hat (`warned`, die UUID), weiter
als 4,5 Blöcke und in Sicht – stehen bleiben, `roar` (`EVENT_ROAR`, `entity.yeti.roar` laut, danach 400 Ticks Pause), `ROAR_TICKS` = 44
lang hinsehen, bei den Schlägen auf die Brust stiebt Schnee aus dem Fell. **Wurf** (`ThrowGoal`): Pause vorbei, Ziel 6 bis 24 Blöcke weit
und in Sicht, er steht auf dem Boden – `EVENT_GRAB`, nach `RIP` = 8 Ticks `rip` (ein `IceChunk` über dem Kopf, `DATA_HOLDING`, Splitter
des Bodens, Glasklirren), bei `RELEASE` = 26 `hurl` (`IceChunk.lob` auf die Füße des Ziels, Kraft 0,85–1,45 nach der Weite,
`EVENT_THROW`, `entity.yeti.throw`), danach 50–100 Ticks Pause; bricht der Wurf ab, zerfällt der Brocken. **Schlag**: `doHurtTarget`
mit `EVENT_SLAM` (beide Fäuste hoch und herab). `canFreeze` nein (dazu `#minecraft:freeze_immune_entity_types` und
`#minecraft:powder_snow_walkable_mobs`), Feuer (`#minecraft:is_fire`) × `FIRE_WEAKNESS` = 1,5; im Schneesturm alle 20 Ticks
`STORM_SPEED` (+25 % Grundtempo). Spawnregel `checkYetiSpawnRules`: nicht im Frieden, unter freiem Himmel auf
`kingdomsatwar:yeti_ground` (Schnee, Eis, Gletschereis, Fels der Oberwelt), kein anderer Yeti in 64 Blöcken; im Schneesturm jeder
dritte Versuch (auch im Hellen, nur die Regeln jedes Wesens), sonst jeder achte und wie ein Monster (dunkel genug); Merkmal
`kingdomsatwar:has_yetis` (Frostgipfel, vereiste Gipfel, Zackengipfel, verschneite Hänge, Eiszapfen), `add_yeti_spawns` (Gewicht 8,
einzeln). Beute `entities/yeti` (1–3 Eisbrocken, 0–4 Schneebälle), Münzen über `kingdomsatwar:drops_coins`. **Der Eisbrocken**
`IceChunk` (`ice_chunk`, Kategorie Verschiedenes, 0,7 Würfel, nicht gespeichert): gehalten (`DATA_HELD`) folgt er `held` (über dem Kopf,
0,3 vor der Mitte), nach 120 Ticks zerfällt er; geworfen fliegt er mit `GRAVITY` 0,05, Yetis trifft der Brocken eines Yetis nicht;
beim Aufschlag `entity.ice_chunk.shatter`, Packeis-Splitter, Schnee und Flocken, und jeder in `RADIUS` = 1,4 (+0,8) nimmt
`CHUNK_DAMAGE` = 7 (`thrown`), Langsamkeit II für 3 s und friert (`setTicksFrozen` 180). Der kleine Brocken eines Spielers
(`IceChunkItem`, `ice_chunk`, bis 16 im Stapel, 10 Ticks Pause, wie ein Schneeball geworfen: 1,15 schnell) trifft nur, was er berührt:
4 Schaden, Langsamkeit I, frieren 100; trifft er einen Yeti, gibt es `adventure/yeti_return`. **Das Bild** `YetiRenderer` (Schatten 1,0,
`EyesLayer` mit `yeti_glow.png`), `YetiModel` (Geometrie `tools/entitygen/models/yeti.py`, 64 Quader, 256 × 128 bei doppelter
Auflösung: Fell in Büscheln wie Dachziegel, Mähne und Zotteln mit ausgefransten Enden, Raureif und Eiszapfen, nacktes blaugraues Gesicht,
Hände und Sohlen): schweres Stapfen (der Leib wiegt sich, die Arme schwingen weit), Atmen; Brüllen (bis 0,8 s die Unterarme quer vor der
Brust, abwechselnd schlagen die Fäuste zu – `yRot` dreht die Oberarme nach innen –, dann die Arme hoch und auseinander, der Kopf in den
Nacken, das Maul auf); Wurf (bücken, über dem Kopf – `holding` über `Anim.follow` –, nach vorn); Schlag. `IceChunkRenderer`: ein
Packeisblock (0,8, aus der Hand eines Spielers 0,42), im Flug überschlagen. **Schneesturm** `world/snowstorm/Snowstorm.at`: es regnet
in der Oberwelt (`Sandstorm.raging`), die Stelle liegt höchstens drei Blöcke unter der Oberfläche, Biom in
`kingdomsatwar:has_snowstorms` und kalt genug für Schnee. Im Client `client/snowstorm/SnowstormClient` (wie der Sandsturm): Stärke aus
neun Proben im Abstand von zwölf Blöcken, gedämpft unter Dach und unter der Erde, weich nachgeführt; Dunst weiß-bläulich, Sicht
`sight` 24 → 10 nach den Böen (`gust`), im Gewitter ein Viertel weniger; Teilchen `snow_flurry` (Flocken) und `snow_drift`
(Schneestaub, nah vor der Kamera blasser) aus `SnowParticle`, mit dem Wind von `Sandstorm.wind`; der Wind (`wind_gale` in
`BiomeAmbience`) heult so stark wie der stärkere der beiden Stürme. Texte `datagen/YetiLang`, Klänge `tools/audio/creature_sounds.py`
(Schnaufen, Brusttrommeln und Brüllen, Knurren, Tod mit Fall in den Schnee, schwere Schritte, der Wurf, zerschellendes Eis), Spawn-Ei
`tools/items_eggs.py`, Eisbrocken `tools/yeti_textures.py`. Erfolge `adventure/yeti` (besiegen) und `adventure/yeti_return`.
Spieltests `yeti_throw` (er warnt, wirft, der Getroffene nimmt Schaden, wird langsamer und friert), `yeti_cold` (auf Pulverschnee, ohne
einzusinken oder zu frieren; Feuer anderthalbfach), `yeti_return` (der Eisbrocken eines Spielers trifft, verlangsamt, der Erfolg
kommt). Vorführung: `yeti`.

## Das Mammut (3.4.4)

**Das Wesen** `entity/creature/mammoth/Mammoth` (`registry/Legends`: `mammoth`, Kategorie Kreatur, 2,0 × 2,9, Augenhöhe 2,4; Spawn-Ei)
ist ein `AbstractChestedHorse` wie Esel und Urelch: Leben 64–76 und Tempo 0,18–0,22 je Tier (`randomizeAttributes`, die Jungen aus
beiden Eltern), Sprungkraft 0,5, Angriff `TRAMPLE_DAMAGE` = 10, Rückstoß 2, Rüstung 4, Rückstoßfestigkeit 0,8, Spürweite 24, Stufen bis
1,5; zähmen wie ein Pferd mit `getMaxTemper` = 150, Futter und Zucht wie beim Pferd, kein Aufbäumen (`canPerformRearing`). Ziele
(`addBehaviourGoals` statt der Pferdepanik): Schwimmen, `ChargeGoal` (nur wilde Große ohne Reiter, mit Ziel: Kopf runter – `DATA_CHARGING`
–, `trumpet`, mit 1,9 hinterher; in Reichweite `doHurtTarget` mit Rückstoß und `EVENT_STOMP`, dann 50–80 Ticks Pause; höchstens 200
Ticks, bis 28 Blöcke), Panik nur für Kälber, Locken mit Heu, Weizen und Pferdefutter; Ziel per `HurtByTargetGoal` (nur wilde Große) mit
`setAlertOthers`, gerufen werden nur wilde große Mammuts. **Reiten**: `canAddPassenger` gesattelt 2, sonst 1; `mobInteract` setzt einen
zweiten Spieler hinter den ersten (`doPlayerRide`); `getPassengerAttachmentPoint` vorn 3,2 hoch und 0,42 vor der Mitte (auf dem Buckel,
der Blick geht über den Kopf), hinten 2,98 und 0,2 dahinter. **Ansturm** statt Sprung: Mit dem Spieler am Zügel bewegt sein Client das
Tier – dort `executeRidersJump` → `rush` (Schub 7 × Kraft × Tempo nach vorn, `stampede` = `STAMPEDE_TICKS` = 20, `stampedeCooldown` =
`STAMPEDE_COOLDOWN` = 60, im Ansturm `getRiddenInput` nur vorwärts und `getRiddenSpeed` × 1,8); der Server erfährt es über
`handleStartJump` → `startTrampling` (dieselben Zeitgeber, `EVENT_STOMP`, Trompete). Ohne Spieler (`stampede`, im Test) beides auf dem
Server. Solange `stampede` läuft, prüft der Server (`trample`) jeden Tick ein Feld vor dem Tier (Hitbox + 0,5, 1,1 nach vorn): Feinde
(`isFoe`: `Enemy`, oder ein `Mob`, der das Mammut oder seinen Reiter angreift; nie Spieler, nie Mammuts, nie die Reiter) nimmt es je
einmal mit 10 Schaden und schleudert sie hoch und weg (`stomp`: Erdbrocken, `entity.mammoth.stomp`); bei `STAMPEDE_GOAL` = 3 in einem
Ansturm gibt es `adventure/mammoth_stampede` für den Reiter. Die Zeitgeber laufen in `tick` auf beiden Seiten (der Sprungbalken zeigt die
Pause über `getJumpCooldown`). `canFreeze` nein (dazu `#minecraft:freeze_immune_entity_types`, `#minecraft:powder_snow_walkable_mobs`,
`#minecraft:can_equip_saddle`). Spawnregel `checkMammothSpawnRules`: auf Schnee, Erde oder `#animals_spawnable_on`, hell; Merkmal
`kingdomsatwar:has_mammoths` (verschneite Ebene, verschneite Taiga, Hain, Eiszapfen), `add_mammoth_spawns` (Gewicht 3, 2–4). Beute
`entities/mammoth` (3–5 Rindfleisch, gebraten wenn es brennt, 2–5 Leder, 0–2 Knochen). Ereignisse `EVENT_TRUMPET` = 105,
`EVENT_STOMP` = 106. **Das Bild** `MammothRenderer` (Schatten 1,4, Kälber nach `ageScale`), `MammothModel` (Geometrie
`tools/entitygen/models/mammoth.py`, 88 Quader, 256 × 256 bei doppelter Auflösung: Schultern, Mitte und Kruppe fallen ab, Buckel und
Rückenkamm dunkel, Fransen um Bauch, Brust und Wangen, Schädel mit Kuppe und Schopf, die Augen an den vorderen Ecken, behaarter Rüssel
in drei Gliedern, Stoßzähne in fünf Gliedern (`tusk_l` … `tusk_l_tip`), Sattel auf dem Buckel mit Decke und Gurten, Packtaschen mit
Seil): Passgang (die Beine diagonal, der Leib wiegt sich), Rüssel, Ohren und Schwanz pendeln; Grasen (`getEatAnim`), Ansturm (Kopf
runter, Rüssel eingerollt, über `Anim.follow`), Trompeten (Rüssel hoch), Stampfen (vorn aufbäumen, herabkrachen); `saddle` und `bags`
nur, wenn es sie trägt, die Stoßzähne nicht bei Kälbern. Texte `datagen/MammothLang`, Klänge `tools/audio/creature_sounds.py`
(Grollen, Trompeten aus Horn und rauer Stimme, Quieken, Tod mit Fall, Tritte, Stampfen, Fressen), Spawn-Ei `tools/items_eggs.py`. Erfolge
`adventure/mammoth` (zähmen) und `adventure/mammoth_stampede`. Nebenbei: Reisende (`traveler`) sitzen jetzt richtig auf Reittieren
(`ridingOffset` wie die anderen Menschen). Spieltests `mammoth_ride` (aufsitzen mit leerer Hand, zwei Reiter hintereinander, kein dritter,
ohne Sattel nur einer, mit Truhe 15 Plätze), `mammoth_stampede` (trampelt Zombies nieder, keinen Spieler und nicht den Reiter; drei auf
einmal bringen den Erfolg), `mammoth_herd` (die Herde greift den Angreifer an, nicht das zahme Mammut und nicht das Kalb), `mammoth_cold`
(auf Pulverschnee, ohne einzusinken oder zu frieren). Vorführung: `mammoth`.

## Die Riesenschildkröte (3.4.5)

**Das Wesen** `entity/creature/giantturtle/GiantTurtle` (`registry/Legends`: `giant_turtle`, Kategorie Wasserkreatur, 2,2 × 1,3,
Augenhöhe 0,8; Spawn-Ei) ist ein `AbstractNautilus` wie der Nautilus: zähmbar, sattelbar, mit Inventar (schleichend
Rechtsklick), im Wasser lenkt der Blick des Reiters auch auf und ab, und die Sprungtaste ist der Flossenschlag des Nautilus (`dash`, im
Wasser 1,2, an Land 0,5, 40 Ticks Pause). Leben 60, Tempo 1,15, Rüstung 8, Härte 2, Rückstoßfestigkeit 0,6, Stufen bis 1;
`SmoothSwimmingMoveControl` (85, 10), `AmphibiousPathNavigation`, atmet unter Wasser. Ziele: `HideGoal` (im Panzer liegen bleiben),
Panik 1,8, Zucht, Locken mit Seegras und Seetang, `ReturnToWaterGoal` (gestrandet ins nächste Wasser bis zwölf Blöcke, nicht mit
Reiter), Schwimmen, Schauen. **Zähmen** (`mobInteract`, nur wilde Große): jedes Seegras oder jeder Seetang zähmt mit 1 zu
`TAME_CHANCE` = 5 (`EventHooks.onAnimalTame`, Herzen oder Rauch), sonst wie beim Nautilus (zahm: verletzt heilt das Futter, sonst
Zucht; die Jungen erben den Besitzer). **Panzer**: Trifft sie ein Wesen und trägt sie niemanden, `hide` – `DATA_HIDING`, `HIDE_TICKS` =
100 (jeder Treffer beginnt sie neu), `EVENT_HIDE` = 107 (Blasen oder Staub), `entity.giant_turtle.hide`; solange nimmt sie nur `HIDE_DAMAGE` = 0,3 des Schadens
(außer `#bypasses_armor`), rührt sich nicht (`isImmobile`) und klingt dumpf. **Reiten**: `canAddPassenger` gesattelt 2, sonst 1;
`getPassengerAttachmentPoint` 1,42 hoch, vorn 0,14, hinten 0,38 dahinter; `getRiddenSpeed` im Wasser 0,034, an Land 0,03 × Tempo;
in `tick` bekommt jeder Spieler auf ihr den Atem des Nautilus (der Nautilus gibt ihn nur dem ersten), und wer lenkt, bekommt
`adventure/giant_turtle_dive`, sobald sie mit ihm `DIVE_DEPTH` = 20 Blöcke unter dem Meeresspiegel taucht (`deepDown`). Spawnregel
`checkGiantTurtleSpawnRules`: im Wasser, 2 bis 25 unter dem Meeresspiegel (`IN_WATER`); Merkmal `kingdomsatwar:has_giant_turtles`
(warmes, laues und tiefes laues Meer, Korallenküste), `add_giant_turtle_spawns` (Gewicht 2, einzeln). Wilde verschwinden wie der
Nautilus, wenn kein Spieler in der Nähe ist, zahme bleiben. Beute `entities/giant_turtle` (1–3 Seegras; nur durch Spieler mit 35 % – je Stufe
Plünderung 10 % mehr – ein Schildpatt). Dazu `#minecraft:can_equip_saddle` und `#minecraft:aquatic`. **Das Bild** `GiantTurtleRenderer`
(Schatten 1,3; im Wasser kippt der ganze Leib mit dem Blick nach oben oder unten; `hiding`, `swimming` und `dash` gleiten über
`Anim.follow`), `GiantTurtleModel` (Geometrie `tools/entitygen/models/giant_turtle.py`, 42 Quader, 256 × 256 bei doppelter Auflösung:
hoher Panzer in Stufen mit Rand und Bauchpanzer, gefeldert mit hellen Nähten, selten Seepocken und Algen; breiter Kopf mit Hakenschnabel,
Kiefer und den Augen an den vorderen Ecken; lange Vorderflossen in zwei Gliedern, kurze Hinterflossen; Sattel mit Decke, zwei Sitzen
und Seilen): im Wasser große, langsame Flossenschläge, die Spitzen schwingen nach, im Flossenschlag schneller und weiter; an Land
stemmt sie die Flossen in den Sand und schiebt sich vorwärts; im Panzer sind Kopf, Flossen und Schwanz eingezogen; `saddle` nur
gesattelt. Texte `datagen/GiantTurtleLang`, Klänge `tools/audio/creature_sounds.py` (Atmen, Zischen, Tod, Schwimmen, Flossenschlag,
bereit, Fressen, Kriechen, Panzer; Ordner `sea`), Spawn-Ei `tools/items_eggs.py`. Erfolge `adventure/giant_turtle` (zähmen) und
`adventure/giant_turtle_dive`. Spieltests `giant_turtle_tame` (Seegras zähmt irgendwann, wird gegessen, Besitzer und Erfolg),
`giant_turtle_ride` (zwei Reiter, kein dritter, der erste lenkt, der zweite sitzt dahinter, beide atmen; „Abgetaucht“ nur für den,
der lenkt), `giant_turtle_hide` (zurückziehen, der zweite Schlag trifft keine halb so hart, danach kommt sie wieder heraus),
`giant_turtle_seas` (Wasserkreatur, in den warmen Meeren). Vorführung: `giant_turtle`.

## Die Zentauren (3.4.6)

**Das Wesen** `entity/creature/centaur/Centaur` (`registry/Legends`: `centaur`, Kategorie Kreatur, 1,3 × 2,45, Augenhöhe 2,2; Spawn-Ei)
ist ein `PathfinderMob` mit `RangedAttackMob`: Leben 40, Tempo 0,28, Angriff 6 (der Huftritt), Rückstoß 1,2, Rüstung 4,
Rückstoßfestigkeit 0,4, Spürweite 32, Lockweite 10, Stufen bis 1,1; verschwindet nie (`removeWhenFarAway`), keine Leine
(`canBeLeashed`), 8 Erfahrung. Den Bogen
bekommt er schon beim Erschaffen (fällt wie beim Skelett selten mit der Beute). Gestalt `DATA_VARIANT` (0–4: Fuchs, Rappe, Schimmel,
Falbe, Schecke; Rappe und Falbe sind Frauen, die Stimme etwas höher), zufällig in `finalizeSpawn`; der Erste einer Gruppe
(`SpawnGroupData` `BandData`) ist `leader`. Der Kopf dreht sich bis 105° gegen den Leib (`getMaxHeadYRot`): Das Modell teilt das auf
Hüfte und Kopf auf. **Ziele**: Schwimmen; `HorseArcherGoal` (mit Ziel und Bogen: alle 8–15 Ticks ein neuer Punkt auf einem Kreis von
elf Blöcken um das Ziel, 0,75 rad weiter in Reitrichtung, Tempo 1,2 bzw. 1,4 unter sechs Blöcken, manchmal die Richtung wechseln;
ohne Sicht oder über 24 Blöcke direkt hin; unter `KICK_REACH` = 3 `kick`; spannen 20 Ticks, `SHOT_INTERVAL` = 30 Pause, bis 26
Blöcke); Locken mit goldenen Karotten; `RideOutGoal` (der Anführer reitet etwa alle ein, zwei Minuten zu einem Punkt bis 28 Blöcke
weit, Tempo 1,45; auf Befehl `rideOut` jeder – erst auf festem Boden, sonst bis zu 20 Versuche); `FollowBandGoal` (nicht der Anführer: zu
ihm oder zur Mitte des Trupps, wenn weiter als sieben Blöcke; ab 16 Blöcken Tempo 1,5); Herumstreifen, Schauen. **Ziele im Kampf**:
`HurtByTargetGoal` (Schaden von Zentauren zählt nicht) mit `setAlertOthers` und dem Horn (`soundHorn`, höchstens alle zehn
Sekunden); `DefendFriendGoal` (jede halbe Sekunde: wer einen Freund in 24 Blöcken in den letzten fünf Sekunden angegriffen hat oder, wenn
es ein Monster ist, von ihm angegriffen wurde – nie Spieler, Verbündete, Bosse); `NearestAttackableTargetGoal` auf `Mob` mit `isPrey`
(`Enemy`, nicht `NeutralMob`, nicht `#c:bosses`, nicht im Wasser, bis `HUNT_RANGE` = 20). **Schießen** (`performRangedAttack`): Pfeil
wie beim Skelett (`ProjectileUtil.getMobArrow`, nicht aufzuheben), Tempo 1,8, Streuung nach Schwierigkeit; er hält vor (die letzte
Bewegung des Ziels mal Abstand/2,2); kein Schuss, wenn ein Verbündeter in der Linie steht (`allyInLineOfFire`). **Huftritt**: `kick`
– Navigation aus, `EVENT_KICK` = 108 (Aufbäumen im Modell), Wiehern; nach sieben Ticks `doHurtTarget`, wenn das Ziel noch in vier
Blöcken ist; `KICK_COOLDOWN` = 50. **Freunde**: eine Menge von UUIDs (gespeichert als `Friends`); eine goldene Karotte (`mobInteract`,
nicht für den, den er gerade angreift) nimmt den Spieler bei allen Zentauren in `BAND_RANGE` = 24 auf, `EVENT_FRIEND` = 109 (Herzen),
`entity.centaur.gift`, Erfolg `adventure/centaur_friend`; Zentauren und Freunde sind Verbündete (`considersEntityAsAlly`) – auf sie
zielt keiner; schlägt ein Freund einen Zentauren (`hurtServer`), streicht ihn `betrayedBy` bei allen in 36 Blöcken, bevor der Trupp sich
wehrt. Erlegt ein Zentaur ein Wesen, das einen Freund im Visier hatte (`killedEntity`), bekommt der Freund
`adventure/centaur_rescue`. Ohne Anführer in der Nähe wird alle fünf Sekunden der mit der kleinsten Kennung Anführer. Spawnregel
`checkCentaurSpawnRules`: auf `#animals_spawnable_on`, hell; Merkmal `kingdomsatwar:has_centaurs` (Savanne, Savannenhochebene,
zerzauste Savanne), `add_centaur_spawns` (Gewicht 2, 3–4). Beute `entities/centaur` (0–2 Pfeile, 0–2 Leder). Klänge: Summen, Stöhnen,
Tod, Kriegshorn, Lachen (`tools/audio/creature_sounds.py`, Ordner `beast`), Hufschlag `entity.horse.step`/`gallop`, Bogen wie bei
Minecraft. **Das Bild** `CentaurRenderer` (Schatten 0,9; fünf Bilder `textures/entity/centaur/<gestalt>.png`; `ItemInHandLayer` für
den Bogen, `ArmedEntityRenderState`), `CentaurRenderState` (`aim` und `gallop` gleiten über `Anim.follow`, `draw` aus der Spannzeit,
`kick` als `AnimationState`), `CentaurModel` (Geometrie `tools/entitygen/models/centaur.py`, 52 Quader, 256 × 128 bei doppelter
Auflösung; was eine Gestalt nicht trägt – Zöpfe, Bart –, ist in ihrem Bild durchsichtig): Schritt diagonal, Galopp paarweise mit
gebeugten Knien und wiegendem Leib, der Schweif hebt sich; der Mensch dreht sich in der Hüfte (55 % des Blicks), im Galopp leicht
vorgebeugt; im Anschlag beide Arme nach vorn, die Zughand an der Sehne; beim Treten bäumt sich der Leib um die Hinterhand auf, die
Vorderhufe schlagen, der Mensch bleibt aufrecht; `translateToHand` über Leib, Rumpf und Arm (die Arme sind um ihren Drehpunkt
gebaut). Texte `datagen/CentaurLang`, Spawn-Ei `tools/items_eggs.py`. Erfolge `adventure/centaur_friend` und
`adventure/centaur_rescue`. Spieltests `centaur_band` (der Trupp hilft dem Angegriffenen), `centaur_shoot` (jagt einen Zombie und
trifft ihn mit Pfeilen), `centaur_kick` (der Huftritt, bevor ein Pfeil gespannt ist), `centaur_friend` (die Karotte macht den ganzen
Trupp zum Freund, sie verteidigen ihn, „Rückendeckung“, nach dem Verrat wendet sich der Trupp gegen ihn), `centaur_steppe` (Kreatur in
Trupps in den Savannen, Gestalt, Bogen, Anführer, bleibt). Vorführung: `centaur`.

## Das Trüffelschwein (3.4.7)

**Das Wesen** `entity/creature/trufflepig/TrufflePig` (`registry/Legends`: `truffle_pig`, Kategorie Kreatur, 0,8 × 0,85, Augenhöhe
0,6; Spawn-Ei) ist ein `TamableAnimal`: Leben 14, Tempo 0,26, Lockweite 10. Gestalt `Variant` (0 rotbraun, 1 schwarz, 2 gefleckt;
zufällig in `finalizeSpawn`, Ferkel nach einem Elternteil), synchron dazu `DATA_DIGGING`. Ziele: Schwimmen, Panik (1,35),
`SitWhenOrderedToGoal`, `TruffleHuntGoal` (3), Paaren, Locken mit braunen Champignons (`isPigFood`), `FollowOwnerGoal` (1,15; 8 → 2,5
Blöcke), Eltern folgen, Umherstreifen, Umschauen. **Zähmen** (`mobInteract`): ein brauner Champignon an ein wildes, erwachsenes Schwein
– mit 1 : `TAME_CHANCE` = 3 zahm (`EventHooks.onAnimalTame`, Ereignis 7 = Herzen, sonst 6 = Rauch; der Auslöser `tame_animal` gibt
`adventure/truffle_pig`); der Herr mit leerer Hand schaltet `setOrderedToSit` um; sonst `Animal.mobInteract` (Paaren zahmer Schweine,
Ferkel füttern). `getBreedOffspring`: Gestalt eines Elternteils, bei zahmen Eltern derselbe Herr. **Trüffelgrund** (`isTruffleGround`):
ein Bodenblock aus `#dirt`, `#grass_blocks` oder `#moss_blocks` (seit 26.x gehört Gras nicht mehr zu `#dirt`), nicht Wurzelerde, darüber
Luft oder Ersetzbares (Gras, Laubstreu), und waagrecht daneben ein Stamm (`#logs`) auf solchem Boden mit einer Krone (`hasCrown`: über
dem Stamm nach höchstens 14 Blöcken aus Stamm und Luft Laub). **Die Suche** (`TruffleHuntGoal`): ist `truffleCooldown` abgelaufen
(nicht als Ferkel, sitzend, reitend, in Panik oder in der Luft), sucht es in ±`SEARCH_RANGE` = 10 waagrecht und −4…+3 senkrecht eine
zufällige Stelle (keine: 400 Ticks warten), schnüffelt (`EVENT_SNIFF` = 110, `entity.truffle_pig.sniff`), läuft hin (1,15), wühlt
`DIG_TICKS` = 50 Ticks (`DATA_DIGGING`, alle zwölf Ticks `entity.truffle_pig.dig`, im Zuschauer Erdkrumen vor dem Rüssel) und gräbt aus
(`unearth`): Bruchpartikel (`levelEvent` 2001), der Boden wird Wurzelerde (nur wenn Wesen die Welt verändern dürfen,
`EventHooks.canEntityGrief` – sonst bleibt die Stelle), `EVENT_FOUND` = 111 (Freudensprung),
`entity.truffle_pig.find`. Zahm fällt eine Trüffel heraus (mit 1 : 6 zwei), der Herr in 32 Blöcken bekommt `adventure/truffle_find`,
die nächste Suche in 2400–4800 Ticks; wild frisst es sie (`generic.eat`), die nächste in 4000–8000. Abgebrochen (unerreichbar nach 200
Ticks, nach 400 Ticks, sitzen, Panik): in 300 Ticks noch einmal. Alle 8–20 Sekunden schnüffelt es so (nicht beim Wühlen, nicht im
Sitzen). Gespeichert: `Variant`, `TruffleCooldown`. Spawnregel `checkTrufflePigSpawnRules` (auf `#animals_spawnable_on`, hell); Merkmal
`kingdomsatwar:has_truffle_pigs` (Wald, Birkenwald, alter Birkenwald, dunkler Wald, Blumenwald), `add_truffle_pig_spawns` (Gewicht 3,
1–2). Beute `entities/truffle_pig` (1–2 Schweinekoteletts, im Feuer gebraten). Stimme: die eines gewöhnlichen Schweins
(`SoundEvents.PIG_SOUNDS` für `PigSoundVariants.SoundSet.CLASSIC`, die Ferkel mit den Ferkelklängen), Tonhöhe 0,88; eigene Klänge
Schnüffeln, Wühlen, Freudenquieken (`tools/audio/creature_sounds.py`, Ordner `beast`). **Die Trüffel** `truffle` (Essen 2/0,4,
Beschreibung) und das **Trüffelragout** `truffle_ragout` (Essen 10/0,8, 1,6 Sekunden, Regeneration I für 200 Ticks, gibt die Schüssel
zurück, Stapel 1; formloses Rezept Trüffel + brauner Champignon + Ofenkartoffel + Schüssel); Marktpreise `trade/MarketPrices` 2 Trüffel
für 5 Bronze, ein Ragout für 4; beide plastisch in der Hand (`tools/relief_models.py`: die Trüffel bei den runden Dingen, das Ragout beim
Essen), Bilder `tools/truffle_textures.py`. **Das Bild** `TrufflePigRenderer` (Schatten 0,55; drei Bilder
`textures/entity/truffle_pig/<gestalt>.png`; Ferkel nach `ageScale`), `TrufflePigRenderState` (`dig` und `sit` gleiten über
`Anim.follow`, `sniff` und `found` als `AnimationState`), `TrufflePigModel` (Geometrie `tools/entitygen/models/truffle_pig.py`, 37
Quader, 128 × 64 bei doppelter Auflösung; das Geschirr ist ein eigener Knochen, sichtbar nur zahm): Trab im Diagonalschritt, Ohren und
Ringelschwanz zucken; beim Wühlen geht der Kopf tief, der Rüssel bohrt, die Vorderbeine spreizen sich; beim Schnüffeln hebt sich der
Rüssel und zuckt; beim Fund ein Sprung vorn und der Kopf hoch; im Sitzen knicken die Hinterbeine ein. Texte `datagen/TrufflePigLang`,
Spawn-Ei `tools/items_eggs.py`. Erfolge `adventure/truffle_pig` (zähmen), `adventure/truffle_find` (der Fund des eigenen Schweins) und
`adventure/truffle_ragout` (das Ragout essen; Ziel). Spieltests `truffle_pig_tame` (Champignons zähmen, Erfolg, Sitzen ohne Suche,
Ferkel zahmer Eltern), `truffle_pig_find` (an einer gebauten Eiche: es wühlt, die Trüffel fällt heraus, Wurzelerde, „Schwarzes Gold“,
die nächste Suche in Minuten), `truffle_pig_wild` (wild frisst es sie; kein Grund an einem Pfeiler ohne Laub oder im Stein),
`truffle_pig_ragout` (Rezept, sättigt, heilt, Schüssel, „Feinschmecker“, Marktpreis), `truffle_pig_forest` (Kreatur in den Wäldern,
nicht in der Ebene, Gestalt, Leine). Vorführung: `truffle_pig`.

## Der Bluthund (3.4.8)

**Das Wesen** `entity/creature/bloodhound/Bloodhound` (`registry/Legends`: `bloodhound`, Kategorie Kreatur, 0,7 × 0,95, Augenhöhe
0,75; Spawn-Ei) ist ein `TamableAnimal`: Leben 20 (zahm 32, `applyTamingSideEffects`), Tempo 0,3, Angriff 5, Spürweite 32, Lockweite
10. Gestalt `Variant` (0 schwarzloh, 1 leberloh, 2 rot; Welpen nach einem Elternteil), synchron dazu `DATA_TRAILING`. Ziele:
Schwimmen, Panik bei Feuer und Ähnlichem (`TamableAnimalPanicGoal`), Sitzen, Anspringen (0,4), Nahkampf (1,2), `TrailGoal` (5),
`FollowOwnerGoal` (10 → 2 Blöcke), Paaren (nur zahme, nicht sitzend), Locken mit Fleisch, Umherstreifen, Umschauen; Zielwahl: wer den
Herrn angreift, wen der Herr angreift, wer ihn angreift, und zahm (nicht sitzend) Banditen in der Nähe (`BanditEntity`, nicht
`isCaptive`); `wantsToAttack` schont Creeper, Rüstungsständer, zahme Tiere und Spieler, die der Herr nicht verletzen darf.
**Zähmen** (`mobInteract`): Fleisch (`#meat` ohne verdorbenes) an einen wilden, erwachsenen Hund – mit 1 : `TAME_CHANCE` = 4 zahm
(`EventHooks.onAnimalTame`, Ereignis 7, sonst 6; danach sitzt er; der Auslöser `tame_animal` gibt `adventure/bloodhound`); zahm heilt
Fleisch (2 je Nährwert), der Herr mit leerer Hand schaltet das Sitzen um. **Die Fährte** (`takeScent`, der Herr mit einem Steckbrief,
`Bounty.WANTED`): `EVENT_SNIFF` = 112, `entity.bloodhound.sniff`; ist die Bande in `Gangs` noch gejagt (`WAITING` oder `CAMPED`, der
Steckbrief nicht erledigt, in der Oberwelt), merkt er sich ihre Nummer und das Lager (`TrailGang`, `TrailCamp`), steht auf, bellt,
Meldung `message.kingdomsatwar.bloodhound.trail`, Erfolg `adventure/bloodhound_trail` – sonst winselt er (`…cold`). `TrailGoal`
(Bewegung und Blick; zahm, mit Fährte, nicht sitzend, ohne Ziel, der Herr lebt in derselben Welt und ist näher als `LOST` = 48):
alle fünf Sekunden liest er die Bande neu (das Lager rückt, wenn es entsteht; ist die Jagd vorbei, endet die Fährte mit Winseln);
waagrecht näher als `ARRIVE` = 18 am Lager schlägt er an (`EVENT_BAY` = 113, `entity.bloodhound.bay`, laut), der Herr in 48 Blöcken
bekommt `…found` und `adventure/bloodhound_camp`, die Fährte ist zu Ende; ist der Herr weiter als `LEAD` = 16 zurück, bleibt er stehen,
schaut nach ihm und bellt alle 2,5–4 Sekunden; sonst läuft er alle zwei Sekunden (oder am Ziel) das nächste Stück (`STRIDE` = 14 Blöcke
zum Lager, Höhe aus `MOTION_BLOCKING_NO_LEAVES`; der erste erreichbare Weg geradeaus, ±35° oder ±70°, sonst einfach geradeaus; Tempo
1,2) und schnüffelt alle 2,5–4,5 Sekunden. Im Zuschauer fallen beim Laufen mit der Nase am Boden rostrote Krümel (`DustParticleOptions`
0xA0442E). Gespeichert: `Variant`, `TrailGang`, `TrailCamp`. Spawnregel `checkBloodhoundSpawnRules` (auf `#animals_spawnable_on`,
`#grass_blocks` oder `#snow`, hell); Merkmal `kingdomsatwar:has_bloodhounds` (Taiga, verschneite Taiga, alte Kiefern- und
Fichtentaiga), `add_bloodhound_spawns` (Gewicht 2, 1–2). Keine Beute (`entities/bloodhound` leer). Stimme: die eines großen Wolfs
(`SoundEvents.WOLF_SOUNDS` für `WolfSoundVariants.SoundSet.BIG`, Welpen mit den Welpenklängen; auf der Fährte statt Hecheln Schnüffeln),
Tonhöhe 0,82; eigene Klänge Geläut und Schnüffeln (`tools/audio/creature_sounds.py`, Ordner `beast`). **Das Bild** `BloodhoundRenderer`
(Schatten 0,5; drei Bilder `textures/entity/bloodhound/<gestalt>.png`; Welpen nach `ageScale`), `BloodhoundRenderState` (`trail`,
`sit` und `angry` gleiten über `Anim.follow`, `sniff` und `bay` als `AnimationState`), `BloodhoundModel` (Geometrie
`tools/entitygen/models/bloodhound.py`, 37 Quader, 128 × 64 bei doppelter Auflösung; das Halsband ist ein eigener Knochen, sichtbar nur
zahm): schwerer Trab im Diagonalschritt, die Ohren schwingen, zahm wedelt die Rute; auf der Fährte streckt sich der Hals nach vorn
unten, die Nase pendelt am Boden, die Rute steht hoch; im Angriff Kopf vor, Maul auf; im Sitzen knicken die Hinterbeine ein; beim
Schnüffeln zuckt die Nase; beim Geläut geht der Kopf hoch, das Maul weit auf. Texte `datagen/BloodhoundLang`, Spawn-Ei
`tools/items_eggs.py`. Erfolge `adventure/bloodhound` (zähmen), `adventure/bloodhound_trail` (am Steckbrief schnüffeln lassen) und
`adventure/bloodhound_camp` (bis ins Lager; Ziel). Spieltests `bloodhound_tame` (Fleisch zähmt, verdorbenes und Knochen nicht, mehr
Leben, Sitzen, Welpen zahmer Eltern), `bloodhound_scent` (die Fährte einer gejagten Bande, keine bei einer zerschlagenen, keine von
einem Fremden; sie endet, wenn die Jagd vorbei ist), `bloodhound_trail` (im großen Prüffeld 40 Blöcke bis zum Lager: er läuft voraus,
wartet auf den Herrn, läuft weiter, schlägt an, „Gestellt!“), `bloodhound_bandit` (zahm stellt er einen Banditen, wild nicht),
`bloodhound_taiga` (Kreatur in den Taigas, nicht in der Ebene, Gestalt, Leine). Vorführung: `bloodhound`.

## Die Brieftaube (3.4.9)

**Das Wesen** `entity/creature/pigeon/CarrierPigeon` (`registry/Legends`: `carrier_pigeon`, Kategorie Kreatur, 0,45 × 0,5,
Augenhöhe 0,42; Spawn-Ei) ist ein `CompanionBird` (wie Rabe und Eule: geht am Boden, segelt in der Luft, `SoaringBird`): Leben 6
(zahm 10), Tempo 0,22, Flug 0,5 Blöcke je Takt, kreist 7 Blöcke weit in 8 Blöcken Höhe, lieber lange am Boden (25–85 Sekunden), landet
auf festem Boden, Zäunen und Mauern (nicht im Laub). Gestalt `Variant` (0 blaugrau 60 %, 1 weiß 15 %, 2 braun 25 %). Wild flattert sie
auf, wer aufrecht näher als 3 Blöcke kommt; geduckt frisst sie Körner (`#parrot_food`) aus der Hand und wird mit 1 : 3 zahm (Ereignis 7,
`adventure/carrier_pigeon`); zahm folgt sie (fliegt nach, landet daneben), sitzt auf Rechtsklick mit leerer Hand, Körner heilen sie.
Sie kämpft nicht (`targetSelector` leer, `wantsToAttack` nein). Synchron `DATA_CARGO` (0 nichts, 1 Brief, 2 Bündel). **Die Post**
(`PigeonPost`, Anhang `pigeon_post` an der Oberwelt): Rechtsklick des Herrn mit einem Stück aus `#kingdomsatwar:pigeon_mail` (Papier,
Buch und Feder, beschriebenes Buch, Karte, `#bundles`) – nur in der Oberwelt – schickt `OpenPigeonPayload` (Taube, Hand, das Stück, die
anderen Spieler ohne Zuschauer mit Entfernung, −1 in einer anderen Welt; niemand da: Meldung `…nobody`); `PigeonScreen` (Briefbogen
`textures/gui/pigeon_letter.png` aus `tools/pigeon_textures.py`, je Mitspieler ein Kärtchen mit Gesicht, Name, Entfernung und Flugzeit,
zwei Spalten, mit dem Mausrad mehr) schickt `SendPigeonPayload` (Taube, Hand, Empfänger); `PigeonPost.send` prüft alles noch einmal
(Herr, nicht unterwegs, höchstens 12 Blöcke, Post in der Hand, der Empfänger da), nimmt ein Stück und ruft `dispatch`: eine Reise
(`Flight`: Nummer, Herr und Empfänger mit Namen, Gestalt, Name der Taube, das Stück, Abschnitt, fällig, Geduld, woher sie kommt,
Träger) im Abschnitt `OUTBOUND`, fällig nach `DEPART_TICKS` = 50 + Flugzeit (`travel`: Weg ÷ 1,1, 100 bis 6000 Takte), Geduld
`PATIENCE` = 24000 Takte; die Taube steigt mit dem Röhrchen (Bündel: Beutel) auf (`Errand.DEPART`, durch alles hindurch, unverwundbar
außer gegen `#bypasses_invulnerability`, nicht gespeichert) und verschwindet nach 50 Takten oder kurz bevor sie die tickende Gegend
verlässt; Meldung `…sent`, Erfolg `adventure/pigeon_send`. **Unterwegs** (alle 20 Takte, `LevelTickEvent` der Oberwelt): Ist eine Reise
fällig und der Empfänger in der Oberwelt, entsteht die Taube neu (Gestalt, Name, Herr) 16 (10, 6) Blöcke vor ihm aus der Richtung des
Absenders, wo die Sicht frei ist (sonst zwei Blöcke vor ihm) und fliegt an (`Errand.ARRIVE`, Abschnitt `DELIVERING`); vor ihm in
Brusthöhe (`perch`; spätestens nach 400 Takten) gibt sie ihm das Stück (Inventar, sonst vor die Füße; Meldung `…delivered`, Erfolg
`adventure/pigeon_receive`, der Herr bekommt `…arrived`) und fliegt heim (`HOMEWARD`, leer, fällig nach dem Rückweg). Ist der Empfänger
nicht da, sieht sie alle 10 Sekunden nach; ist die Geduld aus, kehrt sie mit der Post um (`…not_found`). Daheim fliegt sie ebenso bei
ihrem Herrn an (`HOMECOMING`), gibt ihm Unzugestelltes zurück (`…returned`, sonst `…home`) und ist wieder eine gewöhnliche Taube.
Verschwindet eine Taube im Anflug (Spieler fort, Gegend entladen), geht die Reise einen Abschnitt zurück und sie kommt 5 Sekunden später
wieder; stirbt sie unterwegs (nur mit Gewalt), fällt die Post herab. Spawnregel `checkPigeonSpawnRules` (auf `#animals_spawnable_on`,
`#substrate_overworld`, Sand oder Stein, hell); Merkmal `kingdomsatwar:has_carrier_pigeons` (Ebene, Sonnenblumenebene, Bergwiese),
`add_carrier_pigeon_spawns` (Gewicht 4, 2–4); Beute: 0–1 Feder. Klänge: Gurren, Flügelklatschen, Schmerz, Tod
(`tools/audio/creature_sounds.py`, Ordner `beast`). **Das Bild** `CompanionBirdRenderer` mit `PigeonModel` (Schatten 0,25; drei Bilder
`textures/entity/carrier_pigeon/<gestalt>.png`; Geometrie `tools/entitygen/models/carrier_pigeon.py`, 26 Quader, 64 × 48 bei doppelter
Auflösung; `CompanionBirdRenderState.tame` und `cargo`): fast waagrecht mit voller Brust, die Flügel hängen angelegt senkrecht an den
Flanken (die Unterseite mit den Binden außen), beim Gehen nickt der Kopf, beim Gurren bläht sich der Kropf (eigener Knochen), sie
verbeugt sich zweimal und fächert den Schwanz; schnelle Schläge in der Luft; Fußring (`ring`, nur zahm), Briefröhrchen (`capsule`,
linkes Bein) und Beutel (`pouch`, rechtes Bein) je nach Fracht. Texte `datagen/PigeonLang`, Spawn-Ei `tools/items_eggs.py`. Netz:
Protokoll 27. Spieltests `pigeon_tame` (Körner zähmen nur geduckt, Brot nicht, mehr Leben, Sitzen, kein Angriff), `pigeon_mail` (was sie
trägt, Röhrchen oder Beutel, Flugzeiten), `pigeon_deliver` (losschicken, unverwundbar und nicht gespeichert, beim Empfänger ankommen,
das Buch übergeben, heimkehren als gewöhnliche Taube; beide Erfolge), `pigeon_return` (der Empfänger geht: sie wartet, kehrt um und
bringt das Bündel zurück), `pigeon_plains` (Kreatur auf den Ebenen und Bergwiesen, nicht in der Taiga, Gestalt). Vorführung: `pigeon`.

## Der Nekromant (3.5.0)

**Das Wesen** `entity/miniboss/NecromancerEntity` (`registry/Foes` – die neuen Gegner von 3.5 –: `necromancer`, Kategorie Monster,
0,7 × 2,1, Augenhöhe 1,85, mit `Attributes.SCALE` 1,15; Spawn-Ei im Reiter „Legenden“) ist ein `Monster` und `MiniBoss`
(`MiniBossCore`, grüne Leiste, 120 Erfahrung): Leben 180, Rüstung 6 (Härte 1), Stab 7, Tempo 0,25 (Rage 0,29), Rückstoßfestigkeit
0,6; Untoter (`#minecraft:undead`, nicht in `c:bosses`). Er hält Abstand (`KeepDistanceGoal`: über 13 Blöcke oder ohne Sicht geht er
heran, unter 5,5 weicht er zurück, dazwischen steht er; wer ihm auf 2,4 Blöcke nahe kommt, bekommt den Stab, Ereignis 123 – in Rage mit
Verdorren). Synchron `DATA_POSE` (Totenruf, Seelenblitz, Griff, Schattenschritt, Seelenernte). Seine **Toten** sind Diener des Kerns
(`ModEntities.ZOMBIE`/`SKELETON`, nie Kinder, alter Helm gegen die Sonne, `BoneCaller.SUMMON_TAG`: keine Beute, keine Erfahrung); sie sind
seine Verbündeten (`considersEntityAsAlly`): Seine Seelenblitze fliegen durch sie hindurch (`MonsterShot.canHitEntity` lässt seit 3.5.0
die Verbündeten des Werfers aus), ihre Pfeile tun ihm nichts. **Die Gräber**: `setGraves` (gespeichert als `Graves`) – der Totenacker
trägt beim Bau alle 26 ein. **Künste** (`MiniSpecial`): `raise` (Totenruf, Gewicht 4, wenn höchstens 3 (Rage 5) Tote wandeln): ein
grüner Zauberkreis unter ihm, Warnkreise über drei (Rage vier) Gräbern nahe dem Ziel (2,5 bis 13 Blöcke, frei, in 18 Blöcken um ihn;
aus den sechs nächsten gelost; ohne Gräber Stellen im Boden rings um das Ziel), 24 Takte Totenfeuer und aufbrechende Erde, dann liegen
die Toten 1,7 Blöcke tief (reglos, ohne Schwere, unverwundbar, ohne zu ersticken) und werden in 20 Takten herausgehoben; danach gehen sie
los (Ziel gesetzt) – höchstens 5 (Rage 7) zugleich; `bolt` (Seelenblitz, Gewicht 5, 3,5 bis 22 Blöcke mit Sicht): drei Kugeln
`MonsterShot.Kind.NECRO` (grünes Totenfeuer, 6 Schaden, Rage 7, Verdorren und Schwäche 3 Sekunden) aus der Knochenhand, auf das Ziel
vorgehalten; `grasp` (Griff der Toten, Gewicht 4): Warnkreis (2,2) unter dem Ziel, nach 18 Takten fünf Knochenhände (`SpellFx SPIKE`),
7 Schaden und Langsamkeit V 2¼ Sekunden; `blink` (Schattenschritt, Gewicht 6, unter 4,5 Blöcken): nach 6 Takten 7 bis 12 Blöcke vom Ziel
fort (fester Boden, frei, höchstens 22 Blöcke von daheim); `harvest` (Seelenernte, nur in Rage, Gewicht 3, ab zwei Toten): er schwebt,
seine Toten stehen gebannt, Seelenfeuer strömt 30 Takte lang zu ihm, dann zerfallen sie und jeder heilt ihn um 8. Mit seinem Tod
vergehen die Toten, über den Gräbern steigen Seelen auf. Klänge vom Magier (tiefer), Beute: Knochen, grüne Kerzen, Goldmünzen, selten ein
Schädel und ein Edelstein, `hearts(1)`. **Das Totenfeuer**: eigenes Teilchen `necro_flame` (`BossParticle.NECRO_FLAME`, aufrecht,
leuchtend; acht Bilder aus `tools/necro_textures.py`). **Das Bild** `NecromancerRenderer` (Geometrie `tools/entitygen/models/necromancer.py`,
46 Quader, 128 × 128 bei doppelter Auflösung; Leuchtbild für Augen, Runen, Seelenlicht, Knochenhand, Stabfeuer und Seelengefäß): Den Stab
hält er immer aufrecht (aus den Winkeln von Arm und Unterarm gerechnet), das Feuer flackert, der Umhang weht; im Schlaf über den Stab
gebeugt; Haltungen der Künste (in der Seelenernte schwebt er). Bossleiste `necromancer` (Bildnis und Schattenrauch aus
`tools/bossbar_textures.py`, grüner Rauch und Funken). **Der Totenacker** `worldgen/site/Graveyard` (`SiteKind.GRAVEYARD`, zuletzt
gebaut; Verteilung 40/13; Merkmal `has_site/graveyard`: dunkler Wald, Blasser Garten, Wald, Birkenwald, Taiga, alte Kiefern-Taiga, Ebene,
Nebelmoor; `/kaw structure totenacker`, Boss `nekromant`): eine Fläche (Halbmesser 20,5) im Gelände, die Mauer 27 × 28 aus Bruchstein mit
Pfeilern, das Tor im Süden (Seelenlaternen, Gitterbogen), der Kiesweg, 26 Gräber (Grabstein, Schrägstein, hoher Stein oder Holzkreuz;
Grabhügel aus Wurzelerde und grober Erde; Kerzen, Schädel, Blumen), Seelenlaternen auf Pfählen, drei tote Bäume, der Ritualkreis
(Seelenerde, schwarze Ziegel, grüne Kerzen) und die Gruft (Tiefenschiefer, Giebeldach mit Schädel; Sarkophag, Urnen, Kerzen, zwei
Seelenlaternen, die Truhe `chests/site/graveyard_crypt`), das Schild „Hier ruhen die Vergessenen“. Erfolge `adventure/graveyard` und
`bosses/necromancer` (bei den Mini-Bossen). Spieltests `necromancer_graves_rise` (drei Tote aus den Gräbern: erst reglos in der Erde,
dann frei auf ihrem Grab, mit Helm, ohne Beute, auf das Ziel), `necromancer_harvest` (die Toten zerfallen, er heilt um 8 je Toten),
`necromancer_blink` (danach gut sechs Blöcke fort), `necromancer_graveyard` (der Nekromant schläft im Ritualkreis, Heimplatz, kennt alle
Gräber; Grabhügel und Platz über jedem Grab; eine Truhe, ein Schild) und bei den Mini-Bossen `necromancer_raise`, `…_bolt`, `…_grasp`.
Vorführung: `necromancer`.

## Der Zyklop (3.5.1)

**Das Wesen** `entity/miniboss/CyclopsEntity` (`registry/Foes`: `cyclops`, Kategorie Monster, 1,8 × 3,7, Augenhöhe 3,35, nicht im
Friedlichen; Spawn-Ei im Reiter „Legenden“) ist ein `Monster` und `MiniBoss` (`MiniBossCore`, gelbe Leiste, 120 Erfahrung): Leben 240,
Rüstung 6 (Härte 2), Keule 12 (Rückstoß 1,6, Reichweite `getAttackBoundingBox(1.7)`), Tempo 0,25 (Rage 0,29), Rückstoßfestigkeit 0,9,
Schritthöhe 1,5; nicht in `c:bosses`. Nahkampf (`MeleeAttackGoal`) nur wach, sehend und ohne laufende Kunst. Synchron `DATA_AWAKE`,
`DATA_ENRAGED`, `DATA_BLIND` und `DATA_POSE` (Brocken stemmen, Wurf, Keule über dem Kopf, Zugreifen, Halten, Stampfen); Ereignisse 124
(Hieb) und 125 (Schlag in den Boden). **Künste** (`MiniSpecial`): `boulder` (Felswurf, Gewicht 5, 5 bis 26 Blöcke mit Sicht): ein
`TrollBoulderEntity` aus dem Gestein unter ihm (`rockFrom`), 24 Takte in der hoch erhobenen Linken (`boulderHold` – `TrollBoulderEntity`
fragt seit 3.5.1 den Zyklopen, wo er den Brocken hält, und trifft ihn nie), dann im Bogen (1,2) dorthin, wo das Ziel in 8 Takten sein wird;
12 Schaden, in Rage zerspringt er (`setSplit`); bricht die Kunst ab, zerschellt der Brocken in der Hand. `smash` (Keulenschlag, Gewicht 5,
unter 5,9 Blöcken): er dreht sich zum Ziel, der Einschlag liegt dann 3,2 Blöcke vor ihm fest (Warnkreis 2,2, 20 Takte); 6 Takte vorher
Ereignis 125 (die Keule fällt in 0,3 s), dann 13 Schaden, Stoß, Langsamkeit II 2 Sekunden, Schockwelle und drei Risse (`SpellFx FISSURE`).
`grab` (Zupacken, Gewicht 4, unter 4,2 Blöcken, das Ziel höchstens 2 über ihm): nach 10 Takten greift er (2,4 um einen Punkt 1,9 vor ihm;
nur Wesen unter 2,6 Höhe); wer gefasst ist, wird jeden Takt vor sein Auge gesetzt (`holdPoint`: die Augen des Opfers auf seiner
Augenhöhe), 3 Schaden beim Zugriff, je 5 nach 16 und 32 Takten, nach 56 Takten wird er fortgeschleudert; greift er daneben, ist die Kunst
nach 22 Takten vorbei (`duration()` überschrieben). `rockfall` (Felsregen, nur in Rage, Gewicht 3, unter 20 Blöcken): fünf Warnkreise (1,4)
um das Ziel (einer genau darunter), zweimal Stampfen (Ereignis 125, Schockwelle), ab Takt 10 alle 2 Takte ein Brocken aus 9 Blöcken Höhe
(`TrollBoulderEntity.drop`, 7 Schaden). **Das Auge** (`hitsEye`): ein Geschoss, dessen Einschlag (Schnitt mit der um 0,3 vergrößerten
Hülle) vor ihm liegt, das auf ihn zufliegt und höchstens 0,6 neben der Augenhöhe (3,38) einschlägt; ein Hieb dessen, den er gepackt hält;
oder ein Hieb von vorn, wenn die Augen des Angreifers höchstens 0,9 von seinem Auge entfernt sind (von einem Felsen herab). Dann – wach,
sehend und nicht auf der Hut – `blind`: 140 Takte, er lässt los, die Kunst bricht ab (`MiniBossCore.interrupt`, neu), Erfolg
`adventure/nobody` für den Spieler. Geblendet hält der Kern ihn an (`hold`), er taumelt (alle 20 bis 35 Takte ein Ziel 2,5 bis 5,5 Blöcke
weit, höchstens 14 von daheim), schlägt alle 32 Takte um sich (0,8 × Keule, wer vor ihm steht), nimmt doppelten Schaden; danach ist er noch
300 Takte auf der Hut. Eigene Klänge (`tools/audio/creature_sounds.py`, eine tiefe, langsame Riesenstimme: `entity.cyclops.ambient`,
`…snore`, `…roar`, `…hurt`, `…blind`, `…death`, `…step`, `…throw`). Beute: Hammelfleisch, weiße Wolle, Leder, Goldmünzen, selten ein
Edelstein, `hearts(1)`. **Das Bild** `CyclopsRenderer` (Geometrie `tools/entitygen/models/cyclops.py`, 56 Quader, 256 × 128 bei doppelter
Auflösung; Leuchtbild für die Iris): das Lid (zu im Schlaf und geblendet, sonst blinzelt er), im Schlaf sitzend (Beine vor, Kopf auf der
Brust, die Keule am Boden, Atemwölkchen), beim Erwachen steht er auf; schwerer Gang, Haltungen der Künste, geblendet die Linke auf dem
Auge, der Kopf im Nacken, die Keule blind schwingend, Tränen. Bossleiste `cyclops` (Bildnis aus `tools/bossbar_textures.py`, Erde mit Staub
und Glitzer). **Die Zyklopeninsel** `worldgen/site/CyclopsIsle` (`SiteKind.CYCLOPS_ISLE`, `TOP_LAYER_MODIFICATION`; Verteilung 44/14;
Merkmal `has_site/cyclops_isle`: Ozean, kalter und lauer Ozean, je auch tief; Platz über `Kit.openWater` (24 rings mindestens 5 tief);
`/kaw structure zyklopeninsel`, Boss `zyklop`): eine Insel (Halbachsen 17 × 15) vom Meeresgrund herauf (Säulen, deren Grund schon höher
liegt, bleiben unberührt) – Strand, Wiese, ein flacher Hof vor der Höhle mit einem Pfad zum Strand, der Felshügel (Halbachsen 11 × 9,5, bis
15 hoch, schroff, mit einem Nebenbuckel) aus Stein, Andesit, Tuff, Bruchstein und bemoostem Bruchstein, Gras- und Moosflecken, Büsche. Die
Höhle (Ellipsoid 7,5 × 7,5 × 6,5, Mund nach Süden, Rauchschacht über dem Feuer): Lagerfeuer im Ring aus Bruchsteinstufen, der Spieß (eine
Kette zwischen zwei Fichtenpfählen), der Pferch (Gatter nach Osten, Heu) mit drei Schafen (eins schwarz) – zwei weitere grasen draußen –,
das Strohlager mit Teppichen, ein Fellpolster aus weißer Wolle hinter seinem Sitz, Fässer, ein Kessel „Milch“ (Pulverschnee), Knochen und
die Truhe `chests/site/cyclops_cave` (Münzen, selten ein Herzkristall, ein altes Schwert, ein Kettenhelm oder ein Dreizack, Wein,
Hammelfleisch, Wolle, Gold, ein Kompass, eine Nautilusschale, manchmal ein verzaubertes Buch); draußen der Türstein, Felsen und fünf
Klippen im Wasser, zwei Olivenbäume (Eiche mit Blasseichenlaub), das gekenterte Boot (Fichtenstufen, Ruder, Schädel, Knochen) und das
Schild (`sign.kingdomsatwar.cyclops_isle.1` bis `.3`). Der Zyklop schläft auf seinem Sitz am Feuer (Heimplatz). Erfolge
`adventure/cyclops_isle`, `adventure/nobody` (aus `blind` vergeben) und `bosses/cyclops` (bei den Mini-Bossen). Spieltests
`cyclops_blind_arrow` (ein Pfeil in den Rücken blendet nicht, einer ins Auge schon; geblendet doppelter Schaden; nach 140 Takten sieht er
wieder und ist auf der Hut), `cyclops_blind_grab` (gepackt auf Augenhöhe gehalten, ein Hieb aus der Faust blendet ihn und befreit),
`cyclops_isle` (der Zyklop schläft auf dem Sitz, Heimplatz, Platz über ihm, das Feuer brennt, der Eingang ist frei, eine Truhe, ein Schild,
Schafe im Pferch, fester Strand) und bei den Mini-Bossen `cyclops_boulder`, `…_smash`, `…_grab`, `…_rockfall`. Vorführung: `cyclops`.

## Die Wilde Jagd (3.5.2)

**Der Auslöser** `sky/WildHunt` (`LevelTickEvent.Post`): alle 200 Takte in der Oberwelt, nicht im Friedlichen, in Gewitternächten
(`isThundering`, Tageszeit 13000 bis 23000 über `getOverworldClockTime`) je Kämpfer (`MiniBossCore.fighter`) unter freiem Himmel
(`Spectral.underSky`) mit 12 % – höchstens einmal je Nacht und Spieler (`HUNTED`, die Nacht ist die Tageszählung) und nicht, wenn binnen
160 Blöcken schon eine Jagd reitet. `start`: eine Bahn in zufälliger Richtung (bis 5 Blöcke seitlich versetzt) von 56 Blöcken vor bis 56
hinter dem Spieler, 20 über ihm oder dem Boden (höchstens 8 unter der Bauhöhe); alle Spieler binnen 96 Blöcken hören das Horn aus der
Richtung, aus der sie kommt, lesen „…die Wilde Jagd! Duck dich!“ (`message.kingdomsatwar.wild_hunt.horn`) und gelten für diese Nacht als
gejagt. `spawn(level, from, to, storm, riders, hounds)` ruft den Jäger mit zwei Geisterreitern und drei Geisterhunden (für Vorführung und
Tests frei wählbar).

**Der Wilde Jäger** `entity/hunt/WildHuntsmanEntity` (`registry/Foes`: `wild_huntsman`, 1,5 × 2,9, Augenhöhe 2,55, feuerfest; Spawn-Ei
im Reiter „Legenden“) ist ein `SpectralRider` – abstrakt: ein `Monster` ohne Schwerkraft und Kollision (`noPhysics` um `super.tick`), ohne
Fallschaden, Blitze lassen ihn kalt, nicht schiebbar, die Jagd ist sich verbündet; Haltung `DATA_POSE` (Sturmritt, Wurf, Horn, Zugriff),
Ereignis 124 (Stoß), `DATA_LEAVING` (40 Takte steigt er auf und verweht) – und ein `MiniBoss` (`MiniBossCore`, blaue Leiste, 120
Erfahrung): Leben 220, Rüstung 4 (Härte 1), Hieb 8, Rückstoßfestigkeit 0,8, Folgeweite 48; nicht in `c:bosses`. **Phasen** (gespeichert):
`RIDE` – er reitet die Bahn (Tempo 0,8, mindestens 12 über dem Boden) und sucht alle 4 Takte Wild: einen Kämpfer binnen 26 Blöcken
waagerecht, unter freiem Himmel, der weder schleicht noch schwimmt (`Spectral.lyingLow`); wen er überfliegt, ohne ihn zu wittern, der
bekommt am Ende der Bahn `adventure/lie_low` („…passed“), dann zieht er davon. `notice`: der Heimplatz wandert mit dem Wild, er erwacht,
`HUNT` – er kreist (Halbmesser 9, 6,5 hoch) um sein Wild, Hieb unter 3,4 Blöcken (alle 30 Takte); steht sein Wild 200 Takte unter einem
Dach, verliert er die Spur (`lost`); eine Jagd, die mit dem Sturm kam, zieht mit der Dämmerung oder dem Ende des Gewitters davon (`dawn`,
`calm`), ebenso, wenn der Kern einschläft (400 Takte niemand binnen 40). `leave(level, why)`: der Kern gibt auf, Meldung
`message.kingdomsatwar.wild_hunt.<why>`, Horn, Abflug. Wer ihn im Ritt trifft, wird gewittert. **Künste** (`MiniSpecial`): `charge`
(Sturmritt, Gewicht 5, 5 bis 30 Blöcke, Wild unter freiem Himmel und in Sicht): 16 Takte bäumt er sich auf und zielt, ein Lichtstrahl
(`SpellFx BEAM`, 0,32) zeigt die Bahn, dann 18 Takte mit 1,25 im Sturz die Linie entlang – 11 Schaden und Stoß für jeden, den er streift
(`sweep`, 1,4) –, danach wieder hinauf; Abklingen 80 bis 120. `bolt` (Blitzspieß, Gewicht 5, 3 bis 32 Blöcke, Wild unter freiem Himmel):
ein Warnkreis (2,4) unter dem Wild, in Rage zwei weitere daneben; nach 26 Takten Blitze (nur Bild) und ein Bogen vom Spieß zum Einschlag,
9 Schaden und 3 Sekunden Feuer für jeden im Kreis; Abklingen 70 bis 110. `horn` (Jagdhorn, Gewicht 3, solange weniger als 3 Hunde – in
Rage 5 – laufen): zwei Hunde stoßen zur Meute (9 Blöcke um das Wild, 5 hoch), das Gefolge ist 6 Sekunden schneller; Abklingen 220 bis 280.
`snatch` (Mitreißen, nur in Rage, Gewicht 4, unter 24 Blöcken, Wild unter freiem Himmel, nicht reitend, unter 2,6 hoch): er stürzt herab,
packt nach 18 Takten zu (3 Blöcke), 4 Schaden, trägt sein Wild (`holdPoint`) mit 0,28 je Takt hinauf und lässt es bei Takt 46 fallen;
trifft ihn das Wild im Griff, kommt es los; greift er daneben, endet die Kunst nach 28 Takten; Abklingen 180 bis 240. Fällt er: Meldung
`fallen` („Halali!“), Donner, das Gefolge verweht. Beute: Leder, Kaninchenfell, Phantomhaut, Goldmünzen, selten ein Edelstein,
`hearts(1)`. Gespeichert: `Storm`, `Phase`, `Followers`; eine Jagd, die mit dem Sturm kam, verschwindet in der Ferne.

**Das Gefolge**: `GhostRiderEntity` (`ghost_rider`, 1,3 × 2,6, Leben 30, Rüstung 2, keine Erfahrung, leere Beute) reitet im Zug in seiner
Reihe hinter dem Jäger (`formation`) und kreist auf der Jagd um das Wild; alle 90 bis 150 Takte ein Sturz (Lichtstrahl 0,22 als Warnung,
12 Takte, dann 16 Takte mit 1,1, 6 Schaden). `GhostHoundEntity` (`ghost_hound`, 0,7 × 1,0, Leben 16; ein `Monster` mit eigenem Flug,
Verwehen und Galopp) läuft voraus, umkreist auf der Jagd das Wild (3,5, im Anlauf 0,4) und beißt unter 1,8 Blöcken (3 Schaden,
Langsamkeit 1,5 Sekunden, Abklingen 30 bis 43); unter einem Dach kreist er 2,5 über dem Boden und gibt Laut. Beide ziehen davon, wenn ihr
Jäger fehlt oder abzieht, und nach dem Laden (eine Jagd lebt nur eine Nacht). Alle drei sind `minecraft:undead`. **Das Bild**
`WildHuntRenderer` (Jäger und Reiter; Geometrie `tools/entitygen/models/wild_hunt.py`, 91 Quader, 256 × 256 bei doppelter Auflösung,
Farbstellungen `huntsman` und `rider` – Geweih, Reif, Bart und Horn trägt nur der Jäger) und `GhostHoundRenderer` (`ghost_hound.py`, 28
Quader): halb durchscheinend (`entityTranslucent`, Licht 15, Ein- und Ausblenden), ein Schimmer (`RenderTypes.eyes` mit dem Körperbild,
eisblau getönt) und ein Leuchtbild (Augen, Spießblatt, Nebel an Mähne und Fesseln); Galopp aus der Bewegung, Mähne, Schweif und Umhang
wehen, das Ross neigt sich im Steig- und Sinkflug (bis 30°), die Haltungen der Künste (der Spieß gesenkt, gen Himmel gereckt, das Horn am
Mund, die Hand ausgestreckt); kein Umkippen im Tod. Spur aus Seelenfeuer, Endstab-Funken und weißer Asche. Eigene Klänge
(`tools/audio/creature_sounds.py`: `entity.wild_hunt.horn`, `…gallop`, `…wail`, `…hurt`, `…death`, `…charge`, `entity.ghost_hound.bay`,
`…hurt`, `…death`). Bossleiste `wild_huntsman` (Bildnis aus `tools/bossbar_textures.py`, Füllung mit Blitzen, Rauch und Funken). Erfolge
`adventure/wild_hunt` (gesehen), `adventure/lie_low` (überflogen, ohne gewittert zu werden) und `bosses/wild_huntsman` („Halali“, bei den
Mini-Bossen). Spieltests `wild_hunt_notice` (wer offen dasteht, wird gewittert: der Jäger erwacht, sein Wild ist der Spieler),
`wild_hunt_duck` (wer sich duckt, über den zieht sie hinweg), `wild_hunt_cover` (unter einem Dach verliert sie nach 200 Takten die Spur),
`wild_hunt_weather` (eine Sturmjagd zieht ohne Sturm davon), `wild_hunt_fallen` (fällt der Jäger, vergeht das Gefolge), `wild_hunt_horn`
(das Horn ruft zwei Hunde) und bei den Mini-Bossen `wild_hunt_charge`, `…_bolt`, `…_snatch`. Vorführung: `wild_hunt`.

## Die Runenschmiede (3.6.0)

**Die Runen** `rune/Rune` (`StringRepresentable`, Kodierung über den Namen, im Netz die Ordnungszahl): `THURISAZ` ᚦ, `KENAZ` ᚲ,
`ISA` ᛁ, `ANSUZ` ᚨ (Waffen) und `BERKANO` ᛒ, `URUZ` ᚢ, `EHWAZ` ᛖ, `LAGUZ` ᛚ (Rüstung), je mit Zeichen, Farbe, Art und Zutat; Texte
`rune.kingdomsatwar.<id>`, `….meaning`, `….effect`. Runen mit Bezug zu NS-Symbolik (Sowilo, Tiwaz, Algiz, Othala) sind bewusst nicht
dabei. Am Stück liegt die Rune als Datenkomponente `kingdomsatwar:rune` (`Runes.RUNE`, gespeichert und übertragen);
`RuneEffects.inscribe` setzt sie (eine alte wird ersetzt) und dazu `enchantment_glint_override`. **Was eine Rune aufnimmt:** eine
Nahkampfwaffe (`isWeapon`: einzeln, beschädigbar, mit Angriffsschaden in der Haupthand nach `ForgeQuality.weapon`, aber keine
Spitzhacke, Schaufel oder Hacke) oder ein Rüstungsteil (`isArmor`: Kopf, Brust, Beine oder Füße mit Rüstungswert – kein Elytra, kein
Kürbis). **Die Wirkungen** (`rune/RuneEffects`): als Eigenschaften über `ItemAttributeModifierEvent` – Thurisaz `attack_damage` +1,5
(Haupthand, Kennung `rune_thurisaz`); Berkano `armor` +1, Uruz `max_health` +1 und `knockback_resistance` +0,1, Ehwaz
`movement_speed` +4 % (`ADD_MULTIPLIED_BASE`), Laguz `oxygen_bonus` +1 und `water_movement_efficiency` +0,15 – je Rüstungsplatz eine
eigene Kennung (`rune_<id>/<platz>`), sonst ersetzten sich gleiche Runen an mehreren Teilen. Als Ereignisse, nur bei Nahkampftreffern
(Quelle und unmittelbare Quelle derselbe Angreifer, keine Dornen) mit der Rune in der Haupthand: Kenaz +2 Schaden gegen
`minecraft:undead` (`LivingIncomingDamageEvent`, vor der Rüstung) und 3 Sekunden Feuer, Isa Langsamkeit II für 40 Takte (beides in
`LivingDamageEvent.Post`, wenn Schaden ankam); Ansuz: `LivingExperienceDropEvent` × 1,5 (gerundet), wenn der Spieler, der den Gegner
erschlug, sie in der Hand hält. Im Tooltip steht unter dem Namen die Rune in ihrer Farbe, bei Kenaz, Isa und Ansuz darunter die
Wirkung. Erfolg `kingdoms/rune_warrior` aus `LivingEquipmentChangeEvent`: Runen an allen vier Rüstungsteilen und eine Waffenrune in
der Haupthand.

**Die Runenschmiede** `rune/RuneForgeBlock` (`registry/Runes`: `rune_forge`, Tiefenschiefer, Härte 5, nur mit Spitzhacke, Licht 6,
Blickrichtung; im Reiter „Ausrüstung“): ein Amboss aus Sockel, Hals und Platte (Form je Achse), Rechtsklick öffnet
`RuneForgeMenu` (Titel `container.kingdomsatwar.rune_forge`); `animateTick` lässt Zauberzeichen aus einem Ring über der Platte in den
Kreis schweben, dann und wann eine kleine Flamme. Rezept: drei Tiefenschieferfliesen, zwei Goldbarren und ein Amethystblock über drei
poliertem Tiefenschiefer. In der Zwergenhalle (`worldgen/site/DwarfHall`) steht sie statt des angeschlagenen Ambosses an der Esse.
**Das Fenster** `RuneForgeMenu`: Fächer Stück (nur Waffen und Rüstungsteile, höchstens eins), Runenstein und Ergebnis
(`forge(item, stone)`: nichts, wenn die Art nicht passt oder das Stück diese Rune schon trägt), dazu `cost` als `DataSlot` (5, sonst 0)
und `problem()` (`WRONG_KIND`, `SAME_RUNE`); herausnehmen nur mit fünf Stufen (im Kreativmodus frei), dann kostet es fünf Stufen und
einen Stein, das alte Stück ist fort, es klingt (Amboss, Amethyst, Zaubertisch) und funkelt in der Farbe der Rune; Erfolg
`kingdoms/runes`. Umschalt-Klick sortiert Runensteine, Waffen und Rüstungen in ihre Fächer. `client/rune/RuneForgeScreen` (176 × 166,
Bild `textures/gui/rune_forge.png` aus `tools/rune_textures.py`): dunkler Tiefenschiefer mit Goldrand, oben die Tafel – links in einer
goldgefassten Mulde die Rune groß (16 × 20, gefärbt, mit pulsierendem Schein), daneben Name, Bedeutung und Wirkung (ohne Rune ein
Hinweis) –, darunter Stück, „+“, Stein, der Pfeil (leuchtend in der Farbe der Rune, wenn etwas herauskommt, sonst ein rotes Kreuz) und
das Ergebnis; darunter die Kosten (grün oder rot), „ersetzt …“ oder warum es nicht geht. **Die Marke im Fach**
(`client/rune/RuneClient`, `RegisterItemDecorationsEvent` für alle Gegenstände – welche eine Rune aufnehmen, ließe sich dort noch
nicht fragen): oben links eine 7 × 9 große Rune in ihrer Farbe mit dunklem Rand.

**Runensteine** `rune/RuneStoneItem` (`<id>_rune_stone`, bis 16 je Stapel, ungewöhnlich; Tooltip: Rune, Art, Wirkung, Hinweis auf die
Schmiede) und der **Runenrohling** `blank_rune_stone` (bis 16): Rohling aus vier poliertem Tiefenschiefer, vier Goldnuggets und einem
Amethystsplitter; ein Runenstein formlos aus Rohling und Zutat (Diamant, Lohenstaub, Blaueis, Lapislazuliblock, Eisenblock, Goldener
Apfel, Sattel, Nautilusschale). Beute (`ModChestLootProvider.runeStone(p)`: ein zufälliger Runenstein mit Wahrscheinlichkeit p): in
den Fässern der Zwergenhalle zu 20 % ein Rohling, im Hort zu 60 % ein Runenstein, beim Runenwächter zu 50 %. **Die Bilder**
(`tools/rune_textures.py`, in `tools/generate_textures.py` eingebunden): die Steine (ein schattierter Kiesel, die Rune in 1-Pixel-Strichen
glühend, ihr Schein färbt den Stein), der Rohling mit eingelegtem Amethyst, die Schmiede (Platte mit Goldrahmen und der Rille des
Kreises, Seiten in Bändern für Platte, Hals und Sockel, zwei Leuchtbilder: der Kreis mit vier hellen Kerben und je Seite eine Raute)
und das Fenster samt Teilen. Das Modell (`datagen/RuneModels`): Sockel, Hals, Platte, darüber leuchtende Schichten (`lightEmission`
15) für Kreis und Rauten, Hammer (Stiel aus entrindetem Schwarzeichenholz, Kopf aus Eisen) und Meißel.

**Behoben:** `ForgeQuality` gibt Rüstung und Härte jetzt mit einer Kennung je Rüstungsplatz (`forge_quality_armor/<platz>`) – mit einer
gemeinsamen ersetzte jedes geschmiedete Teil das vorige, und von einer ganzen Rüstung zählte nur ein Stück.

Spieltests `rune_forge` (das Fenster: was hineinpasst, Stück und Stein ergeben das Stück mit der Rune, Umschalt-Klick kostet fünf
Stufen und einen Stein, falsche Art und gleiche Rune ergeben nichts, eine neue Rune ersetzt die alte, mit zu wenig Stufen nicht
herausnehmen), `rune_armor` (vier Berkano +4 Rüstung, vier meisterhaft geschmiedete Teile +6, Uruz, Ehwaz und Laguz an Rüstungsständern;
abgelegt fehlt der Bonus), `rune_strike` (Thurisaz +1,5 nur in der Haupthand, Kenaz brennt und trifft Untote 2 härter, Isa
Langsamkeit II, Dornen zählen nicht) und `rune_wisdom` (Ansuz × 1,5 Erfahrung, andere Runen nicht). Vorführung: `runes`.

## Die Wahrsagerin (3.6.1)

**Die Karten** `fortune/TarotCard` (Nummer, Segen oder Fluch, Wirkung als `Supplier<Holder<MobEffect>>` – beim Magier `null` –,
Farbe; Texte `tarot.kingdomsatwar.<id>`, `.prophecy`, `.effect`): sieben Segen (MAGICIAN, LOVERS, CHARIOT, STRENGTH, HERMIT, STAR,
SUN) und fünf Flüche (HANGED_MAN, DEATH, DEVIL, TOWER, MOON). **Die Lesung** `fortune/Tarot`: `PRICE` 27 Bronze (drei Silber),
`day(level)` = Uhrzeit der Oberwelt / 24000 (ein Tag beginnt am Morgen), `untilDawn` (bis zum nächsten Morgen, mindestens
`MIN_TICKS` 2400); der Tag der letzten Lesung steht im Anhang `ModAttachments.TAROT_DAY` (Long, bleibt über den Tod). `open` (die
Wahrsagerin wurde angesprochen): heute schon gezogen oder kein Geld → eine Zeile über der Schnellleiste und ein Kopfschütteln, sonst
`OpenTarotPayload` (Wesen, Preis). `draw(player, teller, slot)` (aus `DrawTarotPayload`): prüft Abstand (`REACH` 8), Platz, Tag und
Geld, bezahlt, zieht zufällig, `bestow` (Magier: 30 Erfahrungspunkte, sonst die Wirkung bis zum Morgen, Stufe I, ohne Schwebeteilchen
mit Symbol), vermerkt den Tag, legt die Karte als Andenken ins Inventar (`placeItemBackInInventory`), Klang (Segen: Amethyst und
Stufenaufstieg; Fluch: Fluch des Großen Wächters), Funken, die Wahrsagerin hält die Karte hoch, `TarotResultPayload` (Platz, Karte);
Erfolge `adventure/tarot`, `adventure/full_deck` (ein Kriterium je Karte) und bei Flüchen `adventure/cursed_card`. Pakete über
`ModNetwork.send` (nur an Spiele, die den Kanal kennen).

**Die Wahrsagerin** `fortune/FortuneTellerEntity` (`Fortune.FORTUNE_TELLER`, `MobCategory.MISC`, 0,6 × 1,95, ohne Beutetabelle,
feuerfest; Gestalt `DATA_LOOK` 0–2 = zora, morgana, sibylla, `title()` „Madame Zora“ …; `DATA_READING`): Ziele Schwimmen, zurück an
ihren Platz (`ReturnHomeGoal`, Heimplatz gespeichert), Spieler anschauen, umsehen; nicht schiebbar, nicht anleinbar, verschwindet nie.
`mobInteract` → `Tarot.open`. `reading(player, card)`: 70 Takte lang hält sie die Karte (Haupthand, fällt nie) hoch und sieht den Spieler
an. `hurtServer`: nur Kreativ und `BYPASSES_INVULNERABILITY` verletzen sie; ein Spieler, der sie schlägt, bekommt einen der fünf Flüche
zwei Minuten lang (`CURSE_TICKS`, alle zwei Sekunden höchstens einmal). Stimme: der fahrende Händler, etwas höher. Im Spiel
Zauberzeichen um sie herum (beim Hochhalten mehr). **Modell** `tools/entitygen/models/fortune_teller.py` → `FortuneTellerGeometry`
(Menschen-Skelett: Kopf mit Ohrringen, Locken als `hat`, Kopftuch `scarf` mit Knoten und zwei Enden, Münzband `coins`, lange Haare,
Bluse mit Schärpe und Quaste, Fransentuch `shawl`, Rock in zwei Lagen `skirt`, Arme mit Puffärmeln und zwei Armreifen; Textur
128 × 128 in doppelter Auflösung, drei Paletten). `client/fortune/FortuneTellerModel`: Beine schwingen unter dem Rock nur zu 35 %,
Arme etwas vom Rock weg, Haare und Tuchenden folgen der Kopfneigung und schwingen, das Münzband klimpert beim Gehen; im Stehen kreisen
die Hände über der Kugel, nach einer Lesung hebt sie die Karte (`reading` weich über `Anim.follow`). `FortuneTellerRenderer`
(`HumanoidMobRenderer`, Ebene `FortuneClient.LAYER`).

**Das Fenster** `client/fortune/TarotScreen` (248 × 228; Bilder aus `tools/tarot_textures.py`: `gui/tarot/table` – das Samttuch
mit Goldborte und Halbmonden –, `back`, je Karte `gui/tarot/<id>` 64 × 104 und `glow` 96 × 136): Titel mit dem Namen der
Wahrsagerin, Preis; die drei Karten gleiten vom Stapel an ihren Platz (je 110 ms versetzt), heben sich unter der Maus und schimmern
golden; ein Klick sendet `DrawTarotPayload`, die Karte bleibt angehoben und pulsiert, bis die Antwort kommt (nach 4 Sekunden ohne
Antwort schließt sich das Tuch). `reveal(slot, card)`: sie dreht sich um (schmaler werden, Rücken; breiter werden, Bild), leuchtet in
ihrer Farbe, darunter blenden Name mit Nummer, Prophezeiung und Wirkung ein; die anderen beiden dunkeln ab. Ein Klick schließt.
**Die Kartenbilder:** Goldrahmen mit runden Ecken, oben eine Plakette mit der römischen Zahl (eigene 5-Pixel-Ziffern), unten ein Stein
(golden bei Segen, rubinrot bei Flüchen), dazwischen das Bild auf einem Himmel in der Farbe der Karte – gewölbte Formen mit Licht von
links oben und Umriss (`shade`), Schein, Funkeln. Die zwölf Gegenstände `tarot_<id>` (`fortune/TarotCardItem`, bis 16; Tooltip:
Nummer und Name in der Farbe der Karte, Prophezeiung, Wirkung) als kleine Karten 16 × 16.

**Die Kristallkugel** `fortune/CrystalBallBlock` (`Fortune.CRYSTAL_BALL`; Amethyst-Klang, Licht 10, durchscheinend): Rechtsklick zeigt
eines von zehn Bildern (`message.kingdomsatwar.crystal_ball.<n>`) und klingt; Zeichen schweben in die Kugel, hin und wieder ein leiser
Klang. Modell (`datagen/FortuneModels`): goldener Fuß (Platte, Hals, Schale), eine Glaskugel aus fünf Lagen (wo eine Lage auf einer
breiteren liegt, fehlt ihre Unterseite, sonst flimmerten die Flächen), darin ein leuchtender Nebelkern (`lightEmission` 15). Rezept:
drei Amethystsplitter, Glas, ein Goldbarren.

**Das Wahrsagerzelt** `worldgen/site/FortuneTent` (`SiteKind.FORTUNE_TENT`, Verteilung 32/10, Ebene, Sonnenblumenebene, Wiese,
Blumenwald, Wald, Birkenwald, Kirschhain, Königswiesen; `/kaw structure wahrsagerzelt`): eine ebene Fläche (Halbmesser 9), innen bis
3,5 frei, bis 4,3 Samtfutter (unten mit Goldborte), bis 5,2 das Zelttuch in zwölf Bahnen (violett und gelb), Samtdecke in Höhe 4;
darüber der Kegel aus denselben Bahnen, unten eine Blende aus Samt mit Fransen, obenauf ein Goldblock und ein Wimpel. Innen: Dielen,
Teppich in drei Ringen, der Tisch (drei Samtblöcke mit Fransen) mit Kugel, Kerzen und Amethyst, ihr Stuhl, Truhe (`SITE_FORTUNE_TENT`:
Kerzen, Amethyst, Glas, Tinte, Papier, Kräuter, Münzen, zu 35 % eine Tarotkarte, zu 8 % eine Kristallkugel), Fass mit Braustand,
Lesepult mit dem *Buch der Karten* (`FortuneTent.book()`: eine Einleitung und je Seite drei Karten mit Wirkung), Regal, Vase,
Kerzen, Amethyst, zwei Laternen. Draußen: Weg, zwei Laternen auf Pfosten, Schild, Blumen. Die Wahrsagerin hinter dem Tisch, Blick zum
Eingang, ihr Platz gespeichert. Erfolg `adventure/fortune_tent` (betreten).

Spieltests `tarot_reading` (ohne Geld nichts; drei Silber bezahlen, eine Karte, ihre Wirkung, das Andenken, der Tag vermerkt, die
Wahrsagerin hält die Karte; am selben Tag nicht noch einmal, aus der Ferne nicht; am nächsten Tag wieder; sieben Segen, jede Karte mit
Wirkung und Andenken), `tarot_curse` (sie nimmt keinen Schaden, wer sie schlägt, ist verflucht, sie verschwindet nicht) und
`fortune_tent` (gebaut auf einer Wiese: genau eine Wahrsagerin an ihrem Platz und persistent, Kugel auf dem Tisch und leuchtend,
Lesepult mit Buch, Truhe mit der Beute des Zelts, Weg zum Tisch frei). Vorführung: `fortune`.

## Der Talentbaum (3.6.2)

Talentpunkte (Kampf) und Handwerkspunkte werden nicht mehr frei auf Talente verteilt, sondern in einen einzigen großen Baum gesteckt
(`hero/HeroSkill`). Man beginnt in der Mitte; vier Wege (`HeroSkill.Arm`) führen nach oben (Kampf: Krieger, Wächter, Waldläufer),
rechts (Mystik: Mystiker, Glücksritter) – beide aus den Talentpunkten –, unten (Handwerk: Schmied, Holzfäller) und links (Natur:
Bauer, Angler) – beide aus den Handwerkspunkten. Jeder Ast (`HeroSkill.Branch`) hat seine Bahn im Weg (`lane()`), jeder Knoten seine
Stufe im Ast (`depth()` 1–3, nach außen) und seine Seite quer zum Weg (`side()` −1/0/+1), fasst `max()` Punkte und ist offen, wenn sein
Vorgänger `need()` Punkte hat. Die elf alten Talente sind
Grundknoten (je 20, in der Reihenfolge von `Talent`) und Meisterschaften (je 20, offen mit vollem Grundknoten) – `points(Talent)` zählt
beide zusammen, alle Wirkungen der Talente bleiben, wie sie waren. Neu verschlossen: Zähigkeit (10 Punkte Lebenskraft) und
Bogenschießen (10 Punkte Gewandtheit). Der Baum fasst in beiden Töpfen mehr, als der ganze Weg hergibt (Kampf 373 von 219, Handwerk
228 von 125).

**Die neuen Knoten** (Werte je Punkt in `HeroSkill`): Wuchtschlag (Krieger, 10; 1,5 % ein Hieb ×1,5 – `hero/HeroSkills`,
`LivingIncomingDamageEvent`, nur Nahkampf), Blutrausch (5; ein Lebenspunkt je erschlagenem Monster), Standhaft (Wächter, an der
Meisterschaft der Lebenskraft; 4 % Rückstoßfestigkeit), Leichtfuß (Waldläufer, an der Meisterschaft der Gewandtheit; −5 %
Fallschaden über `FALL_DAMAGE_MULTIPLIER`), Manafluss (Mystiker; Zauber 2 % billiger: `Mana.cost(Player, …)` im Stab und in der
Manaanzeige), Runenkunde (3; eine Erfahrungsstufe weniger an der Runenschmiede, nie unter zwei: `RuneForgeMenu.cost(Player)`),
Segensglück (Glücksritter; ein Dungeon, den man öffnet, hat 2 % öfter einen Segen – `DungeonBane.roll(…, blessing)`: wäre es ein Fluch,
entscheidet ein eigener Wurf aus dem Samen, ob doch ein Segen daraus wird; ohne Segensglück bleibt jeder Wurf, wie er war; bei der
Wahrsagerin 4 % Aussicht, einen gezogenen Fluch zurückzulegen und neu zu ziehen), Feilschen (1,5 % Rabatt bei allen Händlern,
`Trading.haggle`), Schmiedekunst (Schmied; die Zonen am Schmiedeamboss 3 % breiter: `ForgeRhythm.widen` im `ForgeScreen`),
Meisterschmied (2 %: ein gelungenes Stück wird eine Güte besser, `Forging.finish`, mit eigener Meldung, Klang und Glanz), Seefahrer
(Angler, 3; Atmung über `OXYGEN_BONUS`), Förster (Holzfäller; 3 % ein Setzling des Baums beim Fällen: `HeroCraft.sapling` sucht ihn
über den Namen – Eiche, geschälte Stämme, Mangroven-Keimling, Karmesin-Pilz) und Kochkunst (Bauer; Essen sättigt 5 % länger). In
der untersten Reihe dazu: Vollstrecker (Krieger, 5; 4 % mehr Schaden gegen Gegner unter einem Drittel ihrer Lebenspunkte), Manaquell
(Mystiker; 3 %: ein Zauber kostet nichts, mit Glanz und Klang), Schatzsucher (Glücksritter; 3 %: ein erschlagenes Monster lässt eine
Münze fallen, meist Bronze, jede vierte Silber – `LivingDropsEvent`), Schatzangler (Angler, 5; 0,15 Glück beim Angeln über
`HeroLevel.fishingLuck`), Zimmermann (Holzfäller; Bretter und Stöcke 5 % reichlicher – im Mittel genau, auch beim Herstellen vieler auf
einmal, `ItemCraftedEvent`) und Hirte (Bauer; 4 % Zwillinge beim Züchten, `BabyEntitySpawnEvent`).

**Gespeichert** als `skills` (Ränge in der Reihenfolge von `HeroSkill`; neue Knoten kommen hinten dazu). Ein Held von vor dem Baum
(`talents` ohne `skills`) bekommt beim Laden alle Punkte zurück und beim Einloggen die Nachricht `hero.kingdomsatwar.tree_refund`.
`HeroLevel.settle` gibt einen Topf auch dann kostenlos zurück, wenn Punkte in einem Knoten stecken, der nicht offen ist.
`HeroLevel.spend(player, HeroSkill)` prüft Punkte, Höchstwert und Vorgänger (`blocked`); öffnet ein Punkt einen neuen Knoten, klingt
zusätzlich Amethyst. `spend(player, Talent)` (Befehle, Tests) füllt erst den Grundknoten, dann die Meisterschaft. `HeroTalentPayload`
trägt jetzt die Nummer des Knotens.

**Das Fenster** `client/hero/TalentTreeScreen` (fast der ganze Bildschirm, im Stil des Charakterfensters): ein Sternenhimmel, in der
Mitte das Rangabzeichen des Helden in einer goldenen Windrose (Grafik `rose`), dahinter ein langsam drehender Strahlenkranz; um sie ein
Kreis aus Strichen, auf dem die vier Gabelungen sitzen (Medaillons `hub` mit dem Bild des Wegs und seinem Namen), weiter draußen ein
zweiter, schwächerer. Von den Gabelungen führen geschwungene Äste zu den Anfängen der Äste; hinter jedem Weg ein Nebel in seiner Farbe,
hinter jedem Ast ein Hauch der seinen; außen an jedem Ast sein Name auf einem weichen Schatten. Die Lage rechnet die Klasse einmal aus
(senkrechte Wege mit engeren Seiten, waagerechte mit weiteren – dort steht die Zahl unter dem Knoten quer zum Weg). Der Anfang eines
Asts ist etwas größer. Beim Öffnen steht die Mitte im Bild, so groß, dass die Gabelungen und die Anfänge aller Äste zu sehen sind.
Runde Fassungen für die Talente,
achteckige Wappen für die Meisterschaften (Grafiken `tools/talent_textures.py`: Eisen verschlossen, Silber offen, Gold voll, dazu ein
grauer Ring, der in der Farbe des Asts getönt wird, und ein Schloss). Die Äste zwischen den Knoten sind geschwungen (Bézier, aus
gedrehten Rechtecken), füllen sich mit den Punkten des Vorgängers, leuchten, sobald der Nachfolger offen ist, und ein Funke wandert
hinüber; ein neuer Punkt blitzt auf, ein Knoten, der sich öffnet, schickt einen Lichtring aus, ein verbotener Klick schüttelt den
Knoten. Beim Öffnen wächst der Baum aus der Mitte nach außen. Ziehen verschiebt, das Mausrad zoomt weich um die Maus, „Ganzer Baum“
zeigt wieder alles. Hinweise: Name und Punkte, Ast und welche Punkte er kostet, was der Knoten tut, jetzt und mit dem nächsten Punkt,
was ihn öffnet bzw. was er öffnet. Unten „Zum Charakter“ und „Neu verteilen“ (der ganze Baum, `HeroLevel.resetAll`, eine Silbermünze je
Punkt). Im Charakterfenster öffnet das Plus einer Talentkarte den Baum an dem Knoten, in den der nächste Punkt ginge (er steht in der
Mitte und zeigt sich mit Lichtringen); „Neu verteilen“ ist dort dem Knopf „Talentbaum“ gewichen.

Spieltests `tree_shape` (je Ast ein Anfang, Vorgänger im selben Ast eine Stufe weiter innen, kein Platz doppelt, vier Wege in vier
Richtungen mit je zwei oder drei Ästen, die die Punkte ihres Wegs nehmen, Talente als Grundknoten und
Meisterschaft), `tree_rules` (verschlossene Knoten nehmen keine Punkte, Meisterschaft erst mit vollem Grundknoten, Höchstwerte,
Neuverteilen), `tree_nodes` (Werte, Zauberkosten, Runenkosten, Rabatt, Schmiedezonen, Aussichten, Kochkunst, Setzlinge),
`tree_blessing` (4000 Dungeons: ohne Glück unverändert, mit ganzem Glück nur Segen, mit 20 % etwa 40 % Segen) und `tree_bloodlust`;
dazu `hero_levels` (alte Helden bekommen ihre Punkte zurück, ein Baum wird genau so geladen, wie er gespeichert wurde) und
`hero_settle` (Punkte in verschlossenen Knoten). Ältere Tests und Vorführungen, die einen Helden mit Punkten in den alten Talenten
bauen (Angeln, Vampir, Heldenweg), nehmen dafür `Hero.withTalents` – je Talent die ersten zwanzig Punkte in den Grundknoten, der Rest
in die Meisterschaft. Vorführung: `talent`.

## Verfluchte Gegenstände (3.6.3)

**Der Fluch am Stück** ist eine Datenkomponente `kingdomsatwar:curse` (`curse/CursedItem`: welcher `Curse`, und ob er `lifted` ist;
registriert in `registry/Cursed`). Fünf Flüche (`curse/Curse`, mit `Kind`): `BLOOD` (nur Waffen), `BINDING` (nur Rüstung), `HUNGER`,
`RESTLESS`, `DARKNESS` (beides). Was einen Fluch tragen kann, entscheiden dieselben Prüfungen wie bei den Runen
(`RuneEffects.isWeapon` / `isArmor`); `Curses.choices` nennt die passenden Flüche. `Curses.curse` setzt die Komponente und den Schimmer
(`ENCHANTMENT_GLINT_OVERRIDE`); die Bindung bringt den Fluch der Bindung von Minecraft mit (`Enchantments.BINDING_CURSE` – so halten
Rüstungsfach, Tauschen und Mobs das Stück fest). `Curses.lift` setzt `lifted` und nimmt die Bindung wieder ab; der Schimmer bleibt.

**Die Kraft** (`curse/CurseEffects`, `ItemAttributeModifierEvent`, wie die Runen): eine Waffe `ATTACK_DAMAGE` +3 in der Haupthand, ein
Rüstungsteil `ARMOR` +2 und `ARMOR_TOUGHNESS` +1 in seinem Fach (je Fach eine eigene Kennung `curse_power/<fach>`); sie gilt, solange
die Komponente da ist – auch gelöst. **Die Flüche:** Blutzoll in `LivingDamageEvent.Post` (Nahkampf, die Quelle ist der Spieler selbst,
keine Dornen; `setHealth`, nie unter 1, ohne Schaden und ohne Unverwundbarkeit danach; dunkelrote Tropfen am Leib); Nimmersatt und
Finsternis jede Sekunde in `PlayerTickEvent.Post` (`Curses.worn`: die verfluchte Waffe in der Haupthand oder das Rüstungsteil im Fach;
Nimmersatt `causeFoodExhaustion` 0,1 je Stück – so viel wie der Effekt Hunger; Finsternis je Stück 1 zu 45 auf 110 Takte Dunkelheit
und ein fernes Raunen); Ruhelos in `CanPlayerSleepEvent` (irgendwo im Inventar, `Curses.carries`; ein eigenes
`BedSleepingProblem` mit Meldung). Tooltip: der Name violett, darunter „Verflucht: …“, was der Fluch tut, und wer ihn löst; gelöst eine
goldene Zeile „Geläutert“. Erfolg `adventure/cursed_item` (`LivingEquipmentChangeEvent`: in die Haupthand bzw. ins Rüstungsfach).
Die Runenschmiede kennt jetzt `Problem.CURSED` und setzt keine Rune auf Verfluchtes.

**Im Client** (`client/curse/CurseClient`): das Fluchmal – eine violette Flamme (`gui/sprites/curse/mark`, `tools/curse_textures.py`)
oben rechts im Fach, sie flackert leise (ein `IItemDecorator` für alle Gegenstände, wie die Rune oben links); der violette Hauch an der
Hand jedes Spielers, der eine verfluchte Waffe führt (Staub und ab und zu ein Hexenfunke, im `ClientTickEvent` – beim eigenen Spieler
nur, wenn man ihn von außen sieht, in der Ich-Sicht stünden die Funken groß vor den Augen).

**Die Beute:** die Beutefunktion `kingdomsatwar:curse` (`curse/CurseFunction`, eingetragen in `Cursed.FUNCTIONS` für
`LOOT_FUNCTION_TYPE`) verflucht ein Stück mit einem zufälligen passenden Fluch; `ModChestLootProvider.cursed(chance)` zieht aus
Eisen- und Stahlwaffen, Diamantschwert und -axt, Eisen-, Ketten-, Stahl- und Diamantrüstung (abgenutzt: 45–90 % Haltbarkeit). Gezogen
wird: Gruft des Totenackers 60 %, Hort der Krypta 45 %, Tiefes Dungeon 30 %, Verschüttete Abtei 20 %, Dungeon-Schatzkammer 8 %,
verborgene Kammer 12 %, verschlossene Truhe 10 %, Kammer hinter dem Endgegner 20 % – die Kargheit (`LeanLootModifier`, Ausrüstung gilt als
wertvoll) lässt davon außerhalb der verschlossenen Truhe und der Endkammer gut ein Viertel liegen.

**Der Priester** (`curse/PriestEntity`, `Cursed.PRIEST`, Spawn-Ei): ein `PathfinderMob` mit dem Menschen-Modell der Bürger und Kutte
(`client/curse/PriestRenderer`; die Priesterin dazu mit Gugel), drei Gesichter (`tools/priest_textures.py`: Soutane mit Knopfleiste,
weißer Kragen, violette Stola ohne Zeichen mit goldenen Fransen, Kordelgürtel aus Hanf), Name „Priester …“/„Priesterin …“. Er bleibt an
seinem Platz (`ReturnHomeGoal`), schaut Spieler an und, wenn keiner in der Nähe ist, wieder zur Tür (`homeYaw`), lässt sich nicht
verletzen und schüttelt den Kopf, wenn ihn jemand schlägt. Im Stehen faltet er die Hände (`CitizenRenderState.folded`); löst er einen
Fluch, hebt er sie zu einem V (`blessing`, 50 Takte) und Lichtsterne steigen von ihnen auf. `Curses.visit`: Vampiren hilft er nicht;
sonst löst er den Fluch des Stücks in der Hand, sonst einer verfluchten Rüstung am Leib (die gebundene kann man ja nicht ablegen), für
eine Goldmünze, Diamant zwei, Netherit drei (`Curses.price`, nach dem Namen des Gegenstands; im Kreativmodus kostenlos) – mit
Glockenklang, Seelen, Hexenfunken und Lichtsternen und dem Erfolg `adventure/curse_lifted`. Zu wenig Münzen: er nennt den Preis; nur im
Gepäck: er spürt den Fluch; sonst grüßt er. **In der Dorfkapelle** (`VillageLandmarks.chapel`, `KingdomVillagePiece.priest`,
`VillageResidents.priest`) steht er vor dem Pult mit Blick zur Tür – nicht in der Gruftkapelle des Vampirdorfs. Das Chorfenster der
Kapelle zeigt seitdem die Sonne statt eines Kreuzes.

Spieltests `curse_items` (Flüche je Art, Kraft auch gelöst, Bindung, Preise, keine Rune auf Verfluchtem), `curse_toll` (Blutzoll, nie unter
einen Lebenspunkt, gelöst und mit anderem Fluch keiner), `curse_burdens` (Nimmersatt am Leib und als Waffe in der Hand, Finsternis,
Ruhelos im Gepäck, Bindung), `curse_priest` (ohne Münzen nichts, zwei Goldmünzen für Diamant, die gebundene Rüstung am Leib, nur im
Gepäck), `curse_loot` (je 400 Truhen von Totenacker und Krypta: Anzahl, passende Flüche, Bindung, abgenutzt) und `curse_chapel` (in
jeder Bauweise ein Priester vor dem Pult, keiner im Vampirdorf). Vorführung: `verflucht`.

## Sternbilder (3.6.4)

**Die acht Sternbilder** (`sky/Constellation`) liegen im Raum der Sterne von Minecraft, bevor sie sich drehen: `hour` ist der
Sternenwinkel, zu dem eines am höchsten steht (180 = Mitternacht; `bestHour()` rechnet ihn in die Uhrzeit um), `tilt`, wie weit es dann
vom Zenit nach Süden (+) oder Norden (−) geneigt ist; dazu seine Farbe, sein Segen (ein `MobEffect`, Stufe I), seine Sterne in Grad um
die Mitte und seine Linien. `center()` ist `(sin tilt, cos tilt, 0)` um −`hour` um die x-Achse gedreht; `offset(x, y)` legt einen Punkt
des Bildes in die Tangentialebene – „oben“ zeigt zur Drehachse (Norden), „rechts“ ist `mitte × oben`, damit das Bild von unten
gesehen nicht gespiegelt ist. `Constellation.sky` dreht wie der `SkyRenderer` die Sterne: erst um den Sternenwinkel um x, dann −90° um
y. Am Himmel steht eines also bei `(−cos t · sin(w − h), cos t · cos(w − h), sin t)`.

**Finden** (`sky/Stargazing`, `PlayerTickEvent.Post`): `canWatch` – Oberwelt, `isScoping()`, Sternenhelligkeit (`STAR_BRIGHTNESS` am
Auge, mal Regen) mindestens 0,2, und über dem Auge nur Himmel; `aimed` – das Sternbild über dem Horizont, dessen Mitte höchstens 7° vom
Blick liegt. Die Werte des Himmels (`STAR_ANGLE`, `STAR_BRIGHTNESS`) hängen am Ort und werden mit Position gelesen
(`environmentAttributes().getValue(…, pos, null)`; `getDimensionValue` wirft in der Entwicklungsumgebung). 40 Takte auf dasselbe
Sternbild (`watch`, je Spieler im Speicher des Servers) → `find`: Es kommt auf die Karte, und ist es das erste dieser Nacht
(`Tarot.day` – die Nacht von Tag n endet am Morgen von Tag n + 1), wirkt sein Effekt bis zum Morgen (`Tarot.untilDawn`, ambient, mit
Symbol), mit Amethystklang und dem Klang eines Leuchtfeuers; sonst eine Meldung über der Schnellleiste (neu, schon bekannt, oder: dieses
wacht heute Nacht über dich). Was einer gefunden hat, ist die Anlage `kingdomsatwar:stargazer` am Spieler (`Stargazer`: gefundene als
Bits, die Nacht des letzten Segens und welches; nur an ihn selbst übertragen, bleibt beim Tod; `registry/Starlore`). Erfolge
`adventure/constellation` und `adventure/all_constellations` (ein Kriterium je Sternbild, `Achievements.grantCriterion`).

**Am Himmel** (`client/sky/ConstellationSky`, `RenderLevelStageEvent.AfterSky`): je Sternbild drei feste Puffer im Raum der Sterne,
100 Blöcke weit – ein weicher Schein je Stern, darüber ein funkelnder Kern (ein Achtstern), dazwischen Linien, die an den Sternen
aussetzen –, gezeichnet mit einer eigenen Pipeline (`SUNRISE_SUNSET` als Dreiecke, Mischung wie der Blitz, beide Seiten) und der
Drehung der Sterne. Hell wie die Sterne (`STAR_BRIGHTNESS` der Kamera), bei Regen blasser; gefundene Linien etwas deutlicher, das im
Fernrohr angeschaute weich in seiner Farbe. **Das Fernrohr** zeigt nachts am Himmel ein 3,4-mal weiteres Feld (`ViewportEvent.ComputeFov`
– Minecraft gibt beim Fernrohr 0,1 zurück, ohne `ComputeFovModifierEvent`; nur das Blickfeld der Welt, nie weiter als ohne Fernrohr,
weich ein- und ausgeblendet). **Die Anzeige** (`client/sky/StargazeHud`, über den Kamera-Overlays): Name in seiner Farbe (gefunden mit
✦), Segen, der Faden der zwei Sekunden und ein Hinweis (hinschauen; schon auf der Karte; heute Nacht schon gesegnet; wacht heute Nacht
über dich).

**Die Sternkarte** (`sky/StarChartItem`, `Starlore.STAR_CHART`; Bild `tools/star_chart_textures.py`): Rechtsklick schickt
`OpenStarChartPayload`, der Client öffnet `client/sky/StarChartScreen` – ein Nachthimmel (Sternenwinkel 108–247 von links nach rechts,
Neigung −50 bis 66 von oben nach unten, die Stunden darunter), gefundene Sternbilder mit Schein, Linien, Namen in ihrer Farbe, die
anderen blasse Punkte mit „?“; Tooltip mit Segen und Stunde, unten der Segen dieser Nacht. Rezept: zweimal Papier, Leuchttintenbeutel,
Amethystsplitter (formlos); in der Truhe der Sterndeuter am Sternensturz (Gewicht 3 von 49).

Spieltests `constellation_sky` (zu seiner Stunde hoch oben, mittags unter dem Horizont, oben Norden und nicht gespiegelt, Sterne um die
Mitte, Zielen in die Mitte trifft, 12° daneben nicht, die Stunden, weit genug auseinander), `constellation_find` (der erste Segen bis zum
Morgen, die zweite nur auf die Karte, keiner doppelt, eine neue Nacht, beide Erfolge), `constellation_watch` (erst nach 40 Takten,
Abschweifen und Wechseln setzen zurück, mit Fernrohr am Auge die Werte des Himmels am Ort) und `constellation_chart` (Rezept, Truhe der
Sterndeuter, Aufschlagen). Vorführung: `sternbilder`.

## Sonnenfinsternis (3.7.0)

**Wann** (`sky/Eclipse`): `scheduled(seed, tag)` – nur an Neumondtagen (Tag mod 8 = 4, so liegt sie nie auf einem Blutmond, der am
Vollmond kommt), ab Tag 10, aus Samen und Woche gestreut jeder vierte. Der Lauf hängt an der Tageszeit: Teilphase 3200–4400 (9:12 bis
10:24 Uhr), ganz verdeckt 4400–5600 (bis 11:36 Uhr), Teilphase bis 6800 (12:48 Uhr). `coverage` steigt und fällt dazwischen
gleichmäßig; die Dunkelheit ist `coverage`⁴ – das Licht sinkt erst, wenn fast alles verdeckt ist. `/kaw finsternis [an|aus]` ruft eine
für heute (vor 11:36 Uhr) oder morgen herbei.

**Die Welt in der Finsternis** ist eine eigene Schicht der Umgebungswerte, gebaut wie Minecrafts Wetter (`WeatherAttributes`): Ein Mixin
(`EnvironmentAttributeSystemMixin`, am Ende von `addDynamicLayers`) hängt für die Oberwelt – auf dem Server wie im Spiel – je Wert eine
zeitabhängige Schicht an, die die Abwandlung `Eclipse.DARKNESS` mit der Dunkelheit einblendet (`stateChangeLerp`; Ja/Nein-Werte kippen
bei halber Dunkelheit): Himmel mal tiefem Blau, Dunst und Wolken wie nachts, `SKY_LIGHT_LEVEL` auf 4 (wie nachts – `skyDarken` steigt,
draußen ist es dunkel, Monster erscheinen), Himmelslichtfarbe und -faktor wie nachts, Sterne (`STAR_BRIGHTNESS` mindestens 0,42),
`MONSTERS_BURN` aus, Augenblüten offen, Knarze wach, Bienen im Stock, Glühwürmchenbusch zirpt. Der Server rechnet die Dunkelheit aus
Samen und Uhr, das Spiel aus dem Tag, den ihm der Server sagt (`EclipsePayload`, bei Anmeldung, Weltwechsel und wenn sich etwas
ändert), und seiner eigenen Uhr.

**Der Lauf** (`LevelTickEvent`, jede Sekunde): morgens die Meldung der Sterndeuter, um 9:12 „Der Mond schiebt sich vor die Sonne …“,
um 10:24 der Titel „Sonnenfinsternis“ mit tiefem Leuchtfeuerklang, wer dabei ist, wird Zeuge, und um jeden Spieler erwachen bis zu drei
Monster (`awaken`: 16–32 Blöcke weit, unter freiem Himmel, von der Art, die dort nachts umgeht, nicht auf friedlich, höchstens acht in
der Nähe; während der Finsternis alle fünf Sekunden eines nach). Um 11:36 „Die Sonne kehrt zurück“ und der Erfolg
`adventure/eclipse` für jeden Zeugen, der lebt; wer in der Finsternis zehn Monster besiegt, `adventure/eclipse_hunter`. In
`CanPlayerSleepEvent` legt sich niemand schlafen (Minecrafts Bettregel ließe es im Dunkeln zu).

**Am Himmel** (`client/sky/EclipseSky`, `RenderLevelStageEvent.AfterSky`, im Raum der Sonne): Ein Mondquadrat (halbe Größe 9,5,
der helle Kern der Sonne 7,5) zieht schräg über die Sonne; gezeichnet wird nur der Teil, der vor dem Kern steht – vor dem hellen Himmel
bleibt der Mond unsichtbar, die Sonne wird zu einer Sichel. Kurz vor und nach der vollen Verdeckung funkelt die letzte Ecke (ein
Achtstern und ein Schein: der Diamantring); ganz verdeckt steht die Korona hinter dem schwarzen Mond – ein bleicher, sacht atmender
Schein, ein hellerer Ring und 14 feine Strahlen, die sich langsam drehen (additiv wie der Schein der Sternbilder). Bei Regen
verblasst alles mit der Sonne.

Spieltests `eclipse_schedule` (nur an Neumondtagen, nicht vor Tag 10, gut ein Viertel, nie mit dem Blutmond), `eclipse_curve` (vorher
und nachher nichts, halb verdeckt, eine Stunde ganz, symmetrisch, das Licht sinkt spät), `eclipse_world` (mit herbeigerufener Finsternis
und Testuhr: Himmelslicht wie nachts, Untote brennen nicht, Sterne, draußen dunkel, kein Schlaf, nicht im Nether, danach wie vorher)
und `eclipse_awaken` (Monster erwachen 16–32 Blöcke weit, wenn Monster erscheinen dürfen). Vorführung: `finsternis`.

## Vulkanausbruch (3.7.1)

**Der Berg** (`worldgen/site/Volcano`, Bauwerk `volcano`, `SiteKind.VOLCANO`): in Aschefeldern, Badlands, zerklüfteten Badlands,
Savanne, Savannenhochebene und zerzauster Savanne, gestreut im Raster 24/8 (verbreitert 38/17 Chunks, mit der Sperrzone um die
Königsburgen). `Kit.land` will ebenes Land: im Umkreis 24 höchstens 12 Blöcke Höhenunterschied, kein Wasser. Ein Kegel mit
Halbmesser 32 und dem Kraterrand in 30 Blöcken Höhe; das Profil ist hohl wie bei einem Schichtvulkan (`H · ((R − d) / (R − RIM))^1,6`,
oben steil, unten flach auslaufend), der Abstand d mit weichem Rauschen verzogen, der Grat mit Zacken aus Rauschen (ein paar Blöcke
breit, keine Nadeln), die Flanken wellig. Innen Vulkangestein mit Basalt und Schwarzstein; im Krater (Halbmesser 9) ein Lavasee
(Halbmesser 5, auf Magma), die Kraterwand nah am See glühend, drei Schlote (Glutspalten) im obersten Block der Kraterwand – vom See
aus der erste Block, der keine Lava ist. Drei erkaltete Lavaströme schlängeln sich hinab (oben glühendes Gestein und Magma, unten
Basalt mit glühenden Rissen und Schwarzstein), die Flanken fleckig aus Asche (mit Ascheschichten), Gestein, Bruchstein und Basalt,
dazu Felsbrocken; am Fuß (8 Blöcke) verbrannte Erde, grobe Erde und Asche unter Ascheschichten und neun verkohlte Bäume. Wo das Land
schon höher ist als der Berg, bleibt es. `Volcano.crater` ist die Mitte des Lavasees.

**Wann** (`volcano/Volcanoes`): Die Krater bei den Spielern sucht der Server alle zehn Sekunden in den geladenen Chunks (zehn um jeden
Spieler, `getStartForStructure`). `start(samen, krater, tag)` streut aus Samen, Krater und Tag jeden fünften Tag (ab dem zweiten)
eine Startzeit zwischen 1000 und 19000 (7 Uhr morgens bis 1 Uhr nachts). Ein Ausbruch dauert 2400 Takte – 400 Grollen, 1600 Ausbruch,
400 Abklingen – und läuft alle zwei Takte, aber nur, wenn ein Spieler keine 160 Blöcke entfernt ist; steht die Uhr (`advance_time`
aus), steht auch er (sonst flöge alle zwei Takte eine Bombe). `/kaw ausbruch` ruft beim nächsten bekannten Krater einen herbei.

**Der Lauf.** Grollen: die Meldung „Der Berg grollt …“, das tiefe Grollen der Basaltdeltas, Rauch, und die Erde bebt
(`VolcanoShakePayload` an die Spieler bis 96 Blöcke, je ferner, desto schwächer; im Spiel zittert die Kamera um gut ein Grad und klingt
ab). Ausbruch: Titel „Vulkanausbruch“, ein Knall, starkes Beben; Lavaspritzer, ein Strahl aus Flammen und eine Rauchsäule (einzelne
Teilchen des Signalfeuers mit einer Geschwindigkeit nach oben – mit einer Anzahl über null bekämen sie zufällige Richtungen und
schwebten nur im Krater); alle halbe Sekunde eine Lavabombe, auf dem Höhepunkt manchmal zwei; alle vier Takte fünf Flecken Asche
(8 bis 60 Blöcke weit, gleichmäßig über die Fläche): auf natürlichen festen Boden frische Asche, auf ein Feld Dünger; um jeden Spieler
in der Nähe fallen Aschenflocken. Abklingen: dünnerer Rauch, dann „Der Vulkan verstummt …“ und für jeden Zeugen des Ausbruchs, der
noch lebt, `adventure/eruption`.

**Die Lavabombe** (`LavaBombEntity`, wird nicht gespeichert): ein festgelegter Bogen wie beim Meteoriten – geradeaus vom Krater zum Ziel
(10 bis 40 Blöcke weit, auf der Höhenkarte) und ein Bogen nach oben (14 bis 38 Blöcke), 34 bis 80 Takte; im Spiel ein sich
überschlagender Brocken glühendes Vulkangestein mit Feuerfahne (`VolcanoClient.LavaBombRenderer`). Beim Aufschlag zischt sie im Wasser
nur. Sonst birst sie (Stärke 1,6, ohne Blöcke zu zerstören), natürlicher Boden darunter wird glühendes Gestein oder Magma, und ringsum
brennt es kurz – nur auf kahlem Gestein und Asche, nicht auf Gras (sonst stünde gleich die Savanne in Flammen) und nicht auf Magma
oder glühendem Gestein (darauf erlischt ein Feuer nie).

**Die Asche** (`FreshAshBlock`): ein Belag, ein Pixel hoch, als Hauch mit Lücken gezeichnet (Gras und Gestein scheinen durch) und
zufällig gedreht. Nach vier Zufallstakten – ein paar Minuten – sinkt sie ein (`bloom`): Erde, grobe, wurzelige und verbrannte Erde
werden Gras, und auf Gras wachsen Halme (42 %), Farne (8 %) oder Blumen (35 %: Mohn, Löwenzahn, Kornblume, Margerite,
Porzellansternchen, Zierlauch, rote und orange Tulpe); auf Sand und Stein verweht sie. Ohne festen Halt fällt sie. Abgebaut gibt sie
jedes zweite Mal Vulkanasche (`VolcanicAshItem`, ein `BoneMealItem`: sie düngt wie Knochenmehl; in der Hand ein plastisches Häufchen
mit Keimling).

Erfolge `adventure/volcano` (den Vulkan finden), `adventure/eruption` (einen Ausbruch aus der Nähe überstehen) und
`adventure/volcanic_ash`. Spieltests `volcano_schedule` (nicht vor dem zweiten Tag, etwa jeder fünfte, ganz innerhalb eines Tages,
der Lauf nach der Uhr und auf Befehl), `volcano_bomb` (Gras glüht, Bretter und Wasser nicht, kein Feuer im Gras, der Flug endet am
Ziel), `volcano_ash` (vier Zufallstakte, Gras und Blumen auf Erde und verbrannter Erde, auf Sand nichts, ohne Halt fort, Vulkanasche
als Dünger) und `volcano_site` (fern gebaut: Lavasee, der nicht ausläuft, Kraterrand, Schlote; ein Ausbruch mit Zeugen – Bomben,
Asche, der Erfolg). Vorführung: `vulkan` (eine gebaute Savanne in der leeren Vorführwelt; `vulkan_suche` sucht in einer echten Welt den
nächsten Vulkan und zeigt ihn von allen Seiten).

Nebenbei für die Spieltests: Plant ein Schritt, den ein Test mit `runAfterDelay` geplant hat, selbst einen weiteren, wuchs die Liste der
geplanten Schritte, während Minecraft sie durchlief – musste sie dabei umziehen, stürzte der ganze Lauf ab („this.wrapped is null“, in
etwa jedem zweiten vollen Lauf). `mixin/GameTestInfoMixin` hält solche Schritte zurück, bis der Durchlauf vorbei ist.

## Der verborgene Talentbaum (3.7.2)

**Nur noch der Baum.** Das Charakterfenster (`client/hero/CharacterScreen`) hat statt der Reiter Kampf und Handwerk mit ihren
Talentkarten und Plus-Knöpfen einen Reiter *Talentbaum* (Lesezeichen mit der Windrose des Baums): oben die freien Punkte beider Töpfe
(zu breit: kleiner gezeichnet), darunter je Weg (`HeroSkill.Arm`) eine Karte – Streifen in seiner Farbe, Bild, Name, Punkte im Weg
und Knoten mit Punkten; kann ein Knoten des Wegs gerade einen Punkt nehmen (`HeroLevel.blocked` ist null), leuchtet die Karte und
zeigt „Punkte frei“. Ein Klick öffnet den Baum an einem Knoten dieses Wegs (`focus`: einer, der Punkte nehmen kann, sonst der äußerste
sichtbare). Darunter der Knopf „Talentbaum öffnen“ (der Hinweis nennt beide Töpfe), dahinter ein goldener Schein, solange Punkte frei
sind, und ein Satz, wie der Baum wächst. Die Zeilen beim Stufenaufstieg nennen den Talentbaum.

**Verborgen.** `HeroLevel.Hero.revealed(knoten)`: zu sehen ist ein Knoten, wenn er offen ist (sein Vorgänger hat `need()` Punkte –
die Anfänge der Äste immer) oder schon Punkte hat. `TalentTreeScreen` zeichnet nur diese Knoten und die Äste zu ihnen; zu einem
verborgenen Nachfolger nur einen Ansatz (das erste Fünftel der Kurve in vier Stücken, die ins Dunkel verblassen). Verborgene Knoten
lassen sich weder zeigen noch anklicken (`nodeAt`). Wird ein Knoten offen, solange das Fenster offen ist (`openAt`), wächst der Ast in
0,6 Sekunden hinüber, ein heller Schein läuft mit, und der Knoten tritt ab 0,38 Sekunden aus einem Lichtring hervor. Der Hinweis
eines Knotens nennt statt der Namen seiner verborgenen Nachfolger nur die Schwellen („Ab 20 Punkten zeigt sich dahinter etwas
Verborgenes (19/20)“). Der Name eines Asts steht hinter seinem äußersten sichtbaren Knoten (`labelAt`, `deepest`), der Schein des
Asts an seiner Meisterschaft erst, wenn sie zu sehen ist; „Ganzer Baum“, der Zoom, der alles zeigt, und die Grenzen beim Verschieben
richten sich nach dem Sichtbaren (`bounds`).

Spieltest `tree_hidden` (am Anfang nur die Anfänge der Äste, ein Knoten zeigt sich genau mit den nötigen Punkten, Verborgenes nimmt
keine Punkte, nach dem Neuverteilen ist es wieder verborgen). Vorführung: `talent`.

Nebenbei: Zwei Spieltests, die selten zufällig scheiterten, sind robuster – `triton_defends` (die Wache darf auch eine Bedrohung aus
einem Nachbartest ins Visier nehmen) und `truffle_pig_wild` (ein paar Takte der langen Pause sind schon vergangen).

## Seltene Sternbilder (3.7.3)

**Zehn neue.** `sky/Constellation` hat hinten zehn neue Einträge (die Reihenfolge ist die der Bits auf der Sternkarte des Spielers –
neue nur hinten anhängen): Amboss, Fuchs, Einhorn, Rabe, Schild, Garbe, Feder, Wal, Schwan, Harfe, je mit Platz am Himmel, Farbe,
Segen (Stufe I, alle achtzehn verschieden), Sternen und Linien. Die Plätze liegen zwischen den alten acht (je mindestens 21° von jedem
anderen, am höchsten zwischen 20 und 4 Uhr) und so, dass sich auf der Sternkarte nichts überdeckt. `command()` gibt das Wort für den
Befehl.

**Der Himmelskalender.** `Stargazing.schedule(samen, nacht)` gibt die Bits der Sternbilder einer Nacht: Die Nächte zählen in Läufen zu
`cycle()` (so viele, wie es Sternbilder gibt – achtzehn). Für jeden Lauf zieht ein Zufall aus Weltsamen und Lauf je Nacht die Helle
des Monds (`|4 − nacht mod 8| / 4`, 1 bei Vollmond) plus etwas Zufall; die dunkelsten `PAIRS` (5) Nächte bekommen zwei Sternbilder,
die hellsten fünf keins, die übrigen acht eins. Dann werden die Sternbilder gemischt und der Reihe nach verteilt – so steht jedes in
jedem Lauf genau einmal am Himmel. `tonight(level)` fragt den Kalender (mit Merker für die Nacht) oder einen erzwungenen Himmel
(`force(level, bits)`, −1 hebt ihn auf; gilt nur für die eine Nacht, beim Serverstart vergessen). Das Fernrohr trifft auf dem
Server nur Sternbilder dieser Nacht (`aimed(blick, winkel, bits)`).

**Das Spiel erfährt es.** `network/ConstellationsTonightPayload` (die Bits) schickt der Server bei der Anmeldung, jede Sekunde, wenn
sich der Himmel geändert hat (eine neue Nacht beginnt um sechs Uhr morgens), und sofort nach `force`. `client/sky/ConstellationSky`
merkt sich die Bits (`tonight()`), zeichnet nur diese Sternbilder und blendet jedes über zwei Sekunden ein oder aus (`PRESENCE`); es
zielt auch nur auf sie. Schaut man in einer Nacht ohne Sternbild gut zweieinhalb Sekunden durchs Fernrohr zum Himmel (`skyward()`),
blendet `StargazeHud` leise „Heute Nacht zeigt sich kein Sternbild“ ein. Das Fernrohr blickt nachts 4,4-mal weiter als sonst (statt
3,4), damit auch die höheren neuen Bilder ganz hineinpassen.

**Die Sternkarte** (`StarChartScreen`) zeigt alle achtzehn auf einem etwas weiteren Himmel (Sternenwinkel 104 bis 256, Neigung −56 bis
66) und kleiner (`scale`). Die Sternbilder dieser Nacht bekommen einen goldenen Stern vor dem Namen (bzw. dem Fragezeichen) und einen
sanft pulsierenden Schein, ihr Hinweis die Zeile „Heute Nacht am Himmel“. Unten steht, ob einen heute Nacht schon eines segnet – und
welche heute Nacht am Himmel stehen („Wal und ein unbekanntes Sternbild“, „zwei unbekannte Sternbilder“, „kein Sternbild“); hat einen
noch keins gesegnet, steht der Himmel oben und darunter der Hinweis, wie man sie findet.

**Erfolge und Befehl.** *Sternstunde* (`adventure/star_hour`): ein zweites Sternbild in derselben Nacht gefunden (meldet `find`).
*Sterndeuter* verlangt alle achtzehn (die Kriterien laufen über alle Sternbilder). `/kaw sternbilder` nennt die Sternbilder dieser
Nacht; mit Cheats stellt `/kaw sternbilder <Name>` eines dazu, `keins` leert den Himmel, `kalender` gibt ihn dem Kalender zurück.

Spieltests: `constellation_nights` (je Lauf jedes genau einmal, 5/8/5 Nächte mit 2/1/0, nie mehr als zwei, derselbe Samen derselbe
Himmel, ein anderer ein anderer, um Neumond eher zwei; heute Nacht der Kalender oder der erzwungene Himmel, das Fernrohr trifft nur
diesen, achtzehn verschiedene Segen); `constellation_find` prüft dazu die Sternstunde, `constellation_sky` alle achtzehn am Himmel.
Vorführung: `sternbilder` (der weite Himmel mit nur zwei Sternbildern, der Wal im Zenit, Einhorn, Harfe und Fuchs zu ihrer Stunde, die
Sternkarte, eine leere Nacht).

## Waldbrand (3.7.4)

**Hitzetage** (`wildfire/ForestFires`): `heatDay(samen, tag)` – nur im Sommer (`Seasons.of(tag)`), aus Weltsamen und Tag gemischt
(SplitMix64) jeder vierte Tag, im Schnitt um zwei je Sommer. Mit Jahreszeiten und ohne Regen meldet der Server an einem Hitzetag ab
`WARN` (1000, sieben Uhr) die Warnung im Gespräch und ab `STORM_START` (8000, zwei Uhr nachmittags) „Donner grollt aus wolkenlosem
Himmel …“; bis `STORM_END` (9200) tobt das Gewitter (`storming`; `/kaw waldbrand` ruft es 1200 Takte lang herbei, zu jeder
Jahreszeit). Dann würfelt der Server jede Sekunde für jeden Spieler, der kein Zuschauer ist, mit 1 zu `STRIKE_ODDS` (8) einen
Einschlag (`strike`): zehn zufällige Stellen 20 bis 72 Blöcke um ihn, die höchste gewinnt (Laub und Stämme zählen 16 Blöcke höher).
Der Blitz ist nur zum Sehen und Hören (`setVisualOnly`: kein gewöhnliches Feuer, kein Schaden); er zündet mit `IGNITE_CHANCE` (35 %),
nur wenn in `BLAZE_SPACING` (96 Blöcken) noch kein Brand ist, und nur, was brennt (`fuel`).

**Ein Brand** (`Blaze`: Ursprung, Beginn und die letzten 48 Flammen als Front): `ignite` setzt eine Flamme in die Luft neben den
getroffenen Block (am liebsten obendrauf) und meldet „Ein Blitz hat den Wald entzündet!“ über der Schnellleiste an Spieler bis 96
Blöcke. Ausbreiten darf sich ein Brand nur bis `RADIUS` (28 Blöcke waagerecht, 40 senkrecht) um den Ursprung und `DURATION` (7200
Takte) lang (`covered`); nach weiteren 2400 Takten wird er vergessen. Brände und Flammen merkt sich nur der laufende Server – nach
einem Neustart brennen die Flammen bloß noch aus.

**Was brennt** (`fuel`): gewachsenes Laub (nicht `persistent` – Hecken brennen nicht), Unterholz (`#kingdomsatwar:wildfire/brush`:
kleine Blumen, Gras, Farne, Büsche, Laubstreu, Ranken, Glühwürmchenbusch, trockenes Gras, Blütenteppiche, hohe Blumen) und Stämme
(`#overworld_natural_logs`), die zu einem Baum gehören (`trunk`: darunter liegt, durch Stämme und verkohlte Stämme hindurch,
gewachsener Boden – `#substrate_overworld` oder Brandboden –, oder gleich daneben hängt gewachsenes Laub). Nie aber nah an Gebautem
(`sheltered`: ein Block aus `#kingdomsatwar:wildfire/shelter` bis `SHELTER` (4) Blöcke weit – Bretter, Holztüren, Betten, Wolle,
Holzzäune und -tore, Holztreppen, -stufen und -falltüren, Lagerfeuer, Kerzen, Schilder, Truhen, Fässer, Glas, Werkbank, Öfen,
Bücherregal, Lesepult, Fackeln, Laternen, Heu, Leitern, Glocke, Komposter, Arbeitsblöcke, Ackerboden, Trampelpfad); die Antwort gilt
für einen ganzen Würfel von vier Blöcken und wird alle 30 Sekunden vergessen.

**Das Waldfeuer** (`WildfireBlock`, ein `BaseFireBlock` wie das Feuer, aber eigener Block im Tag `#fire`: Alter 0 bis 15, liegt auf
dem Boden oder hängt an brennbaren Seiten; im Spiel die Bilder des gewöhnlichen Feuers, dazu Funken; ohne Beute, kein Portal): Alle
22 bis 31 Takte ein Schritt (`step`), wenn ein Spieler nah genug ist (`canSpreadFireAround`). Regen löscht (30 % plus 3 % je Alter).
Die Nachbarn brennen (`burn`): Laub zu einem Drittel – halb Flamme, halb fort; Unterholz zur Hälfte Flamme; ein Stamm zu einem
Neuntel verkohlt (`charred_log`, die Achse bleibt); zu einem Drittel verbrennt der Boden darunter (`scorch`: Gras, Erde, grobe und
wurzelige Erde, Podsol und Moos unter Luft, Flammen oder Unterholz werden Brandboden). Dann greift es weiter (`spread`): in die Luft
rings um die Flamme (3 × 3, eins tiefer bis drei höher) neben Brennbares – Laub zählt 3, Unterholz 2, ein Stamm 1, je Punkt 7 %
(höchstens 50 %), mehr als einen Block höher nur 45 % davon, ältere Flammen seltener. Ohne Nahrung erlischt eine Flamme (auf festem
Grund erst ab Alter 4), mit Alter 15 bald sowieso. Gewöhnliches Feuer entsteht dabei nie.

**Löschen.** Verdrängt Wasser eine Flamme (`affectNeighborsAfterRemoval`), zählt das für den nächsten Spieler bis 12 Blöcke,
Ausschlagen (`playerWillDestroy`) für den, der schlägt; nach zwanzig gelöschten Flammen `adventure/firefighter` (je Spieler gezählt,
beim Serverstart vergessen).

**Rauch und Tiere.** Alle zwei Takte steigt über jedem Brand Rauch auf (`smoke`; Teilchen des Signalfeuers mit fester Geschwindigkeit
nach oben, an alle Spieler bis 512 Blöcke): je nachdem, wie viel an der Front brennt, ein bis fünf Wölkchen, abwechselnd über der
Mitte der brennenden Front (verstreut) und über einzelnen Flammen – immer über der obersten Schicht (Höhenkarte `MOTION_BLOCKING`;
unter den Kronen blieben sie am Laub hängen) und mit einem Wind je Brand, der die Säule leicht neigt. Jede Sekunde fliehen die Tiere
bis 20 Blöcke um die jüngste Flamme (`DefaultRandomPos.getPosAway`, schneller als sonst), und Spieler bis 64 Blöcke um den Ursprung
bekommen `adventure/wildfire`.

**Brandboden** (`wildfire/BurntSoilBlock`, `#dirt`, mit der Schaufel): gibt Erde (mit Behutsamkeit sich selbst). Bei jedem
Zufallstakt wird er zu 1/40 wieder Gras (hell genug, nichts Festes darüber), zu 2/40 wächst ein Weidenröschen darauf, zu 1/400 ein
Setzling nach dem Biom (Taiga Fichte, Birkenwald Birke, Dschungel, Savanne Akazie, Kirschhain Kirsche, sonst Eiche) – nicht, solange
darüber eine Flamme brennt. **Weidenröschen** (`fireweed`): eine Blume wie die anderen (in der seltsamen Suppe Sättigung, magenta
Farbstoff, im Topf `potted_fireweed`). Die Bilder von Weidenröschen und Brandboden zeichnet `tools/wildfire_textures.py`; das
Waldfeuer nimmt die Modelle des gewöhnlichen Feuers.

Erfolge `adventure/wildfire` (*Der Wald brennt*), `adventure/firefighter` (*Brandwache*, ein Ziel) und `adventure/fireweed` (*Aus der
Asche*). Befehle `/kaw waldbrand` (ein Hitzegewitter jetzt) und `/kaw waldbrand blitz` (der Blitz in den nächsten Wipfel bis 48 Blöcke,
nicht bei Gebautem). Spieltests: `wildfire_fuel` (Laub, Unterholz und Stämme brennen – gesetztes Laub, ein Stamm auf Stein ohne Laub
und alles bei Brettern nicht), `wildfire_heat_days` (nur im Sommer, um zwei je Sommer, derselbe Samen dieselben Tage),
`wildfire_strike` (in einen Wipfel: ein Brand; in Stein: nichts), `wildfire_douse` (ausschlagen und Wasser zählen für die
Brandwache), `wildfire_regrowth` (Weidenröschen, dann Gras; unter einer Flamme nichts) und `wildfire_forest` (ein Wald fern der anderen
Tests: Laub verbrennt, Stämme verkohlen, Brandboden – das Haus, die Hecke und der Baum außerhalb bleiben, gewöhnliches Feuer gibt es
nirgends, der Zeuge hat den Erfolg). Vorführung: `waldbrand` (ein Sommerwald mit Wiese und Hütte in der leeren Vorführwelt; ein Blitz,
der für die Bilder stehen bleibt, nur beim Zuschauer).

## Der Pfeilmacher (3.7.5)

**Die Pfeile** (`registry/Fletching`, `fletching/ArrowKind`): vier Gegenstände `steel_arrow`, `silver_arrow`, `barbed_arrow`,
`fire_arrow` (`CraftedArrowItem`, ein `ArrowItem`, im Tag `#minecraft:arrows` – so nehmen Bogen und Armbrust sie wie jeden Pfeil; der
Spender schießt sie, weil `Fletching.registerDispensers` sie beim Start als Geschosse anmeldet). Im Flug sind alle vier ein Wesen
`crafted_arrow` (`CraftedArrowEntity`, ein `AbstractArrow` wie der Pfeil von Minecraft); welche Art, steht in einem gesendeten Byte
(Reihenfolge von `ArrowKind`, im Spielstand `Kind` – nur hinten anhängen). `CraftedArrowRenderer` nimmt das Pfeilmodell von Minecraft mit
dem Bild der Art. „Unendlichkeit“ wirkt nicht (sie gilt nur für `minecraft:arrow`).

**Was sie können.** *Stahl*: Grundschaden 3 statt 2 (der Schaden ist Grundschaden mal Tempo, aufgerundet – mit voll gespanntem Bogen 9
statt 6). *Silber*: gegen `MoonsilverBladeItem.isBane` (Untote, Werwesen, Schattenwesen) während des Treffers doppelter Grundschaden,
danach Leuchten für 60 Takte, Funken und ein heller Klang; im Flug funkelt er. Fällt so ein Wesen, bekommt der Schütze
`kingdoms/silver_hunt`. *Widerhaken*: `Bleeding.inflict` für 95 Takte – der Zustand `bleeding` (`fletching/Bleeding`) schadet jede
20 Takte um 1 (Schadensart `bleeding`: durch Rüstung und Schild, ohne Rückstoß; „… ist verblutet“), der erste Tropfen 15 Takte nach dem
Treffer (sonst schluckte ihn die Schutzzeit des Treffers), also viermal; Untote und `#kingdomsatwar:bloodless` (Golems, Schleime,
Glutgeister, Windgeister, Knorze, Schreinlinge, Plagegeister, Wichtel, die Golems der Dungeons, der Messingwächter – dazu die Wesen
von Minecraft, die sie ersetzen) bluten nicht. *Brandsatz*: Der Pfeil brennt vom Abschuss an (wie mit „Flamme“, also zündet er Lagerfeuer, Kerzen und
TNT), sein Ziel brennt 8 Sekunden; beim ersten Aufprall (Wesen oder Block, nur solange er brennt – Wasser löscht ihn) fängt jedes Wesen
bis 1,5 Blöcke um die Stelle 4 Sekunden Feuer, außer dem Schützen; Flammen, Rauch, das Zischen einer Feuerkugel. Im Boden brennt er
höchstens noch 4 Sekunden; aufgehoben gibt er einen gewöhnlichen Pfeil.

**Woher.** Werkbank: Stahl- bzw. Seesilberbarren über Stock über Feder (je 4); 4 Pfeile und ein Eisenbarren (4 Widerhakenpfeile);
4 Pfeile, Kohle oder Holzkohle (`#minecraft:coals`) und Faden (4 Brandpfeile). Der Pfeilmacher im Dorf (`VillageTrades`) verkauft je 8
für 12, 16, 12 und 10 Bronze. Erfolge `kingdoms/fletcher` (*Pfeilmacher*: jeden der vier einmal besessen) und `kingdoms/silver_hunt`
(*Silber gegen die Nacht*, ein Ziel). Die Bilder (Gegenstände, im Flug, das Zeichen der Blutung) zeichnet `tools/fletching_textures.py`.

Spieltests: `arrows_heads` (Stahl trifft ein Schwein um die Hälfte härter als ein gewöhnlicher Pfeil, Silber ein Schwein gleich, einen
Untoten doppelt), `arrows_barbed` (das Schwein blutet durch 20 Rüstung um genau vier halbe Herzen mehr als ein Vergleichsschwein, die
Art des Schadens stimmt, die Blutung endet; ein Untoter und ein Golem bluten nicht), `arrows_fire` (das Ziel brennt lange, das Schwein
daneben kurz, das ferne nicht, kein Block brennt, ein Lagerfeuer wird entzündet, aufgehoben ein gewöhnlicher Pfeil), `arrows_shoot`
(alle vier im Tag, jeder fliegt als seine Art mit seinem Grundschaden; der Bogen nimmt einen Stahlpfeil, der Spender schießt einen
Silberpfeil) und `arrows_silver_hunt` (der Pfeilmacher verkauft alle vier; ein Silberpfeil erlegt einen Untoten – der Erfolg).
Vorführung: `pfeilmacher` (Werkstatt, Laden, Fenster, gespannter Bogen, Stahlbolzen im Flug, Werwolf, Blutung, Brandpfeil und drei
brennende Banditen, ein Lagerfeuer in der Dämmerung).

Nebenbei: `vampire_bat_sun` wartet jetzt, bis der Schatten unter dem neuen Dach angekommen ist (bei voller Last rechnet das Licht
manchmal länger als eine Sekunde nach), statt fest eine Sekunde.

## Der Fallensteller (3.7.6)

**Wann Wild kommt** (`trapping/Traps`): Schlinge und Kastenfalle ticken zufällig, aber nur, solange sie leer (und die Falle beködert)
sind. Bei jedem Zufallstakt prüft `Traps.quiet`: Blocklicht unter 8 (kein Fackelschein), Himmelslicht ab 8 (draußen – unter Laub reicht
es, in Höhlen und Häusern nicht; im Nether und End gibt es keins) und kein Spieler außer Zuschauern näher als 12 Blöcke. Dann geht mit
`Traps.lucky` nachts (`isDarkOutside`) eins von 5, am Tag eins von 10 hinein – bei drei Zufallstakten je Takt etwa alle sechs bzw. zwölf
Minuten. `Traps.hand` legt den Fang ins Inventar (was nicht passt, fällt zu Boden) und verleiht `adventure/trapper`, bei einem
Silberfuchs auch `adventure/silver_fox`; `Traps.caught` (auch beim Freilassen) nur die Erfolge.

**Der Fang** (`trapping/Prey`, im Blockzustand `prey`): `field_hare`, `snow_hare`, `desert_hare`, `red_fox`, `silver_fox`,
`arctic_fox`, `desert_fox` – Hasen nach dem Biom (`WildAnimals.snowy` oder `#spawns_white_rabbits` Schneehase, `FarmAnimals.warm`, Wüste
oder Tafelberge Wüstenhase, sonst Feldhase), Füchse wie die wilden Füchse (`WildFox.breedFor`: im Schnee 85 % Polarfuchs, in Wüste und
Tafelbergen der Wüstenfuchs, in der Taiga 10 % Silberfuchs, sonst 4 %). `loot` gibt bei Hasen rohe Kaninchen und ein Kaninchenfell (die
Pfote mit eins zu `FOOT`), bei Füchsen ihr Fell; `release` setzt einen `Hare` bzw. `WildFox` mit der passenden Rasse vor die Falle (ist
dort kein Platz, darüber).

**Schlinge** (`trapping/SnareBlock`, `snare`): `facing` und `prey` (nur Hasen); ohne Kollision, sofort abgebaut; hält sich nur auf
`#substrate_overworld` (Erde, Gras, Moos, Schlamm), `#sand` und `#snow` mit fester Oberseite. Läuft ein echter `Hare` hindurch
(`entityInside`), bleibt er hängen – der Mordshase zerreißt sie (übrig bleibt ein Faden), Hasen mit Namen, an der Leine und Junge
nicht. Rechtsklick: ein Kaninchen, ein Fell, Pfote 1/20; danach reißt sie zu 1/5 (Meldung im Aktionsbalken), sonst ist sie wieder
gestellt. Wer eine volle Schlinge abbaut, bekommt den Fang dazu (nicht im Kreativmodus).

**Kastenfalle** (`trapping/AnimalTrapBlock`, `animal_trap`): `facing`, `bait` (`none`, `greens` – `#rabbit_food`; `berries` –
`#fox_food`) und `prey`. Köder geht nur in eine leere Falle ohne Köder (einer wird verbraucht). `spring`: Grünzeug fängt den Hasen,
Beeren den Fuchs der Gegend; der Köder ist weg, die Tür fällt (Klang der Eisenfalltür). Rechtsklick: Hase zwei Kaninchen und ein
Fell (Pfote 1/10), Fuchs sein Fell; geduckt mit leerer Hand `release`. Abbauen einer vollen Falle lässt das Tier frei. Mit der Axt.

**Felle und Teppiche** (`registry/Trapping`): `fox_pelt`, `silver_fox_pelt` (ungewöhnlich), `arctic_fox_pelt`, `desert_fox_pelt`; je
ein `PeltRugBlock` (`fox_rug` …, wie ein Teppich: 1 Pixel hoch, braucht etwas darunter, `facing` nach dem Blick) aus Fell und Leder.
Der Gerber (`VillageTrades`, `TANNER`) kauft die Felle für 5, 6, 8 und 27 Bronze (vor Rabatt) und verkauft 2 Schlingen für 4 und eine
Falle für 18 Bronze; in der Gerbereitruhe auch Schlingen und ein Fuchsfell. Rezepte: 2 Fäden und ein Stock → 2 Schlingen; Bretter,
Eisengitter und Haken (`PPP`/`BHB`/`PPP`) → Kastenfalle.

**Modelle** (`datagen/TrappingModels`, alle nach Norden, gedreht über `facing`): die Schlinge mit Pflock, Knoten und der Schlaufe als
beidseitige Fläche (straff um den Hals des Hasen, wenn einer darin sitzt); die Kastenfalle mit Brettern, Gitterfenstern in den
Seitenwänden, zwei hohen Führungspfosten und der Falltür (offen hochgezogen, zu unten), Trittbrett, Köder und Fang aus Quadern
(sitzender Hase mit angelegten Ohren, liegender Fuchs; der Wüstenfuchs mit gedrehten großen Ohren). Zehn Modelle für die Falle (offen
ohne Köder, mit Grünzeug, mit Beeren; zu mit jedem der sieben Fänge) und ein eigenes für Inventar und Hand (die offene Falle, kleiner
gehalten – mit den Pfosten ist sie höher als ein Block). Die Bilder (Fell und helles Fell je Tier, das
Gitter, Köder, Schnur und Schlaufe, Felle, Teppiche auf Leder, die Schlinge als Gegenstand) zeichnet `tools/trapping_textures.py`.

Erfolge `adventure/trapper` (*Fallensteller*) und `adventure/silver_fox` (*Silberfell*, ein Ziel). Spieltests: `traps_snare` (hält
auf Gras, nicht auf Stein; ein Feldhase bleibt hängen, der Mordshase zerreißt sie und lässt Schnur zurück; der Fang gibt ein Kaninchen
und ein Fell und „Fallensteller“), `traps_box` (die Waren des Gerbers; eine Karotte wird Köder, ein zweiter Köder passt nicht dazu;
Grünzeug fängt einen Hasen – zwei Kaninchen und ein Fell –, Beeren einen Fuchs, der geduckt mit seinem Fell davonläuft; ein
Silberfuchs gibt sein Fell und „Silberfell“) und `traps_quiet` (kein Wild neben einer Fackel, in einer Steinhütte oder neben einem
Spieler; draußen im Dunkeln geht in 400 Zufallstakten ein Hase in die Falle – geprüft, wenn kein anderer Test jemanden in die Nähe
gestellt hat). Unter der Testfläche ist übrigens nur Luft über Barrieren: wer unten dicht braucht, setzt selbst einen Boden.
Vorführung: `fallensteller` (das Lager am Waldrand, Köder, Fang hinter der Gittertür, ein Fuchs läuft frei, Teppiche in der Hütte,
der Laden, Fenster und Hand, die Dämmerung; dann ein Schneefeld und eine Wüste je 400 Blöcke entfernt – jedes mit eigenem Horizont).

## Die Verkleidung (3.7.7)

**Die Farben** (`war/Disguise.wears`): ein Wappenrock oder Umhang (`GarmentItem`, nicht die Kapuze) auf seinem Zubehörplatz, dessen
Farbe `GarmentItem.rgb(realm.field())` ist und dessen Muster genau `realm.heraldry(...)` sind – so, wie `TailorTableMenu.tailor` das
Stück mit dem Banner des Reichs (`Realm.banner`) macht. `fools(level, realm, player)`: in den Farben, kein Zuschauer, nicht enttarnt.
Das Banner weht in den Dörfern des Reichs (`RealmVillages`) und hängt in seinen Burgen; ein Hauptmann, den ein Spieler besiegt, lässt
es fallen (`LivingDropsEvent`). Wappenrock und Umhang mit Wappen sagen es im Fenster (`item.kingdomsatwar.garment.disguise`).

**Die Krieger** (`entity/realm/RealmWarriorEntity`): `isIntruder` ist jetzt `intruder(target) && !fooledBy(target)` – für die
Besatzung der Burgen, die Heerhaufen, den Alarm und die Turmwachen (`WatchTargetGoal`: `watchEnemy && watchSees && !fooledBy`).
`fooledBy` ruft `Disguise.fooled`: der Erfolg `kingdoms/false_colors` und höchstens alle 6000 Takte die Meldung
`message.kingdomsatwar.disguise.fooled` über der Leiste.

**Misstrauen** (`Disguise.watch`, jede Sekunde aus `PlayerTickEvent.Post`; nicht im Kreativ- oder Zuschauermodus): Unter den Kriegern
bis `NEAR` = 6 Blöcke mit freiem Blick, die er täuscht, zählt der genaueste – Fußknecht und Schütze 1, Ritter und Hauptmann 2,
Herrscher 3 –, beim Rennen 1 mehr; ist keiner da, verfliegt es um 1. Der Wert liegt nur im Speicher (`SUSPICION` je Spieler, `calm`
vergisst ihn). Steht er einem Herrscher eines Reichs, mit dem er im Krieg liegt (`RealmState.atWar`), näher als `THRONE` = 5 Blöcke:
Erfolg `kingdoms/throne_spy`. Die Anzeige `meter` (zwölf ■ und □; gelb, ab 6 orange, ab 9 rot) kommt als Meldung über der Leiste.

**Enttarnt** (`Disguise.unmask`): bei `LIMIT` = 12 oder sobald er in den Farben einen Krieger des Reichs verletzt
(`LivingDamageEvent.Post`). Der Anhang `DISGUISE_BURNT` (Reich → bis wann, in Spielzeit; bleibt über den Tod hinaus) bekommt jetzt +
`BURNT` = 24000 Takte; ein Horn (`RAID_HORN`), die Meldung `disguise.unmasked`, und die Krieger des Reichs bis `ALARM` = 24 Blöcke, die noch
kein Ziel haben und ihn jetzt als Eindringling sehen, greifen an.

Erfolge `kingdoms/false_colors` (*Unter falscher Flagge*) und `kingdoms/throne_spy` (*Bis vor den Thron*, eine Herausforderung), beide
nach `kingdoms/coat_of_arms`. Spieltests: `disguise_colors` (nur Farbe und Wappen des Reichs zusammen zählen, nicht für ein anderes
Reich, nicht die Kapuze; der Umhang zählt), `disguise_guard` (eine Wache von Silberau greift den Eindringling an, in ihren Farben nicht –
„Unter falscher Flagge“ –, enttarnt wieder, nach dem Tag nicht mehr), `disguise_suspicion` (ein Fußknecht von Dornfels enttarnt nach
zwölf Sekunden, ein Ritter von Eisenmark nach sechs, ein Ritter in neun Blöcken gar nicht; vor dem Herrscher von Silberau im Krieg
„Bis vor den Thron“) und `disguise_strike` (wer zuschlägt, ist enttarnt; ein Hauptmann von Eisenmark lässt sein Banner fallen).
Vorführung: `verkleidung` (eine Stammburg von Rabenstein auf dem Rasen: Schneidertisch und Fenster, im Tor, vor dem Torhaus, im Hof,
auf dem Wehrgang, das Misstrauen im Thronsaal, vor dem Herrscher, enttarnt; für die Ansicht von außen rückt das Attribut
`camera_distance` die Kamera weiter weg, und `ShowcaseRunner.Step.screenshot(name, true)` lässt einen eben erzielten Erfolg im Bild).

## Der Angelwettbewerb (3.7.8)

**Der Kalender** (`fishing/FishingContest`): Wettbewerbstag ist `Seasons.dayOf(day) == DAY` (= 6, der siebte Tag jeder Jahreszeit, drei
Tage nach dem Dorffest), geangelt wird von `FROM` = 1000 (sieben Uhr) bis `UNTIL` = 12000 (Sonnenuntergang). `open(level)` gilt nur mit
Jahreszeiten (nicht im Spieltest-Server), außer der Befehl hat den Tag erzwungen (`force`) – oder vorzeitig beendet (`close`). Jede
Sekunde (`LevelTickEvent.Post`, Oberwelt): am ersten Tick des Tages die Ansage an alle; alle fünf Sekunden laden die Dörfer um jeden
Spieler ein (`invite`: je Dorfplatz mit einem Fischer, keine Vampirdörfer, bis `REACH` = 96 Blöcke); dann für jeden Wettbewerb `tick`.
Ist es vorbei (Sonnenuntergang, neuer Tag, Befehl), endet jeder mit `finish`.

**Ein Wettbewerb** (`FishingContest.Contest`, nur im Speicher, je Dorfplatz): die Mitangler (`Rival`: der Fischer zuerst, dann bis zu zwei
Bewohner mit Namen, die dem Dorfplatz am nächsten sind) mit ihrem Fang des Tages – ausgewürfelt mit dem Samen aus Dorfplatz und Tag:
der Fischer wirft viermal aus (zwei von drei Würfen „perfekt“), die anderen zwei- oder dreimal, jeder Fang zu einer Zeit zwischen
`FROM` + 300 und `UNTIL` − 300; die Arten aus `pool` (im Kalten Forellen, Saiblinge, Hechte, Lachse; im Warmen Karpfen,
Schlammspringer, Piranhas; sonst Karpfen, Barsche, Forellen, Hechte, Lachse; selten ein Stör oder Arapaima), die Größe mit
`FishSpecies.rollSize`. Dazu die Angler (je Spieler der größte Fisch). `ranking(time)`: der größte zuerst, bei gleicher Größe der
frühere. `tick` verkündet, wenn ein Bewohner die Führung übernimmt, und stellt die `ServerBossEvent`-Leiste (blau: Dorf, wer vorn liegt
mit Fisch und Größe, die verbleibende Zeit) allen Spielern bis `RADIUS` = 80 Blöcke vom Dorfplatz (waagrecht) zu.

**Der Fang** (`Fishing.land` → `FishingContest.caught`): Läuft der Wettbewerb, zählt ein Fisch, dessen Haken bis `RADIUS` vom Dorfplatz
lag (beim nächsten Dorf). `enter`: nur ein größerer als der bisher beste des Spielers; die Meldung sagt Fisch, Größe und Platz, wer
vorn liegt, bekommt „Du führst!“ (und die anderen am Wasser die Nachricht). Für Vorführungen: `Fishing.devSpecies` und `devCm` geben
den nächsten Biss vor.

**Die Siegerehrung** (`finish`): Die Rangliste geht an alle am Wasser und alle Angler; die ersten drei Spieler bekommen den Pokal
(`trophy`: Gold, Silber, Bronze mit zwei Zeilen Beschriftung – Wettbewerb und Fang) und 3 Silber-, 1 Silber- oder 4 Bronzemünzen
(`placeItemBackInInventory`), einen Titel („Erster Platz!“ …) und einen Klang; die anderen ihren Platz. Der Sieger bekommt
`adventure/fishing_contest`; die Jahreszeiten seiner Siege stehen in den bleibenden Spielerdaten (`kingdomsatwar.fishing_contests`, ein
Bit je Jahreszeit) – alle vier: `adventure/angler_king`. Befehl `/kaw angelwettbewerb` (wann; `start` springt zum Morgen des nächsten,
`ende` beendet die laufenden).

**Die Pokale** (`registry/Angling`, `fishing/AnglerTrophyBlock`): `gold_angler_trophy` (selten), `silver_angler_trophy`,
`bronze_angler_trophy` im Reiter „Angeln“, mit der Spitzhacke; `facing` zum Spieler. Modell (`datagen/TrophyModels`, nach Norden):
Sockel aus Nussholz mit einem Rand und einem Schild aus Metall, Fuß, Schaft mit Knauf, der Kelch (innen dunkel) mit zwei Henkeln, ein
Fisch aus sechs um 32° gedrehten Quadern springt heraus; eigenes Modell für Inventar und Hand. Bilder aus `tools/trophy_textures.py`
(poliertes Metall mit Glanzstreif, das dunkle Innere, Nussholz).

Erfolge `adventure/fishing_contest` (*Der größte Fisch*) und `adventure/angler_king` (*Anglerkönig*, eine Herausforderung). Spieltests:
`contest_calendar` (der siebte Tag, sieben Uhr bis Sonnenuntergang), `contest_rivals` (der Fischer zuerst und die zwei nächsten Nachbarn,
viermal ausgeworfen, alles zur rechten Zeit, am selben Tag derselbe Fang), `contest_catch` (Platz zwei, dann vorn, ein kleinerer zählt
nicht; über das Angeln nur während des Wettbewerbs und nur am Wasser des Dorfs) und `contest_prize` (Gold mit Beschriftung, drei
Silbermünzen und „Der größte Fisch“; Silber für den Zweiten; vier Jahreszeiten: „Anglerkönig“). Vorführung: `angelwettbewerb` (ein
Fachwerkdorf am Teich aus einzelnen Gebäuden – Fischerhütte mit Steg, Wohnhaus, Bäckerei, Windmühle –: die Ansage, der Fischer führt,
der Steg, der Drill und der Fang, „Du führst!“, die Siegerehrung bei Sonnenuntergang, das Siegertreppchen, der Pokal im Fenster und in
der Hand).

## Die Lagerfeuer-Geschichten (3.7.9)

**Die Lagerfeuernächte** (`campfire/Campfires`): Alle zehn Sekunden (`LevelTickEvent.Post`, Oberwelt, nicht im Spieltest-Server) zwischen `FROM` = 13000 (Dämmerung)
und `UNTIL` = 18000 (Mitternacht) wird jeder Spieler einmal je Nacht geprüft: `night(uuid, day)` – ein Hash aus Spieler und Tag, etwa jede
dritte Nacht. Ist er dann draußen (`outdoors`: unter freiem Himmel, nicht im Wasser, nicht tiefer als vier Blöcke unter dem Meeresspiegel,
kein Dorfbewohner bis 48 Blöcke) und lagert bis `CROWD` = 96 Blöcke noch kein Wanderer, sucht `spot` 20-mal einen Platz `NEAR` = 16 bis
`FAR` = 28 Blöcke entfernt: `flat` – fünf mal fünf Blöcke fester Boden (kein Wasser, kein Laub, kein Eis), darüber zwei frei. `camp`
setzt das brennende Lagerfeuer, im Süden zwei entrindete Fichtenstämme (Achse X) als Bank, im Westen zwei braune Teppiche als Decke –
nur wo Luft oder Gras war – und den Wanderer 1,6 Blöcke nördlich vom Feuer, Blick nach Süden; der Spieler liest „In der Ferne flackert
ein Lagerfeuer“. Befehl `/kaw lagerfeuer` (mit Cheats): ein Lager in der Nähe, jetzt.

**Der Wanderer** (`campfire/WandererEntity`, `PathfinderMob`, `MISC`, 0,6 × 1,95): drei Gesichter (`DATA_VARIANT`; das letzte eine Frau),
ein Name aus `TownNames.citizen`; `DATA_SITTING`, solange er auf seinem Platz ist (alle Sekunde geprüft; ein Treffer steht ihn auf, die
`SeatGoal` bringt ihn zurück). Wer ihm bis `GREET` = 10 Blöcke nahe kommt, liest einmal „Am Feuer sitzt … und winkt dich heran“.
`mobInteract` → `listen`: jedem Spieler eine Sage (die UUIDs in `Told`), sonst „Mehr weiß ich heute nicht“. Ab `DAWN` = 23000 und am Tag
(`packUp`): Feuer, Stämme und Teppiche, die er gesetzt hat (`Placed`), verschwinden, er selbst auch. Bleibt, wenn man weggeht
(`removeWhenFarAway` → false); keine Beute (`entities/wanderer` leer). Gezeichnet mit dem Bürgermodell (`WandererRenderer`: Gugel,
Reisemantel, Tasche); sitzend in der Haltung der Reiter, 0,62 tiefer. Bilder `textures/entity/traveler/wanderer_1..3.png` aus
`tools/generate_travelers.py` (Mantel in Moosgrün, Erdbraun oder Taubenblau, Gugel, Gurt quer über die Brust, Gürtel, Stiefel, die
Tasche mit einer Kartenrolle).

**Die Sagen** (`campfire/Sagas`): siebzehn Orte der Oberwelt (`SITES`, Kennungen wie bei `/kaw structure`: Sternensturz, Hexenbaum,
Trollhöhle, Zwergenhalle, Gruft, Schlangentempel, verschüttetes Kloster, stille Kathedrale, Labyrinth, Frostgrotte, versunkener Tempel,
Seedrachengebeine, Geisterdorf, Basiliskenbrunnen, Raubritterburg, Schatzinsel, Totenacker). `tell(player, teller, from, random,
prefer)` nimmt die Orte, von denen der Spieler noch keine Sage gehört hat, in zufälliger Reihenfolge (`prefer` zuerst) und versucht
vier: Der erste, dessen nächstes Bauwerk (`KawPlaces.Site.finder`) bis `REACH` = 2500 Blöcke vom Feuer liegt, ist die Sage – im Chat
„… erzählt am Feuer:“, der Titel (golden, kursiv) und die Sage mit Richtung und Schritten (`VillageRumors.direction`/`distance`); dazu
die **Sagenkarte** (`Maps.explorerMap` mit Kreuz, Name „Sagenkarte: Ort“, Titel der Sage als Beschriftung). Gibt es keinen, erzählt er
die Sage vom Drachensiegel (ohne Karte). Gemerkt wird jede Sage in der Anhängsel-Liste `LEGENDS` (`Legend`: Ort, x, z, gefunden;
bleibt über den Tod). Alle zwei Sekunden (`PlayerTickEvent.Post`, Oberwelt) prüft `check`: Wer einem Ort bis `FOUND` = 48 Blöcke
(waagrecht) nahe kommt, liest „„…“ ist wahr – du hast den Ort gefunden“.

Erfolge `adventure/campfire_tale` (*Am Lagerfeuer*: eine Sage gehört), `adventure/legend_true` (*Ein Körnchen Wahrheit*: einen Ort einer
Sage gefunden) und `adventure/legend_keeper` (*Sagenkundig*, ein Ziel: sieben verschiedene Sagen). Spieltests: `campfire_nights` (etwa
jede dritte Nacht, für Spieler und Tag immer gleich), `campfire_camp` (ein Platz auf ebenem Gras, keiner am Wasser; Feuer, Bank, Decke,
der Wanderer sitzt nördlich; am Morgen ist alles fort), `campfire_legend` (die Sage vom Hexenbaum: Karte und „Am Lagerfeuer“, fern noch
nicht, am Ort „Ein Körnchen Wahrheit“; sieben Sagen: „Sagenkundig“) und `campfire_once` (jedem nur eine Sage, ein zweiter Spieler bekommt
seine). Vorführung: `lagerfeuer` (eine Lichtung im Fichtenwald: das Feuer in der Ferne, der Gruß, das Lager, der Wanderer, die Sage am
Feuer, die Sagenkarte in der Hand und im Fenster, am nächsten Morgen vor dem Hexenbaum – in der flachen Vorführwelt mit
`/place structure` gesetzt –, in einer anderen Nacht eine Wanderin).

## Der große Talentbaum (3.8.0)

**Stufen und Punkte** (`hero/HeroLevel`): `MAX_LEVEL` = 1000. `total(level)` liest aus `TOTALS`, beim Laden der Klasse berechnet: die
Kurve bis 3.7 (`legacy(old)`: bis `LEGEND_LEVEL` = 100 `CURVE` · (L − 1)^`CURVE_POWER`, dahinter je alte Stufe der hundertste Schritt
plus `LATE_GROWTH` = 120 mehr – auch zwischen den Stufen) an der Stelle `old` = 1 + (L − 1) · 499 / 999; Stufe 1000 braucht wie die alte
500 20.913.566 Heldenerfahrung. `pointsFor(level)` = level − 1 – ein einziger Topf: `earned()`, `spent()` (alle Ränge zusammen),
`unspent()`. Die Handwerkspunkte, Ränge (`Rank`), Titel und die Kraftstufen sind fort. Gespeichert wird mit `curve` = `CURVE_VERSION`
= 4; `Hero.load` rechnet Fassungen unter 3 wie bisher um (`upgrade`), und unter 4 bleibt die Heldenerfahrung, aber der Baum wird leer
(`skills` = leer); hatte der Held Punkte verteilt, sagt `refunded` es ihm. `RESET_PER_POINT` = 3 Bronze je verteiltem Punkt.

**Die Knoten** (`hero/HeroSkill`): 84 statt 41 (die Reihenfolge der gespeicherten Ränge: die alten Knoten vorn, die neuen dahinter), mit
1.430 Punkten. Neu ist `level()` – ab dieser Heldenstufe öffnet sich der Knoten (1 bis 850) – und `grand()` (Stufe 2 des alten
Talents: `STRENGTH_GRAND` … `FARMING_GRAND`, je 40 Punkte ab Stufe 350). `Talent.value(points)` zählt die Punkte 21 bis 40 ganz und die der
Großmeisterschaft halb (`mastered`, `GRAND_SHARE` = 0,5; `counted` für die gleichmäßigen Werte wie Fangzone und Erholung des Manas);
`Hero.points(talent)` ist Grund-, Meister- und Großmeisterknoten zusammen (0 bis 80). `Hero.reached(skill)`: hat der Vorgänger `need()`
Punkte; `unlocked`: dazu `level() >= skill.level()`; `revealed`: reached oder schon Punkte darin (das Verborgene bleibt verborgen,
versiegelte Knoten zeigt der Baum). `blocked(hero, skill)` liefert `locked`, `level`, `full` oder `no_points`. Die Heldenkraft aus
Knoten: `HERO_MIGHT` (0,2 Schaden je Punkt), `HERO_HEART` (1 Leben), `HERO_SPIRIT` (10 Mana, 2,5 % Erholung), `HERO_HIDE` (0,25 Härte,
28 Punkte) – als Attribut-Modifikatoren wie bisher die Kraftstufen. Neue Werte je Punkt als Konstanten in `HeroSkill` (`FRENZY_SPEED`,
`SWEEP_RATIO`, `REACH_RANGE`, `DRAGONSLAYER_BONUS`, `BERSERKER_BONUS`/`BERSERKER_THRESHOLD`, `FIREPROOF_BURN`, `BULWARK_RESIST`, `LEAP_JUMP`,
`STALKER_SNEAK`, `SURE_FOOT_STEP`, `CLARITY_REGEN`, `MANA_SHIELD_SHARE`/`MANA_SHIELD_COST`, `LEARNER_XP`, `TOOLCRAFT_EFFICIENCY`,
`STONEBREAKER_SPEED`, `BUILDER_RANGE`, `SWIMMER_SPEED`, `DIVER_SPEED`); Attribute über `apply`, der Rest in `HeroSkills` (Drachentöter:
`mighty` – Elementarbosse, Drachen und was in `c:bosses` steht, das Schlagwort nur gelesen; Berserker unter halbem Leben; Manaschild).

**Fähigkeiten, Streicheln, Licht** (`hero/HeroAbility`, `HeroAbilities`, `PatClient`): `HeroAbility.skill()` ist ihr Knoten,
`level()` dessen Stufe; `unlocked(hero)` = mindestens ein Punkt; `cooldownTicks(rank)` = Grundzeit · (1 − `ABILITY_HASTE` · (Rang − 1)),
mindestens eine Sekunde. Streicheln braucht den Knoten `PAT`, das Licht der Unsterblichkeit `IMMORTAL` (`immortal(player)`; ruht
`IMMORTAL_MINUTES` − `IMMORTAL_STEP` · (Rang − 1) Minuten; behält das Inventar in Kampfdimensionen wie bisher).

**Bildschirme:** Taste K öffnet das Charakterfenster (`CharacterScreen`, Vampire den Blutpfad); `HeroPathScreen` (der Heldenweg) ist
fort. Im Charakterfenster: Kopf „von 1000“ mit dem Namen in Gold, Werte (Heldenkraft-Zeilen nur, wenn > 0), das nächste Ziel aus
`HeroGoals.next(hero)` (die nächste Stufe, auf der sich Knoten öffnen – mit Bild oder Schloss) und die Ziele danach, die vier Wege als
Karten („Punkte frei“), Reiter Fähigkeiten mit „wartet im Baum“ und Schloss; ein Klick auf eine versiegelte öffnet `TalentTreeScreen`
an ihrem Knoten. Im Baum (`TalentTreeScreen`): versiegelte Knoten mit goldenem Schein und „ab N“, Großmeisterschaften mit Strahlen und
Wappenform, Tooltips mit Ast · Meisterschaft/Großmeisterschaft/Fähigkeit, „Versiegelt – öffnet sich ab Heldenstufe N“ und der fehlenden
Heldenerfahrung; Nebel und Lichter wachsen mit dem tiefsten sichtbaren Knoten; der Hinweis unten verliert hintere Teile, wenn er nicht in
zwei Zeilen passt. `HeroLevelUpOverlay` nennt die Knoten, die sich mit der Stufe öffnen (nur sichtbare; alle hundert Stufen größer),
`celebrate` dasselbe im Chat. `HeroHud.ping()` setzt den Zuwachs zurück, wenn die letzte Anzeige vorbei ist (die Aufstiegs-Nachricht
kommt vor dem Abgleich des Anhängsels).

**Weiteres:** `QuestTemplate.TIER_2_LEVEL` = 30, `TIER_3_LEVEL` = 80 (Aufträge und Questreihen). Fortschritte: die Rang- und
Titelfortschritte sind fort; neu `hero/first_talent`, `ability`, `pat`, `mastery`, `grand`, `immortal` (`Achievements.tree(player)` nach
jedem verteilten Punkt und beim Anmelden). Bilder: die Rangabzeichen außer dem Ritter (`hero/emblem/knight`, `hero/badge/knight`), die
Titelsiegel und die Bilder des Heldenwegs sind gelöscht (`tools/hero_trail_textures.py` auch); `hero/path/atlas_spacer.png` bleibt (sonst
fehlt im Spiel das höchste Bild des GUI-Atlas). Spieltests: `hero_levels` (1000, Summen, alte Legende → 199, Unsterblicher → 399,
Punkte, Fassung 3 → 4 mit Rückgabe), `hero_talents`, `hero_settle`, `hero_pat`, `hero_command`, `hero_might`, `hero_immortal`, `hero_fame`,
`hero_one_pot`, `hero_craft_tools`, `hero_craft_harvest`, `hero_abilities`, `hero_tree_combat`, `hero_keep`, `tree_shape` (Tiefe bis 7,
Spalten, Stufe nie unter der des Vorgängers, Großmeisterschaften), `tree_rules`, `tree_hidden`, `tree_seals` und `advancements_no_ranks`.
Vorführung: `grosser_baum` (ein junger Held auf Stufe 45, der ganze Baum und der Kampf auf Stufe 640, ein Siegel, eine
Großmeisterschaft, das Licht der Unsterblichkeit, Charakterfenster, Fähigkeiten und der Aufstieg auf Stufe 850 auf einer Birkenwiese).

## Der riesige Talentbaum (3.9.0)

**Der Bau** (`hero/HeroSkill`): 358 Knoten mit 2.317 Punkten. `Arm` hat acht Wege mit einem Winkel in Grad auf dem Bildschirm
(`angle()`, `dirX()`/`dirY()`; Kampf −90, Zauberklinge −45, Mystik 0, Alchemie 45, Handwerk 90, Siedlung 135, Natur 180, Jagd −135),
`trunk()` und `branches()` (nach `offset()` sortiert). `Branch` hat 28 Einträge: je Weg ein Stamm (`TRUNK_*`, `trunk()` = wahr, drei
kleine Knoten mit je zwei Punkten, ohne Vorgänger am Anfang) und zwanzig Äste im Abstand von 18 Grad. Ein Knoten hat `branch`, `depth`
(Stamm 1–3, Ast 1–10), `side` (Stufe 1 nur 0, 2–6 ±1, ab 7 ±2), `max`, `parent`, `need`, `level`, `talent`, `tier` (0 Grund, 1
Meisterschaft, 2 Großmeisterschaft, 3 Krone – `crown()`), dazu `stat()` (`Stat`, 16 Werte mit `perPoint()`, für die kleinen Knoten –
`small()`) oder `situation()` (`Situation`, 27 Lagen mit 3–5 % je Punkt, höchstens fünf Punkte). Der Anfang jedes Asts hängt am dritten
Knoten des Stamms seines Wegs (Bedarf 1). Die alten 84 Knoten sind alle noch da (Schmiedekunst und Meisterschmied beim Schmied, die
Kochkunst beim Koch, der Hirte beim Hirten, das Streicheln beim Tierbändiger); `base/mastery/grand(talent)` suchen über `Tiers`
(einmal aufgebaut). `CROWN_POINTS` = 40. Den Bau (Spalten, Vorgänger, Fächer, Kronen) prüft der Spieltest `tree_shape`.

**Stufen und Punkte** (`hero/HeroLevel`): `CURVE_VERSION` = 5 – `Hero.load` leert den Baum aller älteren Helden; wer aus dem großen
Baum (Fassung 4) kommt, landet in `HUGE` und bekommt beim Anmelden `hero.kingdomsatwar.huge_tree` mit seinen freien Punkten (Fassung
unter 4 wie bisher `great_tree`). `unlocked` verlangt zusätzlich `filled(skill)`: eine Krone erst mit `CROWN_POINTS` Punkten in ihrem
Ast (ohne sie selbst); `blocked` liefert dann `branch`. `stat(hero, Stat)` = Summe Rang · `perPoint`, `situation(hero, Situation)`
ebenso. `apply` setzt je Wert eine Steigerung (`hero_stat_damage`, `_health`, `_armor`, `_toughness`, `_speed` und `_attack_speed` als
Anteil der Basis, `_luck`, `_mining` als Anteil des Abbautempos, `_knockback`, `_fall` als weniger Fallschaden) und `hero_armorsmith`
(ADD_MULTIPLIED_TOTAL auf alle Rüstung); Mana, Erholung, Pfeilschaden, Heldenerfahrung, Heilung und Zauberschaden lesen `stat()` an
ihrer Stelle. `starLuck(player, amount)` ist eine flüchtige Steigerung des Glücks (nur nachts, nicht gespeichert). `spend` ruft für eine
Krone `HeroCrowns.crowned`, und wird ein Ast (kein Stamm) voll (`full(hero, branch)`), `HeroCrowns.completed`. `Hero.withTrunk(arms…)`
gibt Stämmen je einen Punkt (Vorführungen, Tests).

**Die Knoten im Kampf** (`hero/HeroSkills`): `holds(situation, player, target, source)` prüft die Lagen (Nacht = Oberwelt und
`isDarkOutside`, Vollmond über `EnvironmentAttributes.MOON_PHASE`, Untote/Gliederfüßer/Illager/Wasserwesen über die Tags, Sturzhieb nur
Hiebe, Fernschuss nur Geschosse ab 20 Blöcken, hinten = Blickrichtung des Ziels weg vom Helden, Unterzahl = drei Monster in acht
Blöcken …); `situational()` zählt alle zusammen und kommt in `onIncomingDamage` vor dem Wuchtschlag dazu, ebenso Sturmgewalt und
Zauberkraft für Zauber, die Flammenklinge gegen Brennende, die Blutspur gegen Blutende und die Arkane Klinge (+ höchstes Mana ·
`ARCANE_SHARE` für Hiebe). Runenwacht (ab halbem Mana), Zauberschutz und Blitzableiter mindern eingehenden Schaden (zusammen höchstens
alles). `onDamaged` (LivingDamageEvent.Post): Manahieb, Fährtenleser (Leuchten), dann `HeroCrowns.hit`/`hurt`. Dazu Ertrag des Viehs
(`onDrops`), Feinschmecker und Kugelsammler, Heilkunde/Heilkraft (`LivingHealEvent`), Giftfest (`MobEffectEvent.Applicable`, Gift,
Verdorren, Hunger, Blutung), Scharfe Fänge und Dickes Fell (`packDamage`, `packArmor` – höchstens 60 %) für die gezähmten Tiere und
Drachen.

**Die Kronen** (`hero/HeroCrowns`): Pfeilhagel (`ArrowLooseEvent`, voll gespannt: zwei Pfeile mehr, ±8°, nur im Kreativmodus
aufzuheben), Flammenklinge (4 s Brand, +15 %), Dornenpanzer (30 % zurück, nicht auf Dornenschaden), Kettenblitz (20 %, bis drei Feinde
in acht Blöcken, je 6 Magieschaden, 1,5 s Ruhe), Seelenquell (unter einem Viertel: fünf Mana je Lebenspunkt bis zur Hälfte, einmal je
Minute), Sternschnuppe (nachts 12 %, fällt 12 Ticks, 10 Schaden in drei Blöcken, 8 s Ruhe), Goldregen (20 %, stapelbare Beute doppelt
und zwei bis fünf Münzen, nie Bosse und Drachen), Ewiger Trank (doppelte Dauer, 25 % volle Flasche), Weisheit der Alten (Erfahrung
doppelt), Meisterstück, Erzader (`BreakBlockEvent`: bis 24 Erze derselben Art, auch über Ecken), Baumfäller (bis 96 Stämme, nur wenn
natürliches Laub daran hängt), Große Ernte (Reifes in zwei Blöcken ringsum, sät immer), Festmahl (eine von sieben guten Wirkungen, eine
Minute), Fruchtbare Herde (immer Zwillinge, `HERD_AGE`), Wurzelkraft (auf Erde, Moos und Myzel ein Herz alle vier Sekunden, mehr
Wachstum), Kind des Meeres (Wasseratmung, Delfinsgunst, Nachtsicht unter Wasser), Rudelführer (+25 %, −20 %, heilt die Eigenen),
Blutspur (Blutung, +15 %). Erzader und Baumfäller wirken nicht geduckt, das Werkzeug nutzt sich für jeden Block ab; `busy` verhindert,
dass Kronen sich selbst auslösen. `crowned` sendet dem Helden eine Nachricht, allen anderen `crown.announce`, spielt drei Klänge und
`burst` (doppelter Ring zu den Füßen, für die anderen Spirale, Lichtsäule, Totem-Funken und Feuerwerk); `completed` dasselbe in Gold.
**Aura** (`ModAttachments.HERO_AURA`, an, mitgespeichert; `HeroTalentPayload.AURA` = −4 schaltet um): alle zwei Ticks drei kreisende
Staubpunkte in den Farben der Kronen zu den Füßen (für alle), für die anderen dazu aufsteigende Funken (`ENTITY_EFFECT` in der Farbe),
mit einem vollen Ast goldene Lichtpunkte. `devSelf` zeigt dem Helden selbst, was die anderen sehen (nur Vorführungen).

**Bildschirme:** `TalentTreeScreen` ist rund: Gabelungen auf `HUB_R` = 74, die Namen der Wege auf `NAME_R` = 118 (auf dem Weg, mit
Schatten), die Stämme ab 160 alle 42, der Ring `FORK_R` = 272, die Äste ab 300 alle 50; quer `side` · (37 + 10 · |cos θ|), die
Seitenknoten 18 (±1) bzw. 9 (±2) weiter draußen, die Kronen 14. Kleine Knoten 0,72, Kronen 1,3 (mit kleiner Krone obenauf und
Strahlenkranz), Anfänge der Äste 1,12; Rauten (`node_diamond_*`) für die Lagen. Die Äste zwischen den Knoten sind Bézier-Bögen in
Richtung der Äste (einmal berechnet, `LINK`), was außerhalb des Felds liegt, wird nicht gezeichnet; der Zoom geht bis 0,12 hinunter.
Ein voller Ast ist golden (Äste, Name mit Strahlen), eine Krone im Kopf mit Zähler, eine errungene Krone und ein vollendeter Ast zeigen
oben einen Gruß. Kronen nennen im Hinweis „Braucht 40 Punkte in diesem Ast (x/40)“ und zeigen darunter x/40. `CharacterScreen`: acht
Karten in zwei Spalten (Punkte, Kronen, Stern bei freien Punkten), rechts neben „Talentbaum öffnen“ der Knopf der Aura (erst mit einer
Krone). Bilder (`tools/talent_textures.py`): `node_diamond_locked/open/full`, `ring_diamond`, `crown` (15 × 10).

**Weiteres:** Texte für die kleinen Knoten und die Lagen werden je Knoten aus `STATS`/`SITUATIONS` erzeugt (Name, Hinweis, Wirkung).
Fortschritte `hero/crown` (eine Krone), `hero/full_branch` (ein voller Ast), `hero/crowns` (fünf Kronen zugleich, Herausforderung).
Spieltests: `tree_shape` (Stämme, Fächer, Kronen, alle Werte und Lagen, jeder Ast fasst seine 40 Punkte), `tree_rules`, `tree_hidden`
(der Stamm zeigt sich Schritt für Schritt), `tree_small`, `tree_situations`, `tree_crowns`, `tree_vein`, `tree_crowned` und die
angepassten `hero_*`. Vorführung: `riesiger_baum` (Stufe 820 mit sieben Kronen: der ganze Baum, die Mitte, die Zauberklinge, der
goldene Verzauberer, die Hinweise einer Krone und einer Lage, die Feier des Seelenquells im Baum und draußen mit der Aura, das
Charakterfenster).

## Taste K: der Talentbaum (3.9.1)

**Taste:** `ModKeyMappings.CHARACTER` (Kennung `key.kingdomsatwar.character` und Standard K unverändert, damit eigene Belegungen
bleiben; der Name heißt jetzt „Talentbaum“) öffnet ohne offenes Fenster immer `TalentTreeScreen` – für Vampire wie für alle (bis 3.9.0
`CharacterScreen`, für Vampire `BloodPathScreen`). Baum, Charakterfenster und Blutpfad schließen sich auf K und die Inventartaste
(`BloodPathScreen.keyPressed` neu).

**Fußleiste des Baums:** links `gui.kingdomsatwar.tree.character` (öffnet `CharacterScreen`, Hinweis `….character.hint`), für
Vampire (`Vampirism.isVampire`) daneben `gui.kingdomsatwar.tree.blood_path` (öffnet `BloodPathScreen`; Hinweis mit den freien
Blutpunkten aus `BloodPath.of(player).unspent()`, solange welche frei sind, ein pulsierender blutroter Schein über dem Knopf). Alle
vier Knöpfe sind so breit wie ihr Text + 16 (Charakter mindestens 76, Blutpfad 64, „Ganzer Baum“ 80, „Neu verteilen“ 100); passt das
nicht ins Fenster, Text + 10 ohne Mindestbreite (`footerWidth`). Der Hinweis in der Mitte rechnet mit der Breite der linken Knöpfe
(`leftW`). `gui.kingdomsatwar.tree.back` ist fort; im Blutpfad heißt `blood_path.hero_path` jetzt „Talentbaum“.

**Texte:** `vampire.kingdomsatwar.path.level_up.hint` („Ein Punkt ist frei – Taste K, dann „Blutpfad“.“) und `….path.reset`;
`hero.kingdomsatwar.great_tree`/`huge_tree` schließen mit „Öffne den Talentbaum (K).“ Vorführung: `taste_k` (drückt K wie im Spiel
über `KeyMapping.click`, klickt die Knöpfe und schreibt nach jedem Schritt ins Log, welches Fenster offen ist – `[Taste K] …`).

## Ein Maß für alle Klänge (4.0.0)

**Werkzeug:** `tools/audio/klangmass.py` liest `sounds.json`, misst jede `kingdomsatwar:`-Datei (Verweise auf Minecraft nicht)
und ordnet jedes Ereignis nach seinem Namen einer Art zu (`art()`: `music.` → musik, `intro.`/`story.` → erzähler, `voice.` →
sprache, `ambient.bed.` → teppich, Muster in `SANFT` → sanft, `ambient.` → umgebung, `item.`/`block.`/`hero.`/`boss.` → gerät,
sonst nach dem letzten Teil: step/slither … → schritt, flap/wings … → flügel, death, hurt, roar/awaken/howl/screech … → gebrüll,
ambient/call/hiss/laugh … → stimme, alles andere → angriff). Maß: Lautheitsspitze = max. K-gewichtete Leistung im 100-ms-Fenster
(Schritt 25 ms; kürzere Dateien mit Stille aufgefüllt) als LUFS; teppich/musik integriert (BS.1770, pyloudnorm). Eine
`volume` aus sounds.json zählt als 20·log10.

**Angleichen:** Ereignis-Mitte (Median seiner Dateien) außerhalb `[unten, oben]` seiner Art → alle Dateien um denselben Betrag
bis 0,5 dB in den Bereich (`RAND`); eine Datei mehr als 4,5 dB (`STREUUNG`) neben der neuen Mitte → bis 3 dB (`NAEHER`) heran;
true peak über −1 dBTP (`DECKE`) → Begrenzer (`dsp.limiter`, 4-fach überabgetastet). `anwenden()` legt nach, wenn der Begrenzer
Lautheit nimmt (bis zu vier Runden im Speicher), und kodiert dann einmal neu (libvorbis q6). Nicht angefasst: `patpat/`
(LGPL-3.0), Erzähler und Sprache (nur geprüft), die harten Klicks in `ANSCHLAG_GEPRUEFT` (Riesenkrabbe, Riffkoloss: schon so
laut, wie es ohne Zerdrücken geht). Eine Datei in zwei Ereignissen mit verschiedenen Wünschen bleibt (Bericht). `--check`:
Fehlercode 1 bei Angleichbedarf, fehlender Datei oder fehlendem Untertitel/Text (ohne Teppich, Musik, Erzähler).

**Reichweite:** In Minecraft reicht ein Klang 16 Blöcke × max(Lautstärke, 1); `getSoundVolume()` über 1 macht nicht lauter,
nur weiter hörbar. Neu: `DragonBossEntity` 3,0; `RealmBossEntity` (alle Mini-Bosse der Reiche, Grüfte, Nester, Pilz- und
Uhrwerk-Dungeons) 1,6; `Mammoth` 1,6 (Kalb 0,8 wie ein Pferd – bisher erbte das Mammut 0,8 von `AbstractHorse`),
`CaveTrollEntity` (auch Grumbold) 1,6, `MinotaurEntity` 1,6, `ShardWardenEntity` 1,6, `RuneWardenEntity` 1,6; `Yeti`,
`GiantTurtle` (Junge 1,0), `PrimevalElkEntity` (Kalb 0,8), `Centaur`, `WerewolfEntity`, `VoidMawEntity` 1,3. Wer schon eine
eigene Lautstärke hatte (die Bosse 2–5, die kleinen Wesen 0,4–0,6), behält sie. `jar_check` prüft: Jede Datei aus sounds.json
liegt im JAR, jedes Ereignis außer Teppich, Musik und Erzähler hat einen Untertitel mit deutschem Text, und die neuen
`getSoundVolume`-Überschreibungen sind da.

## Natürlichere Bausteine (4.0.1)

**Bausteine:** `tools/audio/natur.py` (nur numpy/scipy, alles mit `seed` reproduzierbar). `glottis()` erzeugt Puls für Puls
die abgeleitete KLGLOTT88-Welle (Fluss (t/Te)²(1−t/Te), offene Phase `offen`·T) mit Jitter (Periode), Shimmer (log-normal),
`rau` (zusätzliche Unruhe), `unter` (jeder zweite Puls schwächer und verspätet), `hauch` (Rauschen im Takt des Flusses),
`neigung` (einpoliger Tiefpass). `vokaltrakt()` schaltet vier Klatt-Resonatoren hintereinander, deren Frequenz und Bandbreite
sich alle 64 Abtastwerte ändern (Formanten nach Peterson & Barney ÷ `groesse`, gleitend zwischen Vokalen, leicht wackelnd),
dazu F5, wahlweise Nasal-Pol/-Nullstelle (270/450 Hz) und die Abstrahlung. `stimme()` = beides mit Tonhöhenverlauf, Drift,
Vibrato und `knarren` (zum Ende sinkt f0 um bis zu 55 %, der Jitter wächst). `knurren()` = `stimme()` mit f0 um 30 Hz, viel
Hauch, fast geschlossenem Mund und Sättigung (`dicht`, tanh – so liegt der Scheitelfaktor bei ~6,5 wie bei nah aufgenommenem
Knurren statt 12). `pfiff()` = Syrinx: Sinus mit gefiltertem Zufallspfad als Zittern, 2./3. Oberton mit a^1,6, `flattern`,
`hauch`, `weich` (Tiefpass). `aufschlag()` (Modalsynthese nach `MATERIAL`), `schritt()` (Stoß aus tiefpassgefiltertem Rauschen,
zweites Aufsetzen, Boden-Rascheln und Körner, Schleifen), `raum()` (Rauschnachhall mit frühen Reflexionen nach `RAEUME`),
`entfernung()` (Tiefpass 18 kHz/(1+m/18)).

**Verwendet:** `ambience.py` (`owl_hoot`, `crow`, `gull`, `bird_cuckoo`, `nightingale`, `bittern`; `owl_kewick` ist fort, alle
Eulen-Abwandlungen rufen), `beast_sounds.py` (`owl_hoot` = Uhu, `raven_caw`, `flamingo_call`, `griffin_growl`),
`creature_sounds.py` (`deer_call`/`deer_ambient`, `deer_death`, `troll_grunz`/`troll_ambient`/`troll_hurt`),
`monster_sounds.py` (`werewolf_growl`). Mehr Abwandlungen: Eule, Krähe, Möwe 4, Kuckuck, Nachtigall, Rohrdommel 3, Hirschruf 5
(mit Schnauben nur noch etwa jeder fünfte), Trollgrunzen und -schmerz 5, Werwolf- und Greifknurren 4. Pegel: Uhu −21,5 dBFS
(die runden Töne sind laut für ihren Effektivwert), Werwolf −13,5. `deer_hurt` und `troll_death` bleiben wie in 4.0.0 (Dateien
unverändert aus 47537d9e).

**Hörprobe:** `tools/audio/hoerprobe.py` lässt AST (`MIT/ast-finetuned-audioset-10-10-0.4593`) und CLAP
(`laion/clap-htsat-unfused`, transformers 4.46.3) abhören: `erkannt` = max. Wahrscheinlichkeit der Zielklassen, `kuenstlich` =
max. über Technik-Klassen, `natur` = sim(„a natural field recording …“) − sim(„a synthesized electronic sound effect“),
`abstand` = sim(Beschreibung) − stärkste Verwechslung, `naehe` = Kosinus der CLAP-Klangmerkmale zu einem `vorbild`. Sie lief in
acht Runden über einen vorübergehenden Workflow auf dem Zweig `ci/dev-tools` (Ergebnis auf `ci/probe-output`); zum Eichen lud
der Workflow einige Schritte und Knurrlaute von Minecraft herunter (nur dort, nur Zahlen zurück). Befunde: AST erkennt auch
echte Schritte kaum als „Walk, footsteps“; zwei echte Schritte auf verschiedenem Boden haben `naehe` ≈ 0,7–0,8, zwei echte
Knurrlaute ≈ 0,86–0,88; die Schritte der Mod liegen bei 0,5–0,7 und blieben. Abnahme (Mittel über alle Abwandlungen, `erkannt`
alt → neu): Möwe 0,00 → 0,63, Flamingo 0,21 → 0,59, Uhu 0,03 → 0,49, Nachtigall 0,09 → 0,49, Eule 0,01 → 0,44, Trollgrunzen
0,01 → 0,31, Kuckuck 0,00 → 0,29, Hirschruf 0,02 → 0,29, Trollschmerz 0,38 → 0,26 (dafür `kuenstlich` 0,25 → 0,09), Greif
0,00 → 0,16, Krähe 0,00 → 0,15, Hirschtod 0,05 → 0,13, Werwolf 0,00 → 0,12, Rabe 0,02 → 0,06; Rohrdommel `natur` −0,43 → −0,16.

## Eigene Stimmen – Dungeons und Kerker (4.0.2)

**Erzeugung:** `tools/audio/dungeon_voices.py`, ein Skript für alle 23 Wesen. `SYNTH` ordnet jedem Klang
(`<wesen>_<art>`) Funktion, Zahl der Abwandlungen, Raum (Größe, Anteil) und Pegel (`fit_lufs`) zu: Ruhe 4 (−19,5 … −22 LUFS),
Schmerz 3 (−15,5 … −17), Tod 2 (−15 … −16,5), Schritt 4 (−20,5 … −24); Manuel Ruhe 6 (Abwandlung `seed % 3`: Lachen,
„hm-hm“, Würfel) und `laugh` 3 (−17), ohne `step` (`OHNE_SCHRITT` nimmt das Ereignis aus `sounds.json` – seine Schritte
bleiben die des Bodens). Dateien `sounds/entity/dungeon/<wesen>_<art><n>.ogg` (300 Stück, 4,7 MB), Ereignisse
`entity.<wesen>.<art>` (92) mit `attenuation_distance` 16/16/24/12 (Ruhe/Schmerz/Tod/Schritt), für die elf großen (`GROSS`:
Spinnenkönigin, Brutmutter, Spinnenritter, Gruftkönig, Kettenfürst, Myzelmutter, Pilzkoloss, Messingwächter, Runenwächter,
Gorrak, Manuel) 24/24/32/16, Lachen 32. Bausteine: `natur.stimme`/`atem` (Raunen, Grunzen, Schreie, Atem), eigene in
`dungeon_voices.py` – `zischen` (Atem durch einen engen Mund in Stößen), `salve`/`klick` (Kieferklappern, Ratschen),
`knochenschlag` (trockenes „tock“, Güte 4,5, mit Rauschanstoß), `klirr`/`ketten` (Teiltöne 1 : 1,59 : 2,27 : 3,13, ~20 ms),
`blech` (Modal „metall“ mit Hüllkurve 0,045·g^0,5 s), `holzknarren` (Ruckgleiten durch Resonatoren 310/720/1290/2150 Hz, Güte
9–12; `breit=True` für den Pilzkoloss: Rauschstöße, Güte 4–6, Reibung nur beim Rutschen), `feder` (vier unharmonische
Teiltöne, die oberen gleiten stärker), `ticken` (gleichmäßiges Tick – Tack mit Klirren), `schnurren` (Rauschen 300–2500 Hz im
Zahntakt), `blubbern`, `puff`, `quietschen`, `schmatz`, `matsch`, `rascheln`.

**Registrierung:** `ModSounds.Voice` (Record: name, ambient, hurt, death, step) mit `voice(name)` und `voice(name, false)`
(ohne Schritt); 23 Stimmen `SPIDERLING` … `DUNGEON_MASTER`, dazu `DUNGEON_MASTER_LAUGH`. Untertitel aus
`datagen/VoiceLang.java` (Tabelle: Name, englisch/deutsch, Ruhe- und Schritttext; Schmerz „… nimmt Schaden“, Tod „… stirbt“;
ein leerer Schritttext – Manuel – heißt kein Schritt), in `ModLanguageProvider` nach `CampfireLang`.

**Wesen:** Jede Klasse gibt in `getAmbientSound`/`getHurtSound`/`getDeathSound` die eigene Stimme zurück und spielt eigene
Schritte (`getStepSound` oder `playStepSound`, Gruftkönig 0,6, Kettenfürst 0,7); Stimmhöhe um 0,92–1,1. Was in Fähigkeiten
nach Minecraft klang, nimmt jetzt die eigene Stimme: der Sprung des Gruftkriechers (Schmerz), der Rollangriff des Zahnradrollers
(Schritt), der Rundumschlag des Aufziehsoldaten (Ruhe), der Ausholer des Hammerknechts (Schmerz), das Erwachen und der Zorn von
Spinnenkönigin, Spinnenritter, Brutmutter, Gruftkönig, Kettenfürst, Myzelmutter, Pilzkoloss, Gorrak und Dornenkönigin (bisher
Verwüster, Wärter, Wither, Knarz), Erwachen und Zorn von Messing- und Runenwächter (dazu), Manuels Lachen (`laugh()`, Tonhöhe
über `level.getRandom()` – `Level.random` ist geschützt) und sein Patzer (Schmerz). Die Dornenkönigin leiht sich die Stimme des
Dornwichts. **Achtung:** Ein `RealmArts.Look` mit Klang der Mod greift beim Bau mit `.get()` auf den `DeferredHolder` zu – als
statisches Feld wäre das vor der Registrierung; deshalb entstehen diese Looks jetzt im Konstruktor (Kettenfürst `QUAKE`, Gorrak
`GLUT`, Dornenkönigin) oder in `arts()` (Spinnenkönigin, Spinnenritter).

**Prüfen:** Spieltest `voices_dungeon` (`VoiceGameTests`) ruft für 24 Wesen (die Dornenkönigin mit der Stimme des Dornwichts)
die geschützten Klang-Methoden per Reflexion auf und erwartet `kingdomsatwar:entity.<stimme>.<art>`. `jar_check` prüft
Abwandlungen, Ordner, Reichweite und deutsche Untertitel aller 92 Ereignisse, dass Manuel keinen eigenen Schritt hat, und dass in
neun Klassen keine Spinne, kein Skelett, Wither, Verwüster, Knarz oder Piglin-Barbar mehr steckt. `klangmass.py` glich nach dem
Erzeugen an (Tod von Weberin, Spinnenkönigin und Spinnling 0,6–1,2 dB leiser, einige Spitzen begrenzt, Manuels Würfel lauter); die beiden
Würfel-Abwandlungen (`dungeon_master_ambient3/6`) stehen in `ANSCHLAG_GEPRUEFT` – lauter ginge nur mit zerdrückten Klicks.

**Hörprobe:** Runden 9 bis 13 der Hörprobe (`ci/dev-tools`, wie in 4.0.1): erst alle 116 Klänge (je Ereignis die erste
Abwandlung, bei Ruhe zwei), dann nur, was schlecht abschnitt. Befunde, die in die Bausteine eingingen: lange harmonische
Metall-Teiltöne → „Ding“/„Telephone“ (jetzt `klirr`/`blech`); unregelmäßige Klicks → „Rain“/„Finger snapping“ (jetzt
gleichmäßiges `ticken`); ein Zahnrad-Surren aus Tönen → „Music“ (jetzt Rauschen mit Zahntakt); ein Quietschen des Bovists →
„Caw“ (fort); tiefes, unruhiges Knarren → „Burping“, höheres → „Sound effect“ (jetzt `holzknarren`); ein Wischer nach oben im
Pilzschmerz → „Whip“ (jetzt Riss und Matsch); Grollen beim Grabwächter → „Explosion“ (fort); die Feder als reiner Ton und
nachklingende Steinbrocken → „Music“ (jetzt unharmonisch und dumpf); tiefe Spinnenschreie mit Unterharmonischen → „Burping“
(jetzt `f0 = 560/g^0,35`, `unter` 0,2, viel Hauch → „Gasp“). Beim Dornwicht schnitt das schmale Knarren besser ab als das breite
(`natur` −0,42 gegen −0,51), es blieb. Abnahme über 115 Klänge, erste gegen letzte Fassung: `natur` −0,29 → −0,28, `abstand`
−0,12 → −0,10, als „Ding“ gehört 9 → 1, Fehldeutungen (Ding, Musik, Peitsche, Fingerschnippen, Rülpsen, Pfeife …) 26 → 21.

## Eigene Stimmen – Wildnis, Wüste und Meer (4.0.3)

**Erzeugung:** `tools/audio/wild_voices.py` nach dem Muster von `dungeon_voices.py` (aus dem es die Bausteine `zischen`, `salve`,
`klick`, `klirr`, `knochenschlag`, `hiss`, `puff`, `raunen`, `schmatz`, `matsch`, `gurgeln` und die Spinnen-Rezepte holt), 20
Wesen, Dateien in `sounds/entity/wild/` (246, 3,8 MB), 78 Ereignisse. Neue Bausteine: `flattern` (Bandrauschen in Stößen im
Flügeltakt, `spitz` = Exponent der Stöße), `sand` (Knistern 1,5–9 kHz über Rauschen), `binden` (flackerndes Bandrauschen
2,2–3,5 kHz), `plopp` (Rauschstoß durch eine fallende Resonanz), `eis`/`eis_bruch` (helles Knistern ohne Nachklang, fallende
Splitter als Klicks mit Güte 6), `spritzer`, `gleiten` (gleitendes Bandrauschen 0,8–1,4 kHz und ein Schmatzer), `panzer`
(Modal „panzer“ mit kurzer Hüllkurve), `laub` (Knistern 1,2–8 kHz in Wellen), `zweig` (Holz mit 12 ms Hüllkurve und
Knackser), `stier` (natur.stimme, nasal 0,7, Ansatz mit geschlossenem Mund), `kreischen`, `jaulen`, `winseln`, `fiepen`
(Syrinx-Pfiff 3–5 kHz, fallend), `kichern`, `koralle_brummen`, `frost_atem`, `chorus_stimme` (Vibrato 6,5 Hz, Hochpass 150 Hz).
Extra-Ereignisse: `entity.minotaur.roar` (3, Reichweite 48), `entity.minotaur.snore` (3, 12), `entity.jackal_warden.howl`
(2, 48), `entity.chorus_warden.scream` (2, 40). Ohne Schritt: Frostgeist, Mondfalter, Nachtschwinge, Rußschwinge,
Funkenkobold. Groß (24/24/32/16): Asterion, Sandpharao, Schakalwächter, Gartenhüter, Korallengolem, Frostpanzer.

**Registrierung:** 20 `ModSounds.Voice` (fünf mit `voice(name, false)`), `MINOTAUR_ROAR`, `MINOTAUR_SNORE`, `JACKAL_WARDEN_HOWL`,
`CHORUS_WARDEN_SCREAM`; `STAR_SPIDERLING` wird von Hand gebaut: seine Ruhe ist `STAR_WEAVER_SPIDERLING` (das Zirpen der
Sternenweberin, Untertitel schon da), Schmerz, Tod und Schritt sind neu. `VoiceLang`: 20 Zeilen mehr (leerer Ruhetext = kein
Untertitel für die Ruhe), vier Extra-Untertitel. Stimmhöhe (`getVoicePitch`) überall um 1,0 – die alten Werte (0,45–1,5) waren
auf die geliehenen Klänge abgestimmt.

**Wesen:** Asterion ruft wach seine Ruhe, schlafend das Schnarchen; Erwachen, Zorn, Anlauf zum Stiersturm und sein Brüllen nehmen
`MINOTAUR_ROAR` (statt Verwüster), das Scharren und die Sprünge der Stampfer seine Ruhe und seinen Schmerz (statt Hoglin), die
Schritte im Stiersturm und beim Stampfen seine Hufe, der Aufprall an der Mauer seinen Schmerz (statt `RAVAGER_STUNNED`).
Schakalwächter: Erwachen und Zorn heulen (statt Verwüster). Gartenhüter: Erwachen und Zorn schreien (statt Enderman).
Sandpharao: Erwachen mit seiner Ruhe, Zorn mit seinem Schmerz. Eigene Schritte bekommen Sandpharao, Schakalwächter und
Gartenhüter (bisher die des Bodens). Der Frostatem des Frostgeists haucht mit seiner Ruhe (statt Breeze), der Funkenkobold
springt mit Kichern zurück (statt Plagegeist), der Tiefenaal schnellt mit seinem Schmerz vor (statt Kabeljau), der Ruf des
Skarabäus ist seine Ruhe, die Eisspinne spinnt mit ihrer Ruhe, der Frostpanzer igelt sich mit seiner Ruhe ein. Die Nachtschwinge
(ein Phantom) behält das Rauschen beim Kreisen und Herabstoßen. Spieltest `voices_wild` (wie `voices_dungeon`, 20 Wesen).

**Hörprobe:** Runden 14 bis 18 (97 Klänge in der ersten). Befunde: tiefe Stierlaute (Grundton um 90 Hz) → „Sound effect“, höher
(110–190 Hz) und nasaler etwas besser; ein Schnauben mit tiefem Stoß → „Explosion“ (Hochpass 250 Hz); ein Knackser-Schauer im
Schmerz des Korallengolems → „Fireworks“ 0,61; ein Schnauben mit Flattern beim Frostpanzer → „Caw“ (jetzt gleichmäßiges
Ausatmen); die tiefe, raue Stimme des Gartenhüters → „Fart“/„Stomach rumble“ (jetzt 115–135 Hz, Hochpass); das dünne Knarren
des Ranklings → „Speech“, nachklingende Zweige → „Music“ (jetzt `laub` und kurze `zweig`); ein langer Winselton → „Music“ (jetzt
zwei, drei kurze). Das Knurren des Schakalwächters hörten beide Netze als Rülpsen – als `knurren` (AST „Burping“ 0,39/0,48,
CLAP näher an „a man belching loudly“ als an „a dog growling“), rollend und nasal ebenso; jetzt hechelt er und faucht kurz
(„Grunt“/„Gasp“, keine Verwechslung mit Rülpsen). Was nicht besser wurde, blieb: der Tiefenaal (eine Folge kleiner Schmatzer →
„Machine gun“), der Mondfalter (weichere Flügelstöße → „Gunshot“). Abnahme über 97 Klänge, erste gegen letzte Fassung: `natur`
−0,27 → −0,26, `abstand` −0,09 → −0,08, Fehldeutungen 26 → 21 (Rülpsen 4 → 1; Feuerwerk, Krähe, Furz fort). Lautheit:
`klangmass.py` glich 22 Dateien an; der Tod von Kristallkriecher und Skarabäus (Knistern und Klicks am Anschlag) steht in
`ANSCHLAG_GEPRUEFT`.

## Eigene Stimmen – Menschen und Wesen der Nacht (4.0.4)

**Erzeugung:** `tools/audio/folk_voices.py` (Bausteine aus `natur`, `dungeon_voices`, `monster_sounds`, `wild_voices`), Dateien
in `sounds/entity/folk/` (142, 1,7 MB), 49 Ereignisse. Eine Stimme ist `P(f0, groesse, neigung, rau, hauch)`: `MANN` 118 Hz,
`FRAU` 212 Hz (Trakt 0,86), `KRIEGER` 112 Hz rau, `BANDIT` 102 Hz rau (vor Schmerz weniger rau – sonst ein Räuspern), `UMBRER`
150 Hz gehaucht, `KOBOLD` 245 Hz (Trakt 0,72, Nase 0,15), `ARCHIVAR`. `silbe` = `natur.stimme` von fa·f0 nach fb·f0 und Vokal
va → vb (nase 0,95 = „m“). Menschen: `mensch_ruhe` (sechs Arten nach seed % 6: „hm“, „hm?“ – erst am Ende hinauf –, „mh-hm“,
Seufzer mit Einatmen, „na ja“, Räuspern), `mensch_schmerz` („ah!“/„uh!“, rasch hinauf und fallend), `mensch_tod` (fallendes
„aaah“ mit Knarren und letztem Atem), `mensch_ja` („aha“ oder „mh-hm!“), `mensch_nein` („hm-hm“ oder „nä“). Flüstern:
`fluester_silbe` (Bandrauschen 0,3–8 kHz durch `natur.vokaltrakt`, keine Glottis) und `zischlaut` („s“ 4,2–9,5 kHz, „sch“
1,8–5,2 kHz). Dazu `seiten` (Bandrauschen 1,5–7 kHz in Stößen), `klagen`, `malachor_raunen`, `kobold_schnattern`/`kichern`
(mit Hauch vor jeder Silbe), `spiegel_schmerz`/`tod` (Eis-Knistern, `eis_bruch`). Extra-Ereignisse: `entity.human_male/female.yes/no`,
`entity.umbrer.yes/no`, `entity.goblin.yes/no` (je 2, Reichweite 12), `entity.necromancer.laugh` (3, 32),
`entity.wailing_spirit.wail` (2, 32), `entity.village_ghost.ambient` (4), `entity.ghost_captain.step` (4). Groß (24/24/32):
Malachor, Schattenarchivar, Kapitän Schwarzflut. `entity.soldier.hurt/death` und `entity.bandit.*` kommen nicht mehr aus
`tools/sound_events.py` (Schlag, Plünderer), sondern aus `folk_voices.py`; `entity.soldier.armor` bleibt dort.

**Registrierung:** `ModSounds.HUMAN_MALE`/`HUMAN_FEMALE` (`voice(name, false)`, ohne Schritt) mit `…_YES`/`…_NO`, `VAMPIRE`,
`NECROMANCER` (+ `NECROMANCER_LAUGH`), `SHADOW_ARCHIVIST`, `SHADE_STALKER`, `WAILING_SPIRIT` (+ `WAILING_SPIRIT_WAIL`),
`VILLAGE_GHOST_SIGH`, `GHOST_CAPTAIN` (mit Schritt), `UMBRER` (+ Ja/Nein), `GOBLIN` (+ Ja/Nein), `MIRROR_IMAGE_HURT/DEATH`;
Helfer `ModSounds.human(feminin)`, `humanYes(feminin)`, `humanNo(feminin)`. `VoiceLang`: zehn Zeilen mehr (Mann, Frau, …,
Goblin), `HAENDLER` für „stimmt zu“/„lehnt ab“, Extra-Untertitel für Lachen, Schrei, Seufzen und das Spiegelbild („bekommt
einen Riss“, „zerspringt“).

**Wer welche Stimme hat:** Männer- oder Frauenstimme nach `isFeminine()` (Gesicht/Variante): `VillagerEntity` (dazu Ruhe alle
24 s im Mittel, nicht im Schlaf; Bewohner der Nacht mit der Stimme des Vampirs), `CitizenEntity` (statt `PLAYER_HURT`),
`TravelingMerchant` (überschreibt Ruhe, Schmerz, Tod, `getTradeUpdatedSound`, `getNotifyTradeSound` des fahrenden Händlers;
Trinken und Verschwinden bleiben), `PriestEntity`, `TravelerEntity`, `GuildHerald`, `Archaeologist`, `DungeonTrader`; die
Wahrsagerin immer mit der Frauenstimme, der Gesandte mit der Männerstimme; Soldaten nach `SoldierNames.isFeminine(name)` (ohne
Namen: unbehelmt und weibliche Variante). Stimmlage `getVoicePitch()` = 0,94 + (UUID-Hash & 0xff)/255 · 0,12 (fest je Person;
die alten Werte 0,6–1,45 waren auf geliehene Klänge abgestimmt). `CoinTrader` bekommt `feminineVoice()`, `openSound()`
(Ruhe-Laut), `agreeSound()` (Ja) und neu `refuseSound()` (Nein; Goblin, Vampir eigene); `Trading.open` und der Handel spielen
sie mit der Stimmlage des Händlers, das `TradeScreen` spielt `refuseSound()` und das `QuestScreen` das Nein des Herolds statt
`VILLAGER_NO`. Ebenso umgestellt: Feiern im Dorf (`VillagerGoals`), Gerüchte (`VillageRumors`), der neue Bürger (`TownManager`),
der Kunde am Marktstand, Aufstand und Kapitulation der Bürger (`RebelGoals`, `CitizenEntity`), Priester-Gruß (`Curses`),
Herold-Nein (`Quests`). Nicht umgestellt: Fehlertöne beim Bauplan, Vermessungsstab und Meisterwürfel (kein Wesen spricht).

**Wesen der Nacht:** Vampir (Ruhe, Schmerz, Tod, Händlerlaute; nicht mehr `ILLUSIONER_*`/`EVOKER_HURT`), Malachor (Ruhe nur
wach; Erwachen mit Lachen statt `EVOKER_CELEBRATE`, Rage mit Raunen und Lachen statt `WITHER_AMBIENT`, die Seelenernte mit
seinem Raunen), Schattenarchivar (Erwachen mit Flüstern, Rage mit Schmerz und leiserem Kreischer), Schattenpirscher (statt
Enderman), Klagegeist (Ruhe statt `SOUL_ESCAPE`, Klageschrei statt `GHAST_SCREAM`, Schmerz und Tod statt Plagegeist),
Geister im Geisterdorf (Seufzen als Ruhe und zu jedem Satz, Tonhöhe 0,9–1,02 statt 0,7–1,0), Kapitän Schwarzflut (Ruhe nur
wach, Schmerz, Tod, Schritt 0,5 statt Ertrunkener; Erwachen mit seiner Ruhe, Rage mit seinem Schmerz), Umbrer und
Umbrer-Wächter (Wächter 0,82–0,88), Goblin-Händler (bisher ohne Schmerz und Tod), Spiegelbild (Riss als Schmerz und beim
Abprallen, Zerspringen als Tod und beim Verblassen; das Glas in `die()` fällt weg, sonst doppelt). Spieltest `voices_folk`
(22 Wesen; „human_male|human_female“ und „soldier|human_female“ als erlaubte Stimmen).

**Hörprobe:** Runden 19 bis 22 (77 Klänge in der ersten). Befunde: nasale kurze Silben bei Kobold und Umbrer → „Quack“/„Duck“
0,36–0,87 (jetzt mit hörbarem „h“ und helleren Vokalen: „Speech“ 0,69–0,78, „Throat clearing“); der harte Einsatz im Lachen des
Vampirs → „Knock“ 0,48 (weicher Einsatz); stoßweiser Atem des Klagegeists → „Caw“ 0,55 (gleichmäßiges gehauchtes „ooh“); das
Flüstern des Archivars als gefiltertes Rauschen → „Sound effect“ 0,54–0,67, als stark gehauchte Stimme (`hauch` 0,98 – die
Glottis schwingt weiter) → „Music“ 0,52–0,58, als echtes Flüstern → „Speech“ 0,47–0,86, „Music“ ≤ 0,15; ein durchgehend
gleitendes „hm?“ der Frauenstimme und das Kichern des Kobolds → „Boing“ (fragend erst am Ende, Hauch vor jeder Silbe); der lange
gleitende Todesschrei des Kobolds mit dumpfem Aufschlag → „Music“/„Drum“ (Schrei, Stöhnen, Atem). Abnahme über 77 Klänge,
erste gegen letzte Fassung: `natur` −0,226 → −0,217, `abstand` −0,168 → −0,169, Fehldeutungen 9 → 0 (Ente 4, Musik 2, Klopfen,
Krähe, Boing), Klänge mit „Speech“ ≥ 0,3 unter den ersten drei 25 → 28. Lautheit: `klangmass.py` glich 8 Dateien an; Riss und
Zerspringen des Spiegelbilds (Klicks am Anschlag) stehen in `ANSCHLAG_GEPRUEFT`.

## Eigene Stimmen – die Drachen (4.0.5)

**Erzeugung:** `tools/audio/dragon_voices.py`, Dateien in `sounds/entity/dragon/<element>_<art><n>.ogg` (84, 2,2 MB), 28
Ereignisse `entity.<element>_dragon.ambient/hurt/death/roar` (Reichweite 32/32/64/96 wie bisher). Ein Element ist
`E(f0, groesse, rau, unter, hauch, nase, jitter, neigung, hall)`: Feuer 255 Hz/1,7, Eis 300/1,55, Blitz 275/1,6 (rau 0,9),
Natur 235/1,75 (Nase 0,25), Erde 215/1,85 (rau 0,85), Wasser 240/1,8, Schatten 245/1,7 (Hauch 0,85, Hall ×1,25). `ruf` =
`natur.stimme` mit Kurven relativ zur Dauer, Zittern 3 % bei 6,5 Hz, Hochpass 120 Hz; `brust` = `natur.knurren` (Rachen 1,6,
Puls 38) unter Gebrüll und Tod; `knurren` (Rachen 1,35) in Ruhe; `atem` und `schnauben` mit Hochpass; `textur` je Element:
Glut (Knistern 1,5–6,5 kHz und Fauchen), Eis (`eis`, Zischen 3–9 kHz), Funken (Knistern 2,5–9 kHz, `zap`), Laub (`laub`),
Kies (Knistern 0,5–3,5 kHz), Blasen (`bubbles`), Flüstern (`whisper`). Ruhe nach seed % 4: Einatmen, Knurren, Ausatmen; Schnauben
und kurzes Knurren; Knurren mit Textur; ein ferner Ruf (Wasser: ein langer, gleitender Walruf, rau 0,2). Schmerz: ein Schrei
f0 · 1,15–1,25, rauer und gehauchter. Tod: das Gebrüll fällt auf 45 %, Knarren 0,7, Brust, ein letzter Atem, `aufschlag("erde")`.
Gebrüll: 2,0–2,6 s, „o → a → a → ɔ“, Brust 0,45, Atem 0,3, Textur 0,18. `dragon_sounds.py` erzeugt die alte Stimme nicht mehr
(Ereignisse `entity.dragon.ambient/hurt/death/roar` und ihre 14 Dateien entfernt; `dragon_roar` bleibt für `ambience.py`).

**Registrierung:** `ModSounds.DragonVoice(voice, roarEvent)` mit `ambient()`, `hurt()`, `death()`, `roar()`; `DRAGON_VOICES`
(EnumMap nach `DragonType`) und `SHADOW_DRAGON`; `ModSounds.dragon(type)` (null = Schatten). `VoiceLang`: sieben Zeilen
(„Feuerdrache knurrt“ … „Nyxar haucht“) und `BRUELLEN` („… brüllt“).

**Wesen:** `DragonBossEntity.voice()`; `getHurtSound` = Schmerz des Elements (bis dahin `GENERIC_HURT`, das „Uff“ des
Spielers, mit Lautstärke 3), `playHurtSound` höchstens alle 30 Ticks, `getDeathSound` = null (den Todesschrei spielt
`tickDeathEffects` im ersten Tick; vorher kam beim letzten Treffer noch `GENERIC_DEATH`), `getVoicePitch` 0,95–1,05. Alle
Gebrüll-, Ruhe-, Schmerz- und Todeslaute der sieben Bosse und ihrer Angriffe (`CommonAttacks`, `FireAttacks`, `MeteorRain`,
`IceAttacks`, `FrostAttacks`, `LightningAttacks`, `StormAttacks`, `NatureAttacks`, `GroveAttacks`, `EarthAttacks`, `RockAttacks`,
`WaterAttacks`, `ShadowAttacks`) nehmen `voice()`; die alten Tonhöhen (0,35–1,2, damit sich die geteilte Stimme je Drache
unterschied) wurden auf 0,9–1,33 umgerechnet (1 + (alt − Grundton des Drachen) / 2). Fort fallen `ENDER_DRAGON_GROWL` unter
Erwachen, Phasenwechsel, Meteorregen und Tod, `RAVAGER_ROAR`/`RAVAGER_DEATH`/`RAVAGER_ATTACK` bei Terragon, `WARDEN_ROAR`/
`WARDEN_DEATH` bei Nyxar, `ELDER_GUARDIAN_DEATH`/`ELDER_GUARDIAN_AMBIENT` bei Thalassa (die Effekte des Wärters – Auftauchen,
Graben, Herzschlag, Schallschlag – und der Fluch des Großen Wächters bleiben). `DragonEntity`: Ruhe (ab Stufe 3; die Kleinen
zirpen), Schmerz, Tod und Gebrüll nach `dragonType`, Tonhöhe weiter nach Alter. `IntroFlight`: Nyxar und die Drachen brüllen mit
ihrer Stimme. `CaravanLeader` (Männerstimme), `TourneyKnightEntity` (Soldat), `WandererEntity` (Mann oder Frau, Ruhe alle 30 s
im Mittel). Spieltest `voices_dragons` (Schmerz, Gebrüll, Tod null bei den Bossen; Schmerz und Tod bei den eigenen Drachen; Nyxar)
und drei Fälle mehr in `voices_folk`.

**Hörprobe:** Runden 23 bis 26 (98 Klänge in der ersten, darunter 14 der alten Stimme). Befunde: die alte Stimme → „Vehicle“,
„Car“, „Accelerating, revving“, „Explosion“; die erste neue (110–170 Hz, Rachen 2–2,7, Unterharmonische 0,25–0,5) → „Fart“
(Erde 0,57), „Stomach rumble“, „Sound effect“; ein Versuch mit sechs Rezepten (Runde 24): hoch und rau mit Zittern (260 Hz,
Rachen 1,7) `natur` −0,11, ein Knurren als Gebrüll → „Vehicle“, zwei Töne (Quinte) → „Explosion“, Knurren mit Rachen 1,3 besser
als 1,7 („Motorcycle“). Ruhe: ein geschlossenes „hmm“ −0,39 → Schnauben und Knurren −0,17; der Ruf des Eisdrachen um 285 Hz →
„Bird“/„Pigeon“ (jetzt höchstens 240 Hz). Ein kurzes Brüllen mit Knurren als Schmerz war nicht besser als der Schrei (zurück).
Abnahme über 84 Klänge, erste gegen letzte Fassung: `natur` −0,270 → −0,204 (die alte Stimme −0,265), `abstand` +0,099 → +0,134
(alt +0,085), Fehldeutungen 13 → 0 (alt 5 von 14: Motor, Explosion). Lautheit: `klangmass.py` glich 5 Dateien an.

## Eigene Stimmen – die Erzmagier und der Zorn der Bosse (4.0.6)

**Erzeugung:** `tools/audio/mage_voices.py`, Dateien in `sounds/entity/mage/<element>_<art><n>.ogg` (84, 1,8 MB), 30 Ereignisse
`entity.<element>_mage.ambient/hurt/death/cast/chant` (Reichweite 16/24/48/32/48, Pegel −21/−15/−14/−14/−14 LUFS). Ein Magier
ist `M(f0, groesse, neigung, rau, hauch, frau, jitter)`: Ignatius 112 Hz/1,04 (rau 0,3), Fulgor 128/0,98 (Zittern 2 %), Gorvan
95/1,1 (rau 0,45), Isolde 222/0,86, Sylvana 212/0,88 (Hauch 0,38), Marena 200/0,86 (Neigung 0,37). `silbe` = `natur.stimme` mit
Tonhöhe fa → (fmitte) → fb relativ zu f0; `formel` = geraunte Silben ohne Wörter (Vokale wechseln, ab und zu ein weiches „m“,
ein „h“ oder ein „s“ davor, Tonhöhe und Stärke laufen von … bis, weicher Einsatz 45 ms, wahlweise mit echtem Flüstern gemischt);
`textur` je Element leise darunter: Glut (Knistern, Fauchen), Funken (Knistern, `zap`), Kies (Knistern 0,5–3,5 kHz), Eis (`eis`,
Zischen), Laub (`laub`), Wasser (Bandrauschen 0,3–3 kHz in Wellen, wenige Blasen). Ruhe nach seed % 4: geraunte Formel
1,1–1,5 s; ein „hm“ (Nase 0,95) und Ausatmen; Einatmen und ein langes, gehauchtes „haa“; Geflüster (`fluester_silbe`,
`zischlaut` aus `folk_voices.py`). Schmerz: „ah!“/„äh!“/„uh!“ 0,2–0,28 s, f0 · 1,4 → 1,55 → 1,0 (Frauen 1,3, weniger rau, mehr
Hauch; Gorvan fällt nur bis 1,3). Tod: Männer ein Schrei, der lange oben bleibt (f0 · 1,85, 1,2–1,5 s), Frauen einer, der bald
fällt (· 1,6, 1,0–1,3 s); ein letzter Atem, Isolde dazu zerspringendes Eis. Zauberruf: „haa!“, „heyaa!“, „ho-haa!“, 0,42–0,52 s,
f0 · 1,3 → 1,42 → 0,95 (Frauen 1,2), Einsatz 30 ms mit „h“ davor. Beschwörung: eine Formel 1,2–1,6 s, die von f0 · 0,95 auf 1,15
steigt und lauter wird (Frauen 0,98–1,18), dann ein langer Ruf (0,5–0,65 s); bei Gorvan ohne „h“, ohne Kies, Hochpass 110 Hz.
Der **Kampfschrei** der Krieger (`entity.soldier.warcry`, 3 Dateien in `sounds/entity/folk/`, Reichweite 48, −14 LUFS) steht in
`folk_voices.py` (`krieger_ruf`): Einatmen, „hu“ (f0 · 1,35 → 1,5), „raah“ (· 1,7 → 1,9 → 1,3, 0,55–0,65 s, rau 0,12).

**Registrierung:** `ModSounds.MageVoice(voice, castEvent, chantEvent)` mit `ambient()`, `hurt()`, `death()`, `cast()`, `chant()`;
`MAGE_VOICES` (EnumMap nach `DragonType`), `ModSounds.mage(type)`; `SOLDIER_WARCRY`. `VoiceLang`: sechs Zeilen („Ignatius raunt“
…) und `ZAUBERN` („… ruft einen Zauber“, „… beschwört“), dazu „Krieger stößt einen Kampfschrei aus“.

**Wesen:** `MageBossEntity.voice()` und `say(level, sound, volume, pitch)`; `getAmbientSound` nur beim Meditieren und im Kampf
(alle 10 s im Mittel, im Kampf 13 s), `getHurtSound` = Schmerz (bis dahin `GENERIC_HURT`), `playHurtSound` höchstens alle 20
Ticks, `getDeathSound` = null (den Todesschrei spielt `tickDeath` im ersten Tick statt `EVOKER_DEATH`), `getVoicePitch`
0,97–1,03. Erwachen: Beschwörung statt `EVOKER_PREPARE_SUMMON`, am Ende der Zauberruf statt `EVOKER_CAST_SPELL`; Phasenwechsel
und große Kunst (`MageUltimates`): Beschwörung statt `EVOKER_PREPARE_WOLOLO`; Zauber: Ruf statt `EVOKER_PREPARE_ATTACK`;
Zaubergeschosse: ein Ruf beim ersten Geschoss, je Geschoss `AMETHYST_BLOCK_CHIME` statt `ILLUSIONER_CAST_SPELL`; das Bannsiegel
ohne eigene Stimme (die Beschwörung des Erwachens trägt es). `MageSignatures`: alle Künste mit Ruf oder Beschwörung, Gorvans
Felsspitzen mit Ruf statt `RAVAGER_ROAR`; `MageGifts`: das Ritual der Erneuerung mit Beschwörung, sein Bruch mit dem Schmerz statt
`EVOKER_HURT`, Ignatius' Auferstehung mit Ruf statt `ENDER_DRAGON_GROWL`, Gorvans Erdwehr mit Ruf. `MageImageEntity`: der Ruf des
Meisters (0,6 laut, Tonhöhe 1,15) statt `ILLUSIONER_CAST_SPELL`. Die Effekte (Leuchtfeuer, Amethyst, Glas, Blitz) bleiben.

**Zorn:** `FuryVoice.of(boss)` (`entity/boss/fury/FuryVoice.java`) nennt Klang und Tonhöhe für `Fury.enrage` statt
`RAVAGER_ROAR` + `ENDER_DRAGON_GROWL`: Drachen ihr Gebrüll, Erzmagier ihren Ruf (0,85), Phasmor sein Erwachen, Quetzara und
Mottenkönigin ihren Schrei, Steinhüter, Malleus, Zerbrochener König, Riffkoloss, Weltenfresser und Kraken ihr Gebrüll, Kantor sein
Fortissimo, Ignara ihren Ruf, Anni und MissMystik ihr Lachen, Asteria ihren Schrei, Seelenhirte, Sternenweberin, Stundenwächter und
Meerhexe ihren eigenen Zorn, der Raubritter sein Horn, Ventor seine Wut, Schrolli sein Wort, der Fürst eines Reichs den
Kampfschrei; wer fehlt, brüllt wie Nyxar. `HeroAbilities`: das letzte Gefecht mit dem Kriegshorn statt `ENDER_DRAGON_GROWL`.
Spieltests `voices_mages` (Ruhe, Schmerz, Tod null, Todesschrei, Ruf, Beschwörung je Magier) und `voices_fury` (jeder Boss der
Mod mit Zornprofil gerät mit einem Klang der Mod in Zorn; Drachen, Erzmagier und Fürst mit dem richtigen; mindestens 30).

**Hörprobe:** Runde 28 bis 38. Befunde: ein steigendes/fallendes Rauschen als Zauber → „Slosh“, „Water“, „Whoosh“, „Sound
effect“, „Explosion“; kurze Rufe mit hartem Einsatz → „Bang“, „Grunt“, „Fart“, „Quack“; das hohe „hya“ der Frauen → „Caw“/„Crow“
0,37; Gorvans weites Gleiten vor Schmerz → „Boing“, seine Silben mit hartem Einsatz → „Bang“ (vier Runden, bis ohne „h“, Kies und
Tiefen); Marena mit 192 Hz → „Male speech“; ein Todesschrei, der lange hoch bleibt → „Speech“/„Sigh“ schwach (Männer) oder
„Crow“ (Frauen); viele Blasen → „Sound effect“. Der Kampfschrei: ein Vokal, tief und rau → „Dog“, hoch → „Crow“, rau → „Quack“;
zwei Silben, kaum rau → „Speech“ 0,62–0,68. Abnahme über die 84 Dateien des Projekts, erste gegen letzte Fassung: `natur` −0,254
→ −0,240, `abstand` −0,149 → −0,136, `kuenstlich` 0,12 → 0,11, Fehldeutungen 10 → 0, „Speech“ ≥ 0,3 unter den ersten drei 38 →
42; der Kampfschrei −0,264, ohne Fehldeutung. Lautheit: `klangmass.py` glich 9 Dateien an.

**Bestand der übrigen Bosse (Runde 29, 228 Klänge von 25 Bossen):** am künstlichsten Mottenkönigin (−0,41; Schmerz „Ding“/
„Clang“, Schrei „Whistle“), Quetzara (−0,39; Ruhe und Zischen „Static“), Zerbrochener König (−0,38; „Ding“, Gebrüll „Vehicle“),
Phasmor (−0,37; „Ding“/„Clang“ überall), Kantor (−0,36; „Foghorn“, Schmerz „Car horn“), Steinhüter (−0,36; „Ding“, „Explosion“),
Zyklop und Yeti (−0,34; „Explosion“, „Car“), Malleus (−0,32; Schmerz „Clang“ 0,86), Basilisk (−0,32; „White noise“); dazu viele
„Music“ bei Asteria, MissMystik, Schrolli, Ignara und der Meerhexe und „Fart“ beim Schmerz des Raubritters – der Plan für 4.0.7
(Bosse in Menschengestalt) und 4.0.8 (Ungeheuer).

## Eigene Stimmen – die Bosse in Menschengestalt (4.0.7)

**Erzeugung:** `tools/audio/boss_voices.py`, Dateien in `sounds/entity/voice/<boss>_<art><n>.ogg` (100, in 47 Ereignissen mit den
bisherigen Namen und Reichweiten): Zyklop (Ruhe 4, Schnarchen 3, Gebrüll 2, Schmerz 3, Geblendet 2, Tod 2, Wurf 3), Malleus
(Ruhe 3, Schmerz 3, Tod 1, Gebrüll 2, Ruf 2), Zerbrochener König (Ruhe 3, Schmerz 3, Tod 1, Erwachen 1, Gebrüll 2), Phasmor
(Ruhe 3, Schmerz 3, Tod 1, Erwachen 1), Seelenhirte (Ruhe 2, Schmerz 3, Tod 1, Erwachen 1, Zorn 1), Raubritter (Schmerz 3, Tod 1,
Ansturm 2), Kantor (Ruhe 3, Schmerz 3, Tod 1), Ignara (Gebet 2, Schmerz 3, Tod 1, Erwachen 1, Ruf 2), Meerhexe (Ruhe 2,
Schmerz 3, Tod 1, Erwachen 1, Lachen 2, Zorn 1), MissMystik (Ruhe 3, Lachen 3, Schmerz 3), Asteria (Schmerz 3). Eine Stimme ist
`V(f0, groesse, neigung, rau, hauch, unter, jitter, frau)`: Zyklop 100 Hz/1,25, Malleus 92/1,3 (rau 0,55; sein Gebrüll und Tod
wie ein großes Tier: um 200 Hz, Rachen 1,55, rau 0,75, Hauch 0,65, Zittern 3 %, `natur.knurren` als Brust und Atem darunter),
König 88/1,25 und Hirte 84/1,3 (hohl: `hohl` = Stimme mit Hauch 0,95 plus Atem, in den Schreien mehr Stimme), Phasmor 104/1,15,
Raubritter 112/1,05, Kantor 98/1,1, Ignara 215, Meerhexe 195 (rau 0,3), MissMystik 232, Asteria 222. Bausteine: `stimme` (Kurven
relativ zu Dauer und Grundton), `grunz`, `schrei`, `h` (ein „h“), `summen`, `glut`, `wasser`, `steine` (Staub und wenige Brocken in
unregelmäßigem Abstand); `mensch_ruhe`, `fluester_silbe` und `zischlaut` aus `folk_voices.py`, `whisper`, `sand`, `knochen`.
Aus den alten Skripten (`creature_sounds.py`, `forge_sounds.py`, `void_creatures.py`, `phasmor_sounds.py`, `soul_shepherd_sounds.py`,
`robber_knight_sounds.py`, `sordin_sounds.py`, `flame_priest_sounds.py`, `sea_witch_sounds.py`, `mystik_sounds.py`,
`star_sounds.py`) sind diese Ereignisse und ihre 100 Dateien entfernt; ihre übrigen Klänge bleiben dort (die Funktionen der alten
Stimmen ebenfalls, ungenutzt). Kein Java-Code geändert – die Ereignisse heißen wie bisher.

**Hörprobe:** Runde 39 bis 44 (Runde 29 war der Bestand). Befunde: Plattenrüstung unter Schmerz und Tod → „Ding“ (auch gedämpft
und mit Kettenhemd), Rüstung im Takt beim Ansturm → „Music“ 0,73, zwei dumpfe Schläge → „Drum“; gleiche Steinbrocken im Takt →
„Music“, ein Brocken oder knackender Marmor unter dem Schmerz des Königs → „Explosion“; Malleus menschlich tief → „Sound effect“
0,45, wie ein Tier −0,17; der Wurf des Zyklopen mit „h“ davor → „Fart“ 0,34 bis 0,91, höher gerufen → „Crow“, als langes Grunzen
→ „Grunt“/„Groan“; MissMystiks gesummte Melodie → „Mosquito“, „Music“, ihr „hm?“ → „Boing“; ein fast nur gehauchter Zorn des
Hirten → „Snort“. Abnahme über die 100 Dateien des Projekts gegen die alten Stimmen derselben Ereignisse (Runde 29, 86 Dateien):
`natur` −0,302 → −0,231, `abstand` −0,233 → −0,141, Fehldeutungen 67 → 0. Lautheit: `klangmass.py` glich 8 Dateien an.

## Eigene Stimmen – die Ungeheuer (4.0.8)

**Erzeugung:** `tools/audio/creature_voices.py`, Dateien in `sounds/entity/voice/<wesen>_<art><n>.ogg` (132, in 54 Ereignissen,
52 mit den bisherigen Namen): Mottenkönigin (Ruhe 3, Schmerz 3, Tod 1, Schrei 2, Erwachen 1), Quetzara (Ruhe 3,
Zischen 3, Schmerz 3, Tod 1, Schrei 2, Erwachen 1), Steinhüter (Ruhe 3, Schmerz 3, Tod 1, Gebrüll 2, Erwachen 1), Yeti (Ruhe 4,
Tod 2, Gebrüll 2, Wurf 3), Basilisk (Ruhe 4, Schmerz 4, Tod 2, Aufrichten 3), Sternenweberin (Ruhe 3, Schmerz 3, Tod 1,
Erwachen 1, Zorn 1), Weltenfresser (Ruhe 3, Schmerz 3, Tod 1, Gebrüll 3), Riffkoloss (Ruhe 3, Schmerz 4, Tod 1, Gebrüll 2),
Kraken (Ruhe 3, Schmerz 4, Tod 1, Gebrüll 2), Höhlentroll (Tod 2, neu: Schnarchen 3 und Gebrüll 2), Scherbenwächter (Schmerz 3,
Tod 1, Schritt 4, Schuss 4, Stampfen 2), Splitter des Scherbenwächters (Treffer 4), Irrlicht (Ruhe 4, Schmerz 2, Tod 2,
Verschwinden 3). Die großen Ungeheuer rufen mit `dragon_voices.ruf` und einem eigenen `E(f0, groesse, rau, unter, hauch, nase)`:
Weltenfresser 210/1,8 (sein Gebrüll 235/1,75), Steinhüter 195/1,7, Kraken 225/1,8, Riffkoloss 235/1,7, Troll 215/1,55,
Yeti 205/1,55. `tier_ruhe` (wie bei den Drachen vier Arten: Atem mit leisem Knurren durch einen kleinen Rachen 1,35, Schnauben
und Knurren, Knurren, ein ferner Ruf oder ein Walruf), `tier_schmerz`, `tier_tod` (mit einem Fall: Aufschlag auf Erde 3,0 und
Staub), `tier_gebruell`, jeweils mit Beiwerk (`t_blasen` 220–800 Hz, `t_kies`, `t_splitter`, `t_riff` aus Knirschen, Klicken
und Blasen). Der Schmerz des Weltenfressers bleibt tiefer (175 Hz × 1,15–1,25, Rachen 1,7). Mottenkönigin, Quetzara, Basilisk:
`schrei` (rau, viel Hauch), `zischen` aus `dungeon_voices.py`, `flattern`; Sternenweberin: `spinne_ruhe/schmerz/tod` aus
`dungeon_voices.py` (Größe 1,8 in Ruhe, 2,2 bei Schmerz und Tod); Scherbenwächter: `eis`, `eis_bruch`, der Schritt des
Steinhüters (`keeper_sounds.step`) mit leisem Eisknistern; Irrlicht: `whisper` und Atem, verlischt als weiches „fff“.
Raum je Ereignis klein (die großen 0,9–2,0 s, Anteil 0,12–0,22). Aus den alten Skripten (`fae_sounds.py`, `quetzara_sounds.py`,
`keeper_sounds.py`, `creature_sounds.py`, `star_weaver_sounds.py`, `void_creatures.py`, `sea_boss_sounds.py`, `kraken_sounds.py`,
`sea_creatures.py`; `tools/sound_events.py` für das Irrlicht) sind diese Ereignisse und ihre 98 eigenen Dateien entfernt (beim
Scherbenwächter und Irrlicht die Verweise auf Minecraft); der Schmerzlaut des Yetis bleibt in `creature_sounds.py`.

**Java:** `ModSounds.TROLL_SNORE` („entity.cave_troll.snore“) und `TROLL_ROAR` („entity.cave_troll.roar“) mit Untertiteln
(„Troll schnarcht“, „Troll brüllt“). `TrollFatherEntity`: schlafend `getAmbientSound` = Schnarchen, `playAmbientSound` spielt es
mit Tonhöhe 0,8 (seine Stimme liegt bei 0,6 – so tief würde es zu einem Brummen); Erwachen (2,5/0,8), Zorn (3,0/0,75) und sein
Schrei (3,0/0,75) mit `TROLL_ROAR` statt `RAVAGER_ROAR` (beim Erwachen ohne das Grollen darüber). `ReefColossusEntity`: benommen
nach dem Panzerwirbel `REEF_COLOSSUS_HURT` (2,0/0,75) statt `RAVAGER_STUNNED`. Gametest `voices_monsters`: die zwölf Wesen klingen
bei Schmerz (und wo sie schon beim letzten Treffer schreien, im Tod) nach ihrer eigenen Stimme, der schlafende Trollvater
schnarcht mit „entity.cave_troll.snore“.

**Hörprobe:** Runde 45 bis 49 (Runde 29 war der Bestand). Befunde: Brüllen um 175 Hz durch einen Rachen von 1,75 mit großem Hall
→ „Explosion“, „Vehicle“; ein Knurren mit großem Rachen → „Machine gun“, „Explosion“; ein kurzes, tiefes Brummen
(`koralle_brummen` um 90 Hz) → „Fart“ 0,47–0,67; Steinbrocken, auch rasch verklingend → „Music“ 0,35–0,41; Kies unter dem ganzen
Todesschrei → „Static“; ein dichtes Knistern → „Fireworks“; Flügelschläge 14–18 je Sekunde → „Machine gun“; Blasen unter dem
Walruf → „Stomach rumble“ 0,50; ein Schritt im Schnee → „Explosion“ (auch als Fall eines Körpers); ein Luftstoß mit hartem
Einsatz → „Whip“; Schritte auf Kies, Erde oder Stein → „Bang“, die der Steinwesen aus 4.0.2 → „Knock“. Mit den Stimmen der
Drachen klangen die großen Ungeheuer am natürlichsten (Riffkoloss in Ruhe −0,05, Gebrüll −0,07). Abnahme über die 132 Dateien
des Projekts (Runde 49): `natur` −0,210; bei den 36 Ereignissen, die es schon gab, −0,334 → −0,213, Fehldeutungen 44 → 0
(beim Stampfen „Explosion“ und bei einem Schritt „Bang“ bleiben – für einen Aufschlag richtig). Lautheit: `klangmass.py` glich 22
Dateien an.

## Eigene Stimmen – die letzten Leihgaben (4.0.9)

**Erzeugung:** `tools/audio/spell_voices.py`, Dateien in `sounds/entity/voice/<wesen>_<art><n>.ogg` (27, in 11 neuen Ereignissen):
Zauberruf (`cast`, 3, Reichweite 32 – beim Knochenrufer und Schattenarchivar 24) und Beschwörung (`chant`, 2, Reichweite 48 –
beim Knochenrufer und Schattenarchivar 32) für `necromancer`, `dungeon_master`, `bone_caller`, `sand_pharaoh`,
`shadow_archivist`, dazu `crypt_king.chant`. Malachor (`M(108, 1,05, Neigung 0,45, rau 0,5, Hauch 0,45)`) und Manuel
(`M(128, 1,0, 0,38, 0,3, 0,3)`) mit `ruf`/`beschwoerung` nach dem Muster der Erzmagier (`silbe`, `hauchlaut`, `formel` aus
`mage_voices.py`), Malachor mit Seelenflüstern (`whisper`) darunter; Knochenrufer (125/105 Hz, Rachen 1,0), Gruftkönig (92 Hz,
1,35) und Sandpharao (100/80 Hz, 1,3) mit `hohl_ruf`/`hohl_beschwoerung` aus `raunen` (dungeon_voices.py: viel Atem, weicher
Einsatz) und Knochen, Krone (`ketten`) oder Sand und Binden; der Schattenarchivar nur geflüstert (`fluester_silbe`, `zischlaut`,
`fluestern` aus folk_voices.py, beim Ruf Seiten). Untertitel über die Tabelle `ZAUBERN` in `VoiceLang` („… ruft einen Zauber“,
„… beschwört“) und „Gruftkönig beschwört“.

**Java:** `ModSounds.NECROMANCER_CAST/CHANT`, `DUNGEON_MASTER_CAST/CHANT`, `BONE_CALLER_CAST/CHANT`, `CRYPT_KING_CHANT`,
`SAND_PHARAOH_CAST/CHANT`, `SHADOW_ARCHIVIST_CAST/CHANT`. Statt `EVOKER_*`: `NecromancerEntity` (Beschwören → chant, Ausholen der
Seelenblitze und des Griffs → cast; jeder Blitz nur `SOUL_ESCAPE`), `DungeonMasterEntity` (Herausforderung nur sein Lachen,
Beschwörungskreise → chant, Monster erscheinen und Fluch → cast), `BoneCaller` (Knochensalve → cast, Gebeine → chant),
`CryptKingEntity` (Wachen → chant statt Illager-Magier und Raunen), `BroodMotherEntity` (nur ihr Zischen). `SandPharaohEntity`,
`ShadowArchivistEntity`, `ChorusWardenEntity` und `GhostCaptainEntity` legen die betroffenen `RealmArts.Look` jetzt in `arts()`
bzw. im Konstruktor an (wie der Kettenfürst seit 4.0.2 – erst dann sind die Klänge sicher angemeldet), Tonhöhe 1,0 bzw. 0,8–0,9:
Sandpharao Fluch (chant/cast), Diener (chant/`SOUL_ESCAPE`), Erwachen chant statt `ELDER_GUARDIAN_CURSE`, Zorn cast;
Schattenarchivar Säulen (chant/`BOOK_PAGE_TURN`), Wirbel (chant/cast), Fesseln und Leser (chant/`SCULK_SHRIEKER_SHRIEK`),
Erwachen chant; Gartenhüter Sprung `CHORUS_WARDEN_SCREAM` statt `ENDERMAN_STARE`; Kapitän Schwarzflut `GHOST_CAPTAIN.ambient()`
statt `DROWNED_AMBIENT_WATER` und im Zorn statt `ELDER_GUARDIAN_CURSE`. `PhasmorEntity` Leerenblick `PHASMOR_AMBIENT` statt
`ENDERMAN_STARE`; `RealmWarriorEntity` Trank `SOLDIER_WARCRY` statt `RAVAGER_ROAR`. Kampf: `Family.own()` (alle Familien ab
`WERWOLF`); `Fight` Raserei, `MeleeMoves.Slam` und `MeleeMoves.Bite` spielen für eigene Monster nur deren Stimme
(`playAmbientSound`), `SpecialMoves.Roar` für Banditen `BANDIT_AMBIENT`, für andere eigene Monster nur ihre Stimme;
`DungeonTraps` im Nest `SPIDERLING.ambient()`. Gametest `voices_spells`: die elf Klänge angemeldet und eigen, `Family.own()` ab
dem Werwolf.

**Hörprobe:** Runde 50 bis 52. Befunde: ein langes, geflüstertes „aaah“ am Ende der Beschwörung mit gleichmäßig flatternden
Seiten → „Music“ 0,52–0,78 (auch mit wenigen Seiten noch 0,34); ohne beides, mit einem kurzen geflüsterten Ruf am Ende
„Speech“ 0,61–0,90. Die Beschwörung des Gruftkönigs um 78 Hz klang weniger natürlich als um 92 Hz. Abnahme über die 27 Dateien
(Runde 52): `natur` −0,261, Fehldeutungen 0; die Rufe und Beschwörungen hört sie als Sprechen („Speech“ bis 0,89, „Male speech“).
Lautheit: nichts anzugleichen.

## Musik der Welten (4.0.10)

**Komponist:** `tools/audio/world_music.py` schreibt neun Partituren (`Stueck`: Spuren, Takte, Akkordraster) und spielt sie
mit `music.render_stems` und FluidR3_GM. Akkordfolgen als Text (`"D | G | Bm | A | Em7 A | D"`, je Takt ein oder mehrere
Akkorde; `"D/C"` mit eigenem Basston; Arten `m`, `7`, `maj7`, `m7`, `sus2`, `sus4`, `add9`, `m9` …), Melodien als Text
(`"A4:1 D5:1 F#5:1.5 E5:.5 | …"`, r = Pause, _ = Haltebogen). Begleitung: `flaeche` (gehaltene Akkorde, gemeinsame Töne
gebunden – aber nie über eine Lücke hinweg; `auswahl=(1, 2)` für Glas über Akkorden mit großer Septime), `bass`
(Basston, auf Wunsch mit Quinte), `gebrochen` (Muster in die Tonfolge Basston + Akkordtöne ab der Quinte; Zusatztöne erst ab
C4; nichts klingt über den nächsten Akkord hinaus, wie ein Pedalwechsel), `rolle` (gerollter Akkord), `funken` (vereinzelte
hohe Akkordtöne), `wirbel` (Pauke), `atem` (Ausdruck CC11, je Phrase an- und abschwellend), `schwelle`. Die Lagen meiden
kleine Sekunde und kleine None (`voicing`). Anschlag je Instrument (`ANSCHLAG`, Klavier ×1,45, Solisten ×1,25 …): Die
Mischung gleicht jede Spur ohnehin auf ihren Pegel an, ein kräftiger Anschlag wählt aber die helleren Proben des Soundfonts –
ein leises Klavier klang dumpf wie ein E-Piano. **Prüfung** vor dem Spielen (`--pruefen`): jeder Takt hat seine Länge, jede
lange Melodienote (ab 1,5 Schlägen) passt in ihren Akkord, keine gehaltenen Töne reiben in kleiner Sekunde oder None
(Durchgangsnoten der Melodie dürfen). **Mischung:** je Spur Pegel (`LEVELS`) und Hallanteil (`SENDS`), Klangregelung für
Taiko, Pauke, Bass und Tuba (kein Tiefbass-Dröhnen) und Glas, je Stück Lautheit (−20 bis −21 LUFS, Art „musik“),
Nachhall 2,4–4,8 s, Höhen und Tiefen; Ogg Vorbis Qualität 4 (zusammen etwa 16,6 MB). In `sounds.json` als `music.<welt>`
mit `"stream": true`.

**Die Stücke:** `overworld_day` (D-Dur, 72 BPM, 40 Takte), `overworld_night` (a-Moll, 60), `nether` (e-phrygisch mit
andalusischer Kadenz, 70), `end` (h-Moll, 56), `shadow_world` (d-Moll mit phrygischem Es, 58), `void` (C-lydisch, 52),
`fae_realm` (G-lydisch, ¾, 84, 56 Takte), `urmeer` (d-dorisch, 62, Harfe in Triolen), `abyss` (c-Moll mit neapolitanischem
Des, 60). Form je Stück: Einleitung – A – B – A' – Ausklang.

**Im Spiel:** `world/music/WorldMusicThemes` (gemeinsam für Server und Client): `THEMES` (Welt → `Theme(day, night, every,
keepUnderwater)`) für Oberwelt (Tag/Nacht, jedes dritte Stück, unter Wasser bleibt Minecraft), Nether und End (jedes dritte)
und die fünf Welten der Mod (jedes zweite); `Rotation` zählt je Welt die Stücke von Minecraft seit dem letzten eigenen, das
erste Stück einer Welt ist ihr eigenes. `client/music/WorldMusic` hört auf `SelectMusicEvent` mit niedrigster Vorrangstufe
(die Kampfmusik des Schöpfers bricht das Ereignis vorher ab): Läuft ein Stück, zählt es nur (und hält im End das eigene
End-Stück gegen Minecrafts End-Musik, die sonst jede laufende Musik ersetzt); in der Pause entscheidet es einmal je Welt und
setzt dann `Music(eigenes Stück, min, max wie Minecraft, false)` – nachts (`isDarkOutside`) das Nachtstück. Nichts ändert sich
im Menü, bei Musik, die die laufende ersetzt (außer der gewöhnlichen End-Musik), wenn eine andere Mod gewählt hat, und wenn
`ModClientConfig.WORLD_MUSIC` aus ist (auch als Schalter „Musik der Welten“ in Musik & Geräusche, `SoundSettings`). Titel
für die Anzeige „Jetzt läuft“: `kingdomsatwar.music.<stück>` (aus dem Pfad der Datei), auch für die vier Stücke der Schöpfung.
Gametest `world_music`: neun verschiedene Stücke für genau diese acht Welten, gestreamt, mit Datei und Titel, Tag/Nacht, der
Wechsel. Probelauf `music` (Szene im Client, mit `ALSOFT_CONF` als WAV mitgeschnitten): in jeder Welt spielt zuerst das eigene
Stück, die Anzeige nennt den Titel.

**Hörprobe:** Runde 53 bis 56, je drei Ausschnitte von 10 s je Stück, Beschreibung und Verwechslungen („cheap general midi video
game music“, „a cheesy synthesizer ringtone“, „8-bit chiptune music“). Befunde: die Kirchenorgel im Abgrund hörte sie als
„Hammond organ“ (0,38) – ersetzt durch tiefe Streicher; Melodien im Streichersatz (Geigen) und Synthesizer-Flächen lagen nahe
an „billiger MIDI-Musik“, Soloinstrumente (Flöte, Cello, Horn, Englischhorn, langsame Geige) weit davon – Mittelteile neu
besetzt (Cello in der Nacht, Flöte und Cello in der Oberwelt, Flöte im Urmeer, Oboe im End, Hörner im Abgrund, Klavier statt
Vibraphon und Halo-Fläche in der Leere). Abnahme (Runde 56, 27 Ausschnitte): „Music“ 0,56–0,90, künstlich höchstens 0,03,
Abstand zur MIDI-Musik +0,09 bis +0,31 (Mittel +0,19, die Musik der Schöpfung +0,05 bis +0,19); Stimmung meist „Sad“ und
„Tender music“, die Leere „New-age music“. Lautheit: nichts anzugleichen.

## Musik der Kämpfe (4.0.11)

**Komponist:** `tools/audio/battle_music.py` nutzt die Partitur der Weltmusik (`world_music.Stueck`, jetzt auch mit
Schlagzeug-Spuren: `spur(…, drums=True)` auf Kanal 10, das Orchester-Set Bank 128/48 mit Konzert-Basstrommel 36, kleiner Trommel
38, Becken 49/55). Je Thema eine Funktion mit `stufe` 1 oder 2: dieselbe Form und dieselben Melodien, in Stufe 2 schneller
(+6 bis +8 BPM) und voller (Trompeten in der Lage der Hörner, Chor, mehr Pauken, hohe Tremolo-Streicher, Becken). Hilfen:
`galopp` (Achtel und zwei Sechzehntel auf Grundton und Quinte), `trommeln`/`schlaege` (Pauke und Taiko), `stoesse`/`blech`
(Akkordstöße der Posaunen), `drohen` (tiefes Blech: Grundton, Nachbarton in c-phrygisch, Grundton), `walzer` (Pizzicato auf
Eins, Akkord auf Zwei und Drei), `pochen` (Achtel der tiefen Streicher), `marsch` (Marschtrommel; in „Schwert und Schild“ nur in
jedem zweiten Takt ganz), `bogen` (Streicher im Schritt statt Dauerfeuer). Mischung −19 LUFS (der Sieg −18,5), Nachhall 1,9 s,
Drachen und Ungeheuer unten −2,5 dB; je Stück 55–93 s (Schleife), zusammen etwa 9,4 MB. In `sounds.json` als
`music.battle_<thema>_<stufe>` und `music.victory`, gestreamt.

**Im Spiel:** `world/music/BattleThemes` ordnet die Übersetzungsschlüssel der Bossleisten den Themen zu – `boss.kingdomsatwar.<boss>`
(Drachen, Erzmagier, die großen Bosse), `boss.kingdomsatwar.<art>.named` (Mini-Bosse) und `entity.kingdomsatwar.realm_warrior.of`
(die Herrscher der Reiche); Schrolli (`schrolli*`) behält seine Musik. `client/music/BattleMusic` liest die Leisten der Anzeige
(`BossHealthOverlay.events`, privat – per Reflexion; ohne Zugriff gibt es einfach keine Kampfmusik) und setzt im
`SelectMusicEvent` (Vorrang LOW, wie die Musik des Schöpfers) `Music(battle_<thema>_<stufe>, 0, 0, true)`: Sie ersetzt die
laufende Musik sofort und beginnt nach ihrem Ende gleich wieder. Die Stufe richtet sich nach dem Anteil des Lebens (unter
`STAGE_TWO` 0,5 die zweite) und bleibt je Leiste auf der höchsten erreichten. Im `ClientTickEvent`: Ist der Kampf vorbei, hält
es eine laufende Kampfmusik an; lag das Leben zuletzt unter `FALLEN` (0,12) und lebt der Spieler, spielt es `music.victory`
als einzelnen Klang (`SimpleSoundInstance.forMusic`). `WorldMusic` zählt die Kampfmusik nicht im Wechsel mit. Schalter
`ModClientConfig.BATTLE_MUSIC` (auch in Musik & Geräusche neben „Musik der Welten“). Titel für „Jetzt läuft“ („Drachenkampf“,
„Drachenkampf (Raserei)“ …). Gametest `battle_music`: jede Bossleiste der Sprachdatei (außer Schrolli) hat ein Thema, jede
Zuordnung eine Leiste; elf Stücke gestreamt mit Datei und Titel; die Stufen. Probelauf `battlemusic` (nachgestellte Leisten im
Client): Drache bei 90 % Stufe 1, bei 40 % Stufe 2, bei 60 % bleibt Stufe 2, gefallen: Stille und der Siegesklang (im
Mitschnitt zu hören); Malachor „Finsternis“, ein Herrscher „Krieger“, beim Fortgehen ohne Sieg; Schrolli ohne Kampfmusik.

**Hörprobe:** Runde 57 bis 59, je zwei Ausschnitte von 10 s je Stück. Befunde: in Drachenkampf und Ungeheuer der zweiten Stufe
hörte sie ein Fahrzeug (0,10–0,19) – Taiko in Achteln und Sechzehnteln und das tiefe Blech; weniger Taiko und −2,5 dB unten
nahmen es ganz. „Video game music“ bei grellen Trompeten über den Hörnern und Dauer-Marschtrommel (Krieger bis 0,40, Drachen 0,19)
– die Trompeten in die Lage der Hörner, im Krieger der Chor statt der Trompeten und die Trommel nur in jedem zweiten Takt: Drachen
0,05–0,11, Krieger 0,09–0,20; der Sieg mit Geigen und Hörnern statt Trompeten-Arpeggio 0,17 → 0,06. Abstand zur MIDI-Musik
überall positiv (+0,13 bis +0,39). Lautheit: nichts anzugleichen.

## Alles drin – die 1.0 Beta (1.0 Beta)

**Version:** `mod_version=1.0-beta` in `gradle.properties` – in `neoforge.mods.toml` steht `version="1.0-beta"`, das JAR heißt
`kingdomsatwar-1.0-beta.jar`. Am Code ändert sich nichts: Die Beta ist der Stand von 4.0.11. Nichts im Code liest oder vergleicht
die Versionsnummer (keine Umrechnung alter Spielstände hängt an `mod_version`), deshalb laden Welten aus 4.0.11 unverändert,
obwohl die Nummer kleiner ist. Die alte 1.0 („Der Kraken erwacht“, nach 0.99) bleibt in den Texten als „seit 1.0“ stehen; die
neue heißt „1.0 Beta“ und später „1.0“ mit Hinweis.

**Prüfliste:** `tools/pruefliste/inhalt.py` hält die Punkte (`BEREICHE`: je Blatt eine Liste aus Was, Worauf achten, So kommst
du hin, Seit), zusammengestellt aus der Tabelle „Entwicklungsstand“ und den Abschnitten „Neu in …“ im heutigen Stand – ohne
das, was seit 3.8.0 fort ist (Ränge, Titel, Handwerkspunkte, Heldenweg), doppelte Zeilen zusammengelegt. Die Wege stammen aus
dem Code: `/kaw boss` und `/kaw structure` aus `KawPlaces` (Bosse mit `tp` und, wo es geht, `awaken`; 144 Ziele bei den
Bauwerken), `/kaw dim` aus `DimensionCommand`, die Ereignisse aus `ModGameEvents`, die Namen für `/summon` aus der Sprachdatei,
die Tasten aus `ModKeyMappings` (J Chronik, K Talentbaum, Z Fähigkeit – tippen setzt ein, halten öffnet das Rad –, G
Streicheln, V Zauberkreis, R Drachenodem, H Fischbuch, I Zubehör, B Rucksack, N Fledermausgestalt). `tools/pruefliste/bauen.py
inhalt.py ziel.xlsx` (openpyxl) baut daraus die Tabelle: „Übersicht“ (je Bereich die Zeilen mit `COUNTA`, Geprüft mit
`COUNTIF(…,TRUE)`, die vier Ergebnisse mit `COUNTIF(…,"Klappt")` usw., Fortschritt in Prozent, eine Gesamtzeile), „Tipps“ und
je Bereich ein Blatt mit einer Tabelle A:H – Nr fortlaufend über alle Blätter, Geprüft als FALSE (wird zum Kästchen), Was,
Worauf achten, So kommst du hin, Ergebnis als Auswahlliste (Klappt, Teilweise, Fehler, Nicht gefunden), Notiz, Seit als Text.
238 Punkte in 14 Bereichen.

**Bildtafel:** `docs/bilder/beta_1_0.jpg` – die Punkte der Prüfliste je Bereich und die Mod in Zahlen: 8 Welten, über 50 Bosse
und Mini-Bosse, über 130 Bauwerke, 358 Talentknoten, 8369 Fischarten, 24 eigene Musikstücke.

**Prüfung:** voller Gametest zweimal, je 1196 von 1197 bestanden; die beiden Ausreißer (`temple_boulder` im ersten,
`soul_shepherd_fight` im zweiten Lauf) bestehen allein (3 von 3 und 1 von 1) und im jeweils anderen Lauf – unter Last wackelig,
am Code hat sich seit 4.0.11 nichts geändert. JAR 142.946.143 Bytes, jar_check OK (48.689 Einträge), check20 13 wie bisher,
Server bereit nach 7,1 s, Lautheit: nichts anzugleichen.

## Spinnen wie echte (1.0 Beta 2)

**Version:** `mod_version=1.0-beta2`. Beim Testen gewünscht: „Alle Spinnen sollen im Arachnophobie-Modus drin sein. Zudem sollen
die Spinnen noch realistischer werden.“ Nur das Aussehen und die Bewegung der Spinnen ändern sich (alles im Client), nicht ihr
Verhalten; Spielstände laden unverändert.

**Das Skelett:** `tools/entitygen/models/spider_rig.py` baut eine Spinne aus `body` (Kopfbrust in Lagen, Brustschild, Stiel) >
`head` (Kopfteil mit Augen in der Anordnung der Familie – `wolf`, `tarantula`, `orb` –, `<seite>_fang` mit Giftklaue,
`<seite>_palp` > `_palp_tip`), `body` > `abdomen` (ein Ellipsoid aus sieben Quadern, optional Haar-Hüllen) > `spinnerets`, und
acht Beinen `<seite>_<paar>_leg` (Hüfte und Schenkel) > `_shin` (Knie und Schiene) > `_foot` (Mittelfuß und Fußglied). Jedes Bein
liegt in seiner eigenen −z-Richtung: Die Hüfte dreht um y (Fächer und Schritt), Knie und Fuß um x; die Winkel rechnet
`leg_angles` so aus, dass die Fußspitze auf y = 24 steht. `Rig(hair, eyes, fang, abdomen_scale, head, legs=[Leg(...)])` stellt
eine Art ein; `head=False` lässt den Kopfteil weg (der Spinnenritter). 4 Texel je Pixel (`tex_res=4`). Die Spinnen über Tage
(`spider.py`, eine Geometrie für alle vier Arten und die Brutmutter) malen nach echten Arten; die Höhlenspinne hat eine eigene
Geometrie (`cave_spider.py`, sehr lange, dünne Beine, hoher Hinterleib, im Spiel 0,7-fach). Die besonderen Spinnen malt
`rig_paint.py` nach einem `Style` (Frost, Seide, Winkel, Sanduhr, Eiersäcke, Ringel, Stacheln, Gift) – Eisspinne mit
`crystal_0..4`, Netzweberin mit `thread` an den Spinnwarzen, Königin mit Goldreif und `crown_0..4` (im Spiel 1,3-fach),
Spinnling (0,42-fach), Spinnenritter mit dem Oberkörper von früher (Helm jetzt `helm`).

**Die Bewegung:** `client/renderer/monster/SpiderRig` hält die Knochen und bewegt sie: `walk` (zwei Vierergruppen im Wechsel –
links 1, rechts 2, links 3, rechts 4 –, je Paar 0,35 später, Stemmen von vorn nach hinten, Heben beim Vorschwingen; Wippen des
Leibs, nachschwingender Hinterleib), `idle` (Taster, Atmen über die Größe des Hinterleibs, alle drei Sekunden ein zuckendes
Bein), `threat`, `bite`, `leap`, `climb`, `curl`, `raise`, `lift`, `crouch`, `wall`. `RealSpiderModel` (Spinnen, Höhlenspinne,
Brutmutter), `DungeonSpiderModel` (Eisspinne, Spinnling, Netzweberin mit ihren Künsten; ersetzt `IceSpiderModel` und
`NestSpiderModel`), `SpiderQueenModel` und `SpiderKnightModel` (Schlaf, Biss, Künste) nutzen es. `WildSpiderRenderer` glättet
im Client Klettern, Drohen und Sprung (je Spinne in einer `WeakHashMap`): Den Boden prüft es selbst (`noCollision` 0,2 Blöcke
darunter – `onGround` kennt der Client bei fremden Wesen nicht sicher), an der Wand zählt der Weg nach oben für den Schritt,
und `setupRotations` richtet die Spinne um die Mitte ihres Leibs auf. Im Tod hebt es sie um 0,66 Blöcke × (1 − cos), damit sie
auf dem Rücken liegt statt im Boden zu versinken (der Posenstapel ist dort schon um die Größe des Wesens gestreckt). Die
Dungeon-Spinnen richten sich an der Wand im Modell auf (`wall`, geglättet über `Anim.follow`, Platz 2).

**Arachnophobie-Modus:** `MooslingRenderer<T extends Mob>` mit `Kind` (Bild, Leuchten, Größe, Zeichen) und `MooslingModel`
(Blick, Hüpfen und Watscheln, Atmen; `show` blendet genau ein Zeichen ein). Die Geometrie `moosling.py` trägt alle Zeichen als
Knochen am Moosball (`sprout`, `crown`, `knit_cap`, `crystals`, `rider` mit `lance`); jedes Bild malt alle, der Renderer zeigt
eines. `DungeonMonsterRenderer` und `TombBossRenderer` bekommen ein `Kind` (nur die Spinnen), `StarWeaverRenderer` und
`StarSpiderlingRenderer` ihren Moosling fest; im Modus `MOOSLING` reichen sie ihren Zustand an ihn weiter. Die Sternenweberin
hängt als Moosling am Sternenfaden aus der Oberkante des Balls. Im Tod kippt ein Moosling um 90 Grad auf die Seite und wird so
weit angehoben, dass er auf dem Boden liegt. Die Ebene `cave_moosling` entfällt (die Größe setzt der Renderer).

**Probeläufe:** Szene `spiders` (alle Arten, nah, von oben und der Seite, Drohen, eine Spinne läuft eine Wand hinauf –
Bild für Bild versetzt, weil Minecraft Wesen ohne KI nicht bewegt –, der Wechselschritt von der Seite, die Augen bei Nacht,
der Tod, Klassisch und Mooslinge zum Vergleich) und Szene `special_spiders` (die besonderen Spinnen in einer Reihe, naturgetreu
und als Mooslinge, jede nah, ein watschelnder Moosling, einer, der umkippt). Gefunden und behoben: Frisch gesetzte Spinnen
hielten die Vorderbeine hoch (der Client hielt sie für springend), das Augenleuchten war bei Tag zu grell, im Tod versanken
Spinnen und Mooslinge halb im Boden, die Königin als Moosling war viel zu groß (ihre eigene Größe 1,8 kommt hinzu).

**Bildtafel:** `docs/bilder/spinnen_1_0_beta2.jpg` – Wolfsspinne, Rotknie-Vogelspinne, Höhlenkreuzspinne, eine Spinne an der
Wand; Eisspinne, Spinnenritter, Spinnenkönigin, Netzweberin; darunter alle Spinnen als Mooslinge.

**Prüfung:** voller Gametest 1195 von 1197; die beiden Ausreißer (`triton_defends`, `volcano_site`) bestehen allein (je 1 von
1) – sie haben mit den Spinnen nichts zu tun. JAR 143.463.367 Bytes, jar_check OK (48.705 Einträge, mit neuen Prüfungen: das
Skelett in allen sieben Spinnen-Geometrien, die alten Modelle fort, ein Moosling in jedem Renderer einer Spinne, die Zeichen der
Mooslinge, der Text der Einstellung), check20 13 wie bisher, Server bereit nach 5,4 s, Lautheit: nichts anzugleichen.

## Seltener und steiler (1.0 Beta 3)

**Version:** `mod_version=1.0-beta3`. Beim Testen gewünscht: „Manche mobs spawnen zu häufig z.B. Leerenschlund. Zudem möchte ich
das dass leveln etwas angepasst wird Level 1 erhält man zu einfach du kannst die Level noch anheben.“ Auf Nachfrage: den Anfang
langsamer und alles anderthalbmal so teuer; welche Wesen zu oft erscheinen, prüfe ich selbst – alle.

**Die Spawn-Listen lesen:** `gametest/SpawnBalanceGameTests` (`spawn_balance`) liest für jedes Biom die Liste so, wie das Spiel
sie benutzt – in 26.3 das Umgebungsattribut `minecraft:gameplay/natural_mob_spawns`, also
`biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY)` mit allen
Biom-Modifikatoren (`replace_spawns`, `add_spawns_in_category`, `neoforge:add_spawns`/`remove_spawns`). Mit
`-Dkingdomsatwar.spawndump=<Datei>` schreibt er alles als JSON (je Zeile Art, Gewicht, Gruppe, Platz – `frei`, `boden`, `wasser`,
`lava`, `eigen` – und Kosten). Er prüft: mehr als 60 Biome; frei in der Luft (`SpawnPlacementTypes.NO_RESTRICTIONS`) erscheinen nur
Leerenschlund und Nachtschwinge; in Kristallwald, Sternenstaubfeldern und Weltenresten hat der Leerenschlund höchstens ein
Viertel des Gewichts; die Obergrenzen des Leerenschlunds (nah 2, weit 4 – Leerenschlünde anderer Tests in der Nähe zählen mit;
200 Versuche von `checkMawSpawnRules` scheitern). `tools/spawns/auswerten.py <dump> [--biom x] [--wesen x]` zeigt je Wesen den
größten und den mittleren Anteil an den Monstern eines Bioms und markiert FREI, VIEL (über 35 %), RUDEL und DICHTE. Ergebnis
(136 Biome): Zu oft erschienen Wesen, die frei in der Luft erscheinen dürfen (fast jeder Versuch gelingt), und Wesen, die in
ihrem Biom fast allein in der Liste stehen; in der Oberwelt war die Mischung gut (Kobold, Mimik, Werwolf und Höhlentroll hatten
schon Obergrenzen, Vampire nur in der Vampirwelt).

**Die Obergrenzen:** `entity/SpawnCrowd.room(level, Klasse, pos, radius, max)` – weniger als `max` dieser Klasse im Würfel um
`pos`; `room(…, max, area)` dazu weniger als `area` im Abstand `AREA_RADIUS` = 256 (Wesen erscheinen von selbst nur bis 128
Blöcke um einen Spieler und verschwinden weiter draußen sofort; mit dem doppelten Abstand sieht jede Stelle, an der etwas
erscheinen kann, den ganzen Umkreis). Nur für das Erscheinen von selbst, nicht für Spawner (`EntitySpawnReason.isSpawner`); die
Proben stehen am Ende der Regeln, nach `checkMobSpawnRules`, weil sie am teuersten sind.

| Wesen | nah (Abstand) | weit | dazu |
|---|---|---|---|
| `VoidMawEntity` | `CROWD` 2 (`CROWD_RADIUS` 48) | `AREA` 4 | nur jeder dritte Versuch |
| `NightWingEntity` | 3 (40) | 6 | nur jeder dritte Versuch |
| `DistortlingEntity` | 4 (32) | 12 | |
| `ShadeStalkerEntity` | 4 (32) | 12 | |
| `CrystalCrawlerEntity` | 4 (32) | 12 | |
| `ThornWightEntity` | 3 (32) | 8 | wie bisher jeder zweite Versuch |
| `AnglerfishEntity` | 2 (32) | 6 | |
| `ShardWardenEntity` | 2 (48) | 4 | wie bisher jeder dritte Versuch |

Gewicht des Leerenschlunds (`voidrealm/VoidSpawns`, `abyss/AbyssBiomes`, Datengenerierung): Sternennichts 30 → 12, Kristallwald
20 → 10, Schwerelose Ruinen 10 → 6, Sternenstaubfelder 15 → 8, Splitterklippen 30 → 12, Weltenreste 10 → 5, Sternentrümmer 10 → 5,
Die Naht 15 → 6.

**Probelauf** `void_spawns` (`VoidShowcase.spawns`): im Kreativmodus auf Schwer mit `spawn_mobs` und `spawn_monsters`, je ein
Bruchstück im Sternennichts, an den Splitterklippen und im Kristallwald (`island`, aus `views` herausgelöst); alles im Umkreis von
200 Blöcken fort, `tick rate 60`, 3.600 Serverticks warten, dann im Umkreis von 128 Blöcken zählen und 20.000 Proben der
Obergrenze an zufälligen Stellen im Umkreis stoppen. Mit den alten Regeln (in einem eigenen Arbeitsbaum gebaut): 70, 68 und 70
Leerenschlünde – die ganze Obergrenze für Monster, im Kristallwald kein einziger Zerrling. Jetzt (drei Läufe): je 4
Leerenschlünde, 0, 12 und 12 Zerrlinge, 4 und 18 bis 20 Monster; die Zeit je Tick bleibt etwa gleich (alt 7–13 ms, neu 5–19 ms
bei 60 Ticks je Sekunde neben dem Client), eine Probe der Obergrenze kostet 2 bis 7 µs.

**Der Heldenweg** (`hero/HeroLevel`): `TOTALS[L]` = round(`STEEPER` · (`TOTALS_BEFORE[L]` + `STEP_BASE` · (L − 1))) mit
`STEP_BASE` = 100 und `STEEPER` = 1,5; `TOTALS_BEFORE` ist die Kurve bis Beta 2 (`totalBefore`). Stufe 2: 170 (vorher 13), Stufe 10:
3.629 (1.519), Stufe 100: 409.952 (263.401), Stufe 1000: 31.520.199 (20.913.566). `CURVE_VERSION` = 6: `Hero.load` rechnet Helden
unter 6 mit `steeper(xp)` um – Stufe und Anteil des Wegs zur nächsten Stufe nach der alten Kurve, dieselbe Stufe und derselbe
Anteil auf der neuen (über Stufe 1000 der Überschuss mal 1,5); verteilte Punkte bleiben. Alle Punkte zurück gibt es weiter nur
unter `HUGE_TREE_CURVE` = 5 (der riesige Baum, 3.9.0). Test `hero_levels`: Eckwerte; je 37 Stufen neu ≥ alt · 1,5 + 140 und
`levelFor(steeper(alt))` = Stufe; alte Helden (Legende 199, Unsterblicher 399); ein Held der Fassung 5 halb auf dem Weg zu Stufe
121 bleibt auf 120 mit 45–55 % Fortschritt, seinen Punkten und Entdeckungen.

**Prüfliste:** 242 Punkte – dazu „Steilerer Heldenweg“ (Start und Held) und „Seltenere Leerenschlünde“ (Welten).

**Bildtafel:** `docs/bilder/seltener_1_0_beta3.jpg` – ein Leerenschlund (Szene `void_creatures`), die Leerenschlünde um den Spieler
nach drei Spielminuten vorher und jetzt (Säulen, 70 gegen 4), die Heldenerfahrung bis Stufe 15 vorher und jetzt (Linien) und eine
Tabelle von Stufe 2 bis 1000. Der Text im Charakterfenster nennt für Stufe 1000 jetzt rund 31,5 Millionen (`HeroLang`).

**Prüfung:** voller Gametest 1198 von 1198 (mit `spawn_balance`). JAR 143.474.358 Bytes, jar_check OK (48.707 Einträge, mit neuen
Prüfungen: `SpawnCrowd` in allen acht Regeln, das Gewicht des Leerenschlunds in den acht Biomen, der steilere Heldenweg), check20
13 wie bisher, Server bereit nach 6,2 s, Lautheit: nichts anzugleichen.

## Kleinode (1.0 Beta 4)

**Version:** `mod_version=1.0-beta4`. Beim Testen gewünscht: „Ich möchte das am ende von den Strängen im Fähigkeitenbaum auch coole
Fähigkeiten warten.“ Auf Nachfrage: je Ast eine (20), und sie wirken von selbst wie die Kronen – keine neue Taste.

**Im Baum** (`hero/HeroSkill`): zwanzig neue Knoten der Stufe 4 (`tier` 4, `jewel()`; `HeroSkill.jewels()`, `Branch.jewel()`), je
einer am Ende des längsten Seitenstrangs seines Asts (Seite ±1 oder ±2, nie tiefer als die Krone), mit einem Punkt (`max` 1), ab
Heldenstufe 300 bis 550, der Vorgänger braucht 3 Punkte (nach einer Großmeisterschaft 10, nach dem Weltenwanderer 5). Sie stehen
**ganz hinten in der Aufzählung** – gespeichert werden die Punkte als Liste in dieser Reihenfolge, fehlende werden hinten mit 0
aufgefüllt; so passen alle alten Spielstände. Die Plätze sind mit den Abständen von `TalentTreeScreen.place` ausgerechnet (der engste
Abstand zu einem anderen Knoten 15,9; im Baum sonst 11 bis 13). `HeroLevel.full` verlangt alle Knoten eines Asts – also auch das
Kleinod: Ein Ast, der vorher golden leuchtete, leuchtet erst wieder mit seinem Kleinod. `HeroLevel.spend` ruft beim Erringen
`HeroJewels.won` (ein Ring aus Licht in der Farbe des Asts, sechs Funken wie Kanten, Klang aus Amethyst und Stufenaufstieg, zwei
Zeilen im Chat). 378 Knoten, der Baum fasst 2.337 Punkte.

**Im Fenster** (`client/hero/TalentTreeScreen`): Form `gem` – eine sechseckige Fassung (`node_gem_*`, `ring_gem`, gebaut mit
`tools/talent_textures.py`: `gem_dist`, Spitze oben, Funken auf den Facetten), 1,15-mal so groß wie ein gewöhnlicher Knoten, ein
Strahlenkranz und drei kreisende Funken in der Farbe des Asts; darüber der Edelstein `hero/tree/jewel` (11 × 9, grau geschliffen,
getönt: errungen in der Farbe des Asts, etwas aufgehellt, offen blasser, sonst dunkel). Hinweis „Kleinod“ mit weißer Beschreibung
und „Dieses Kleinod trägst du“; der Hinweis eines Asts nennt sein Kleinod (oder „Kleinod: noch verborgen“); der Kronenzähler oben
nennt dazu die Kleinode („Kleinode: 3 von 20“). Errungen: das Banner „Ein Kleinod ist dein!“ mit dem leuchtenden Edelstein statt der
Krone, Ringe und Funken in der Farbe des Asts. Nebenbei: Auf schmalen Bildschirmen (große GUI-Skalierung) fiel die Zeile unter
„Talentbaum“ selbst halb so groß noch in die Heldenstufe – dann bleibt sie jetzt weg.

**Die Wirkungen** (`hero/HeroJewels`, alles auf dem Server; Haken in `HeroSkills.attack`/`defend`/`onDamaged` und im
`AetheritStaffItem`): Schattentanz (20 %, Ruhe 4 s, Gegenschlag +50 % binnen 3 s; der Schatten: eine dunkle Gestalt aus Staub, Rauch
und Tinte), Hinrichtung (`LivingDamageEvent.Pre`, nach Rüstung: unter 15 % → tödlich; nicht `mighty`: Bosse, `c:bosses`, Drachen;
nicht Spieler), Unerschütterlich (ein Treffer über ¼ der Lebenspunkte zur Hälfte, 5 s kein Rückstoß über `LivingKnockBackEvent`,
Ruhe 30 s), Runenmal (jeder 5. Hieb: Runenkreis, nach 12 Ticks 8 Schaden bis 3 Blöcke, 10 Mana), Sturmstoß (aus dem Sprint: Ring
aus Wind `SHOCKWAVE`, Wolken nach außen, 4 Schaden für die anderen, 2 s langsam, Ruhe 3 s), Zauberecho (20 %, nach 12 Ticks noch
einmal, ohne Mana), Sternenkranz (nachts bis 3 Sterne, alle 15 s einer nach, 8 Schaden und Leuchten für den Angreifer), Glückstreffer
(8 %, dreifach, Bosse und Drachen doppelt, mitunter eine Bronzemünze), Unheilswolke (die schädlichen Wirkungen des Gefallenen, 5 s,
bis 3 Blöcke), Spiegelbann (`ProjectileImpactEvent`, 25 %, zurück zum Schützen; nicht Shulkerkugeln), Ambossschlag (12 %, +50 %, 2 s
betäubt mit Sternchen über dem Kopf), Felsbrecher (3 × 3 quer zum Blick, nicht härter als der Block + 1,5, keine Blockobjekte;
geduckt nur einer; mit der Erzader baut bei Erz die Ader ab), Neues Grün (der Setzling aus dem Namen des Stamms, Mangrove als
Keimling; schon bei `EventPriority.HIGH` – vor dem Baumfäller, der sonst die Stämme schon gefällt hätte), Pfefferwolke (satt = ab
18 Nahrung, bis 4 Blöcke, 3 s blind/langsam/schwach, Ruhe 15 s), Sturmritt (ab 0,25 Blöcken je Tick, 5 Schaden, je Feind einmal je
Sekunde; das Reittier fällt sanft), Goldene Ernte (5 % Gold, 0,5 % goldener Apfel), Wurzelgriff (30 %, drei Ranken `VINE` um die
Füße, 2 s fest, Ruhe 8 s), Sog der Tiefe (im Wasser 3 s hinab, `BUBBLE` am Gepackten, Ruhe 10 s), Unzertrennlich (`LivingDeathEvent`
mit hoher Priorität: eigene Tiere und Drachen bleiben mit 4 Lebenspunkten stehen, 10 s Resistenz III, je Tier alle 5 Minuten),
Jagdfieber (8 s, je Stufe 10 % und Tempo, bis 3). Was ein Kleinod selbst trifft oder abbaut, läuft in `quietly` (setzt `busy` hier
und in `HeroCrowns`) und löst nichts weiter aus. Was später geschieht (Rune, Stern, Echo, Setzling), Wolken, Sog und Betäubung zählt
`onServerTick` – nur, solange die Zeit läuft (`/tick freeze` hält auch sie an). `devAlways` lässt in Vorführungen alles gelingen,
für Tests gelingt es nur den Helden in `ALWAYS`.

**26.3 und `#dirt`:** In 26.3 gehören Gras, Podsol und Myzel nicht mehr zu `#minecraft:dirt` (nur Erde, Grobe Erde, Wurzelerde),
sondern zu `#grass_blocks`, alles zusammen zu `#substrate_overworld` und mit Ackerboden zu `#supports_vegetation`. Neues Grün fragt
deshalb `#supports_vegetation`; und die **Wurzelkraft** (Krone des Druiden) heilte bis jetzt auf Gras nicht – `HeroCrowns.natural`
fragt jetzt `#substrate_overworld`.

**Tests** (`gametest/JewelGameTests`, sechs): `jewel_shape` (zwanzig, je Ast eines, ganz hinten, ein Punkt, ab Stufe 300, ohne
Nachfolger, am Ende eines Seitenstrangs; Stufe, Vorgänger und „voll“ am Spiegelbann; ein Ast nur mit Kleinod vollendet),
`jewel_blows` (Hinrichtung, Glückstreffer, Ambossschlag, Schattentanz mit Gegenschlag, Unerschütterlich mit Rückstoß und Ruhe,
Jagdfieber mit zwei Stufen), `jewel_bursts` (Sturmstoß nur aus dem Sprint, Runenmal mit Schaden und Mana), `jewel_guard`
(Spiegelbann über `ProjectileImpactEvent`, Unzertrennlich und seine Ruhe, ein Zombie im Wasserbecken gegen Sternenkranz,
Pfefferwolke, Wurzelgriff und Sog der Tiefe), `jewel_craft` (Felsbrecher mit Trichter und Obsidian, geduckt; Neues Grün auf Erde
und – mit dem Baumfäller – auf Gras; Goldene Ernte; die Wurzelkraft auf Gras und Moos; die Setzlinge) und `jewel_life`
(Unheilswolke, Sturmritt, Zauberecho). Gefunden dabei: Vanilla-Zombies, -Schweine, -Pferde, -Skelette und -Wölfe ersetzt die Mod beim
Erscheinen durch ihre eigenen (`FarmAnimalConversion`) – das Objekt aus `helper.spawn` ist dann nicht in der Welt; die Tests nehmen
deshalb gleich die Arten der Mod. `tree_shape` lässt Kleinode schon auf Stufe 6 in die zweite Spalte.

**Vorführung** `kleinode` (`JewelShowcase`): im Baum der ganze Baum, das Handwerk aus der Nähe (Neues Grün, Felsbrecher, die Krone
des Bergmanns), der Hinweis des Sternenkranzes und das Jagdfieber, das errungen wird; draußen (ein Held nur mit dem einen Kleinod)
Sternenkranz um Mitternacht, Schattentanz, Runenmal und wie es zerbirst, Sturmstoß, Wurzelgriff, Unzertrennlich, Glückstreffer,
Felsbrecher und Neues Grün. Was nur einen Augenblick zu sehen ist, wird bei angehaltener Zeit aufgenommen (`/tick freeze`, auslösen,
`/tick step n`, Bild) – vorher hielt der langsame Rechner die Rune erst fest, als sie schon zerborsten war.

**Prüfliste:** 243 Punkte – dazu „Kleinode“ (Start und Held).

**Bildtafel:** `docs/bilder/kleinode_1_0_beta4.jpg` – zwei Kleinode neben der Krone des Bergmanns, der Hinweis, „Ein Kleinod ist
dein!“, der ganze Baum; Sternenkranz, Unzertrennlich, Runenmal und wie es zerbirst; Sturmstoß, Wurzelgriff, Felsbrecher, Neues Grün.

**Prüfung:** voller Gametest 1204 von 1204 (mit den sechs `jewel_*`); im Lauf davor fielen `throwing_bola` und `basilisk_well` aus,
beide bestehen allein (je 1 von 1) und haben mit den Kleinoden nichts zu tun. JAR 143.545.330 Bytes, jar_check OK (48.720 Einträge,
mit neuen Prüfungen: `HeroJewels` und `JewelGameTests`, die fünf neuen Bilder des Baums, die zwanzig Kleinode in `HeroSkill` mit Namen
und Beschreibung auf Deutsch und Englisch, die Texte im Fenster, die Haken in `HeroSkills`, `HeroLevel`, `AetheritStaffItem` und
`TalentTreeScreen`), check20 13 wie bisher, Server bereit nach 11,2 s, Lautheit: nichts anzugleichen.

## Wünsche aus dem Test (1.0 Beta 5)

**Version:** `mod_version=1.0-beta5`. Beim Testen gewünscht: „Wenn man spawner abbaut soll man 1000 xp für den skill tree bekommen
und mit allen Schwertern der Mod soll man auch spinnenweben abbauen können“ und „Wölfe sollen auch zwischen 5-10 Knochen brauchen um
gezähmt zu werden“. Auf Nachfrage: nur Monster-Spawner; Spinnweben in der Oberwelt, in Dungeons und die Sternenspinnweben; alles mit
Klinge zählt.

**Spawner** (`hero/HeroLevel`): `onBreak` gibt für `minecraft:spawner` `SPAWNER_EXPERIENCE` (1.000) über `award` (im Dungeon mit
Manuels Faktor), nicht mit `hasInfiniteMaterials`. Der Haken läuft jetzt mit `EventPriority.LOWEST`: Ein abgebrochener Abbau
(Bauverbot in Dungeon, Stadt, Bann) erreicht ihn nicht mehr – vorher gab es Erz-Erfahrung auch für Blöcke, die stehen blieben.
Prüfungs-Spawner zählen nicht.

**Klingen gegen Spinnweben** (`item/Blades`): `#kingdomsatwar:blades` (Datagen, `ModItemTagsProvider.BLADES`: die sieben Schwerter
von Minecraft und 21 der Mod – Stahl-, Draconium-, Nachtstahl-, Abyssit- und Mithrilschwert, Abyssit-Großschwert, Mondsilber-,
Meteor-, Krallen-, Glutzahn-, Gruft- und Phasenklinge, Minutenzeiger, Entermesser, Chepesch, Nachtstahl- und Gezeitendolch, Giftzahn,
Wurfmesser, Grabsichel, Seelensense; nicht Hämmer, Keulen, Speere, Stäbe, Haken) und `#kingdomsatwar:webs` (Spinnwebe und
Sternenspinnwebe). `cutsWeb(entity, state)`: Spieler mit einer Klinge in der Haupthand an einem Netz. `PlayerEvent.BreakSpeed`
(niedrige Priorität) hebt die Geschwindigkeit auf die eines Schwerts an einer Spinnwebe (15) – geteilt durch das, was das Werkzeug
selbst schafft, damit Eile, Wasser und Sprung wie sonst zählen; `PlayerEvent.HarvestCheck` lässt den Faden fallen (Spinnweben
brauchen sonst das richtige Werkzeug). Die Bauverbote fragen `cutsWeb` zuerst: `MageArena.refusesBreak(entity, dimension, state)`
(Dungeons, Kampfdimensionen der Bosse, Sphäre, Spiegelreich – für Abbau und Abbaugeschwindigkeit), `DesertWard` (Sandgrab) und
`LabyrinthWard`. Mit den Schwertern von Minecraft ging die Spinnwebe vorher schon, die Sternenspinnwebe (in `#sword_efficient`) aber
nur mit 1,5; Klingen der Mod ohne Schwert-Regel (etwa die Phasenklinge) schafften beides nur wie mit der Hand.

**Wölfe** (`entity/creature/wild/WildWolf`): `mobInteract` fängt den Knochen eines wilden, nicht wütenden Wolfs auf dem Server ab: beim
ersten Knochen würfelt der Wolf `MIN_BONES`…`MAX_BONES` (5…10), jeder Knochen zählt (`bonesFed`), beim letzten
`EventHooks.onAnimalTame`, zahm, sitzt, Herzen (Ereignis 7) – davor Rauch (6). `BonesNeeded`/`BonesFed` werden gespeichert. (Vanilla:
jeder Knochen mit einem Drittel Glück.)

**Holzfäller-Bürger:** geprüft, weil Gras in 26.3 nicht mehr zu `#dirt` gehört – Bäume aus der Welt und aus Setzlingen stehen auf
Erde (`TreeFeature` legt sie unter den Stamm), der Holzfäller findet sie wie bisher (`town_lumberjack`).

**Tests** (`gametest/WishGameTests`, vier): `wish_spawner` (+1.000 mit der Spitzhacke, Stein nichts, im Kreativmodus nichts),
`wish_blades` (alle 21 Klingen der Mod und die Schwerter von Minecraft im Tag, Hammer, Keule, Hellebarde, Speer und Hirtenstab nicht;
jede Klinge mindestens 15 an Spinnwebe und Sternenspinnwebe; der Stock nicht; Phasenklinge und Grabsichel bekommen beim Abbauen den
Faden), `wish_ban` (die Regel des Bauverbots für Gruft, Spiegelreich und Sphäre – die Welten selbst gibt es auf dem Testserver nicht)
und `wish_wolf` (acht Wölfe: keiner vor dem fünften Knochen, jeder spätestens nach dem zehnten zahm, nicht alle gleich; gespeichert und
geladen bleiben zwei Knochen gezählt).

**Vorführung** `wuensche` (`WishShowcase`): ein Spawner in einem verfallenen Verlies, vorher und abgebaut (mit der Leiste: „+1.000“
bei der Heldenstufe), ein Gang voller Spinnweben und Sternenspinnweben, mit der Gruftklinge durchschnitten (die Hand zeichnet das Spiel
nur mit der Leiste – deshalb dort mit), ein Wolf mit Rauch und mit Herzen.

**Prüfliste:** 246 Punkte – dazu „Spawner bringen Heldenerfahrung“ (Start und Held), „Wölfe zähmen“ (Tiere) und „Klingen gegen
Spinnweben“ (Ausrüstung).

**Bildtafel:** `docs/bilder/wuensche_1_0_beta5.jpg`.

**Prüfung:** alle 1208 Tests (`star_stone` einmal nicht – ein Sternsplitter rollte aus dem Feld; allein bestanden), check20 13 wie
bisher, Server bereit nach 6,1 s, Lautheit: nichts anzugleichen.

## Kampf und Manuel (1.0 Beta 6)

**Version:** `mod_version=1.0-beta6`. Beim Testen gewünscht: „Passe den Talentbaum so an, dass man erst richtig viel Schaden macht,
wenn man Stufe 800 aufwärts ist. Gerade ist es so: Wenn man Stufe 240 in Kampf reinsteckt, macht man schon die meisten Sachen easy
tot. Zudem soll Manuel der Dungeon Master es noch schwerer machen.“ Auf Nachfrage: „Starke Knoten erst spät“ (Stärke-Meisterschaft ab
300, Heldenhand ab 500, Großmeisterschaft und Berserker ab 800 – vorher nicht lernbar) und bei Manuel „Mehr Leben und Schaden“ und
„Mehr Flüche“.

**Rechnung vorher:** Ein Held auf Stufe 240, der alles in den Krieger steckt, hatte +22 Angriffsschaden (Stärke mit Meisterschaft
+12, Heldenhand +8 ab Stufe 150, Schärfe +2) – bei 7 eines Diamantschwerts das Vierfache, dazu Wuchtschlag und Vollstrecker.

**Talentbaum** (`hero/HeroSkill`, nur die Stufen – Reihenfolge und Plätze bleiben, die gespeicherten Ränge auch):
`STRENGTH_MASTERY` und `ARCHERY_MASTERY` 1 → 300 (der Bogen genauso, sonst wiche man auf ihn aus), `HERO_MIGHT` 150 → 500,
`STRENGTH_GRAND` und `ARCHERY_GRAND` 350 → 800, `BERSERKER` 650 → 800. Weil kein Knoten vor seinem Vorgänger aufgehen darf
(`tree_rules`), folgen die Nachfolger: `EXECUTIONER` 1, `W_EDGE_1` 60, `SWEEP` 150, `W_AIRBORNE` 200 → 300; `R_ARROW_1` 40,
`R_FARSHOT` 150, `R_ARROW_2` 200 → 300; `WHIRLWIND` 300, `W_CROWD` 400 → 500; `FLAME_BLADE` 750 und das Kleinod `EXECUTION` 500 →
800. Und weil die Fähigkeiten der Reihe nach aufgehen (`hero_abilities`: Wirbelschlag jetzt 500), `EAGLE_EYE` 450 → 550 und
`R_EDGE_1` dahinter 450 → 550. Nachgerechnet (`wish_late_damage`, ein gieriger Held, Knoten für Knoten in der Reihenfolge des Baums):
Stufe 240 +7,4 (Stärke 6, Schärfe 1,4), Stufe 800 +29,2 (Stärke mit allen 80 Punkten 18, Heldenhand 8, Schärfe 3,2). Die Magie
bleibt, wie sie ist (gewünscht war der Kampf).

**Alte Helden:** nichts Neues nötig – `HeroLevel.settle` beim Einloggen gab schon immer alle Punkte kostenlos zurück, wenn
`Hero.valid()` nicht stimmt (Punkte in einem Knoten über der eigenen Stufe); die Nachricht „Deine Talentpunkte passten nicht mehr zu
Heldenstufe …“ sagt, warum.

**Manuel** (`dungeon/DungeonMastery`): die Stufen als Tafeln – `TOUGHER` {0, 0,5, 1, 2} (das Mehr an Leben, jetzt schon ab Stufe 1),
`HARDER` {0, 0, 0,25, 0,5} (Schaden), `EXTRA_BANES` {0, 1, 3, 4}, `BLESSING_ODDS` {4, 4, 5, 6} (jeder wievielte Extra-Wurf ein Segen
wird). `toughen` setzt wie bisher den Modifikator `kingdomsatwar:dungeon_mastery` auf das Leben (einmal, voll geheilt);
`harder(mob)` liest die Stufe aus seinem Betrag, und `onIncomingDamage` (`LivingIncomingDamageEvent`) hebt jeden Treffer, dessen
Urheber (`getEntity()`, also auch der Schütze eines Pfeils oder der Wirker eines Zaubers) so einen Modifikator trägt. Gegner aus
Dungeons von vor der Beta 6 tragen dort nur die Hälfte – sie gelten als Stufe 1 und treffen wie bisher. `DungeonBane.rollExtra` hat
dafür `blessingOdds` bekommen (der alte Aufruf bleibt bei 4); die Extras alter Dungeons stehen gespeichert und ändern sich nicht.

**Spieltisch:** Die Karte der höchsten Stufe wäre übergelaufen (bis „Manuels Würfel“ unter dem Rand). Kürzer: „+4 Flüche/Segen“
und „Gegner: ×3 Leben, +50 % Schaden“ – das Leben als Vielfaches (im Deutschen mit Komma: ×1,5), so passt alles über das goldene Band.

**Tests:** `dungeon_master_stages` (Leben ×1,5/×2/×3, `harder` 0/0/0,25/0,5, Würfe 1/3/4, Segen jeder 4./5./6.), dazu in
`WishGameTests`: `wish_late_damage` (die Stufen der sechs Knoten; ein gieriger Held eine Stufe davor ohne, auf der Stufe mit vollem
Knoten; Stufe 240 höchstens +10, Stufe 800 mindestens das Dreifache), `wish_late_refund` (Meisterschaft auf Stufe 240: `settle` gibt
alles zurück, nur Offenes bleibt), `wish_manuel_hits` (ein Zombie jeder Stufe, Hieb und Pfeil gegen einen Spieler im Überlebensmodus:
das 1,25- und 1,5-Fache des gewöhnlichen Treffers) und `wish_manuel_curses` (600 Samen je Stufe: immer so viele Würfe wie verlangt,
Fluchanteil um 0,75, 0,8 und 0,83). Angepasst: `hero_talents` (die Meisterschaft erst ab 300).

**Vorführung** `spaet` (`LateShowcase`): der Krieger auf Stufe 240 (Siegel „ab 300“ und „ab 500“, der Hinweis der Meisterschaft),
auf 799 (dreimal „ab 800“) und 800, Manuels Spieltisch mit der höchsten Stufe gewählt (ein Manuel ohne Tor neben dem Helden – ohne Tor
bleibt er stehen).

**Prüfliste:** 248 Punkte – dazu „Großer Schaden erst spät“ (Start und Held) und „Manuels Stufen härter“ (Dungeons).

**Bildtafel:** `docs/bilder/kampf_1_0_beta6.jpg`.

**Prüfung:** alle 1212 Tests (`volcano_site` einmal nicht – bekannt wacklig, allein bestanden; der Krieger im Test: Stufe 240
+7,4, Stufe 800 +29,2), check20 13 wie bisher, Server bereit nach 5,7 s, Lautheit: nichts anzugleichen.

## Richtig stark ab 800 (1.0 Beta 7)

**Version:** `mod_version=1.0-beta7`. Beim Testen gewünscht: „Mache allgemein, dass man richtig stark ist, wenn man über Stufe 800
ist, beim Talentbaum.“ (Antwort auf die Frage, ob die Magie auch so gestaffelt werden soll.) Auf Nachfrage: „Alle Wege“ gestaffelt wie
der Kampf, und ab 800 ein „Legendenknoten“ in der Mitte – nicht die Großmeisterschaften voll und nicht die Kronen stärker.

**Staffelung** (`hero/HeroSkill`, nur Stufen): alle Meisterschaften (Stufe 1 der Knoten) 1 → 300, `HERO_HEART` 150, `HERO_HIDE` und
`HERO_SPIRIT` 200 → 500, alle Großmeisterschaften 350 → 800; die Nachfolger folgen (`tree_rules`), zusammen 45 Knoten: im
Waldläufer `FEATHERFALL`, `R_SPEED_1`, `STALKER`, `R_SNEAK` → 300 und `SHADOW_DANCE` → 800; im Wächter `STEADFAST`, `G_HP_1`,
`G_TOUGH_1`, `BULWARK`, `G_SHIELD` → 300 und `G_KNOCK_1`, `G_ARMOR_2`, `G_TOUGH_2` → 500; in der Mystik `WELLSPRING`, `Y_MANA_1` →
300, `MANA_SHIELD` → 500, `Y_MANA_2` → 800; `TREASURE_HUNTER`, `F_LUCK_1`, `B_DEEP`, `B_SPIDER`, `O_EDGE_1`, `A_SPEED_1`,
`TREASURE_ANGLER` → 300. Die Reihenfolge der Fähigkeiten bleibt (keine liegt hinter einer Meisterschaft).

**Die Legende** (`HeroSkill.LEGEND`, als letzter Knoten angehängt – die gespeicherten Ränge bleiben): `Branch.TRUNK_COMBAT`, Stufe 0
im Ast, kein Vorgänger, 200 Punkte, ab 800, Art 5 (`legend()`), Farbe `LEGEND_COLOR`. Sie gehört zu keinem Weg: `Hero.points(Branch)`,
`points(Arm)`, `withTrunk`, die Karten der Wege im Charakterfenster und das Pulsieren der Gabelungen lassen sie aus.
`HeroSkill.legendRoom(level)` = Stufe − 799, höchstens 200: `HeroLevel.blocked` sagt darüber „room“, `Hero.valid()` prüft es mit
(zu viel darin – etwa nach `/kaw hero level` nach unten – gibt `settle` beim Einloggen alles zurück). Wirkung: `HeroLevel.legend(hero)`
= 0,005 je Punkt; `apply` setzt `hero_legend_health` (`ADD_MULTIPLIED_TOTAL` auf das Leben), `HeroSkills.attack` hebt jeden Treffer,
dessen Urheber der Held ist (Hieb, Pfeil, Zauber), nach den Lagen und vor Kleinoden und Wuchtschlag. Das Charakterfenster rechnet den
Schaden mit und nennt die Legende im Hinweis der Werte.

**Im Baum** (`TalentTreeScreen`): Die Legende steht bei (0, 0) mit der Größe 1,75 (so groß wie das Abzeichen – zum Zeigen und
Anklicken); `drawNode` lässt sie aus, `drawCenter` zeichnet sie: Glanz und Strahlenkranz wachsen mit den Punkten, mit dem ersten ein
zweiter, gegenläufiger Kranz; ein pulsierender goldener Ring, solange sie einen Punkt nimmt; Blitz und Funken bei jedem Punkt, die
Feier einer Krone beim ersten (`legendAt`, Banner „Die Legende erwacht!“), ein Lichtring, wenn sie sich öffnet; darunter „ab 800“ oder
die Punkte. Ihr Hinweis beginnt wie der alte der Mitte (Heldenstufe, verteilte Punkte, wohin die Wege führen) und erklärt dann die
Legende („Auf Stufe 850 fasst die Legende 51 Punkte – mit jeder Stufe einer mehr“). Umschalt-Klick zählt bis zum Platz der Stufe.

**Fortschritte:** `hero/legend` „Die Legende erwacht“ und `hero/living_legend` „Lebende Legende“ (alle 200), beide Herausforderungen.

**Tests:** `tree_shape` kennt die Legende (in der Mitte, ohne Vorgänger, ab 800, 200 Punkte, nur eine), `tree_rules` spielt jetzt auf
Stufe 300 (die Meisterschaft der Lebenskraft); neu in `WishGameTests`: `wish_all_late` (elf Meisterschaften 300, Heldenkraft 500, elf
Großmeisterschaften 800; ein gieriger Held eine Stufe davor ohne, auf der Stufe mit vollem Knoten – Wächter, Mystik, Bergmann),
`wish_legend_room` (Platz auf den Stufen 1, 799, 800, 850, 999, 1000; „level“, „room“, „full“; 51 Punkte auf 850 gültig, 52 nicht; in
keinem Weg gezählt; zu viel darin: `settle` gibt alles zurück) und `wish_legend_power` (100 und 200 Punkte: Leben ×1,5 und ×2, Hieb
und Pfeil gegen ein Schwein ebenso).

**Vorführung** `legende` (`LegendShowcase`): die Mitte auf Stufe 799 (mit Hinweis), der erste Punkt auf 800 (die Feier), 850 mit 51
Punkten (mit Hinweis) und 1000 mit allen 200.

**Prüfliste:** 249 Punkte – dazu „Die Legende in der Mitte“ (Start und Held).

**Bildtafel:** `docs/bilder/legende_1_0_beta7.jpg`.

**Prüfung:** alle 1215 Tests auf Anhieb, check20 13 wie bisher, 321 eigene Fortschritte in der JAR, Server bereit nach 5,7 s,
Lautheit: nichts anzugleichen.

## Ein Angriff, viele Arten (1.0 Beta 8)

**Gewünscht:** „Ich möchte, dass die Mobs noch mehr unterschiedliche Angriffe haben – aber immer nur einen.“ Auf Nachfrage: jedes
Monster genau einen, etwa zwölf neue Arten, und das Temperament bringt keinen zweiten mehr mit.

**Genau einer** (`entity/combat`): `Style.roll` würfelt das Temperament und genau einen Angriff aus `Family.pool(ranged)` (leer bei
Nachtwidder, Seelenreiher und Aschengeist, die ihre eigenen Angriffe haben); Umkreisen (Lauernd), Deckung (Zäh) und Kampfschrei
(Anführer) kommen nicht mehr vom Temperament – sie sind gewöhnliche Angriffe in den Auswahlen (Umkreisen: Werwolf, Rissjäger,
Lindwurm; Deckung: Schlächter, Bandit; Kampfschrei wie bisher). `Family` hat kein `min`/`max` mehr; jede Auswahl hat vier bis acht
Angriffe (Borstling und Bandit mit Armbrust eigene: Salve, Zielschuss, Kampfschrei/Rückzugssprung, Speerwurf/Netzwurf).
**Alte Spielstände:** `Style.settled` macht beim Anhängen (`Combat.attach`) aus einem gespeicherten Stil mit mehreren oder fremden
Angriffen einen mit genau einem passenden (einer der bisherigen, sonst ausgewürfelt; Temperament und Tempo bleiben) und speichert ihn.
`Combat.setStyle` (Tests, Vorführungen) bleibt frei.

**Seit 2.0** hat die Familie `UNTOTE` (alle Zombies) nur noch fünf Angriffe, die sonst niemand kann: Umwerfen, Galle, Armwurf, Hände aus
dem Boden, die Horde rufen (`entity/combat/moves/ZombieMoves`). Körper, Bewegungen und Bauplan: `tools/werkstatt/ZOMBIES_2_0.md`.

**Zwölf neue Angriffe** (an `MoveKind` angehängt – die Nummer geht übers Netz –, 43 insgesamt):

| Angriff | Klasse | Haltung | Wesentliches |
|---|---|---|---|
| Fußfeger `TRIP` | `MeleeMoves.Trip` | ducken | Vorwarnung 9: flacher Staubbogen; trifft im Halbrund (±85°, 2,8 Blöcke) nur, wer am Boden ist (Sprung hilft); 0,7-facher Hieb, Langsamkeit IV 36 Ticks, nach unten |
| Rückhand `BACKHAND` | `MeleeMoves.Backhand` | werfen (Drehung), eigene Arme | Vorwarnung 12, die Faust auf der anderen Schulter; ±75°, 3 Blöcke, Hieb ×1,0, Rückstoß 1,8 mit Hub 0,38 |
| Kopfstoß `HEADBUTT` | `MeleeMoves.Headbutt` | beben | 1,2–5,5 Blöcke, Vorwarnung 13, 8 Ticks Satz (0,7); Hieb ×1,1, Übelkeit 80, Langsamkeit II 50, Sternchen über dem Kopf |
| Entwaffnen `DISARM` | `MeleeMoves.Disarm` | Arme hoch, eigene Arme | jeder Schild in der Hand 5 s unbrauchbar (`BlocksAttacks.disable`), Hieb ×0,8, Schwäche II 70 Ticks, Splitter der Waffe |
| Lebensraub `LEECH` | `MeleeMoves.Leech` | packen | heilt um den angerichteten Schaden (Leben + Absorption vorher/nachher), höchstens 25 % seines Lebens, nach 8 Ticks rotem Strom; lieber, je verwundeter |
| Rüstungsbrecher `SUNDER` | `MeleeMoves.Sunder` | Arme hoch | bricht einen erhobenen Schild, Hieb ×1,25, dann `ModEffects.DENTED_ARMOR` 140 Ticks (je Stufe −4 Rüstung, −1 Härte; Bild `mob_effect/dented_armor` aus `tools/combat_textures.py`) |
| Erdstoß `QUAKE` | `SpecialMoves.Quake` | Arme hoch | 6 Ticks vor dem Stampfen steht die Richtung fest: `FISSURE` (glühend, `param` = 6) bis Abstand + 2,5 (höchstens 11); dann alle 2 Ticks eine `SPIKE` (beim Splitterwächter `CRYSTAL`) im Abstand 1,4; trifft ±1 Block neben der Spur, Hub 0,62; über einem Abgrund endet der Riss |
| Frostatem `FROST_BREATH` | `SpecialMoves.FrostBreath` | aufbäumen, eigene Arme | Kegel 6,5 Blöcke, ±24° (plus halbe Breite), räumlich (auch von Fliegern), folgt dem Ziel um 10 % je Tick; alle 4 Ticks: Langsamkeit II, +45 Frost (bis 40 über der Grenze; Leder schützt), 2 Schaden |
| Netzwurf `NET` | `RangedMoves.Net` | werfen | `GladiatorNetEntity.loose()`: das Netz legt sich nur in Luft (kein Gras, keine Blumen), fängt keine Monster (`Enemy`), daneben keine Falle; gespeichert („Loose“) |
| Speerwurf `SPEAR` | `RangedMoves.Spear` | werfen | `ThrownWeaponEntity` (Wurfspeer der Ritter, Kraft 0,62 ≈ 5,6 Schaden), `Pickup.DISALLOWED`, 2 Blöcke je Tick, Vorhalt und Fallausgleich |
| Splitterfächer `SHARDS` | `RangedMoves.Shards` | werfen | fünf `MonsterShot` im Abstand von 12°, je 2,5 Schaden, gezielt mit der Fallstärke der Art (`MonsterShot.gravity`): Eis, Leere, Funken, Schleim, Tinte, Seelenfeuer, sonst Knochen |
| Blitzschlag `LIGHTNING` | `SpecialMoves.Lightning` | Arme hoch, eigene Arme | läuft nebenher; ein `CIRCLE` (Halbmesser 1,6) folgt dem Ziel 14 Ticks mit 0,15 Blöcken je Tick (gehen ist schneller), nach 26 Ticks `ARC` von bis zu 14 Blöcken über dem Kreis, 4,5 Zauberschaden und Langsamkeit I; zündet nichts an |

Der **Hinterhalt** kennt den Schattenpirscher (Schatten und Tinte statt Endfunken). Haltungen: `CombatPoses` (Rumpf über
`MoveKind.Pose`, Arme der Menschen- und Illagergestalten je Angriff).

**Auswahlen:** Untote +Fußfeger, Lebensraub, Entwaffnen; Gebeine +Speerwurf; Brandgebein +Entwaffnen, Rüstungsbrecher, Speerwurf;
Spinnen +Lebensraub; Hexe +Blitzschlag; Wegelagerer +Netzwurf, Speerwurf; Schlächter +Entwaffnen, Rüstungsbrecher, Rückhand, Deckung;
Beschwörer +Blitzschlag, Splitterfächer; Gaukler +Netzwurf, Blitzschlag; Verwüster +Erdstoß, Rückhand, Kopfstoß; Schleime
+Lebensraub, Splitterfächer; Leerwandler +Lebensraub, Splitterfächer; Borstling +Fußfeger, Entwaffnen (Armbrust +Speerwurf);
Borstenhüne +Erdstoß, Rückhand, Rüstungsbrecher; Keiler +Kopfstoß, Erdstoß; Glutgeist, Rauchqualle +Splitterfächer (Rauchqualle auch
Blitzschlag); Nachtmahr +Blitzschlag, Frostatem, Splitterfächer; Werwolf +Lebensraub, Rückhand, Umkreisen; Moorschlurfer +Erdstoß,
Rückhand, Umklammern; Rissjäger +Kopfstoß, Umkreisen, Giftbiss; Höhlentroll +Erdstoß, Rückhand; Lindwurm +Umkreisen; Dornenwicht
+Fußfeger, Entwaffnen; Schattenpirscher +Lebensraub, Hinterhalt; Kristallkrabbler +Splitterfächer, Frostatem; Splitterwächter
+Splitterfächer, Erdstoß; Zerrling +Splitterfächer, Lebensraub; Bandit +Fußfeger, Entwaffnen, Netzwurf, Deckung (Armbrust +Netzwurf).

**Tests** (`CombatGameTests`): `combat_styles` – 40 Wiedergänger, jeder genau einen aus der Auswahl, mindestens fünf verschiedene;
jede Auswahl vier bis acht ohne Doppelte (die drei mit eigenen Angriffen leer), jeder neue Angriff kommt vor; `settled` (alter Stil
behält einen passenden, fremder bekommt einen aus der Auswahl, heutiger bleibt gleich); ein Wiedergänger aus altem Spielstand kommt
mit genau einem seiner drei. Neu, je einer: `combat_trip`, `combat_backhand`, `combat_headbutt`, `combat_disarm`, `combat_leech`
(heilt, höchstens ein Viertel), `combat_sunder` (Zustand, Rüstung −4), `combat_quake`, `combat_frost_breath`, `combat_net` (Netz um
den Ritter, löst sich), `combat_spear` (trifft, nicht aufzuheben), `combat_shards` (fünf Funken des Glutgeists) und
`combat_lightning` (trifft; wer nach dem Folgen hinaustritt, bleibt heil).

**Vorführung** `kampf8` (`CombatShowcase.beta8`, Bilder `kampf8_<name>`): die Ritter stehen ohne eigenen Willen, aber nicht starr –
sie fliegen, straucheln und hängen im Netz.

**Prüfliste:** 250 Punkte – „Kampfstile der Monster“ angepasst, dazu „Zwölf neue Monsterangriffe“ (Wesen).

**Bildtafel:** `docs/bilder/kampf_1_0_beta8.jpg`.

**Prüfung:** alle 1227 Tests auf Anhieb (die 28 der Kampfstile auch einzeln), check20 13 wie bisher, 48.744 Einträge und 321 eigene
Fortschritte in der JAR, Server bereit nach 4,2 s, Lautheit: nichts anzugleichen.

## Die große Küche (1.0 Beta 9)

**Gewünscht:** „Ich möchte, dass das Essen noch mehr wird – vor allem soll man auch kochen können und die neuen Fische mit
einbeziehen. Für das Kochen soll man Minispiele absolvieren, um das Essen noch besser zu machen.“ Auf Nachfrage: Herd, Backofen und
Brett; Rühren, Hitze halten, Wenden, Schneiden und Würzen; Fische nach Gruppen; etwa sechzig Gerichte. Dazu der Kobold (unten).

**Gerüst** (`kitchen/`): `Station` (STOVE, OVEN, BOARD), `CookGame` (STIR 8 s, HEAT 10 s, FLIP 7,5 s, CHOP 7 s; je eine
Mindestdauer 7 / 9 / 4 / 4,5 s), `DishQuality` (SIMPLE, GOOD ab 45, DELICIOUS ab 70, MASTERFUL ab 90; Nährwert +0–3, Sättigung
×1–1,5 (höchstens 1,6), Dauer ×1–2, die erste Wirkung meisterhaft +1 Stufe, aber nur von I auf II; `score` = gerundeter Durchschnitt +
`fishBonus` 0/4/8/12/20 je Seltenheit), `FishGroup` (zehn Wasser nach dem Kapitel des Fischbuchs – das Urmeer am Biom
`kingdomsatwar:urmeer…`, die Legenden nach ihrem Wasser –, dazu SHELLFISH über die Endung des Namens, ANY, LEGENDARY; der Kugelfisch
nie; `samples` für das Kochbuch), `Dish` (Welt, Kochstelle, Spiele, `Need`s mit Fischgruppe, Portionen, Gefäß – Schüsseln stapeln
zu 16 –, Nährwert, Wirkungen; `make` setzt Güte, `FOOD` und `CONSUMABLE` nur über einfach) und `Dishes` (61 Gerichte, `DishItem`
mit farbigem Namen, Schimmer ab meisterhaft und Tooltip mit Güte, Wirkungen, Nährwert und Sättigung – höchstens 20 – und einer Zeile
Erzählung). Bauteil `Kitchen.DISH_QUALITY` (0–3).

**Kochstellen** `KitchenStationBlock` (waagerecht gedreht, `LIT`, Licht 13): Herd (`kitchen_stove`, Ziegel, Herdplatte, Topf mit
Eintopf, Pfanne mit Spiegelei; brennend glühen die Schlitze der Feuertür), Backofen (`bake_oven`, Steinsockel, Lehmkuppel in vier
Stufen aus Lehmputz, gemauerte Stirn mit Feuermaul, Glut dahinter – brennend leuchtet sie –, Kamin aus Ziegeln), Schneidebrett
(`cutting_board`, braucht einen festen Block darunter, `PushReaction.POPPED`). `kindle` zündet für 600 Ticks (`tick` löscht, wenn
niemand mehr kocht); `animateTick`: Flammen und Dampf am Herd, Flammen im Maul und Rauch aus dem Kamin am Ofen. Texturen
`tools/kitchen_textures.py`, Modelle `KitchenModels`.

**Ablauf** (`Cooking`, Server): `open` schickt `KitchenOpenPayload`; das Kochbuch fragt mit `CookRequestPayload` (Gericht,
gewählte Fische); `request` prüft Kochstelle, Abstand (6) und Zutaten (`plan`: Plätze 0–35 und Nebenhand, beim Fisch der gewählte,
sonst der gewöhnlichste), merkt sich den Gang (Nummer, Samen, Beginn), zündet und schickt `CookStartPayload`. `result`
(`CookResultPayload`, leer: abgebrochen) prüft wieder Stelle, Abstand, Zahl der Spiele und die **Mindestdauer** (sonst „zu schnell“),
plant neu, nimmt die Zutaten (Reste: `getCraftingRemainder` oder `USE_REMAINDER` – Eimer, Flaschen), gibt das Gericht, feiert (Klang,
Rauch, ab köstlich Funken) und vergibt die Fortschritte; zurück geht `CookDonePayload` (Güte, Zahl, Punkte; −1: misslungen).
Kochkunst: `HeroSkill.COOKING_LEEWAY` 3 % je Stufe Spielraum in allen Spielen.

**Fenster** (`client/kitchen`): `KitchenScreen` – Kochbuch (Liste nach Welten mit Wappen, „…“ bei langen Namen, Kochbares grün;
Rezept mit Spielen, Zutaten ✓/✗, Fischwahl mit Pfeilen, Wirkungen, Portionen, „Kochen!“), Spielkarte (1,7 s), die Spiele nacheinander
(Punkte dazwischen), Ergebnis auf einem nachtblauen Band mit Sternen; beim Kochen und für das Ergebnis ein Fenster mit einem einzigen
Feld (`PANEL_PLAY_V`). Spiele: `StirGame` (Löffel folgt der Maus, Leuchtpunkt auf wechselnden Bahnen), `HeatGame` (Thermometer,
Blasebalg, Windstöße, grünes Feld), `FlipGame` (Bräune-Leiste mit goldenem Feld, drei Runden; in der Pfanne Fladen, Filet oder
Schnitzel – roh, golden, verbrannt überblendet –, im Flug davor; Sterne unter der Leiste), `ChopGame` (Messer pendelt, fünf Marken,
dann Salzstreuer und Leiste; Rückmeldung unter dem Schnittgut; sechs Sterne). Der Hinweis unten rechts je Abschnitt
(`CookingGame.hintKey`). Bilder `tools/kitchen_gui.py` (`gui/kitchen/book|stove|oven|board.png`).

**Netz:** fünf Pakete (`KitchenOpen`, `CookRequest`, `CookStart`, `CookResult`, `CookDone`). **Daten:** Rezepte der drei Kochstellen,
Beute (sich selbst), Werkzeug-Tags, 61 Bilder (`tools/items_kitchen.py`) als Reliefs in der Hand, Kreativ-Tab „Küche“, Texte
(`KitchenLang`), vier Fortschritte (`kingdoms/first_dish`, `masterful_dish`, `world_kitchen` mit sieben Welten, `royal_feast`).

**Der Kobold** (gewünscht: „Er soll Fackeln aus dem Inventar klauen, wegrennen und sich nach 20 Sekunden einbuddeln – dann sind er
und die Fackeln endgültig weg – und aus dem Nichts auftauchen, wenn die Spieler in Höhlen sind, auch im eigenen Strip-Mine-Gang“;
später: „keine Benachrichtigung, sondern ein halbes Herz Schaden, und er lacht dreckig; zudem soll er sich anschleichen“):
`Kobold.getaway` zählt nach dem ersten Diebstahl 400 Ticks; dann `startBury` (36 Ticks, `EVENT_BURY`, dreckiges Lachen
`entity.kobold.cackle`) und `vanish` (der Sack ist fort, keine Meldung). Bis dahin meidet er jeden (`shuns`). `KoboldBurrows`: alle
20 Ticks je Spieler – unter Tage (Oberwelt, Augen höchstens auf 56, kein Himmelslicht, nicht friedlich, Spielregeln `spawn_mobs` und
`spawn_monsters`) nach 1200 Ticks, dann alle 600 Ticks zu 1:8, danach 3600 Ticks Ruhe und kein zweiter in 40 Blöcken – ein Platz im
Ring von 6 bis 13 Blöcken auf natürlichem Boden, den der Spieler nicht sieht (zuerst hinter ihm), mit Weg zu ihm; `emerge` (30 Ticks,
`EVENT_EMERGE`). Im Bild sinkt er dabei ein (`KoboldRenderer`, `sink`). **Anschleichen:** `PickpocketGoal` mit `SNEAK_SPEED` 0,65 zur
Stelle 1,1 Blöcke hinter dem Rücken (geht das nicht, geradewegs), geduckt (`DATA_PROWLING`), ohne Laut und `MovementEmission.NONE`
(keine Schritte, keine Erschütterung). **Zwicken:** `rob` ohne Meldung, dafür `kingdomsatwar:kobold_pinch` (`PINCH` = 1, nie
skaliert, durch Rüstung und Schild, kein Rückstoß; „… wurde von einem Kobold zu Tode gezwickt“) und 5 Ticks später das Lachen.
Die Ereignisse `EVENT_EMERGE`/`EVENT_BURY` sind 116/117: 63 fängt der Client vorher ab (der Schnüffler) – das brach die Verbindung
ab; `entity_events_safe` prüft seither alle Wesen auf 21, 35 und 63.

**Tests:** `KitchenGameTests` – `kitchen_dishes` (61, 30/17/14, passende Spiele, Nährwert, Mindestdauer, jede Welt, jede Fischgruppe
gebraucht und mit Fischen), `kitchen_fish_groups` (alle Arten außer dem Kugelfisch mit Wasser, Meeresfrüchte, Urmeer, Legenden,
Kabeljau), `kitchen_quality` (Schwellen, Zuschlag, einfach ohne Angabe, meisterhaft: Nährwert +3, doppelte Dauer, II bleibt II),
`kitchen_cook` (Goldfisch statt Forelle → meisterhaft, Verbrauch, Fortschritte, nicht zweimal, nicht am Brett, nicht von weitem),
`kitchen_rushed` (zu schnell, abgebrochen, falsche Zahl – nichts verloren; dann köstlich), `kitchen_remainder` (Pfannkuchen: Eimer
zurück), `kitchen_stations` (Brett braucht Halt, Herd brennt und erlischt). `KoboldGameTests`: `kobold_getaway`, `kobold_caught`,
`kobold_emerge` (auch: ohne Monster kein Kobold), `kobold_pickpocket` (schleicht, zwickt genau 1 durch Diamant), `entity_events_safe`.

**Vorführungen** `kueche` (`KitchenShowcase`, Bilder `kueche_<n>`: Küche, Kochstellen, Kochbuch, die vier Spiele, Ergebnisse,
Tooltips, in der Hand in beiden Sichten, alle Gerichte) und `kobold9` (`KoboldShowcase.burrows`: Auftauchen, Anschleichen mit freier
Kamera, Zwicken, Eingraben).

**Prüfliste:** 265 Punkte in 15 Bereichen – neu „Küche“ (13), dazu zwei zum Kobold (Wesen).

**Bildtafel:** `docs/bilder/kueche_1_0_beta9.jpg`.

**Prüfung:** alle 1238 Tests auf Anhieb, check20 13 wie bisher, 49.083 Einträge und 325 eigene Fortschritte in der JAR, Server
bereit nach 6,0 s, Lautheit: nichts anzugleichen.

## Noch mehr Essen (1.0 Beta 10)

**Gewünscht:** „Füge noch mehr Essen hinzu.“ Auf Nachfrage: mehr Gerichte für die Küche, neue Zutaten und Pflanzen, Süßes und
Getränke; etwa sechzig; alle Welten gleichmäßig; kein neues Minispiel.

**Pflanzen** (`Cuisine`, Abschnitt „Noch mehr Essen“): dreizehn `BerryBushBlock`s über `bush` (Boden als Prädikat: `overworldSoil`
– `SUBSTRATE_OVERWORLD` und Ackerland –, Netherrack/`NYLIUM`, Seelenerde/-sand/Basalt/Schwarzstein/Netherrack, Leerenmoos/Sternenstaub/
Endstein, Endstein, `shadowSoil`, `faeSoil`, Sand/Kies, `chaosSoil`; Licht halbreif/reif: Feuerfeige 2/5, Sternanis 2/4,
Perlzwiebel 0/3, Mondkürbis 2/6, Schattenpflaume 0/2, Feenmandel 0/2, Zuckerpilz 1/4, Wirrwurz 0/2, Glimmbirne 3/7) und der
Meersalat als `SeaGrapeBlock` (`sea_lettuce_plant`, ohne Leuchten). Die Frucht ist zugleich das Saatgut (`plantable`), alle außer
dem Sternanis (Gewürz) sind ein kleiner Happen. Listen `bushes()` (jetzt 17 – Modelle und Beute laufen darüber), `plantables()`,
`foods()` und neu `newPlants()`; Tags `c:foods/berry|fruit|vegetable`. **Wild** (`WildCrops.PATCHES`, je ein Grüppchen halb- oder
ganz reif): Erdbeeren (Wald, Blumen-, Birkenwald, Alm, Ebene), Minze (Alm, Sumpf, Sonnenblumenebene, Blumenwald, Fluss), Feuerfeigen
(Karmesinwald, Nether-Ödland, Wirrwald), Aschenlauch (Seelensandtal, Basaltdeltas), Sternanis (Sternenstaubfelder, Kristallwald,
Sternennichts), Perlzwiebeln (Perlenhain, End-Hoch- und Mittelland), Mondkürbis (Glimmerweiten, Schattenwald), Schattenpflaumen
(Schattenwald, Seelensumpf), Feenmandeln (Glimmerwald, Blütenwiesen), Zuckerpilze (Dornenwildnis, Glimmerwald, Pilzhain), Meersalat
(Meeresgrund: Korallenbänke, Tangwald, Korallengarten, Sturminseln), Meerspargel (Strände der Sturminseln), Wirrwurz (Bruchlande,
Schattenschlund, Naht), Glimmbirnen (Glutsturz, Sternentrümmer, Bruchlande). Bilder `tools/items_garden.py`: vierzehn Früchte im
Vanilla-Stil, dazu je vier Stufen – Sträucher über `shrub` (eigene Höhe und Breite je Stufe), eigene Zeichner für Minze, Aschenlauch,
Perlzwiebeln, Mondkürbisranke, Zuckerpilze, Meersalat, Meerspargel und Wirrwurz.

**Gerichte** (`Dishes`, Abschnitt „Noch mehr Essen“): fünfzig – je Welt sieben, in der Oberwelt acht –, damit 111 (57 am Herd, 33 im
Ofen, 21 am Brett). Neu **`Dish.Vessel.BOTTLE`** (`Builder.bottles(n)`: je Portion eine Glasflasche als Zutat; `food` mit
`alwaysEdible`, `consumable` über `Consumables.defaultDrink()`, `usingConvertsTo(GLASS_BOTTLE)`, Stapel 16) für die neun Getränke;
`Builder.need(List, n)` für „zwei Eier“. Bilder `tools/items_kitchen2.py` mit den Vorlagen der Küche und neuen (bauchige und hohe
Flasche, Spieß, Würfel, Bonbons, Kuchenstück, Gugelhupf); Reliefs; Texte `KitchenLang.moreDishes`, die Pflanzen in `CuisineLang.plant`.

**Tests:** `kitchen_dishes` (111, 57/33/21, Nährwert jetzt ab 2), neu `kitchen_drinks` (neun Getränke, jede Welt eins, je Portion
eine Flasche, trinken wie ein Trank, auch satt, Flasche bleibt – auch meisterhaft; Minztee am Herd: zwei Minze, Zucker, zwei von drei
Flaschen) und `kitchen_new_plants` (vierzehn, jede in mindestens zwei Gerichten, essbar außer Sternanis, jede wild, jede Welt
mindestens zehn Gerichte). `cuisine_bushes` prüft alle 17 Sträucher nacheinander auf einem Fleck (Boden ja, Stein nein, pflanzen,
Knochenmehl, pflücken, nachtragen; Leuchten), `cuisine_water_crops` den Meersalat.

**Vorführung** `essen10` (`MoreFoodShowcase`): Garten mit zwei Beeten auf den richtigen Böden (der Meersalat im Teich), vier
Pflanzen in vier Stufen, bei Nacht, die Tafel mit 14 Früchten und 50 Gerichten (`DishSheet` nimmt jetzt jede Liste), Kochbuch und
Hitze halten mit Minztee, Glimmbirnensaft am Brett, das Inventar mit Tooltip, Getränk, Spieß, Frucht, Torte und Milch in der Hand,
beim Trinken, von hinten und von vorn.

**Prüfliste:** 269 Punkte in 15 Bereichen – vier neue in „Küche“.

**Bildtafel:** `docs/bilder/essen_1_0_beta10.jpg`.

**Prüfung:** alle 1240 Tests auf Anhieb, check20 13 wie bisher, 49.523 Einträge und 325 eigene Fortschritte in der JAR, Server
bereit nach 6,35 s, Lautheit: nichts anzugleichen.

## Wünsche aus dem Test (1.0 Beta 11)

**Gewünscht:** alle Bauwerke noch einmal durchgehen; ein Todeszähler; im Mehrspieler schlafen, wenn die Hälfte schläft; Klänge in
Höhlen und Häusern nicht von oben; Ring, Amulett und Armbrust aus Meteoreisen; mehr Zubehör (rund sechzig, reine Werte, aus jeder
Welt, selbst gemacht, gefunden, von Bossen, beim Händler); Start bei Stufe 0; in der Küche anklicken und kochen können, Rezepte kaufen
oder finden (einzeln, ein paar einfache von Anfang an, für alle zusammen); ein Piratensäbel zum Selbermachen.

**Bauwerke:** Prüflauf `worldsiteaudit` über alle 132 (`SiteAudit`: näher heran – Höhe `top + size·0,32 + 4`, Abstand
`size·0,42 + 4` –, der Blick von innen dorthin, wo `widest` die längste freie Linie findet; `-Dkingdomsatwar.auditviews=N` fotografiert
jetzt auch die ersten N Baufehler aus der Nähe). `WalkAudit` kennt die Geheimgänge: Schalter im Kasten (± Rand) suchen über
`SecretMechanisms.find` ihre Mechanismen; ein Mechanismus mit `OPEN` gilt als offen, eine Luftzelle vor einem `StepStoneBlock`, der in
sie zeigt, als Stufe (`Secrets.SECRET_STEP`, Richtung `StepStoneBlock.climb`, jetzt öffentlich). Behoben: der Alchemistenturm (die
geheime Treppe beginnt unter der ersten Platte – vorher stieß der Kopf unter der Turmmauer an; Test `secret_alchemist` prüft jetzt auch
die Begehbarkeit), das Piratenschiff (`hatch`: die Treppe von z = 2 bis 6, die oberste Stufe in der Ebene des Decks, unten frei vor
dem Fockmast bei z = 8; `boarding`: Fallreep bei z = −1 an Steuerbord, Leiter von y = −3 bis zum Deck, Lücke in der Reling; `GUNS`
−3, 1, 6 statt −5 – das Rohr stand vor dem Fuß der Treppe aufs Achterdeck), der Tiefe Kerker (Stufen vor der Turmtür bis auf das
Gelände), die Aschenesse (Thronwache bei (0, 38, 8) statt im Geländer), die Jagdhütte (kein Pfad unter Laub, das beim Bau schon da
ist – Bäume der Gegend wachsen erst nach den Bauwerken) und die Wachtürme der Reiche (`RealmTowers.nearSite`: kein Turm, wo höchstens
zwei Chunks entfernt ein anderes Bauwerk der Mod beginnt, bei Magiertürmen vier – sie suchen sich ihren Platz bis zu zwei Chunks
neben ihrem Chunk; einer stand am Wasser-Magierturm, dessen Gemäuer seine Tür zustellte).
Gewollt: verschüttete und schwebende Bauwerke, Rätseltüren, brüchige Wände.

**Dächer** (beim Testen gemeldet: Schlitze unter Traufe und Giebel in der Burg von Silberau): `VillageBuilder.gableAlongZ/X` und
`hipRoof` verlangen Mauern bis auf Traufhöhe `y`; die Burgen (`RealmCastle`: Kaserne `y < eaves` mit Dach auf `eaves`, Kapelle mit
`eaves + 1`, Ecktürmchen `ROOF + 4` über Mauern bis `ROOF + 3`, Wachturm und Flankentürme `top + 1`, Schmiede `5` über `4`;
`DesignedCastle.hall` mit `top + 1`) setzten es einen Block zu hoch. Jetzt dichtet der Builder selbst ab (`seal`: Luft über einem
vollen Mauerblock wird zu diesem Block; `sealEaves` für Satteldächer, `sealHip` für Walmdächer mit Überstand – ob der äußerste Ring
übersteht, entscheidet die Mehrheit der Stellen im Chunk, sonst ein Blick einen Block weit hinüber; als Mauer unter dem Überstand
zählt nur ein voller Block, Gleichstand dichtet ab – sonst blieb der Glockenturm der Kapelle, dessen Überstand auf der Firstplatte
liegt, je nach Lage zu den Chunkgrenzen offen). Für die Siedlung dasselbe in `PlanBuilder.hipRoof` (`sealHip`/`sealEave` auf dem
Bauplan: Zeche und Kartenhaus). `BuildAudit.roofGap` meldet „Lücke zwischen Mauer und Dach (n Blöcke, Traufe …)“: Luft auf einer
Mauerkrone, darüber Dach, daneben die unterste Dachstufe (schräg darunter keine weitere), die zu ihr ansteigt und unter der nichts
ist – Heu unter der Dachschräge, ein Balken unter dem Zeltdach oder eine Treppe im Haus zählen nicht. Test `castle_roofs`: Silberau
ohne Abdichten (`VillageBuilder.sealRoofs = false`) muss Lücken zeigen, dann die Burgen der vier großen (zweimal) und sechs kleinerer
Reiche (je Größe zwei, alle Klimas, gedreht), jede fest anders zu den Chunkgrenzen gelegt (`ALIGN_X/Z`), ohne eine; die
Bauprüfungen der Siedlung (`audit_town_*`) finden ebenfalls keine. `DesignedCastle.shelter`: das Pultdach reicht bis an die Mauer.

**Todeszähler** (`rules/DeathCounter`): zählt mit `Stats.DEATHS` (gehört zur Welt, kennt alte Tode); die Spielerliste zeigt
`HeroFame.prefixed(...)` plus `DeathCounter.badge` („☠ N“, `0xC8A8A0`), bei jedem Tod `message.kingdomsatwar.death_counter` an alle.
**Schlafen** (`rules/SleepRule`): beim Serverstart einmal je Welt `players_sleeping_percentage` = 50 (Merker `SLEEP_RULE_SET` an der
Oberwelt) – wer umstellt, behält seine Wahl. Tests `death_counter`, `sleep_rule`.

**Klänge unter Dach** (`client/ambience/BiomeAmbience`): alle vier Ticks `roofedAt` – über dem Kopf bis zur Höhenkarte
`MOTION_BLOCKING` ein Block mit Kollision, der kein Laub ist; dazu `openness` aus 16 Säulen ringsum (Abstand 2 und 5). Unter Dach
klingen Draußen-Klänge gedämpft (0,55) und auf Augenhöhe (−0,5 … +1,5), alles andere höchstens 1,5 über den Augen; Himmelsklänge
(`aloft`) entfallen; mit Himmelslicht unter 4 ist draußen fast still. Vorführung `klang11` (Wiese, Baum, Haus, Höhle; Protokoll mit
`-Dkingdomsatwar.ambienceDebug=true`).

**Maustasten:** Seit Minecraft 26 zählt `MouseButtonEvent.button()` ab 1 (`InputConstants.MOUSE_BUTTON_LEFT`). `KitchenScreen`,
`GlassBenchScreen`, `MapTableScreen` und `AccessoryScreen` verglichen mit 0 – jetzt mit der Konstanten. Geprüft mit echten Klicks
(XTest) in der Vorführung `kuecheklick` (`-Dkingdomsatwar.kitchenDebug=true` schreibt jeden Klick ins Protokoll).

**Rezeptkarten** (`kitchen/KitchenRecipes`, `kitchen/RecipeCardItem`): Grundgerichte `STARTERS` (sieben, je Kochstelle zwei oder drei);
gelernte als `List<String>` im Anhang `KITCHEN_RECIPES` der Oberwelt (für alle). `Cooking.open` schickt die bekannten mit
(`KitchenOpenPayload(pos, station, known, all)`, `all` im Kreativmodus), `Cooking.request` lehnt Unbekanntes ab
(`kitchen.kingdomsatwar.unknown`); das Kochbuch zeigt sie grau mit Schloss und `recipe_missing`. Die Karte trägt das Gericht in
`ModDataComponents.DISH`, Seltenheit nach Welt; Rechtsklick lernt (Meldung an alle, Klang, Funken) oder meldet „schon bekannt“.
Verkauf über `Trading.recipeOffers(server, home, away, homePrice, awayPrice)` (Sonderangebot `recipe:<id>`): Wirt (Oberwelt 30, je
andere Welt eins zu 70), die Korallengärtnerin des Meervolks (Urmeer 40), Goblin-Händler (Nether und Abgrund je eins zu 90), Umbrer-Bauern (zwei der
Schattenwelt für 6 Mondsilberklümpchen). Truhen: GLM `recipe_cards` (`RecipeCardLootModifier`, 12 %, legendär 0,4 %; nicht in Dungeons;
`KitchenRecipes.pick` nimmt am liebsten Unbekanntes). Test `kitchen_recipes`; die Köche der Küchentests sind `chef` (können alles).

**Meteoreisen** (`item/sky`): `MeteorBladeItem.blast(level, player, spare, center, damage, radius, push)` ist jetzt die gemeinsame
Druckwelle. `MeteorGear`: `LivingFallEvent` ab 4 Blöcken → `impact` (4 Schaden, 2,5 Blöcke), der Ring trägt `FALL_DAMAGE −25 %`;
`LivingDamageEvent.Post` unter 8 Leben → `starShield` (Absorption II 10 s, dann 3600 Ticks Ruhe je Spieler); `ProjectileImpactEvent`
für Bolzen mit der Marke `kingdomsatwar.meteor_bolt` (2 Schaden, 2 Blöcke, ohne Blöcke). `MeteorCrossbowItem extends CrossbowItem`:
`onUseTick` lässt die Ladezeit 1,2-mal so lang laufen, `performShooting` ×1,2, `createProjectile` zündet (5 s) und markiert; 930
Haltbarkeit, Tags wie eine Armbrust. Modell `ModModelProvider.crossbow` (Ladung, drei Spannstufen im Takt der langsameren Armbrust,
Bolzen, Rakete; im Inventar flach, sonst Relief mit der Haltung der Armbrust); `MeteorCrossbowClient` gibt die Haltung
`CROSSBOW_HOLD`, solange sie geladen ist. Rezepte: Ring und Amulett wie alle Ringe und Amulette, die Armbrust aus Lohenruten,
Meteoreisen, Faden und Haken. Tests `meteor_gear`, `meteor_crossbow`, `beta11_recipes`.

**Zubehör** (`accessory`): `AccessoryOrigin` (CRAFTED, RELIC, DUNGEON, FOUND, BOSS, MERCHANT) und `SiteKind.World` am `Accessory`
(neuer Konstruktor); 62 neue Teile (Meteorring und -amulett, je Welt vier von der Werkbank, zwei Funde, eins vom Boss, vier beim
Händler der Oberwelt), sechs neue Werte in `AccessoryStat` (SWEEPING, MINING_EFFICIENCY, SNEAKING_SPEED, SURE_FOOTED, GRAVITY – weniger
ist besser –, BLAST_STEADY). Herkunft im Tooltip. Funde: GLM `realm_jewels` (`RealmJewelLootModifier`, 3 % je Truhe, nicht in Dungeons,
`worldOf(dimension)`), Bossbeute: `ModEntityLootProvider.jewel` (20 %) für Raubritter, Malleus, Phasmor, Noctua, Seelenhirte,
Sternenweberin, Stundenwächter, Meerhexe; Händler: `Trading.baseOffers(MERCHANT)` 140–180 Bronze. Texte `JewelryLang`, Bilder
`tools/jewelry_textures.py` (69: die Teile, sechs Armbrust-Stufen, die Rezeptkarte), Reliefs über `tools/relief_models.py`. Tests
`jewelry_set`, `jewelry_stats`, `jewelry_sources`.

**Heldenstufe ab 0** (`hero/HeroLevel`, Kurvenfassung 7): `total(n)` = alte Kurve `TOTALS_V6[n + 1]` (Stufe 1 = 170, Stufe 1000
um eine Stufe fortgesetzt), `levelFor` ab 0, `pointsFor(n) = n`. Alte Helden (`curve < 7`): `zeroBased` – dieselbe Zahl und derselbe
Anteil des Wegs, dadurch ein Punkt mehr; Meldung `hero.kingdomsatwar.zero_based` beim Einloggen. `HeroFame` mit −1 als „unbekannt“,
damit „[0]“ erscheint; `HeroGoals.previous` beginnt bei 0. Test `hero_level_zero`, `HeroGameTests` und `HeroCraftGameTests` angepasst.

**Entermesser** (`Adventures.CUTLASS`): Rezept `cutlass` „  I“ / „GI “ / „S  “ (zwei Eisenbarren, ein Goldbarren, ein Stock).

**Vorführung** `beta11` (`Beta11Showcase`): Bogen mit allen neuen Teilen, Armbrust und Rezeptkarte, sechs Tooltips, das
Zubehörfenster, die Meteorarmbrust gespannt (eigene Sicht, vorn, hinten, beim Spannen), der Einschlag, das Entermesser (Rezept, eigene
Sicht, vorn), das Sternenschild, die Küche mit Schlössern, die Spielerliste.

**Prüfung:** alle 1250 Tests (zwei, die je nach Lage des Testlaufs in der Welt manchmal scheitern – `throwing_bola` und
`dungeon_lock_in` –, einzeln nachgeholt; vorher behoben: die Bauprüfung der Siedlung meldete Heu, Balken und Treppen unter Dächern,
Zeche und Kartenhaus hatten den Schlitz wirklich, der Glockenturm der Kapelle blieb je nach Chunkgrenze offen), check20 13 wie
bisher, 49.891 Einträge und 325 eigene Fortschritte in der JAR, Server bereit nach 7,8 s, Lautheit: nichts anzugleichen. Erneut
durchgesehen mit Nahaufnahmen: Alchemistenturm, Aschenesse, Tiefer Kerker, Piratenschiff und Wasser-Magierturm ohne Befund, die
Jagdhütte nur mit Laub eines später gewachsenen Baums über dem Pfad.

## Richtig in der Hand, schöne Burgen (1.0 Beta 12)

**Gemeldet:** Viele Gegenstände werden falsch gehalten (auf Nachfrage: alle Arten, alle Fehler – Größe, Drehung, Sitz in der Faust,
nur in einer Sicht falsch), einige Speere mit F5; viele Gebäude, vor allem die Burgen, sind hässlich (die vier Stammburgen, die Burgen
der kleinen Reiche, Raubritterburg, Dornenschloss und Co., auch andere Gebäude; mehr Form, schönere Dächer, stimmigere Blöcke, mehr
Leben). Stäbe aufrecht, die Hellebarde wie ein Speer; von den übrigen Gebäuden zuerst die Bauwerke in der Welt.

**Haltung.** Vorführungen `griff` (jeder Gegenstand in eigener Sicht und an Puppen) und `griff_f5` (lange Waffen mit F5 von hinten,
vorn, von der Seite, beim Ausholen und im Stoß; `-Dkingdomsatwar.hold=…`; der Körper wird nach dem Versetzen ausgerichtet). In 26.3
fragt `AvatarRenderer.getArmPose` zuerst `IClientItemExtensions.getArmPose`, dann die Benutzung, dann
`HumanoidMobRenderer.usesSpearPose` (Tag `minecraft:spears` oder ein STAB-Schwung) – Wurfspeer und Frostspeer lagen im Modell wie ein
Speer, bekamen aber die Armhaltung ITEM. Jetzt nennt `HeldLikeSpear` Wurfspeer, Frostspeer und Stahl-Hellebarde, `SpearHoldClient`
gibt ihnen `ArmPose.SPEAR` (außer beim Benutzen), `DataComponents.ATTACK_ANIMATION` sticht (`SwingAnimationType.STAB`, 14 bzw. 18
Ticks). Stäbe: `MonsterGearModels.Held` (Drehung, Verschiebung, Größe für die rechte Hand, die linke gespiegelt geschrieben – 26.3
liest nur „rotation“, NeoForges `rightRotation` schreibt „left_rotation“, das unbeachtet bliebe); die Werte rechnet
`tools/held_poses.py` aus der Kette des Spiels aus (Faust bei (−1, 9, 0)/16 im Arm, Spieler 0,9375-fach). Der Aetherit-Stab hat je
Rang ein Modell `_casting` (`ModModelProvider.staffModel`, `conditional(isUsingItem)`), die Hellebarde liegt mit (5, 270, 50) wie
`spear_in_hand`, das Blatt aber rechts oben. Test `held_like_model`: ein Speer-Modell genau dann, wenn die Speer-Haltung (über 400
Modelle geprüft, mindestens sechs Speere).

**Stammburgen** (`RealmCastle`, Höhe 46): Ecktürme mit Böschung, Gesimsen, Kragsteinkranz und Galerie mit zwölf Schießfenstern, darauf
ein steiles Kegeldach (Ring um Ring eine Schicht volle Blöcke und eine Schicht Treppen, an den Außenecken Ecktreppen); Bergfried mit
steilem Walmdach, Dachfenstern und runden Scharwachtürmchen, zwei weitere am Torhaus; Flankentürme mit steilem Zeltdach und
Blitzableiter; Strebepfeiler an der Ringmauer; `stone()` verwittert in Zellen von 3 × 3 × 3. `CastleStyle` mit Steinen der Mod
(Eisenmark Quaderstein auf Feldstein unter Schieferschindeln, Dornfels behauener Sandstein unter roten Ziegeln, Silberau
Kalksteinziegel unter Kupfer). Vorführung `castles` mit `-Dkingdomsatwar.realms=…`.

**Burgen der kleinen Reiche** (`CastleKit`, `DesignedCastle`, `CastleDesign`): Kegel- und Zeltdach liegen jetzt als `cone` und
`spire` im `VillageBuilder` (auch für Stammburgen und Bauwerke); der letzte Ring ist voll, Ringe unter einem Block Halbmesser entfallen
– keine schiefe Treppe mehr auf der Spitze. Runde Ecktürme mit Kegeldach auf einer Brüstung mit Scharten, Helm- und Zeltdächer,
Türmchen und Torbauten steil; Scharwachtürmchen an den vorderen Ecken des Bergfrieds (rund ab halber Breite 6, sonst
`smallBartizan` 3 × 3 mit Spitzhelm), in jedem eine Laterne; Sockel und Gesims an den Türmen; die Höhe aus Ring, Turm und Tor neu
gerechnet. Kleine Bauweisen mit Feldstein, Kalkstein (graue statt weißer Verwitterung), Schiefer-, Holzschindel- und Ziegeldächern.
Vorführung `reiche`.

**Raubritterburg** (`RobberCastle`): Mauerwerk in Flecken (Steinziegel bleiben der Grundstein – die Geheimtür im Palas sieht gleich
aus); Nordtürme mit Brüstung, Scharten, Laterne und Kegeldach aus Schieferschindeln; Südtürme mit vorgekragtem Zinnenkranz; der
Bergfried mit vorgekragter Brustwehr aus vollem Stein, gemauertem Türmchen und Zeltdach; Gusserker über dem Tor, Fackeln; Banner
schwarz mit rotem Raben (`kingdomsatwar:raven`) und rotem Rand statt Wollblöcken; Bereich bis +40. Test `site_robber_castle` zählt
die Banner und prüft den Raben am Tor.

**Dornenschloss** (`ThornCastle`): Ecktürme bis 16 mit Dachkammer, Mondstein-Kragsteinkranz und Kegeldach aus Schieferschindeln, die
Spitze aus gemeißeltem Mondstein und einem Endstab; Tortürme bis 12; der Palast unter einem steilen Walmdach mit vier Gauben
(`dormer`); Feenstein in Flecken; die Ansichten von außen weiter weg. `WonderGameTests` zählt Schieferschindeln statt
Tiefenschieferfliesen.

**Bauwerke in der Welt:** alle Bauwerke der Oberwelt mit `worldsite_<Bauwerk>` und `wlab_<Wunder>` aus der Nähe (mehrere Szenen mit
Komma). Überarbeitet: `Caravanserai` (runde Ecktürme mit `dome` und Kupferspitze, Pischtak mit Spitzbogen-Nische und Rahmen aus
türkiser Keramik, `box()` – auch für `SiteSamples` – bis ±14 und +16), `AlchemistTower` (Kegeldach aus Schieferschindeln mit einem
Loch und Sparren), `FrostGrotto` (geschlossene Schneedecke, Andesit und Packeis in Flecken), `SerpentTemple` (Schuppen als
Rautenmuster aus grüner Keramik), `RealmWatchtower` (eckig mit steilem Zeltdach).

**Prüfliste:** 288 Punkte in 15 Bereichen – sieben neue.

**Bildtafel:** `docs/bilder/burgen_1_0_beta12.jpg`.

**Prüfung:** alle 1252 Tests; drei, die je nach Lage des Testlaufs in der Welt manchmal scheitern (`dragonwar_strike`,
`ventor_storm_trident`, `dungeon_lock_in`, in einem abgebrochenen ersten Lauf `star_stone` und `throwing_bola`), einzeln nachgeholt
und bestanden. check20 13 wie bisher, 49.902 Einträge und 325 eigene Fortschritte in der JAR, Server bereit nach 8,3 s; keine neuen
Klänge, also nichts anzugleichen.
