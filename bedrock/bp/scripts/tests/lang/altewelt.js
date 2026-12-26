// Eine Welt, in der erst jemand mit 1.0.3 gespielt hat (tools/bds.sh: Ordner „vorher“, tools/strecke/pionier), und nun kommt diese Fassung: Gebautes bleibt
// stehen, längst Versprochenes entsteht noch, in Land von früher baut der Bauhof, was der Weltgenerator dort nicht setzen konnte – und neues Land hat seine
// Bauwerke von selbst.      AKTE=1.0.3 TESTS=altewelt
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { byGenerator, foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { CELL, isOldLand, isSettled, placeById, placesNear } from "../../world/places.js";
import { nearest, realize } from "../../world/plan.js";
import { hasOldLand } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), cell = v => Math.floor(v / CELL);
const LANDS = [[3072, 3072], [3584, 3072], [3072, 3584], [3584, 3584]];
const list = places => places.map(p => `${p.kind} ${p.x},${p.z}`).join("; ");
/** Was beim Laden der Welt schon im Verzeichnis stand: [Kennung, steht es?] – später kann, während andere Proben laufen, schon Neues entstanden sein */
let before = [];
world.afterEvents.worldLoad.subscribe(() => (before = placesNear(world.getDimension("overworld"), { x: 0, z: 0 }, 9000, undefined, true).map(p => [p.id, p.standing])));

probe("Alte Welt", async ({ ok, dimension, wait }) => {
  const steps = [];
  watchBuilding(text => steps.push(text));
  const [standing, planned] = [true, false].map(up => before.filter(([, stood]) => stood === up).map(([id]) => placeById(id)).filter(Boolean));
  say(`aus 1.0.3: ${standing.length} stehen (${list(standing)}); ${planned.length} vorgemerkt (${list(planned)})`);
  if (!ok(standing.length >= 3, "in der alten Welt steht schon etwas")) return;
  ok(planned.filter(p => p.kind.endsWith("_dragon_lair")).length >= 4, "die Drachennester sind noch vorgemerkt");
  ok(standing.every(p => isOldLand("overworld", ...p.key.split("/")[0].split(",").map(Number))), "ihr Land gilt als alt");
  ok(standing.every(p => !p.turn), "nichts davon ist gedreht");
  // --- was steht, steht noch: die Blöcke, die ein Bauwerk ausmachen, sind an ihrem Platz
  for (const place of standing.filter(p => p.marks().length).slice(0, 3)) {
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
    const real = await realize(place);
    ok(real?.standing && !real.turn, `${told.kind} in Land von 1.0.3: der Bauhof hat es gebaut (${real?.standing ? `${real.x},${real.y},${real.z}` : "nein"})`);
    ok(steps.some(s => s.startsWith("nicht vom Generator")), `${told.kind}: vorher nachgesehen`);
    if (promised >= 2) break;
  }
  say(`${promised} Orte in Land von 1.0.3 versprochen und gebaut`);
  // --- das längst Versprochene
  for (const kind of ["seal_circle", "nature_dragon_lair"]) {
    const place = placesNear(dimension, { x: 0, z: 0 }, 9000, kind, true)[0];
    if (!ok(place, `${kind} ist vorgemerkt`)) continue;
    const before = [place.x, place.z], real = await realize(place);
    ok(real?.standing, `${kind} entsteht (${before} -> ${real && [real.x, real.y, real.z]})`);
  }
  // --- neues Land
  for (const kind of ["crypt", "graveyard", "dungeon"]) {
    const place = await nearest(kind, dimension, { x: -6000, y: 64, z: 5000 });
    if (!ok(place && byGenerator(kind) && place.entry.g, `${kind} in neuem Land: vorhergesagt`)) continue;
    const real = await realize(place);
    ok(real?.standing && real.id === place.id && !real.entry.g, `${kind} in neuem Land: der Weltgenerator hat es gesetzt (${real && [real.x, real.y, real.z, real.turn]})`);
  }
  // --- nirgends steht eins im anderen
  const now = placesNear(dimension, { x: 0, z: 0 }, 12000).filter(p => !["t"].includes(p.key.split("/")[1])), clash = [];
  for (const [i, a] of now.entries()) for (const b of now.slice(i + 1)) if (a.box.x0 <= b.box.x1 && a.box.x1 >= b.box.x0 && a.box.z0 <= b.box.z1 && a.box.z1 >= b.box.z0) clash.push(`${a.kind} ${a.key} – ${b.kind} ${b.key}`);
  ok(!clash.length, `Überschneidungen: ${clash.join("; ")}`);
  ok(hasOldLand(), "die Welt weiß, dass sie alt ist");
  watchBuilding(undefined);
}, { seconds: 700 });
