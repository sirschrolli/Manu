// Eine Welt von früher endet mitten in einem Bauwerk, das der Weltgenerator dieser Fassung setzt: Es fehlt ein Stück, einmal ohne, einmal mit dem Anker. Der Bauhof
// baut es nach, sobald niemand hinsieht, gedreht wie der Rest. (Hat dort schon jemand gebaut: bewohnt.js)      VORHER=v103 AKTE=1.0.3 TESTS=angeschnitten … 700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { foretell } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { CELL, cellPlaces, hasOpenRim, Place, pretend } from "../../world/places.js";
import { marksOf, stands } from "../../world/torn.js";
import { outline } from "../lib/generator.js";
import { awake } from "../lib/wach.js";

const say = text => console.warn(`[KAW] MESS ${text}`), cell = v => Math.floor(v / CELL);
/** Art, ein Punkt in seinem Feld, wo er steht, wenn er hinsieht (auf der Seite des neuen Landes); „1“: In diesem Feld war schon die ältere Fassung (das Übliche am
 *  Rand des erkundeten Landes) */
const CASES = [["aqueduct", 4192, 2688, [4216, 2688], "0"], ["robber_castle", 2592, 3904, [2632, 3904], "1"]];

probe("Angeschnittene Bauwerke", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), steps = [], go = awake(me);
  watchBuilding(text => steps.push(text));
  for (const [kind, x, z, [px, pz], state] of CASES) {
    const cx = cell(x), cz = cell(z), told = await work(foretell(dimension, "land", cx, cz, { old: true }), "Vorhersage");
    pretend("overworld", cx, cz, state);
    if (!ok(told?.kind === kind, `${kind}: vorhergesagt (${told?.kind})`)) continue;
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
  go.end();
  watchBuilding(undefined);
}, { seconds: 640 });
