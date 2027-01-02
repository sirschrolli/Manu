# Wunder der Siedlung (Java 2.0, Vorschau 35 und 36)

Gewählt am 22.12. (Runde 5, „Wunder“): **Große Arena** – „Kämpfe und Turniere vor Zuschauern“ · **Hängende Gärten** – „Terrassen voller Blumen und Wasser“. Beides sind Bauten der eigenen Siedlung (ab Stadt, je Siedlung einmal), so groß, dass man sie von weitem sieht.

## Gemeinsam
- Entworfen und angesehen in Python (`tools/schoepfung/wunder_arena.py`, `wunder_gaerten.py`), ausgegeben als `.stage`; `economy/town/WonderDesigns` macht daraus einen gewöhnlichen Bauplan. Damit gelten Baurahmen, Großbaustelle mit mehreren Baumeistern, Abreißen und Reparieren wie bei jedem Haus.
- **Baustoffe:** Ein Wunder kostet nur jeden vierten Stein (sonst wären es über 10 000), dafür Gold. Das Innere der Ränge ist Erde und kostet nichts.
- Eine eigene Seite „Wunder“ im Stadtfenster (`TownScreen.drawWonder`): links die Karten, rechts eine Federzeichnung, die `tools/wunder_zeichnung.py` aus dem Bauplan selbst rechnet (`textures/gui/wonder/`).
- Plan und Vermessung: `architect/WonderPlans` (`.stage` → `PlanScan`), `economy/town/BuildingType.wonder()`.

## Große Arena (Vorschau 35)
**Der Bau:** steinernes Oval, 53 × 50 Blöcke, 18 hoch. Kampfplatz aus Sand, Mauer mit Gitter, zwei Ränge, Bogengang mit Laternen, Sonnensegel rot und weiß, Tor der Kämpfer vorn mit zwei Türmen, gegenüber der Zwinger der Bestien, darüber die Ehrenloge mit drei Thronen.

**Die Zuschauer:** gut 300, gezeichnet in einem Rutsch (kein Wesen je Zuschauer). Sie sitzen, reden, klatschen, springen auf, buhen, eine Welle läuft ringsum. Wie voll es ist, hängt von Bewohnern und Ruhm ab. Nachts brennen Feuerschalen.

**Der Arenameister** (eine Person in 3D, steht im Tor): Bei ihm sucht man aus, was gespielt wird.
1. **Zweikampf** – gegen die Kämpfer der Arena, einen nach dem anderen (neun mit Namen, eigener Rüstung und eigener Waffe, jeder mit genau einer besonderen Attacke; am Ende der Champion).
2. **Bestienhatz** – fünf Runden, jede kommt aus dem Zwinger; das Gitter hebt sich.
3. **Große Schlacht** – die eigenen Soldaten gegen die Mannschaft eines Reichs.
4. **Turnier** – acht Kämpfer aus den Reichen treten gegeneinander an; man sitzt in der Loge, setzt Münzen auf einen und jubelt mit, oder man tritt selbst an.

**Gunst der Menge:** Wer abwechslungsreich kämpft, ausweicht, pariert und nahe dran bleibt, den liebt sie (Leiste mit Daumen? nein: mit Lorbeer). Bei voller Gunst fliegen Blumen, Münzen und Brot in die Arena. Wer wegläuft, wird ausgebuht.

**Niemand stirbt:** Wer fast am Ende ist, dem schenkt die Menge das Leben. Keine Kämpfe Spieler gegen Spieler (abgelehnt), aber Freunde dürfen zusammen in die Arena.

**Lohn:** Münzen (Eintrittsgeld der Zuschauer, auch für die Siedlung), Ruhm der Arena (mehr Zuschauer), Siegerkranz und die Waffen der besiegten Kämpfer, Erfolge.

### Stand (2.1.2027)
Gebaut ist: Zweikampf (Leiter mit neun), Bestienhatz (fünf Runden), eigenes Turnier (drei Kämpfe, Startgeld 2 Silber), Zuschauen mit Wetten, Gunst der Menge, Ruhm der Arena, Siegerkranz, fünf Erfolge, `/kaw arena [kampf <name>|hatz|turnier|zuschauen|fertig|neu]`. Nicht gebaut: die **Große Schlacht** (eigene Soldaten gegen ein Reich) und die **Waffen der Besiegten** als Gegenstände.

| Klasse (`games/`) | wofür |
|---|---|
| `Arena`, `Arenas` | eine Arena mit Menge, Meister, Gong und Toren; lebt, solange jemand in der Nähe ist |
| `Bout` → `Duel` → `Joust`, `BeastHunt`, `Tourney` | die Spiele; Gunst, Geschenke, Preisgeld (6× am Tag), niemand stirbt |
| `Fighter`, `GladiatorEntity`, `Swordplay` | die neun, ihr Leib, ihre Kampfführung (jede Kunst in `works`) |
| `CrowdEntity`, `CrowdRenderer`, `tools/zuschauer.py` | bis zu 400 Zuschauer in einem einzigen Wesen |
| `ArenaTalk`, `ArenaBook` | Fenster des Meisters, was aufgeschrieben wird |
| `ArenaTestAccess`, `gametest/GamesGameTests`, `client/dev/GamesShowcase` | Prüfungen (`arena_*`) und Vorführungen (`arena_volk, _kaempfer, _kuenste(2), _duell, _turnier, _hatz, _fenster, _stadt, _sicht, _nacht, _film1, _film2, _gesichter`) |

**Lehren:** Eine Bewegung, die es für eine Waffe nicht gibt, lässt das Spiel abstürzen (`RulerTimes.get`) – Prüfung `arena_arts` sieht jetzt jede einzeln nach. Die Wegsuche hört einen Block vor dem Ziel auf. Wer springt, kommt beim Zuschauer zwei bis drei Ticks später an als auf dem Server. Leuchtende Ringe (`ECHO`, `SHOCKWAVE`) blenden auf hellem Sand.

## Hängende Gärten (Vorschau 36, ausgeliefert am 2.1.2027, 11:59)
**Der Bau:** ein Stufenberg aus hellem Stein mit blauen Bändern, vier Terrassen übereinander (je fünf hoch), vorn tief, hinten schmal, obenauf ein Pavillon mit der Quelle. Vorn eine breite Freitreppe, links und rechts davon je ein Wasserlauf, der von Stufe zu Stufe in Becken fällt. Bogengänge in den Wänden, Bäume in den Ecken, über jede Kante hängen Blütenranken. Innen eine Grotte hinter den Wasserfällen.

**Die Blumensammlung:** zwanzig Beete, am Anfang leer. Die **Gärtnerin** (3D-Person, gießt, pflanzt, schneidet, riecht) nimmt seltene Blumen aus allen Welten an (auch die eigenen: Feuerlilie, Mondblume, Feenrose, Sternblüte, Leerenblüte …). Jede neue bekommt ihr Beet und blüht dort für alle sichtbar. Je mehr blüht, desto mehr Schmetterlinge, desto länger der **Blütenduft**, desto froher die Leute.

**Lohn:** wer eine Weile im Garten bleibt, trägt den Blütenduft mit (heilt langsam); jeden Tag ein **Blumenstrauß** von der Gärtnerin, ein gutes Geschenk für Gesandte und Herrscher; Erfolge.

**Neue Blöcke:** Blütenranken in vier Farben, die lang herabhängen (auch für die eigene Burg zu haben).

### Stand (2.1.2027)
- **Bau:** `tools/schoepfung/wunder_gaerten.py` (24 708 Blöcke, Kuppel aus blauen Kacheln, kein Lapis und kein Gold; Ansichten `vorn, schraeg, nah, terrasse, hinten, oben, grotte, drauf`; ausgeben mit `python3 -B -m tools.schoepfung wunder_gaerten`, danach die Zeichnung `tools/wunder_zeichnung.py wunder_gaerten`). Über die Rinnen führen Stege, auf den Wangen der Treppe stehen Töpfe und Laternen. Ranken hängen nie vor einem Bogen: Beim Setzen von unten nach oben fehlt ihnen dort der Halt, und sie fallen ab.
- **Rechnen zwischen Zeichnung und Welt:** `architect/WonderSite` (auch die Arena nutzt es jetzt).
- **Paket `gardens`:** `Bloom` (die zwanzig Blumen, gleiche Reihenfolge wie die Beete), `GardenPlan` (Beete, Bänke, Wasserfälle), `GardenSites` (welche Gärten leben; `way` führt von draußen erst auf den Platz vor der Treppe), `Garden` (was die Gärtnerin tut: `Tending`, `Planting`, `Meeting`, `Resting`, `Standing`; Duft; Nachwachsen), `GardenBook` (Herbarium, Anhang `gardens` an der Oberwelt), `GardenerEntity`, `ButterfliesEntity`, `GardenTalk`, `GardenGifts` (Strauß, Krone), `GardenCommand` (`/kaw gaerten`, `… blume NAME`, `… alle`, `… leer`), `GardenTestAccess`.
- **Gärtnerin Rosalinde:** Kleider `gardener` in `truppen_volk.py` (Hut mit Blüten `x_blossoms`, Kanne `wt_can`, Blumenkorb `k_flowers`), Bewegungen `garten()` in `truppen_alltag.py` (giesst, pflanzt, riecht, steht_kanne, geht_kanne); gezeichnet von `GardenerRenderer`.
- **Schwarm:** `client/renderer/gardens/ButterfliesRenderer` (Tafel `tools/falterschwarm.py`): drei Falter je Beet, sieben an der Hecke; nachts acht Glühwürmchen je Beet. Alles folgt aus Zeit und Nummer, der Server schickt nur die Bits der Blumen.
- **Herbarium:** `client/gardens/HerbariumScreen`, gezeichnet von `tools/herbarium.py` (doppelte Auflösung).
- **Blütenduft:** `gardens/ScentEffect`: halbes Herz alle fünf Sekunden (alle zwanzig Blumen: alle drei), nicht bis fünf Sekunden nach einem Treffer; hält je nach Zahl der Blumen 1 bis 15 Minuten.
- **Strauß** (ab drei Arten, einmal am Tag): Gesandter oder Herrscher +5 Gunst (je Reich einmal am Tag), Leute +4 Ansehen, Freund: beide duften zehn Minuten. **Blütenkrone**, wenn alle blühen, für jeden, der etwas beigetragen hat: zwei Herzen, Duft, Bienen lassen einen in Ruhe. Modelle `tools/kueche/gaerten.py`.
- **Leute:** am Feierabend geht gut die Hälfte in den Gärten spazieren und setzt sich dort auf die Bänke (`CitizenGoals.Gather`).
- **Klänge:** `tools/audio/garten_klang.py`. Das Rauschen der Wasserfälle kommt von selbst aus der Umgebung (`world/ambience`).
- **Prüfungen:** `TerraceGameTests` (terrace_build, _bloom, _talk, _gifts, _town). **Szenen:** gaerten_bau, _leben, _pflanzen, _fenster, _dinge, _stadt, _riecht, _geschenk.
- **Nebenbei gefunden:** Gesten der Leute (nicken, sich verbeugen …) gingen manchmal verloren, weil dasselbe Bild zweimal ausgerechnet wird, das zweite Mal für einen Augenblick davor. `CivilRenderer.BACK` fängt das ab.

## Regeln, die hier gelten
Mittelalterlich; keine Ansagen im Chat; niemand spricht mit Stimme (Jubel ohne Worte ist erlaubt, wie bei Ventor); keine Kreuze, auch nicht im Sand; jedes Wesen genau eine besondere Attacke; nie zu `c:bosses`; bestehende Welten bleiben heil.
