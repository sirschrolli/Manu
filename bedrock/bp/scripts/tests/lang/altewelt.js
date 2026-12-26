// Eine Welt, in der erst jemand mit 1.0.3 gespielt hat (tools/bds.sh: Ordner „vorher“, tools/strecke/pionier), und nun kommt diese Fassung: Gebautes bleibt
// stehen, längst Versprochenes entsteht noch, in Land von früher baut der Bauhof, was der Weltgenerator dort nicht setzen konnte – und neues Land hat seine
// Bauwerke von selbst. Ebenso mit 1.0.4: Dort hat der Weltgenerator schon gesetzt, was seine damalige Lostabelle vorsah.      AKTE=1.0.3 (oder 1.0.4) TESTS=altewelt
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { formerEditions, isFresh } from "../../world/era.js";
import { byGenerator, foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { CELL, enter, isOldLand, isSettled, placeById, placesNear } from "../../world/places.js";
import { nearest, prepareUnique, realize } from "../../world/plan.js";
import { hasOldLand } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), cell = v => Math.floor(v / CELL);
const LANDS = [[3072, 3072], [3584, 3072], [3072, 3584], [3584, 3584]];
/** Land, das der Pionier mitten in einem Bauwerk enden lässt */
const LANDS_CUT = [[4096, 2608, 4175, 2767], [2496, 3840, 2591, 3967]];
const list = places => places.map(p => `${p.kind} ${p.x},${p.z}`).join("; ");
/** Was beim Laden der Welt schon im Verzeichnis stand: [Kennung, steht es?] – später kann, während andere Proben laufen, schon Neues entstanden sein */
let before = [];
world.afterEvents.worldLoad.subscribe(() => (before = placesNear(world.getDimension("overworld"), { x: 0, z: 0 }, 9000, undefined, true).map(p => [p.id, p.standing])));

probe("Alte Welt", async ({ ok, dimension, wait }) => {
  const steps = [], young = formerEditions().length > 0;      // (aus 1.0.4 oder später: Es gibt Land mit Bauwerken einer früheren Lostabelle)
  watchBuilding(text => steps.push(text));
  const [standing, planned] = [true, false].map(up => before.filter(([, stood]) => stood === up).map(([id]) => placeById(id)).filter(Boolean));
  say(`aus ${young ? "1.0.4" : "1.0.3"}: ${standing.length} stehen (${list(standing)}); ${planned.length} vorgemerkt (${list(planned)})`);
  if (!ok(standing.length >= 3, "in der alten Welt steht schon etwas")) return;
  // (seit 1.0.5 dauert ihre Suche länger, als der Pionier bleibt, und eines steht vielleicht schon)
  const lairs = [...standing, ...planned].filter(p => p.kind.endsWith("_dragon_lair")).length;
  ok(lairs >= (young ? 3 : 4), `die Drachennester sind nicht vergessen (${lairs})`);
  ok(standing.every(p => isOldLand("overworld", ...p.key.split("/")[0].split(",").map(Number))), "ihr Land gilt als alt");
  if (!young) ok(standing.every(p => !p.turn), "nichts davon ist gedreht");
  // --- was steht, steht noch: die Blöcke, die ein Bauwerk ausmachen, sind an ihrem Platz
  // (was am Rand des Landes nur zur Hälfte entstanden war, zählt hier nicht: grenze.js)
  for (const place of standing.filter(p => p.marks().length && !LANDS_CUT.some(([x0, z0, x1, z1]) => p.box.x1 >= x0 && p.box.x0 <= x1 && p.box.z1 >= z0 && p.box.z0 <= z1)).slice(0, 3)) {
    const { x0, z0, x1, z1 } = place.box;
    await withLoaded(dimension, { x0, z0, x1, z1 }, async () => {
      await wait(10);
      const marks = place.marks(), there = marks.filter(m => dimension.getBlock(m)?.typeId.split(":")[1].startsWith(m.block.slice(0, 6)));
      ok(there.length > marks.length * 0.8, `${place.kind}: ${there.length} von ${marks.length} Blöcken stehen noch`);
    }, "probe");
  }
  // --- in altem Land sagt niemand etwas voraus
  const [first] = standing;
  ok(!(await work(foretell(dimension, "land", cell(first.x), cell(first.z)), "Vorhersage")), "für altes Land gibt es keine Vorhersage");
  // --- Land, das 1.0.3 erzeugt hat, ohne dort nachzusehen: Der Weltgenerator hat nichts gesetzt, eine Karte weist trotzdem hin – dann baut der Bauhof
  let promised = 0;
  for (const [x, z] of LANDS) {
    const cx = cell(x), cz = cell(z), told = isSettled("overworld", cx, cz) ? undefined : await work(foretell(dimension, "land", cx, cz), "Vorhersage");
    if (!told?.natural) continue;
    const place = await nearest(told.kind, dimension, { x: told.x, y: 64, z: told.z }, { within: 0, reach: 400 });
    if (!ok(place && cell(place.x) - cx <= 1 && place.entry.g, `${told.kind}: die Karte weist auf das vorhergesagte Feld`)) continue;
    promised++;
    steps.length = 0;
    // (hat das Spiel gerade diesen Chunk damals nicht gesichert, ist er neu entstanden, und der Weltgenerator hat es selbst gesetzt)
    const real = await realize(place), again = await withLoaded(dimension, { x0: told.x, z0: told.z, x1: told.x, z1: told.z }, () => isFresh(dimension, told.start[0] >> 4, told.start[1] >> 4), "probe");
    // (oder nur der Chunk mit dem Anker ist alt: Dann steht ringsum schon ein Stück, und es wird ergänzt)
    const part = steps.some(s => /^(eingetragen|angeschnitten)/.test(s));
    ok(real?.standing && (again || part || !real.turn), `${told.kind} in Land von 1.0.3: der Bauhof hat es gebaut (${real?.standing ? `${real.x},${real.y},${real.z}` : "nein"})`);
    ok(again || part || steps.some(s => s.startsWith("nicht vom Generator")), `${told.kind}: vorher nachgesehen (${steps.slice(0, 6).join(" | ")})`);
    if (promised >= 2) break;
  }
  say(`${promised} Orte in Land von 1.0.3 versprochen und gebaut`);
  // --- das längst Versprochene
  await prepareUnique();
  for (const kind of ["seal_circle", "nature_dragon_lair"]) {
    const place = placesNear(dimension, { x: 0, z: 0 }, 9000, kind, true)[0];
    if (!ok(place, `${kind} ist vorgemerkt`)) continue;
    const before = [place.x, place.z], real = await realize(place);
    ok(real?.standing, `${kind} entsteht (${before} -> ${real && [real.x, real.y, real.z]})`);
  }
  // --- neues Land
  let set = 0;
  for (const kind of ["crypt", "dungeon", "castle_ruin", "nature_mage_tower", "tide_shrine", "deep_dungeon"]) {
    const place = set < 3 && await nearest(kind, dimension, { x: -6000, y: 64, z: 5000 });
    // (was der Weltgenerator dort nirgends setzt, baut der Bauhof: Das prüft schon der Teil darüber)
    if (!place || !byGenerator(kind) || !place.entry.g) continue;
    set++;
    const real = await realize(place);
    ok(real?.standing && real.id === place.id && !real.entry.g, `${kind} in neuem Land: der Weltgenerator hat es gesetzt (${real && [real.x, real.y, real.z, real.turn]})`);
  }
  ok(set === 3, `${set} in neuem Land vorhergesagt`);
  // --- Eine Karte aus der früheren Fassung weist in Land, das es noch nicht gab: Heute setzt der Weltgenerator dort etwas anderes oder nichts, und es entsteht trotzdem
  for (let cx = 30, n = 0; young && cx < 60 && n < 3; cx++) {
    const cz = -20, tell = edition => work(foretell(dimension, "land", cx, cz, { old: true, ...(edition && { edition }) }), "Vorhersage"), was = await tell(1), now = await tell();
    if (!was?.natural || (now?.kind === was.kind && now.variant === was.variant)) continue;
    n++;
    const place = enter("overworld", cx, cz, { k: was.kind, v: was.variant, p: [was.x, 64, was.z], s: 0, g: 1, ...(was.q && { q: was.q }) });
    steps.length = 0;
    const real = await realize(place), title = `${was.kind} auf einer Karte aus der früheren Fassung (heute dort: ${now?.kind ?? "nichts"})`;
    ok(real?.standing && real.kind === was.kind, `${title}: steht ${real?.standing ? `${Math.round(Math.hypot(real.x - was.x, real.z - was.z))} Blöcke daneben` : `nicht (${steps.slice(-6).join(" | ")})`}`);
    say(`${title}: ${real?.standing ? `${Math.round(Math.hypot(real.x - was.x, real.z - was.z))} Blöcke neben der Stelle` : "–"}`);
  }
  // --- nirgends steht eins im anderen
  const now = placesNear(dimension, { x: 0, z: 0 }, 12000).filter(p => !["t"].includes(p.key.split("/")[1])), clash = [];
  for (const [i, a] of now.entries()) for (const b of now.slice(i + 1)) if (a.box.x0 <= b.box.x1 && a.box.x1 >= b.box.x0 && a.box.z0 <= b.box.z1 && a.box.z1 >= b.box.z0) clash.push(`${a.kind} ${a.key} – ${b.kind} ${b.key}`);
  ok(!clash.length, `Überschneidungen: ${clash.join("; ")}`);
  ok(hasOldLand(), "die Welt weiß, dass sie alt ist");
  watchBuilding(undefined);
}, { seconds: 900 });
