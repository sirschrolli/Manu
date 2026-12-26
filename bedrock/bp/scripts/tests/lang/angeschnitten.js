// Eine Welt von früher endet mitten in einem Bauwerk, das der Weltgenerator dieser Fassung setzt: Es fehlt ein Stück, einmal ohne, einmal mit dem Anker. Der Bauhof
// baut es nach, sobald niemand hinsieht, gedreht wie der Rest. (Hat dort schon jemand gebaut: bewohnt.js)      VORHER=v103 AKTE=1.0.3 TESTS=angeschnitten … 700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly } from "../../world/climate.js";
import { foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { decided, decision, levelOf } from "../../world/borders.js";
import { CELL, cellPlaces, enter, hasOpenRim, Place, pretend, strike } from "../../world/places.js";
import { glimpse, marksOf, stands } from "../../world/torn.js";
import { outline } from "../lib/generator.js";
import { awake } from "../lib/wach.js";

const say = text => console.warn(`[KAW] MESS ${text}`), cell = v => Math.floor(v / CELL);
/** Land aus der älteren Fassung, von x, z bis x, z: vom Pionier (tools/strecke/pionier: LANDS und CUTS) – oder jeder zweite Streifen einer Gegend (tools/strecke/streifen.js) */
const STRIPES = Array.from({ length: 12 }, (_, i) => [-1536 + i * 128, -1536, -1536 + i * 128 + 63, -1]);
let LANDS = [[4096, 2608, 4175, 2767], [2496, 3840, 2591, 3967], ...[[3072, 3072], [3584, 3072], [3072, 3584], [3584, 3584]].map(([x, z]) => [x - 32, z - 32, x + 223, z + 223])], CASES = 2;
/** Was die heutige Lostabelle an ihren Rändern setzt: Bauwerke, die teils in altem, teils in neuem Land lägen: { cx, cz, told, side: wo er steht, wenn er hinsieht } */
function* onEdges(dimension) {
  const out = [], seen = new Set();
  for (const [x0, z0, x1, z1] of LANDS) {
    for (let cx = cell(x0) - 1; cx <= cell(x1) + 1; cx++) for (let cz = cell(z0) - 1; cz <= cell(z1) + 1; cz++) {
      if (seen.has(`${cx},${cz}`)) continue;
      const told = yield* foretell(dimension, "land", cx, cz, { old: true }), b = told?.box;
      if (!told?.natural) continue;
      let old = 0, all = 0;
      for (let a = b.x0 >> 4; a <= b.x1 >> 4; a++) for (let c = b.z0 >> 4; c <= b.z1 >> 4; c++) {
        all++;
        if (LANDS.some(l => a * 16 + 15 >= l[0] && a * 16 <= l[2] && c * 16 + 15 >= l[1] && c * 16 <= l[3])) old++;
      }
      if (!old || old === all) continue;
      seen.add(`${cx},${cz}`);
      const mx = (b.x0 + b.x1) / 2, mz = (b.z0 + b.z1) / 2;
      out.push({ cx, cz, told, side: [mx + Math.sign(mx - (x0 + x1) / 2) * 24, mz], part: `${old} von ${all} Chunks alt` });
    }
  }
  return out;
}

probe("Angeschnittene Bauwerke", async ({ ok, equal, player, dimension, wait }) => {
  if (world.getDynamicProperty("kawprobe:streifen")) LANDS = STRIPES;
  const { me } = await player({ mode: "Creative" }), steps = [], go = awake(me);
  watchBuilding(text => steps.push(text));
  const edges = await eagerly(work(onEdges(dimension), "Vorhersage"));
  say(`am Rand des alten Landes: ${edges.map(e => `${e.told.kind} ${e.told.x},${e.told.z} (${e.part})`).join("; ")}`);
  ok(edges.length >= CASES, `genug zu prüfen (${edges.length})`);
  // („1“: In diesem Feld war schon die ältere Fassung – das Übliche am Rand des erkundeten Landes)
  for (const [i, { cx, cz, told, side: [px, pz] }] of edges.slice(0, CASES).entries()) {
    const { kind } = told;
    pretend("overworld", cx, cz, `${i % 2}`);
    const find = () => [...cellPlaces("overworld", cx, cz)].find(place => place.kind === kind);
    await go({ x: px, y: 160, z: pz });
    for (let i = 0; i < 40 && !(find()?.standing && find().entry.f?.[0] !== 1 && find().entry.c); i++) await wait(20);
    const place = find();
    // (welche Chunks sind da, und wo steht etwas davon?)
    const shape = place ?? new Place("overworld", `${cx},${cz}`, { k: kind, v: told.variant, p: [told.x, 64, told.z], q: told.q, s: 2 }), seen = await work(marksOf(shape), "Spuren");
    say(`${kind} bei ${told.x},${told.z} q${told.q} Kasten ${JSON.stringify(told.box)}: ${[...seen].map(([key, list]) => `${key} ${stands(dimension, list)?.toFixed(2) ?? "–"}`).join("; ")}; ${steps.slice(-6).join(" | ")}`);
    if (!ok(place?.standing, `${kind}: eingetragen`)) continue;
    say(`${kind}: ${place.x},${place.y},${place.z} q${place.turn}; fehlt in ${place.entry.c}; noch offen ${JSON.stringify(place.entry.f)}`);
    // einmal ringsum, damit jeder Chunk an der Reihe war
    for (const [a, b] of [[place.box.x0, place.box.z0], [place.box.x1, place.box.z0], [place.box.x1, place.box.z1], [place.box.x0, place.box.z1]]) {
      await go({ x: a, y: 160, z: b });
      await wait(60);
    }
    ok(find().entry.c?.length > 0, `${kind}: Es fehlt ein Stück (${find().entry.c})`);
    if (find().people().length) equal(find().entry.s, 2, `${kind}: niemand zieht ein, solange es halb ist`);
    // --- fort, in Sichtweite des Bauhofs, aber nicht vor seiner Baustelle
    steps.length = 0;
    await go({ x: place.box.x1 + 130, y: 160, z: pz });
    for (let i = 0; i < 150 && find().entry.c?.length; i++) await wait(20);
    say(`${kind}: ${steps.filter(step => /baue nach|nachgebaut|bleibt|passt|setze/.test(step)).join(" | ")}`);
    if (!ok(!find().entry.c?.length, `${kind}: nachgebaut`)) continue;
    // --- zurück: Ist jetzt alles da?
    await go({ x: px, y: 160, z: pz });
    const b = place.box;
    await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
      for (let i = 0; i < 30 && find().entry.f; i++) await wait(20);
      const marks = await work(marksOf(place), "Spuren"), shares = [...marks].map(([key, list]) => [key, stands(dimension, list)]);
      ok(shares.every(([, share]) => share >= 0.9), `${kind}: jeder Chunk steht (${shares.filter(([, share]) => !(share >= 0.9)).map(([key, share]) => `${key}: ${share}`)})`);
      for (const line of await work(outline(dimension, find()), "Vergleich")) say(`${kind}: ${line}`);
    }, "probe");
    for (let i = 0; i < 30 && find().entry.s < 3 && find().people().length; i++) await wait(20);
    // (der Rand erledigter Felder hat beim Bauhof die geringste Eile)
    for (let i = 0; i < 60 && hasOpenRim("overworld", cx, cz); i++) await wait(20);
    ok(!hasOpenRim("overworld", cx, cz), `${kind}: das Feld ist geprüft`);
    ok(!find().people().length || find().entry.s === 3, `${kind}: jetzt ziehen die Bewohner ein (${find().people().length})`);
  }
  // --- Steht in altem Land schon etwas vom Bauhof, in das es hineinmüsste, bliebe es für immer halb: Dann weicht es ganz (borders.js)
  const far = edges.slice(CASES).find(({ told }) => edges.slice(0, CASES).every(e => Math.hypot(e.told.x - told.x, e.told.z - told.z) > 700));
  if (ok(far, "ein drittes Bauwerk am Rand, weit genug von den anderen")) {
    const { cx, cz, told } = far, b = told.box, spots = [];
    await go({ x: told.x + 1500, y: 160, z: told.z });
    for (let x = b.x0; x <= b.x1; x += 8) for (let z = b.z0; z <= b.z1; z += 8) if (LANDS.some(l => x >= l[0] + 4 && x <= l[2] - 4 && z >= l[1] + 4 && z <= l[3] - 4)) spots.push([x, z]);
    const [x, z] = spots[spots.length >> 1] ?? [b.x0, b.z0], rival = enter("overworld", cx, cz, { k: "witch_tree", v: 0, p: [x, 64, z], s: 2 }, "b");
    steps.length = 0;
    pretend("overworld", cx, cz, "1");
    await decided(dimension, cx, cz);
    say(`${told.kind} ${told.x},${told.z} neben einem Bauwerk des Bauhofs: ${steps.filter(step => /^(Rand|Rest|im Rest)/.test(step)).join(" | ")}`);
    ok(decision(cx, cz, "land") === 2, `${told.kind}: weicht (${decision(cx, cz, "land")})`);
    await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
      await wait(20);
      const [level, range] = await work(levelOf(dimension, told), "Spuren"), shape = new Place("overworld", `${cx},${cz}`, { k: told.kind, v: told.variant, p: [told.x, level, told.z], q: told.q, s: 2 });
      const lift = await work(glimpse(shape, await work(marksOf(shape), "Spuren"), new Set(), range), "Spuren");
      ok(lift === undefined, `${told.kind}: nichts ist übrig (${lift})`);
      ok(![...cellPlaces("overworld", cx, cz)].some(place => place.kind === told.kind && place.standing), `${told.kind}: steht nicht mehr im Verzeichnis`);
    }, "probe");
    strike("overworld", cx, cz, rival.key.split("/")[1]);
  }
  go.end();
  watchBuilding(undefined);
}, { seconds: 800 });
