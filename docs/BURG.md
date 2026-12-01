# Burg und Garten (3.2) – Technik

Der Meilenstein 3.2 macht aus der eigenen Siedlung eine Burg: zuerst die Burgmodule – Türme, Mauern und ein Torhaus als
Bausteine –, danach Gärten und Statuen, Geheimgänge, Kerker und Lösegeld, die Herberge und die Glasbläserei. Die Schritte stehen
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
