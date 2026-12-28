# Bauwerke und eigene Welten

Alle Bauwerke der Java-Mod stehen auch in Bedrock. Sie werden nicht nachgebaut: Die Java-Mod erzeugt sie wirklich, ein Exporter liest die Blöcke aus, ein
Umwandler macht daraus Vorlagen. Die meisten Bauwerke der Oberwelt setzt der **Weltgenerator** selbst, zusammen mit dem Land; nur was er nicht kann, baut ein
Script (der **Bauhof**).

| Schritt | Wo | Was |
|---|---|---|
| Aufzeichnen | `gametest/BedrockStructures.java` (Java) | erzeugt jede Art in zwei bis acht Spielarten und schreibt Blöcke, Wesen, Schilder, Bücher und Anker nach `bedrock/export/bauwerke.tar.xz`; Gewächse und Felsen nach `gewaechse.tar.xz` |
| Umwandeln | `tools/kaw/structures.py`, `siterules.py` | Kacheln `bp/structures/kaw/…`, dazu `world/generated/sites.js` (was jede Spielart enthält) und `rules.js` (wo was steht, aus den Regeln der Java-Mod) |
| Weltgenerator | `tools/kaw/puzzle.py`, `looks.py` | ganze Vorlagen `bp/structures/kaw/gen/…` und die Dateien in `bp/worldgen/`, dazu `world/generated/puzzle.js` |
| Eintragen, Vorhersagen | `bp/scripts/world/anchors.js`, `grid.js`, `climate.js`, für alte Welten `torn.js`, `patch.js` | der Anker im Bauwerk meldet sich; wo eins steht, rechnet das Script aus dem Weltsamen |
| Bauhof | `bp/scripts/world/yard.js`, `unique.js`, `spot.js`, `build.js`, `cellars.js` | Dörfer, Burgen, Buchten, Einmaliges, Nether, End: Platz suchen, ebnen, bauen, eintragen |
| Suchen | `bp/scripts/world/search.js` (Einstieg für alle: `plan.js`) | das nächste Bauwerk einer Art, für Karten und Aufträge |
| Eigene Welten | `bp/scripts/worlds/`, `tools/kaw/worlds.py` | Land, Tore, Ankunft, Erze, Bauwerke dort |

Neu aufzeichnen: `EXTRA_JVM="-Dkingdomsatwar.bauwerke=ORDNER" … --tests "kingdomsatwar:bedrock_structures"`, mit `-Dkingdomsatwar.bauten=feature/` nur
die Gewächse. Vorschaubilder ohne Spiel: `python3 bedrock/tools/bauwerk_schau.py BILD.jpg --muster bedrock/export/bauwerke.tar.xz site/crypt/0`.

## Was der Weltgenerator setzt

Bedrock erzeugt eigene „Jigsaw“-Bauwerke ohne Experiment. Vorteil: Sie entstehen in den Fäden des Weltgenerators, ohne dass ein Script dafür Land vorausladen
muss – genau das hat früher Server und Spieler aufgehalten. `puzzle.py` schreibt dafür je Art eine Vorlage pro Spielart, ein Bauwerk und ein Los in einem
gemeinsamen Satz: Raster 16 Chunks (ein Feld des Verzeichnisses, 256 Blöcke), je Feld höchstens eins an der Oberfläche und eins in der Tiefe. So stehen nie
zwei ineinander. Welche Bauart in welche Landschaft gehört, sagt `looks.py`; wie oft was kommt, der nächste Abschnitt.

**Wie oft etwas steht: wie in der Java-Mod wirklich.** Deren Raster sagen das nicht, denn viele Bauwerke scheitern dort am Gelände. Gezählt hat es `SpacingGameTests`
(`-Dkingdomsatwar.spacing=500`: je Startwert und Welt 256 km²); die Zusammenfassung steht in `tools/kaw/dichte.json`, das Modell in `dichte.py`:

1. Die Summe je Welt und Schicht ist die von Java (Oberwelt 4,3 Bauwerke des Generators je km² oben und 6,8 tief im Fels, Nether 7,7, Ende 3,7, Feenreich 13,9, Abgrund 11,9 …).
2. Jede Art steht so oft wie dort, aber wenigstens einmal je zehn Quadratkilometer ihrer Landschaften. Gemischte Sätze (`wonders_*`) teilen sich nach ihren Gewichten.
3. Dörfer stehen nicht seltener als in 1.0.4. Mehr als ein Bauwerk passt nicht in ein Feld: Wo Java öfter etwas setzt (Gezeitenschreine am Strand, Seelenpferche im Seelenmoor), bleibt es dabei.

Daraus rechnet `weights` die Gewichte der Lose, für Nether, Ende und eigene Welten `solve` Wahrscheinlichkeit und Gewichte je Landschaft; dort zählt mit, wie oft eine Art Platz findet
(`FITS`, gemessen mit `TESTS=dichte_bauhof` und `TESTS=dichte_welten`). In den eigenen Welten gelten die Anteile der Landschaften an unserem Gelände (`OURS`), und es bleibt je Feld bei
einem Versuch, wo der genügt: Findet der erste Zug keinen Platz, scheitert der zweite meist am selben Hindernis, und die Zahlen gerieten durcheinander. Gemessen je km² (Java in Klammern):
Nether 7,6 (7,7), Ende 3,6 (3,7), Feenreich 14,0 (13,8), Schattenwelt 11,5 (11,3), Abgrund 12,0 (11,9), Urmeer 10,5 (10,1), Leere 4,2 (5,2: Java hat dort Sternennetze dichter, als Felder da
sind). Für die Oberwelt braucht es keinen Server mehr: `TESTS=dichte SAMEN=…` schreibt die Landschaft jedes Felds ins
Protokoll, damit lässt sich jede Lostabelle nachzählen.

Was man wissen muss (alles gemessen auf 1.26.71):

- Eine Vorlage darf 128 × 128 Blöcke groß sein. Der Generator dreht sie um 0, 90, 180 oder 270 Grad. Richtungen von Minecraft und `minecraft:cardinal_direction`
  drehen mit, eigene Zustände wie `kaw:axis` nicht. Der Ort weiß seine Drehung (`place.turn`), `place.at()`, `spot()`, `marks()`, `people()` und `box` rechnen sie
  ein. **Nie selbst `place.x + stelle` rechnen.**
- `beard_box` ebnet das Land rings um den Kasten, nach der untersten Lage der Vorlage. Darum ist ein Bauwerk zweigeteilt: Alles ab der Bodenlage liegt im Satz
  `land`, was darunter ist, im Satz `land_below` mit demselben Salz, denselben Gewichten und derselben Reihenfolge – beide würfeln dasselbe.
- Nach dem Biom fragt das Spiel in der Höhe, in der der Drehpunkt (`mitte`) sitzt. Beim Keller liegt er darum dicht unter der Oberfläche (`puzzle.py`: `_hinge`). Bis 1.0.4 saß er ganz
  unten: Lag dort eine Üppige oder eine Tropfsteinhöhle, blieb der Keller weg. Das traf vor allem den Tiefen Kerker (3 von 15). Und weil der Satz danach weiterwürfelte, steckt dort manchmal
  der Keller eines anderen Bauwerks (eine Gruft ohne Kapelle). `cellars.js` merkt es (`hollowed`, `entry.u`), findet das Fremde (`grid.js`: `runnersUp`), schließt es mit Fels und gräbt den
  richtigen Keller nach – nur, wenn dort niemand gebaut hat oder gewesen sein kann. Proben: `TESTS=keller`; `TESTS=kellerlos`; mit zwei echten Kerkern aus 1.0.4 `VORHER=… AKTE=1.0.4
  SAMEN=4711 TESTS=kelleralt` (`tools/strecke/nachlass/kellerwelt.js`).
- Wo das Land abfällt oder Wasser steht, endet die Platte als senkrechte Kante, fünf Blöcke dick. `slopes.js` sieht nach, sobald ein Bauwerk eingetroffen ist (`entry.b`),
  und schüttet dort einen Hang an: mit dem Boden, der am Rand der Platte üblich ist, mal breiter, mal schmaler, Bäume bleiben stehen. Auf ebenem Land geschieht nichts.
  Gräben und Gruben gehören zum Grundriss (`sites.js`: `rows`) und bleiben.
- `separation` muss kleiner sein als die Hälfte von `spacing`, und Gewichte über ein paar Hundert lehnt das Spiel ab (529): Beides lässt den ganzen Satz wegfallen.
- Bäume und Gras wachsen immer erst nach den Bauwerken, gleich welche Stufe man angibt. Über offener Erde liegt darum ein unsichtbarer Platzhalter (`site_hush`),
  sonst stünden Bäume in Höfen und Gängen.
- Vorlagen, die breiter als 40 Blöcke sind, zerlegt `puzzle.py` in 3 × 3 Stücke (über 96 Blöcke: 5 × 5). Verbinder in der untersten leeren Lage fügen sie wieder
  zusammen, in jeder Drehung auf den Block genau. Der Anker steckt nur im mittleren Stück. Geebnet wird um jedes Stück, auch um ein leeres. Liegt das meiste unter der Erde
  (Wasserstollen, Krypta), entfallen darum oben die leeren Randstücke (`tiles`, `_visible`); was übrig bleibt, steht in `PUZZLE.top`.
- Wesen in Vorlagen erscheinen nicht; Bewohner setzt weiter das Script. Truhen füllen sich beim Öffnen aus ihrer Beutetabelle.
- Im End stellt der Generator Bauwerke auch über die Leere. Nether und End baut darum weiter der Bauhof.

**Der Anker.** In jeder Vorlage steckt ein unsichtbarer Block `site_anchor`. Kommt jemand auf vier Chunks heran, tickt er: `anchors.js` liest Art, Spielart und
Drehung ab, trägt den Ort ein, nimmt den Block fort, meldet `place_built` und holt Chunk für Chunk nach, was der Generator nicht kann (Texte auf Schildern,
handgelegte Treppenecken, quer stehende Gitter, Platzhalter fort). Er darf nie `minecraft:replaceable` sein: Im Tiefen Dunkel überwuchs ihn sonst der Sculk, und
niemand erfuhr, dass dort eine Stille Kathedrale steht. Seine Nummer steht in `tools/kaw/anker.json` und **darf sich nie ändern**: In echten Welten
stehen Anker, die noch niemand gesehen hat. Neue Spielarten kommen ans Ende.

**Die Vorhersage.** Das Spiel würfelt mit Javas Zufallszahlen aus dem Weltsamen. `grid.js` rechnet nach, was in einem Feld steht, `climate.js` fragt den Weltsamen
nach der Landschaft. Beides lädt keinen Chunk:

```js
import { nearest } from "../world/plan.js";
import { foretell, vacant } from "../world/grid.js";
const crypt = await nearest("crypt", dimension, player.location);                 // Place, auch wenn sie noch niemand gesehen hat (crypt.standing: Ist sie schon da?)
const told = await work(foretell(dimension, "land", cx, cz), "Vorhersage");       // { kind, variant, q, x, z, box, natural } oder undefined
if (await work(vacant(dimension, kasten), "Umgebung")) { … }                      // steht dort nichts, und kommt auch nichts mehr?
```

**Höhen und Landschaft aus dem Samen.** `climate.js` fragt das Spiel nach der nächsten Stelle einer Landschaft in einem kleinen Kasten. Kommt genau die gefragte Stelle
zurück, stimmt die Landschaft, und die Höhe in der Antwort ist die erste freie Schicht über dem Boden. Das lädt nichts, kostet aber 2 bis 4 ms, wenn die Landschaft stimmt
(das Spiel rechnet dafür das Gelände), und fast nichts, wenn nicht. Es gilt nur für Land, das es noch nicht gibt: Danach zählen die Baumkronen mit.

Das Spiel prüft zuerst die Mitte des Kastens, dann ein Netz von der untersten Ecke an, und was unter die Welt reicht, schneidet es ab. Tief im Fels
(`biomeOf(dimension, x, z, y)`) liegt die gefragte Stelle darum in der untersten Ecke statt in der Mitte. Gemessen: 476 von 520 Stellen stimmen, vorher 310 (`TESTS=dunkel`).

Diese Fragen sind das Teuerste, was die Scripts der Welt tun. Darum teilen sich alle Suchen im Hintergrund ein Maß von einer Millisekunde je Tick (`patience`), und der Bauhof denkt
immer nur über ein Feld zur Zeit nach, über das nächste zuerst. Sucht ein Auftrag sein Ziel, gilt das Dreifache (`nearest` macht das von selbst). Steht jemand davor und wartet, etwa
beim Kartenhändler, legt man `eagerly(…)` darum: Dann entfallen die Pausen. `TESTS=samenkosten` misst nach.

```js
import { landAt } from "../world/climate.js";
import { plot } from "../world/plot.js";
const land = await work(landAt(dimension, x, z), "Höhe");                         // { biome, y }: y ist der oberste Block des Bodens; Wasser steht bis 62
const best = await work(plot(dimension, "realm_castle", { x, z, variant, far: 128 }), "Bauplatz");   // der ebenste trockene Platz ringsum, ohne einen Chunk zu laden
```

Bekommt `plot` die Kästen der Nachbarn (`taken`), hält es wenigstens 8 Blöcke Abstand und, wo es geht, 48. Ein Grenzturm entsteht so dicht neben etwas anderem gar nicht.
`TESTS=abstand` misst die Abstände, `TESTS=kathedrale` die Vorhersage im Tiefen Dunkel.

**Welten von früher.** Land aus Fassungen bis 1.0.3 hat keine Bauwerke des Generators, Land aus 1.0.4 und 1.0.5 die einer anderen Lostabelle (beide derselben). Jede ausgelieferte Tabelle steht in
`tools/kaw/lose.json` (`tools/ids.py … --festhalten` trägt sie ein) und bleibt im Paket: `PUZZLE.edition` zählt sie, `PUZZLE.former` sind die früheren. Beim ersten Start mit einer neuen
Tabelle gelten alle schon erledigten Felder als alt (`era.js`, `reopen`). Sie tragen im Verzeichnis eine 1 (`isOldLand`), dort sagt `foretell` nichts voraus; was in ihnen und zwei Felder
ringsum stehen kann, nach der neuen und nach den früheren Tabellen, sagt `tales`. Weist eine Karte in Land, das es schon gab, ohne dass ein Feld eingetragen war, sieht der Bauhof vorher
nach dem Anker und baut es sonst selbst.

Stößt neues Land an welches aus einer früheren Tabelle, kann auf demselben Fleck zweierlei stehen: Der Chunk, in dem ein Feld sein Bauwerk hat, ist immer derselbe, was darin steht, nicht.
`borders.js` entscheidet, bevor jemand hinkommt: Was in altem Land steht, bleibt immer und wird ergänzt. Das andere wird abgetragen (`remains.js`), aber nur in Chunks, die diese Fassung
erzeugt hat – der Weltgenerator dreht in jedem einen Block Grundgestein um (`isFresh`) –, und nur, wenn noch nie jemand näher als 160 Blöcke war (`remember` schreibt sich auf, welchen
noch offenen Feldern jemand nahe kam). Sonst bleiben beide, und jedes wird nur dort ergänzt, wo das andere nicht steht. Stand das frühere schon im Verzeichnis, kennt es jemand: Dann wird
es auch später noch wieder ganz, sobald alle 80 Blöcke weit weg sind und sich in dem anderen niemand eingerichtet hat. Dasselbe gilt, wenn in altem Land etwas steht, das der Bauhof
gebaut hat, und das neue dort hineinmüsste: Es bliebe für immer halb. Ist ein Feld einmal erledigt, kostet es beim nächsten Besuch nichts mehr (`closed`). Probe: `VORHER=… AKTE=1.0.4 TESTS=grenze` mit `tools/strecke/streifen.js`; `TESTS=reste` trägt je Untergrund ein ganzes Bauwerk ab.

Am Rand des alten Landes schneidet der Generator durch: Schon erzeugte Chunks fasst er nicht mehr an, dort fehlt einem Bauwerk ein Stück. In solchen Welten
(`era.js`: `hasOldLand`) vergleicht `anchors.js` darum jeden Chunk eines neuen Bauwerks mit seinen Kacheln (`torn.js`: `marksOf`, `stands`). Was fehlt, steht in
`entry.c`; der Bauhof baut es nach (`patch.js`), gedreht wie der Rest und erst, wenn niemand hinsieht. Bis dahin ziehen keine Bewohner ein. Liegt der Anker selbst im
alten Land, meldet er sich nie: Dann sucht der Bauhof an der vorhergesagten Stelle nach dem Rest (`observe`). Hat dort schon jemand gebaut, bleibt alles, wie es ist.
Proben: `VORHER=… AKTE=1.0.3 TESTS=angeschnitten`, und in einer neuen Welt `TESTS=bewohnt`.

Altes Land hat keinen glatten Rand. War ein Chunk früher nur Sekunden geladen und änderte sich nichts darin, behielt Bedrock ihn oft nicht: Er entsteht neu, nach den heutigen Regeln
(gemessen mit `tests/lang/netheralt.js`: 31 von 64 nach fünfzehn Sekunden). Einem Bauwerk können darum auch Chunks mittendrin fehlen, nach einem Wechsel der Lostabelle selbst einem,
das schon ganz dastand (`anchors.js`: `prove`). Und gerade der alte Chunk kann der sein, in dem
jemand gebaut hat. Vor dem Nachbauen sucht `lived` (`torn.js`) dort nach Truhen, Betten, Werkbänken, Türen, Fackeln, Brettern … Findet es etwas, bleibt das Bauwerk angeschnitten.

## Der Bauhof

`yard.js` baut Dörfer (jedes Haus steht auf seiner eigenen Höhe; wo eins hingehört, sagt das Los des Generators), Buchten (die Seeseite muss zum Wasser zeigen),
Burgen und Wachtürme der Reiche, alles Einmalige, Nether und End.

Der Belag der Wege und die Mauern liegen Säule für Säule auf dem Land, schmale Gräben werden überbrückt. Der Platz ist eben, und was auf einem Weg gebaut und höchstens elf
Blöcke breit ist (Torbogen, Laterne mit Arm), steht in einem Stück auf einer Höhe; seine Pfosten reichen bis zum Boden (`build.js`: `street`).

Uferdörfer (mit Stegen und Booten) würfelt der Same, bevor jemand das Land kennt. Enden ihre Stege nicht im Wasser, setzt `villages.js` kurz vor dem Bauen ein anderes
Dorf derselben Bauweise an dieselbe Stelle; in Java entscheidet das der Grundriss selbst.

Regeln, die bleiben müssen, weil sonst die Welt stockt:

1. Nachgesehen wird nie, indem etwas geladen wird. Ein Ladegebiet kostet nicht nur seine eigenen Chunks, sondern auch vier ringsum: (Breite + 8)² Chunks.
2. Eine Baustelle zur Zeit, danach eine Pause, die sich nach ihrer Dauer richtet; und nur, wenn der Server mitkommt (`pulse.js`: `calm()`).
3. Wenigstens 80 Blöcke weg von jedem Spieler, höchstens 176. Wer lange in der Nähe bleibt, etwa weil er dort wohnt, muss ihm nur den Rücken zukehren (ab 48).
   Versprochenes (Karte, Auftrag, Drachennest) entsteht schon 400 bis 520 Blöcke voraus und zur Not vor aller Augen.
4. Wo ein Spieler einen Block gesetzt hat, baut niemand mehr.

Wo eine Burg, ein Turm oder etwas Einmaliges hinkommt, sucht `plot.js` vorher aus dem Weltsamen aus. Geladen wird nur noch die Stelle, an der wirklich gebaut wird; dort sieht
`spot.js` noch einmal genau hin. Die Buchten liegen am Wasser: Ihre Kandidaten wandern vom Ufer aus landein- und seewärts (`SEAWARD`).

Nester, Siegelkreis, Atoll, Zitadelle und Schlund liegen, wo die Java-Mod sie hinlegt (`rings.js`): Ring um Ring um den Ursprung, von innen nach außen, abwechselnd links und rechts einer
Grundrichtung, und der erste Platz, der ganz in der richtigen Landschaft liegt, gilt. Die Grundrichtung kommt aus Javas Zufallszahlen. Gemessen mit denselben Startwerten 1 und 2: Wasser-,
Sturm- und Feuernest und Atoll liegen 8 bis 61 Blöcke neben der Stelle in Java (`TESTS=einmalig SAMEN=1`); wo eigene Landschaften mitspielen, die in Bedrock anders verteilt sind, auch weit
daneben. Die Suche rechnet 8 bis 17 Sekunden, verteilt auf die ersten Minuten einer neuen Welt. Sie ruht, solange das erste Dorf gesucht und gebaut wird (`keepFree`, zweiter Wert), und
tritt hinter jede andere zurück, auf die jemand wartet (`humble`). Was eine bestehende Welt schon festgelegt hat, bleibt.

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
- Wachtürme stehen an den Grenzen der Reiche, auf den Ecken der Felder.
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

Die Oberwelt, der Nether und das End sind in Felder von 256 Blöcken geteilt. In einem Feld können mehrere Orte stehen: Der Schlüssel ist „cx,cz“, dazu ein Fach
(`/t` tief im Fels, `/w` Wachturm, `/n` vom Generator neben einem anderen, `/b` vom Bauhof neben einem anderen); wer alles will, nimmt `cellPlaces`. Einmaliges
(Drachennester, Siegelkreis, Atoll, Stammburgen) ist vom ersten Tag an vorgemerkt (`unique.js`). Passt etwas Vorgemerktes in seinem Feld nirgends hin (Meer,
steiler Hang), zieht es höchstens zweimal in ein Nachbarfeld mit dem richtigen Biom; danach entsteht es, und das Gelände fügt sich. Enderaugen
(`world/eye.js`) fliegen zum nächsten Sternensturz; im Umkreis von 2.700 Blöcken liegen meist drei.

## Die eigenen Welten

Bedrock erlaubt eigenen Welten ohne Experiment nur den leeren Erzeuger und ein einziges Biom. Darum gilt:

- **Dateien** (`tools/kaw/worlds.py`): Welt, Biom, Himmel und der Dunst jeder Gegend. Eine Anmeldung über das Script braucht es nicht.
- **Land** (`worlds/settle.js`, `piece.js`, je Welt eine Datei): entsteht in Schollen von 64 × 64 Blöcken vor den Spielern her, gerechnet nach den
  Höhenformeln der Java-Mod. Was fertig ist, steht in `kaw:boden/<welt>/…` und wird nie wieder angefasst.
- **Gegenden**: In Java sind es Biome. `ask("land", { dimension, x, z, y })` nennt ihren Namen; undefined heißt, dass dort noch kein Land ist.
- **Ankunft** (`worlds/arrive.js`): `ask("travel", { player, to, at })` macht erst das Land fertig und bringt dann den Spieler hin – mitten in eine Scholle, dann
  genügt diese eine. Solange ist es dunkel, mit Namen und einem Satz der Welt (`worlds/curtain.js`, auch auf dem Weg in die Kampfwelten); niemand kann ihm etwas
  tun. Wer gleichzeitig kommt, kommt gemeinsam an (`docked`). `foresee(welt, { x, z })` lässt das Land drüben schon entstehen, wenn jemand Anstalten macht
  (Rahmen, Schlüssel, Siegel). Wer ins Nichts stürzt, wird verwundet am nächsten Tor oder dort ausgespuckt, wo er zuletzt sicher stand.
- **Dunst** (`worlds/air.js`): je Gegend in sechs Sichtweiten von 144 bis 20 Blöcken. Er endet immer vor dem, was noch entsteht, Land oder Bauwerk
  (`clearing` in `settle.js`): Niemand sieht zu. `ask("sight", { player })` nennt die Weite.
- **Himmel** (`ambience/vault.js`, `tools/kaw/vaultart.py`): Bedrock gibt eigenen Welten keinen. Abendsonne, Mond, Sterne, Milchstraße und Risse sind Leuchtbilder,
  60 Blöcke um jeden Spieler.
- **Tore** (`worlds/gates.js`): Schattentor, Feentor, Leerenriss, Abgrundriss, Gezeitentor, jedes mit Gegenstück und Rückweg.
- **Bauwerke** (`worlds/sites.js`): Das Land kennt sie, bevor es entsteht, und formt sich danach.
- **Erze** (`worlds/ores.js`) liegen schon im Boden, wenn er gesetzt wird, je Chunk so viele wie in Java (das Land ist dünner, darum dichter); **Bewuchs** (`worlds/flora.js`) kommt nach dem Wasser, Kleines je Chunk auf einmal.
- **Spiegelreich** (`worlds/mirror.js`): hinter jedem alten Spiegel eine eigene Insel mit drei Kammern, Spiegelbildern und einem Schatz.
- **Schlaf** (`worlds/rest.js`): nirgends außer im Urmeer; Feenreich und Schattenwelt merken sich das Bett.
- **Etwas hinzufügen**: `adorn("Name", function* (realm, piece) { … })` aus `settle.js` läuft für jede fertige Scholle. Es liest die Welt nicht, sondern
  nimmt Höhen und Haut aus `piece.layers`. Wo ein Bauwerk steht, ist `piece.taken[säule]` gesetzt.

- **Tiefe** (`worlds/depths.js`, `worlds/hollows.js`; Schalter `worlds/deepens.js`): Gelegt wird das Land zuerst nur so dick, wie man es sieht (Feenreich und Schattenwelt 14
  Schichten, Urmeer 7), darunter Grundgestein als Sohle. Ist der Schalter an und geht jemand unter die Erde, wächst um ihn herum Chunk für Chunk der Fels darunter nach, bis auf
  Javas Grund, in der Schattenwelt mit Höhlen; dann fällt die alte Sohle. Gesetzt wird nur in Luft, jeder Chunk genau einmal (vermerkt durch einen Block Grundgestein unter dem
  neuen Grund). Eingänge und Öffnungen in den Wänden der Abgründe entstehen nur zusammen mit neuem Land. Ist er aus, bleibt es bei der Sohle, ohne Höhlen.

Anders als in Java: Das Urmeer ist flacher, weil Wasser auf Bedrock mehr als doppelt so viel kostet wie Stein. Die schwebenden Inseln der Schattenwelt hängen tiefer (Höhe 172),
sonst lägen sie hinter dem Dunst. In den tiefsten Höhlen steht keine Lava. Der Abgrund besteht aus drei gewellten Lagen statt aus einem Raum voller Rauschen.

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
- **Raster und Salz des Weltgenerators** (`tools/kaw/puzzle.py`): Sie sagen, in welchem Chunk eines Felds sein Bauwerk steht. Änderten sie sich, stünden am Rand des alten Landes zwei
  Bauwerke ineinander. Und die Nummern der Anker (`tools/kaw/anker.json`).
- **Jede ausgelieferte Lostabelle** (`tools/kaw/lose.json`). Gewichte, Reihenfolge und Spielarten dürfen sich ändern, aber nur, wenn die alte Tabelle im Paket bleibt (siehe „Welten von
  früher“). Das merkt der Bau von selbst: Weicht die Tabelle von der letzten festgehaltenen ab, bekommt sie die nächste Nummer.
- **Die Landformeln** in `worlds/*.js` (Rauschen, Höhen, Gegenden): Eine Änderung gäbe Kanten zwischen altem und neuem Land.
- **Die Namen der Schlüssel**: `kaw:orte/<welt>/…` (Orte; je Feld ein Zeichen: 0 unbekannt, 1 von einer früheren Fassung erledigt, 2 erledigt,
  3 wie 1 und auch sein Rand ist geprüft), `kaw:boden/<welt>/…` (fertiges Land, je Scholle eine Ziffer), `kaw:tore`, `kaw:spiegel`, `kaw:zeitalter` (gibt es Land von früher, und
  nach welchen Lostabellen?), `kaw:grenzen` (was an dessen Rand entschieden ist), `kaw:endstaedte`.

## Was Minecraft selbst gebaut hat

In neuem Land bleibt nichts davon. Das meiste entsteht gar nicht erst (`tools/kaw/lands.py`: Jede Landschaft trägt einen eigenen Namen, nach dem kein Dorf fragt), auch im
Nether: Statt Festung und Bastion stehen dort die Aschenesse und die Hortfeste (`TESTS=netherland`). Vier Dinge fragen kein Biom und entstehen überall; Minecrafts Zufall hängt
nur am Startwert der Welt, darum rechnet `world/vanilla.js` nach, wo (`/locate` nennt dieselben Stellen, auch nachdem dort nichts mehr steht):

- **Portalruinen**: in der Oberwelt gut eine je 640 × 640 Blöcke, im Nether eine je 400 × 400. Jede wird geräumt, sobald ihr Land geladen ist oder jemand auf 130 Blöcke
  herankommt. Nie in altem Land, nie, wo schon ein Spieler war. In der Oberwelt schließt sich der Boden (`world/heal.js`), im Nether der Fels (`world/netherruin.js`: In jeder
  Höhe setzt sich fort, was ringsum liegt – Fels, Luft oder Lava). `ruinIn("overworld", x0, z0, x1, z1)` sagt, ob in einem Kasten eine liegt.
- **Die Festung mit dem Endportal** (bei uns trägt der Sternensturz das Portal, dorthin fliegen die Enderaugen): in jedem vierten Feld von 200 × 200 Chunks eine. Ihre Gänge
  reichen neun Chunks weit (`fortNear`). Der Merkstein der Minen räumt sie Chunk für Chunk mit (`world/fort.js`): In jeder Säule wird vom Boden bis zur Decke alles Fels.
- **Minen**: `world/mines.js`, `tools/kaw/mines.py`.
- **Die Endstadt samt Endschiff** (in der Java-Mod steht die Sternwarte dort). Ein Zwilling des Bioms hilft im Ende nicht: Ersetzen lassen sich nur Landschaften der Oberwelt und des
  Nethers (gemessen auf 1.26.71). `world/cities.js` rechnet darum die Plätze aus dem Weltsamen (Raster, und Land ab Höhe 60 an vier Ecken), lädt sie 512 Blöcke voraus und nimmt die Stadt
  mit ihren Shulkern fort; Endstein und Chorus bleiben. Gemessen: eine Stadt in fünf Sekunden, drei Städte mit einem Schiff und 34.158 Blöcken ohne Rest. Nichts verschwindet, was jemand
  kennen könnte: Jeder neue Chunk trägt eine unsichtbare Marke (`tools/kaw/cities.py`, `site_hush` bei y = 0). Fehlt sie irgendwo unter der Stadt, ist das Land älter, und sie bleibt für
  immer; ebenso, wenn in neuem Land schon jemand näher als 128 Blöcke war. Proben: `TESTS=staedte`, und mit einer Welt aus 1.0.4, in der jemand davorsteht, `TESTS=altende`.
- Die Gerippe in den Seelensandtälern (Netherfossilien) verstreut in Bedrock eine Regel des Weltgenerators. In unserem Paket steht eine mit demselben Namen, die nirgends gilt: Damit
  entstehen sie nicht (`tools/kaw/lands.py`, `TESTS=netherfossil`). Dort liegen die Riesengebeine.

**Was schon jemand kennt, verschwindet nie** – auch nicht, wenn eine neue Fassung über eine alte Welt kommt. „Dieses Feld ist erledigt“ (`isSettled`) reicht dafür nicht: Der Bauhof hakt
ein Feld erst ab, wenn er dort fertig ist, und solange jemand zusieht, baut er nicht (gemessen: So verschwand eine Ruine, vor der in 1.0.4 jemand gestanden hatte). Eine Grenze setzt
Bedrock selbst: Einen Chunk, in dem sich nie etwas geändert hat, speichert es nicht und erzeugt ihn nach dem Update neu, dann nach den neuen Regeln. Darum:

- **Festung**: In einer Welt, die älter ist als diese Fassung, sieht `inquire` (`world/vanilla.js`) in fünf Reihen von Chunks nach. Land von früher hat keinen Merkstein mehr oder hatte
  nie einen; ein einziger solcher Chunk genügt, und sie bleibt für immer ganz, samt Bett und brennendem Portal. Bis das klar ist, warten die Merksteine. Wer schon darin steht, behält sie.
- **Mine**: Liegt ein Stück von ihr in Land aus der Zeit vor den Merksteinen (bis 1.0.3), bleibt sie fünf Chunks weit stehen (`isKnown` in `world/mines.js`).
- **Portalruine**: Im Nether bleibt alles bis zwei Felder um Erledigtes, überall jede, in der ein Tor brennt oder in der schon einmal jemand stand.

Geprüft wird das mit echten Updates: `TESTS=altfestung` (nach 1.0.4) und `TESTS=altmine` (nach 1.0.3), das frühere Paket liegt dazu im Ordner „vorher“ (`tools/strecke/nachlass/`).
Was die Räumer an Rechenzeit kosten, misst `tests/lang/raeumstrecke.js` neben der Messstrecke (`STRECKE=1`, zum Vergleich ein Paket ohne Räumer im Ordner „reihe“).

- **Alte Welten** haben noch Dörfer, Tempel, Außenposten, Wracks (und im Nether Portalruinen). Im Spielleiter-Menü (nur Kreativmodus) zeigt „Standard-Bauwerke in der Nähe“, was davon steht, was
  beim Abtragen verschwände und was bleibt (`admin/oldworld.js`, `world/oldworld.js`). Dörfer erkennt `world/pieces.js` Haus für Haus: Das Spiel stellt jedes Haus der
  Bauart einmal weit draußen in der Leere auf (`placeJigsaw`), danach wird im Dorf nach genau diesen gesucht. Was nicht passt, hat jemand gebaut und bleibt stehen.
  Dazu kommen die Wege und die wilden Beete zwischen den Häusern samt Wasserlöchern und Kleinkram am Rand (`judge` in `world/oldworld.js`).
  Danach fragt das Menü, ob dort eines unserer Dörfer entstehen soll (`world/instead.js`): Von selbst baut der Bauhof in altem Land nichts mehr. Hat dort jemand
  gebaut, bleibt es bei der Wiese.

Das Land heilt `world/heal.js`: `wound.take(x, y, z, BASE | LEVEL | UPON)` für alles Fremde, dann `yield* wound.heal(slate)`. Vorlage für Höhe, Schichten, Pflanzen und
Wasser ist das gesunde Land nebenan – die Datei kennt keine einzige Landschaft. Wasser braucht Sorgfalt, denn auf dem Server fließt es: Ein vergessenes Wasserloch
läuft den Hang hinunter. Darum verschwinden kleine Gewässer in den Beeten mit, Tümpel daneben behalten ihren Rand, und Seen bleiben Seen.

**Das erste Dorf** (`story/first.js`): Betritt jemand eine neue Welt, entsteht meist 260 bis 440 Blöcke entfernt eines unserer Dörfer, und der Wegweiser zeigt darauf. Den Platz
sucht `world/foresee.js`, ohne etwas zu laden: Landschaft und Bodenhöhe stehen im Weltsamen (gemessen an 160 Stellen auf zwei Samen, 158-mal auf höchstens einen Block
genau; daneben lagen nur Felsnadeln der Tafelberge). `TESTS=anfang SAMEN=…` prüft es, `TESTS=ahnung` die Vorhersage.

Prüfen: `TESTS=ruinen,ruinen_nether,festung,minen`; `TESTS=standard SAMEN=…` fragt `/locate` in allen drei Welten nach allem, was Minecraft bauen könnte. Mit Bildern vorher und
nachher (`tools/gelaende.py PROTOKOLL ORDNER`) `TESTS=ruinen_bilder SAMEN=…`, `TESTS=netherruinen` und `TESTS=altland` – dafür nach dem Bauen
`bp/biomes/mc_*.json` löschen, dann entsteht das Land wie in den ersten Fassungen.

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

Kommt man überall hin? `KAW_JAVA=<Java-Mod> python3 tools/begehen.py <Paket> 'site/castle*' --java` geht die fertigen Kacheln wie ein Spieler ab (Körper 0,6 × 1,8, Kollision der eigenen Blöcke aus
ihren Dateien, das Gegenstück zu `WalkAudit.java`) und nennt jede Truhe, jedes Bett, jeden Arbeitsplatz, jede Tür, Treppe, Leiter und jeden Raum, die er nicht oder nur mit einem Sprung erreicht –
daneben, wie es im selben Muster in Java ist. `--was siedlung` nimmt die Entwürfe der Siedlung in vier Drehungen, `--was dungeons` lässt die Baumeister ohne das Spiel Dungeons bauen und geht sie ab,
`--schlimm` rechnet Minecraft-Blöcke mit unsicherer Form als ganze Würfel. Auf dem Server prüft `tests/begehbar.js` nach (vorher `tools/begehen_probe.py <Probenpaket>`): Ein Probenspieler geht
Treppen und Leitern wirklich hinauf, ein Lot fällt auf jeden Block, der in einem Bauwerk steht, und misst seine Form nach, und in zwei Pfahldörfern (auf der Wiese, am Ufer) gehen die Bewohner vom Steg an
die Arbeit, ans Bett und wieder hinaus.

Vier Stellen, an die in Java niemand (oder nur geduckt) kommt, sind hier begehbar: Stege und Häuser der Pfahldörfer liegen einen statt zwei Blöcke über dem Land, und jeder Steg, der ins Freie läuft,
endet in einer Treppe (`landing` in `kaw/pflege_orte.py`, `ascent` in `world/build.js`). Die Leiter der Kettenburg führt neben dem Ecktürmchen aufs Dach (`roof_ladder`), und aus dem Saal der
Raubritterburg kommt man in den Eckturm hinter dem Kamin (`tower_door`). In den Dungeons ist über der Wendeltreppe der Turmkammer und der Treppe des Bergfrieds ein Block mehr frei (`BETTER` in
`kaw/dungeon.py`); Räume, die schon stehen, bleiben, wie sie sind.

## Steht alles wie in Java? (`tools/vergleiche_java.py`)
`KAW_JAVA=<Java-Mod> python3 tools/vergleiche_java.py <Paket> ['village/clay/*' …] [--was bauwerke,kampfwelten,generator,siedlung,dungeon,gewaechse] [--json DATEI]` (eine Minute) hält jede fertige
Vorlage Zelle für Zelle gegen den rohen Export. Beide Seiten liest es von Grund auf; vom Umwandler nimmt es nur dessen Regeln, um zu wissen, was sich ändern sollte. Jede Zelle ist *gleich*, *gewollt*
anders (mit dem Namen der Regel, und das Paket hat genau deren Ergebnis) oder *unerklärt* – das ist ein Fehler. Dazu alles, was nicht im Zustand steht: Farbe der Betten und Banner, Muster, Beute, Pflanze im Topf, Drehung der Köpfe, Text und Farbe der Schilder, Doppeltruhen,
Treppenecken, Wesen. Ob die Übersetzung der Zustände selbst stimmt, sagt eine zweite, davon unabhängige Tabelle (`tools/zustaende.py`), die jeden Bedrock-Zustand des Pakets zurückliest. Sie ist auf
Mojangs Server gemessen: In `tests/richtungen.js` stellt ein Probenspieler 74 Blöcke aus vier Himmelsrichtungen hin, `python3 tools/zustaende.py PROTOKOLL` vergleicht mit dem, was Java aus demselben
Handgriff macht. Den Rest des Wegs, von der Kachel in die Welt, prüft `lib/verify.js` (`tests/lang/pflege_alle.js`), auch jede Drehung.

Was dabei herauskam und nun gilt:
- Endstäbe zählt Bedrock waagerecht nach der Seite, an der sie halten (`ROD` in `kaw/vanillastates.py`); alle anderen Richtungen heißen wie in Java.
- Leuchtende, gefärbte, gewachste Schrift muss in der Kachel stehen (`_sign`), die Worte schreibt das Script darauf.
- Gleiche Truhen nebeneinander verbinden sich von selbst, eine mit Beute aber nicht: Doppeltruhen nennen darum ihre andere Hälfte (`beside`). Eine Kachelgrenze darf nicht durch sie laufen.
- Treppenecken rechnet das Spiel beim Setzen aus den Nachbarn, nach der Regel von Java bis auf eins: Dass daneben eine gleich gerichtete Treppe weiterläuft, verhindert die Ecke hier nur, wenn sie
  aus demselben Stoff ist. Was abweicht, steht in `corners` und wird danach zurechtgesetzt – ebenso Kürbisstiele, die das Spiel aufrichtet, solange der Kürbis noch nicht liegt.
- Zwei Ecken von Hand unmittelbar nebeneinander halten nicht: Die eine rechnet das Spiel um, sobald die andere gesetzt ist. Jede Ecke hat aber zwei Namen, die gleich aussehen, und unter dem
  passenden kommt das Spiel von selbst darauf (`settled`). Nur wo zwei gerade Treppen nebeneinander von Hand zu setzen wären (zwölf in sechs Bauwerken, 48 unter den Sphären der Magier), bleibt eine Ecke.
- Räumt man einen Block unter Wasser ab (auch Seegras; mit `fillBlocks`, `fill` oder `setType`), bleibt eine Wasserquelle zurück; erst das zweite Mal wird die Stelle leer. Die Tafel (`world/slate.js`)
  geht darum in zwei Schritten vor, `lib/verify.js` auch.
- Prüfungsspawner lesen ihre Einstellung aus den Blockdaten der Kachel und rufen genau Javas Wesen. Ihren Zustand stellt kein Script: Auf „kämpft“ gesetzt, halten sie sich für fertig und werfen die
  Belohnung ohne Kampf aus. Sie bemerken nur, wen sie sehen, und rufen weiter, wenn der Spieler ausweicht (`onTrial` in `mobs/lamplight.js`).
- Nicht wie in Java, weil Bedrock es nicht kann: Wappentiere auf Bannern (eine Raute), die Lage eines Knopfs auf dem Boden, das Zauntor zwischen unseren eigenen Mauern (es sitzt drei Pixel höher:
  Bedrock erkennt nur seine, und `in_wall_bit` springt auch von Hand gestellt im selben Tick zurück). Achtzehn Pulte mit Text sind leer; man liest sie durch Antippen.

## Prüfen

- `TESTS=tore` jedes Tor für sich hin und zurück, gebrochener Rahmen, Ankunft im Gedränge; `TESTS=welten` Ankunft, Land im Umkreis, Sturz in allen fünf Welten.
- `TESTS=reise_zwei` zu zweit durch jedes Tor, zurück und noch einmal; `TESTS=reise_nebel` ob je etwas Unfertiges zu sehen ist und was Vorausdenken bringt;
  `TESTS=reise_heim` Tod, Abmelden unterwegs und Neustart (hält den Server einmal an); `TESTS=kampfwelt_reise` der Weg in die Kampfwelten. Mit `SCHWACH=50` messen.
- `TESTS=weltkarte` nimmt Land von oben auf, `tools/weltkarte.py PROTOKOLL PAKET BILD.png` zeichnet daraus schräge Ansichten.
- `TESTS=welten_orte` Bauwerke dort; `TESTS=welten_ruhe` Schlaf und Bett; `TESTS=spiegel` das Spiegelreich; `TESTS=admin` Reisen über das Spielleiter-Menü.
- `TESTS=sternensturz` Endportal und Enderauge; `TESTS=pruefungen` Prüfungsspawner und Tresore; `TESTS=fest` ob `isFirm` für jeden Block des Spiels stimmt.
- `SAMEN=4711 TESTS=samen` (15 Minuten): alle Arten der Oberwelt, des Nethers und des Ends auf einem fremden Weltsamen – zu finden, gebaut, auf festem Grund.
- `TESTS=rennen` und `TESTS=rennen_welten` (je sieben Minuten): was das Bauen den Geräten zumutet, während jemand rennt – Aufrufe und neu zu zeichnende Würfel je
  Sekunde, Ticks über 75 ms, und ob das Land der eigenen Welten schnell genug kommt.
- `TESTS=generator_1`, `generator_2`, `generator_tief` (je rund acht Minuten): jede Art und Bauart, die der Weltgenerator setzt – kam sie, wie vorhergesagt, stimmt
  jeder Block, sitzt der Boden auf der Höhe des Landes, liegt etwas in der Truhe? `TESTS=bauhof`: Dorf, Burg, Bucht und Turm entstehen, aber nie vor den Augen.
- `AKTE=1.0.3 TESTS=altewelt` mit einem Ordner `vorher/bp` neben dem Paket: Erst spielt jemand mit der alten Fassung, dann kommt diese (`tools/bds.sh`).
- `TESTS=versprochen`: Wer mit einer Karte hingeht, findet genau ein Bauwerk. Ein Probenspieler lädt kein Land; `awake` aus `tests/lib/wach.js` hält um ihn so viel wach, wie auf
  einem Realm tickt.
- `python3 bedrock/tools/pruefe_wege.py ORDNER` prüft auch den Weltgenerator: Jede Vorlage muss von einem Satz aus erreichbar sein, und nichts Genanntes darf fehlen.
- `TESTS=nestritt` (acht Minuten): ob beim Ritt oder Flug geradewegs zu den Drachennestern alles steht; `TESTS=bauzeit` wie lange Dorf, Burg und Nest brauchen;
  `TESTS=wachturm` die Türme an den Grenzen. `STRECKE=3 SCHWACH=50`: drei Spieler auf einem schwachen Server, mit und ohne Addon (`tools/strecke/`).
- `TESTS=dorf_am_hang` (zwei Minuten): ebener Platz, unzerscherte Tore, der Dorfname an ihrer Tafel, Wege über einen Graben.
- `TESTS=boeschung` (eine Minute): Hang vor einer freistehenden Platte, Geröll an der Wand, Fluss und Burggraben, und dass auf ebenem Land nichts geschieht.
- `TESTS=liegt_herum` was nach dem Bauen als Gegenstand herumliegt; `TESTS=last_siedlung` (zwölf Minuten) was eine arbeitende Siedlung, ein Dorf und eine Burg
  den Geräten zumuten: Aufrufe, Würfel, Wesen in Bewegung, Gegenstände am Boden. `TESTS=langsam,rennen` nennt jeden Schritt, der zu lange dauert.
- `TESTS=leistung` Ticks je Sekunde und die Wesen je Art.
- `TESTS=kacheldaten` Leuchtschrift, Doppeltruhen, Buch und Statuen aus den Kacheln; `TESTS=pfeilfallen` die Stolperdrähte im Schlangentempel und im Tiefen Kerker (beide unter einer Minute);
  `TESTS=richtungen` (drei Minuten) wie Bedrock jeden gerichteten Block hinstellt, dazu Türangeln, Treppenecken, Truhenpaare. `TESTS=pflege_alle` (zwanzig Minuten) und `TESTS=pflege_dorf`
  (sechs Minuten) setzen jede Spielart und jedes Dorf und vergleichen Block für Block samt Zuständen.

## Alle Arten

Grund, Anker und Blöcke wie oben beschrieben. „Blöcke der Mod“ findet `place.marks("name")`, Anker `place.anchor("name")`.

### Oberwelt (70 Arten)

| Kennung | Name | Grund | Spielarten | Anker | Blöcke der Mod (`marks`) | Bewohner |
|---|---|---|---|---|---|---|
| `alchemist_tower` | Alchemistenturm | land | 3 |  |  | witch |
| `apiary` | Imkerei | land | 3 |  |  | bee |
| `aqueduct` | Wasserstollen der Alten | rock | 5 |  |  |  |
| `bandit_camp` | Räuberlager | land | 12 |  |  | villager |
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
| `deep_dungeon` | Tiefer Kerker | land | 8 |  |  | cave_troll |
| `dig_site` | Ausgrabung | land | 9 |  |  | archaeologist |
| `dune_ruin` | Dünenruine | land | 8 |  |  |  |
| `dungeon` | Dungeoneingang | land | 16 |  | dungeon_gate | dungeon_master |
| `dwarf_hall` | Zwergenhalle | rock | 3 |  |  | rune_warden |
| `earth_dragon_lair` | Terragons Felsschlucht | land, einmalig (900–2500 Blöcke vom Ursprung) | 1 |  | dragon_lair_core |  |
| `earth_mage_tower` | Magierturm der Erde | land | 2 |  | magic_table | earth_mage |
| `ember_gate` | Glutpforte | land | 3 |  |  |  |
| `error_zone` | Fehlerzone | land | 12 |  | error_core |  |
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
| `labyrinth` | Labyrinth | land | 8 |  |  | minotaur |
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
| `trap_temple` | Fallentempel | land | 8 |  | pendulum, symbol_stone, temple_door, golden_idol |  |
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
