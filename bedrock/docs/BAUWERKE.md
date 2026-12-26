# Bauwerke und eigene Welten

Alle Bauwerke der Java-Mod stehen auch in Bedrock. Sie werden nicht nachgebaut: Die Java-Mod erzeugt sie wirklich, ein Exporter liest die Blöcke aus, ein
Umwandler macht daraus Kacheln, und ein Script setzt sie in die Welt.

| Schritt | Wo | Was |
|---|---|---|
| Aufzeichnen | `gametest/BedrockStructures.java` (Java) | erzeugt jede Art in zwei bis sechs Spielarten und schreibt Blöcke, Wesen, Schilder, Bücher und Anker nach `bedrock/export/bauwerke.tar.xz`; Gewächse und Felsen nach `gewaechse.tar.xz` |
| Umwandeln | `tools/kaw/structures.py`, `siterules.py` | Kacheln `bp/structures/kaw/…`, dazu `world/generated/sites.js` (was jede Spielart enthält) und `rules.js` (wo was steht, aus den Regeln der Java-Mod) |
| Setzen | `bp/scripts/world/` | Platz suchen, ebnen, bauen, eintragen |
| Eigene Welten | `bp/scripts/worlds/`, `tools/kaw/worlds.py` | Land, Tore, Ankunft, Erze, Bauwerke dort |

Neu aufzeichnen: `EXTRA_JVM="-Dkingdomsatwar.bauwerke=ORDNER" … --tests "kingdomsatwar:bedrock_structures"`, mit `-Dkingdomsatwar.bauten=feature/` nur
die Gewächse. Vorschaubilder ohne Spiel: `python3 bedrock/tools/bauwerk_schau.py BILD.jpg --muster bedrock/export/bauwerke.tar.xz site/crypt/0`.

## Ein Bauwerk oder einen Raum per Script setzen

```js
import { withLoaded } from "../world/load.js";
import { raise, empty } from "../world/build.js";

const at = { dimension, x: 100, y: 40, z: -60 };
await withLoaded(dimension, { x0: 60, z0: -100, x1: 140, z1: -20 }, async () => {
  await empty(dimension, { x: 90, y: 40, z: -70 }, { x: 110, y: 50, z: -50 });   // Platz schaffen, wenn nötig
  await raise("crypt", { ...at, variant: 1, level: false });                     // level: false = nichts ebnen
}, "dungeons");                                                                  // eigene Reihe: hält niemanden auf
```

- `y` ist die erste freie Schicht über dem Boden. Ausnahme: Arten mit Grund `rock` liegen im Fels, dort ist `y` der Boden der unteren Halle, die
  Oberfläche liegt 30 höher.
- In ungeladene Chunks setzt das Spiel Kacheln erst, wenn sie geladen werden. Darum alles in `withLoaded`. Aufträge derselben Reihe (letzter Wert) laufen
  nacheinander. Alle zusammen dürfen 300 Chunks geladen halten. Nie `withLoaded` in einem `withLoaded` derselben Reihe rufen, das wartet auf sich selbst.
  Wer nach dem Suchen nur noch ein Stück davon braucht, ruft `await narrow(kasten)` (kommt als Argument in die Arbeit): Der Rest wird frei, ohne dass das Stück
  dazwischen entladen wird.
- Der Bauhof (`world/plan.js`) hält Schritt mit einem Reiter: Drei Späher sehen voraus nach, was in ein Feld gehört (die Hälfte bleibt leer und ist damit
  erledigt), zwei Trupps bauen. Zuerst kommt das Feld dran, in dem ein Spieler auf seinem Weg als Nächstes ankommt. Ein dritter Trupp baut nur Drachennester:
  Ihr Platz steht seit dem ersten Tag der Welt fest, darum entstehen sie auf Vorrat, sobald jemand auf 700 Blöcke herankommt. Am längsten dauert es, neues Land
  zu erzeugen (auf dem Prüfserver rund vierzig Chunks je Sekunde): Darum lädt jedes Bauwerk nur so viel, wie seine Platzsuche braucht.
- Wachtürme stehen an den Grenzen der Reiche, auf den Ecken der Felder. Ihr Platz bleibt so nah an der Ecke, dass auch das Ebnen niemandem in die Quere kommt.
- Eigene große Arbeit gehört in `work(generator)` aus `world/pace.js`: nach jedem kleinen Schritt (höchstens 2 bis 3 ms auf dem Server) `yield`. Der Takt
  richtet sich nach dem Gerät.
- Wer viele Blöcke ändert, schreibt sie auf eine **Schiefertafel** (`world/slate.js`) und lässt am Ende `slate.carve()` laufen: Dann kommt jede Chunk-Säule auf
  einmal in die Welt. Jeder Tick, in dem sich in einem 16er-Würfel etwas ändert, lässt die Geräte der Spieler ringsum diesen Würfel neu zeichnen; zwanzig
  Ticks lang immer wieder denselben Würfel zu ändern, sieht man als Ruckeln. `clearTrees`, `level` und `steady` nehmen eine Tafel entgegen (oder eine
  Dimension, dann setzen sie selbst).
- Vor jedem größeren Setzen steht `yield* turn(dimension, x, z, würfel)` (`world/pace.js`). Alles zusammen ändert so im Umkreis von 160 Blöcken um einen Spieler
  höchstens rund zwanzig Würfel je Sekunde, weiter weg achtzig. Jeder Spieler hat sein eigenes Maß: Was bei dem einen entsteht, bremst nicht das Bauen bei
  einem anderen weit weg. In den eigenen Welten sind es immer achtzig (das Land entsteht dort im Dunst am Horizont), und wer im Dunkeln auf seine Ankunft
  wartet, bekommt so viel, wie die Zeit hergibt.
- Pflanzen, deren Boden getauscht wird, verschwinden im selben Tick vorweg (`weed` in `world/ground.js`, `slate.pluck`). Sonst fallen sie als Gegenstände
  herunter und liegen fünf Minuten da, sobald jemand kommt: Um ein frisches Dorf waren es fast siebenhundert (`TESTS=liegt_herum`).
- Bauwerke rücken bei der Platzsuche um bis zu acht Blöcke auf das Raster der Chunks (`align` in `world/spot.js`): Eine Kachel berührt dann im Schnitt fünf
  Würfel statt zehn.
- Eine einzelne Kachel: `world.structureManager.place("kaw:site/crypt_0_3", dimension, ecke)`; die Ecken stehen in `SITES[art].variants[n].tiles`.

Der Grund einer Art (`SITES[art].ground`): `land` an Land, `coast` an der Wasserkante, `edge` an der Kante einer Insel, `rock` im Fels, `seabed` am
Meeresgrund, `water` auf dem Wasser, `lava` auf dem Lavameer, `air` schwebend.

## Das Verzeichnis der Orte (`world/places.js`)

```js
placeAt(dimension, location)?.kind                    // „crypt“, wenn dort eine steht
placesNear(dimension, location, 500, "realm_castle")  // alle im Umkreis, das nächste zuerst
await nearest("volcano", dimension, location)         // das nächste, auch wenn es noch niemand gesehen hat (es wird dort vorgemerkt)
await realize(place)                                  // baut etwas Vorgemerktes sofort und gibt den fertigen Ort zurück
placeById(place.id)                                   // findet ihn wieder, auch wenn er ein Feld weiter ziehen musste
place.anchor("throne"), place.marks("dungeon_gate"), place.people(), place.box, place.info
place.data.besiegt = true; place.save();              // was ein Thema sich zu diesem Ort merken will
```

Nachrichten: `place_built { place }`, `place_entered { player, id, first, place }`, `person_placed { entity, place, occasion, details }`.

Die Oberwelt, der Nether und das End sind in Felder von 256 Blöcken geteilt. Kommt jemand einem Feld nahe, würfelt `plan.js` nach den Häufigkeiten der
Java-Mod, was dort steht, sucht den besten Platz, ebnet ihn und baut. Einmaliges (Drachennester, Siegelkreis, Atoll) ist vom ersten Tag an vorgemerkt.
Passt etwas Vorgemerktes in seinem Feld nirgends hin (Meer, steiler Hang), zieht es höchstens zweimal in ein Nachbarfeld mit dem richtigen Biom; danach
entsteht es, und das Gelände fügt sich. Enderaugen (`world/eye.js`) fliegen zum nächsten Sternensturz; die ersten drei liegen im Ring wie die Festungen.

## Die eigenen Welten

Bedrock erlaubt eigenen Welten ohne Experiment nur den leeren Erzeuger und ein einziges Biom. Darum gilt:

- **Dateien** (`tools/kaw/worlds.py`): Welt, Biom, Himmel und der Dunst jeder Gegend. Eine Anmeldung über das Script braucht es nicht.
- **Land** (`worlds/settle.js`, `piece.js`, je Welt eine Datei): entsteht in Schollen von 64 × 64 Blöcken vor den Spielern her, gerechnet nach den
  Höhenformeln der Java-Mod. Was fertig ist, steht in `kaw:boden/<welt>/…` und wird nie wieder angefasst.
- **Gegenden**: In Java sind es Biome. `ask("land", { dimension, x, z, y })` nennt ihren Namen; undefined heißt, dass dort noch kein Land ist.
- **Ankunft** (`worlds/arrive.js`): `ask("travel", { player, to, at })` macht erst das Land fertig und bringt dann den Spieler hin. Wer ins Nichts stürzt,
  wird verwundet am nächsten Tor oder dort ausgespuckt, wo er zuletzt sicher stand.
- **Tore** (`worlds/gates.js`): Schattentor, Feentor, Leerenriss, Abgrundriss, Gezeitentor, jedes mit Gegenstück und Rückweg.
- **Bauwerke** (`worlds/sites.js`): Das Land kennt sie, bevor es entsteht, und formt sich danach.
- **Erze** (`worlds/ores.js`) liegen schon im Boden, wenn er gesetzt wird; **Bewuchs** (`worlds/flora.js`) kommt nach dem Wasser, Kleines je Chunk auf einmal.
- **Spiegelreich** (`worlds/mirror.js`): hinter jedem alten Spiegel eine eigene Insel mit drei Kammern, Spiegelbildern und einem Schatz.
- **Schlaf** (`worlds/rest.js`): nirgends außer im Urmeer; Feenreich und Schattenwelt merken sich das Bett.
- **Etwas hinzufügen**: `adorn("Name", function* (realm, piece) { … })` aus `settle.js` läuft für jede fertige Scholle. Es liest die Welt nicht, sondern
  nimmt Höhen und Haut aus `piece.layers`. Wo ein Bauwerk steht, ist `piece.taken[säule]` gesetzt.

Anders als in Java: Der Boden ist nur so dick, wie man gräbt (Feenreich und Schattenwelt mindestens 14 Schichten, Urmeer 7), darunter liegt Grundgestein.
Das Urmeer ist flacher, weil Wasser auf Bedrock mehr als doppelt so viel kostet wie Stein. Die schwebenden Inseln der Schattenwelt hängen tiefer (Höhe 172),
sonst lägen sie hinter dem Dunst. Höhlen gibt es dort nicht. Der Abgrund besteht aus drei gewellten Lagen statt aus einem Raum voller Rauschen.

## Was es kostet (gemessen auf dem Server 1.26.71)

| Arbeit | je Block |
|---|---|
| Kachel setzen | 1,3 bis 2,2 µs |
| Quader füllen (`fillBlocks`) | rund 1 µs, dazu 7 µs je Aufruf |
| einzelner Block (`setBlockPermutation`) | 1,2 bis 2,4 µs |
| Wasser in einen Chunk, der seit einer Sekunde keins bekommen hat | 2,6 µs |
| Wasser in einen Chunk, der noch am vorigen Schub arbeitet | bis 40 µs (seine Warteschlange wird bei jedem Block ganz durchsucht) |
| eine Struktur im Speicher beschreiben (`world/slate.js`) | 0,9 µs, dazu 1 µs beim Setzen; leere Stellen kosten fast nichts |
| lesen: `getBlock` mit Kennung / `getTopmostBlock` | 2 µs / 1 µs |

Leere Stellen einer Struktur lassen die Welt, wie sie ist, und die Nachbarn reagieren wie immer: Sand rutscht nach, Schnee ohne Boden verschwindet
(`TESTS=kladde` misst das nach).

In leeren eigenen Welten führt das Spiel keine Regeln aus `feature_rules` aus (gemessen am 24.12.2026): Boden, Wasser und Bewuchs muss dort das Script setzen.

Ein Handy braucht das Drei- bis Fünffache. Deshalb hat keine Kachel mehr als rund 3.000 gesetzte Blöcke, und kein Füllen mehr als 4.096.

Stolpersteine: `Block.isSolid` gibt es nur in Versuchsfassungen (sonst immer undefined); ob man auf einem Block stehen kann, sagt `isFirm` aus
`world/ground.js`. Der zweite Wert von `getTopmostBlock` ist die Höhe, von der aus **abwärts** gesucht wird. Ein simulierter Spieler lädt keine Chunks. Sand und Kies ohne festen Grund fallen sofort;
der Umwandler legt ihnen Sandstein oder Andesit unter. Schichtweises Setzen (`animationMode`) lässt Türen, Laternen und Ranken abfallen.

Wer nach oben oder unten sucht (gemessen am 26.12.2026, `tests/oberster.js`): `getTopmostBlock` sieht durch Wasser, Lava, Laub, Pflanzen und Lagerfeuer hindurch.
`getBlockBelow` und `getBlockAbove` sehen mit `includePassableBlocks: false` nur volle Blöcke, also kein Laub, keine Treppe, Stufe, kein Glas und keinen Zaun. Wasser
und Lava sieht damit niemand, auch kein Strahl, was immer `includeLiquidBlocks` sagt; eine Angabe `maxSteps` gibt es nicht, sie heißt `maxDistance`. Darum immer diese
nehmen: `groundAt` (gewachsener Boden und wie tief das Wasser darüber steht) und `footing` (worauf man fiele, auch Wasser) aus `world/ground.js`, `struck` mit `liquids`
aus `core/ray.js`, `openSky` aus `core/sky.js`.

## Was in echten Welten gespeichert ist

Seit dem 23. Dezember 2026 gibt es Welten mit diesem Addon. Darum bleibt ab jetzt fest:

- **Die Nummern der Spielarten**: Ein Ort merkt sich nur Art und Nummer (`entry.v`). Neue Spielarten kommen ans Ende, keine fällt weg, keine tauscht den Platz
  (so kamen am 24.12.2026 die Dörfer mit Außenhöfen dazu, `hof_…`: `Source.names` in `tools/kaw/structures.py` reiht sie hinter alle anderen).
- **Die Landformeln** in `worlds/*.js` (Rauschen, Höhen, Gegenden): Eine Änderung gäbe Kanten zwischen altem und neuem Land.
- **Die Namen der Schlüssel**: `kaw:orte/<welt>/…` (Orte), `kaw:boden/<welt>/…` (fertiges Land, je Scholle eine Ziffer), `kaw:tore`, `kaw:spiegel`, `kaw:sterne`.

## Was die Muster nach dem Export noch lernen (`tools/kaw/pflege*.py`)
Die Muster kommen aus der Java-Mod (`export/bauwerke.tar.xz`, `export/gewaechse.tar.xz`). Beim Bau geht jedes durch `pflege.improve`, für die Kacheln wie für die ganzen Vorlagen des
Weltgenerators. Nichts davon wird von Hand in Dateien gezeichnet; jede Spielart entsteht aus ihrer Nummer, also immer gleich.

| Datei | Aufgabe |
|---|---|
| `pflege.py` | `Work`: ein Muster zum Umbauen (lesen, setzen, Treppenecken, Zäune); `@rule("Name…")` meldet eine Regel an; `EXTRA`/`derive`: Muster, die es im Export nicht gibt |
| `pflege_burgen.py` | Burgen und Wachtürme der Reiche: Sockel, Gesims, Bogenfries, Portal, Hof, Säle |
| `pflege_ruinen.py`, `pflege_lehm.py` | Burgruinen mit Ringmauer und Bergfried; Lehmdörfer mit Erkern, Sonnensegeln und Kuppeln |
| `pflege_netze.py`, `pflege_esse.py` | ganze Wasserstollen; Aschenesse mit Brücken und Türmen, Flammenheiligtum mit Stegen (im Export stehen diese drei verkürzt) |
| `pflege_orte.py`, `pflege_boden.py` | einzelne Orte; Spielarten für andere Böden (roter Sand, Schnee …), dazu `looks.py`: welche Spielart zu welchem Biom passt |

Nach jeder Änderung: `python3 tools/pruefe_bauwerke.py --paket <Paket> 'site/castle*'` (schwebt etwas, hängt etwas ohne Halt, ist eine Tür zugemauert, eine Truhe unerreichbar oder leer, ein
Raum stockfinster?), ein Bild mit `tools/bauwerk_schau.py` und auf dem Server `tests/pflege.js`, für alle Spielarten `tests/lang/pflege_alle.js`.

## Prüfen

- `TESTS=tore` jedes Tor für sich hin und zurück, gebrochener Rahmen, Ankunft im Gedränge; `TESTS=welten` Ankunft, Land im Umkreis, Sturz in allen fünf Welten.
- `TESTS=welten_orte` Bauwerke dort; `TESTS=welten_ruhe` Schlaf und Bett; `TESTS=spiegel` das Spiegelreich; `TESTS=admin` Reisen über das Spielleiter-Menü.
- `TESTS=sternensturz` Endportal und Enderauge; `TESTS=pruefungen` Prüfungsspawner und Tresore; `TESTS=fest` ob `isFirm` für jeden Block des Spiels stimmt.
- `SAMEN=4711 TESTS=samen` (15 Minuten): alle Arten der Oberwelt, des Nethers und des Ends auf einem fremden Weltsamen – zu finden, gebaut, auf festem Grund.
- `TESTS=rennen` und `TESTS=rennen_welten` (je sieben Minuten): was das Bauen den Geräten zumutet, während jemand rennt – Aufrufe und neu zu zeichnende Würfel je
  Sekunde, Ticks über 75 ms, und ob das Land der eigenen Welten schnell genug kommt.
- `TESTS=rechtzeitig` (sieben Minuten): ob jemand zu Fuß oder im Galopp ein Feld betritt, das noch nicht bebaut ist; `TESTS=nestritt` (acht Minuten) dasselbe für
  Ritt und Flug geradewegs zu den Drachennestern; `TESTS=bauzeit` wie lange Dorf, Burg und Nest brauchen; `TESTS=wachturm` die Türme an den Grenzen.
- `TESTS=liegt_herum` was nach dem Bauen als Gegenstand herumliegt; `TESTS=last_siedlung` (zwölf Minuten) was eine arbeitende Siedlung, ein Dorf und eine Burg
  den Geräten zumuten: Aufrufe, Würfel, Wesen in Bewegung, Gegenstände am Boden. `TESTS=langsam,rennen` nennt jeden Schritt, der zu lange dauert.
- `TESTS=leistung` Ticks je Sekunde und die Wesen je Art.

## Alle Arten

Grund, Anker und Blöcke wie oben beschrieben. „Blöcke der Mod“ findet `place.marks("name")`, Anker `place.anchor("name")`.

### Oberwelt (70 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `alchemist_tower` | Alchemistenturm | land | 3 |  |  | witch |
| `apiary` | Imkerei | land | 3 |  |  | bee |
| `aqueduct` | Wasserstollen der Alten | rock | 3 |  |  |  |
| `bandit_camp` | Räuberlager | land | 3 |  |  | villager |
| `barrow` | Hünengrab | land | 3 |  |  |  |
| `basilisk_well` | Basiliskenbrunnen | land | 3 |  |  | stone_statue, basilisk |
| `brood_grotto` | Brutgrotte | rock | 3 |  |  | brood_mother |
| `buried_abbey` | Verschüttetes Kloster | rock | 3 |  |  |  |
| `caravanserai` | Karawanserei | land | 3 |  |  |  |
| `castle_ruin` |  | land | 6 | origin |  | bandit, bandit_archer |
| `charcoal_camp` | Köhlerei | land | 10 |  |  |  |
| `clam_field` | Muschelfeld | seabed | 4 |  |  |  |
| `coral_palace` | Korallenpalast | seabed | 2 |  |  | elder_guardian |
| `crypt` | Gruft der Vergessenen | rock | 3 |  |  | crypt_king |
| `crystal_grotto` | Kristallgrotte | rock | 3 |  |  | zombie, bat |
| `cyclops_isle` | Zyklopeninsel | water | 3 |  |  | sheep, cyclops |
| `deep_dungeon` | Tiefer Kerker | land | 3 |  |  | cave_troll |
| `dig_site` | Ausgrabung | land | 3 |  |  | archaeologist |
| `dune_ruin` | Dünenruine | land | 8 |  |  |  |
| `dungeon` | Dungeoneingang | land | 16 |  | dungeon_gate | dungeon_master |
| `dwarf_hall` | Zwergenhalle | rock | 3 |  |  | rune_warden |
| `earth_dragon_lair` | Terragons Felsschlucht | land, einmalig (900–2500 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `earth_mage_tower` | Magierturm der Erde | land | 2 |  | magic_table | earth_mage |
| `ember_gate` | Glutpforte | land | 3 |  |  |  |
| `error_zone` | Fehlerzone | land | 3 |  | error_core |  |
| `expedition` | Basislager der Expedition | land | 3 |  |  |  |
| `fallen_star` | Sternensturz | land | 4 |  |  |  |
| `fire_dragon_lair` | Pyrrhons Vulkankrater | land, einmalig (1200–2800 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `fire_mage_tower` | Magierturm des Feuers | land | 2 |  | magic_table | fire_mage |
| `forgotten_vault` | Vergessenes Gewölbe | rock | 3 |  |  | skeleton, zombie |
| `fortune_tent` | Wahrsagerzelt | land | 3 |  |  | fortune_teller |
| `frost_grotto` | Frostgrotte | land | 3 |  |  |  |
| `ghost_village` | Geisterdorf | land | 3 |  |  | village_ghost |
| `graveyard` | Totenacker | land | 3 |  |  | necromancer |
| `hunting_lodge` | Jagdhütte | land | 3 |  |  |  |
| `ice_dragon_lair` | Glaciaras Gletscherkessel | land, einmalig (1000–2600 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `ice_mage_tower` | Magierturm des Eises | land | 2 |  | magic_table | ice_mage |
| `labyrinth` | Labyrinth | land | 3 |  |  | minotaur |
| `lightning_dragon_lair` | Voltarions Sturmgipfel | land, einmalig (1100–2700 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `lightning_mage_tower` | Magierturm des Blitzes | land | 2 |  | magic_table | lightning_mage |
| `mirror` | Alter Spiegel | land | 3 |  | ancient_mirror |  |
| `nature_dragon_lair` | Verdantis' Uralter Hain | land, einmalig (700–2300 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `nature_mage_tower` | Magierturm der Natur | land | 2 |  | magic_table | nature_mage |
| `pirate_bay` | Piratenbucht | coast | 4 |  |  | pirate_captain, pirate |
| `pirate_ship` | Piratenschiff | water | 3 |  |  | pirate_captain, pirate |
| `realm_castle` | Stammburg | land, einmalig (900–2400 Blöcke vom Ursprung) | 20 | standard, throne, treasury, envoy |  | realm_archer, realm_crossbowman, realm_footman, realm_captain, realm_knight … (7) |
| `realm_tower` | Wachturm | land | 40 |  |  | realm_archer |
| `robber_castle` | Raubritterburg | land | 2 |  | raven_banner | allay, vindicator, evocation_illager, pillager |
| `sea_dragon` | Gebeine eines Seedrachen | seabed | 3 |  |  |  |
| `seal_circle` | Siegelkreis | land, einmalig (220–640 Blöcke vom Ursprung) | 2 |  | seal_socket, seal_plate |  |
| `senn_hut` | Sennhütte | land | 3 |  |  | cow, goat |
| `serpent_temple` | Schlangentempel | land | 3 |  | serpent_altar |  |
| `silent_cathedral` | Stille Kathedrale | rock | 2 |  | organ_desk |  |
| `smuggler_cove` | Schmugglerhöhle | coast | 4 |  |  | boat, bandit, bandit_archer |
| `sunken_atoll` | Versunkenes Atoll | water, einmalig (450–1300 Blöcke vom Ursprung) | 1 |  | atoll_core |  |
| `sunken_temple` | Versunkener Tempel | seabed | 3 |  | tide_gate |  |
| `tide_shrine` | Gezeitenschrein | land | 3 |  |  |  |
| `trap_temple` | Fallentempel | land | 2 |  | pendulum, symbol_stone, temple_door, golden_idol |  |
| `treasure_isle` | Schatzinsel | water | 3 |  |  | drowned |
| `trial_arena` | Arena der Prüfungen | rock | 3 |  | arena_seal |  |
| `troll_den` | Trollhöhle | rock | 3 |  |  | troll_father |
| `village_clay` | Lehmdorf | land | 17 |  | fermenting_barrel, mercenary_board, smokehouse | swordsman, guild_herald, archer, villager, priest … (6) |
| `village_nordic` | Nordisches Dorf | land | 17 |  | mercenary_board, smokehouse, fermenting_barrel | swordsman, guild_herald, archer, villager, priest … (7) |
| `village_stilt` | Pfahldorf | land | 6 |  | fermenting_barrel, mercenary_board | swordsman, guild_herald, archer, villager, priest |
| `village_timber` | Fachwerkdorf | land | 24 |  | mercenary_board, smokehouse, fermenting_barrel | swordsman, archer, guild_herald, villager, priest … (7) |
| `village_vampire` | Vampirdorf | land | 8 |  | fermenting_barrel, smokehouse | villager, vampire |
| `volcano` | Vulkan | land | 2 |  |  |  |
| `water_dragon_lair` | Thalassas Versunkene Grotte | seabed, einmalig (800–2400 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `water_mage_tower` | Magierturm des Wassers | land | 2 |  | magic_table | water_mage |
| `witch_tree` | Hexenbaum | land | 3 |  |  |  |

### Nether (11 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `ash_forge` | Aschenesse | lava | 2 |  | glut_anvil | wither_skeleton |
| `broken_bridge` | Zerbrochene Brücke | lava | 3 |  |  | blaze, wither_skeleton |
| `ember_dungeon` | Glutkerker | land | 3 |  |  | wither_skeleton, gorrak |
| `flame_sanctuary` | Flammenheiligtum | lava | 3 |  | flame_altar |  |
| `giant_bones` | Riesengebeine | land | 8 |  |  |  |
| `gold_mine` | Borstling-Goldmine | land | 3 |  |  | chest_minecart, piglin, piglin_brute |
| `hortfeste` | Hortfeste | land | 2 |  |  | piglin, piglin_brute, hoglin |
| `lost_gate` | Verlorene Pforte | land | 3 |  |  |  |
| `soul_chapel` | Seelenkapelle | land | 3 |  |  | skeleton |
| `strider_ranch` | Schreiterhof | lava | 3 |  |  | strider, piglin |
| `wart_brewery` | Warzenbrauerei | land | 3 |  |  | piglin |

### End (8 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `airship_wreck` | Luftschiffwrack | land | 3 |  |  | endermite, enderman |
| `chorus_garden` | Chorusgarten | land | 3 |  |  | enderman, chorus_warden |
| `dragon_grave` | Drachengrab | land | 3 |  |  | endermite, enderman, rift_hound |
| `end_quarry` | Endsteinbruch | land | 3 |  |  | chest_minecart, enderman, endermite |
| `phase_sanctuary` | Phasenheiligtum | air | 3 |  | void_throne |  |
| `purpur_watchtower` | Purpurwarte | land | 3 |  |  | shulker |
| `starwatch` | Sternwarte | air | 2 |  | starstone, elytra | shulker |
| `void_angler` | Leerenangler | edge | 4 |  |  | enderman, endermite |

### Schattenwelt (13 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `crystal_mine` | Kristallmine | land | 3 |  |  | chest_minecart |
| `herb_hut` | Kräuterhütte | land | 3 |  |  | glimmer_moth, umbrer |
| `island_monastery` | Inselkloster | water | 3 |  |  | umbrer |
| `lighthouse` | Leuchtturm | land | 3 |  |  |  |
| `moon_temple` | Mondtempel | land | 3 |  |  |  |
| `moon_well` | Mondbrunnen | land | 3 |  |  | glimmer_moth |
| `night_caravan` | Nachtkarawane | land | 3 |  |  | moon_stag, umbrer, umbrer_guard |
| `old_world_ruin` | Ruine der alten Welt | land | 3 |  |  |  |
| `shadow_citadel` | Schattenzitadelle | land, einmalig (900–1700 Blöcke vom Ursprung) | 1 |  | shadow_throne_core |  |
| `shadow_library` | Schattenbibliothek | land | 3 |  |  | shade_stalker, glimmer_moth, shadow_archivist |
| `sky_hermitage` | Schwebende Einsiedelei | air | 3 |  |  | umbrer, glimmer_moth |
| `soul_pen` | Seelenpferch | land | 2 |  | soul_bell |  |
| `umbrer_village` | Dorf der Umbrer | land | 8 |  |  | umbrer_guard, umbrer |

### Feenreich (9 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `fae_market` | Feenmarkt | land | 3 |  |  | fairy |
| `gingerbread_house` | Lebkuchenhaus | land | 3 |  |  | witch |
| `lake_pavilion` | Seepavillon | water | 3 |  |  | fairy |
| `mondhain` | Mondhain | land | 2 | origin |  |  |
| `moonstone_quarry` | Mondsteinbruch | land | 2 | origin | keeper_stone |  |
| `mushroom_tea_house` | Pilzteestube | land | 3 |  |  | mushroomling, fairy |
| `mystik_stage` | Zauberbühne | land | 2 | origin | stage_hat |  |
| `pumpkin_carriage` | Kürbiskutsche | land | 3 |  |  | rabbit, fairy |
| `thorn_castle` | Dornenschloss | land | 3 |  |  | thorn_wight, thorn_queen |

### Leere (8 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `sky_stairs` | Himmelstreppe | edge | 4 |  |  | shard_warden, star_ray |
| `star_fountain` | Sternbrunnen | land | 3 |  |  | distortling, star_ray |
| `star_raft` | Sternenfloß | air | 3 |  |  | star_ray |
| `star_web` | Sternennetz | air | 2 |  | weaver_nest |  |
| `stranded_camp` | Gestrandetes Lager | land | 3 |  |  | distortling, skeleton |
| `void_beacon` | Leuchtfeuer | edge | 4 |  |  | star_ray, distortling, void_keeper |
| `void_throne` | Thron der Alten | air, einmalig (450–800 Blöcke vom Ursprung) | 1 |  | throne_seal |  |
| `world_archive` | Weltenarchiv | land | 3 |  |  | shard_warden, distortling |

### Abgrund (8 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `bell_tower` | Glockenstuhl | air | 3 |  |  | vex |
| `chain_keep` | Kettenfeste | air | 3 |  |  | skeleton, chain_lord |
| `clock_tower` | Uhrturm | air | 2 |  | clock_heart |  |
| `floating_garden` | Schwebegarten | air | 3 |  | lift_crystal |  |
| `inverted_house` | Verkehrtes Haus | air | 3 |  |  | vex |
| `pilgrim_rest` | Pilgerrast | air | 3 |  |  | umbrer |
| `torn_bridge` | Zerrissene Brücke | air | 3 |  |  | skeleton, phantom |
| `world_eater_hoard` | Schlund der Welten | air, einmalig (500–900 Blöcke vom Ursprung) | 1 |  | seal_shard, lift_crystal, hoard_seal |  |

### Urmeer (9 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `diving_bell` | Taucherglocke | seabed | 3 |  |  | anglerfish, glow_jellyfish |
| `drift_raft` | Treibgutfloß | water | 3 |  |  | shark |
| `fisher_isle` | Fischerinsel | water | 3 |  |  | mermaid, giant_crab |
| `galleon` | Galeone | seabed | 3 |  |  | drowned, shark, anglerfish, ghost_captain |
| `kraken_maw` | Krakenschlund | water, einmalig (350–900 Blöcke vom Ursprung) | 1 |  | kraken_core |  |
| `research_dome` | Forscherkuppel | seabed | 3 |  |  | glow_jellyfish, triton, manta_ray |
| `sea_village` | Meeresdorf | seabed | 2 |  |  | mermaid, triton |
| `tide_pillars` | Gezeitensäulen | seabed | 3 |  |  | mermaid, triton, glow_jellyfish |
| `witch_grotto` | Hexengrotte | seabed | 2 |  | witch_cauldron |  |
