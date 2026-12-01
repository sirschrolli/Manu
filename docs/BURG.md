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
