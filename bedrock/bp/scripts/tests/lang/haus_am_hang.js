// Kommt man in jeden Bau der eigenen Siedlung auch am Hang zu Fuß hinein? Jeder Entwurf steht einmal zwei Blöcke über dem Land und einmal zwei Blöcke tief im
// Hang; jemand geht von draußen zu seinem Bett, an seinen Arbeitsplatz, zur Truhe. Versetzt werden darf niemand. Läuft nur, wenn man sie nennt: --proben haus_am_hang
import { lead } from "../../core/mind.js";
import { job } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { RUN, changed, standNear, tally } from "../../core/walk.js";
import { doubts, laid, reach, seen } from "../../town/doorsteps.js";
import { besideBed } from "../../town/people.js";
import { bounds, designs, planOf, spot, turn } from "../../town/plans.js";
import { BUILDINGS, BUILDING_IDS } from "../../town/types.js";
import { probe } from "../lib/probe.js";
import { endTown, newTown, raise } from "../lib/siedlung.js";

/** Welche Bauten, und welche ihrer Entwürfe nur gespiegelt sind (die sparen wir uns) */
const TYPES = { field: [], mine: [], lumber_hut: [], market: [], smithy: [4], tavern: [3], glassworks: [2], map_house: [], storehouse: [4], house: [9, 10, 11, 12, 13], townhouse: [6, 7, 8], inn: [2], barracks: [], throne_hall: [] };
const say = text => console.warn(`[KAW] ${text}`), round = p => `${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)}`;

probe("haus_am_hang", async ({ ok, player, dimension, at, wait }) => {
  const R = 24, HIGH = 22;
  dimension.runCommand(`tickingarea add circle ${at.x} 0 ${at.z} 4 kaw_hang true`);
  await wait(40);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 40, z: at.z + 0.5 } });
  me.runCommand("effect @s slow_falling infinite 1 true");
  const layer = (y, id) => {
    for (const [x0, x1] of [[-R, 0], [1, R]]) for (const [z0, z1] of [[-R, 0], [1, R]]) dimension.runCommand(`fill ${at.x + x0} ${y} ${at.z + z0} ${at.x + x1} ${y} ${at.z + z1} ${id}`);
  };
  const town = newTown(me, dimension, { x: at.x, y: at.y + 60, z: at.z }, "Hangdorf"), kaputt = [];
  let tried = 0, stairs = 0;
  for (const [type, twins] of Object.entries(TYPES).filter(([one]) => BUILDING_IDS.includes(one))) for (const d of designs(type).filter(n => !twins.includes(n))) for (const [name, floor, land] of [["über dem Land", 2, 0], ["im Hang", 0, 2]]) {
    for (let y = -1; y <= HIGH; y++) layer(at.y + y, y < land - 1 ? "dirt" : y === land - 1 ? "grass_block" : "air");
    layer(at.y - 2, "stone");
    const b = await raise(town, { type, d, r: tried % 4, at: [at.x, at.y + floor, at.z] }, wait), p = planOf(b), box = bounds(b);
    // (was eben noch dort stand, weiß die Wegsuche fünf Sekunden lang – hier soll sie gleich neu hinsehen)
    for (let x = -R; x <= R; x++) for (let z = -R; z <= R; z++) for (let y = -2; y <= 13; y++) changed(dimension, { x: at.x + x, y: at.y + y, z: at.z + z });
    await wait(2);
    const beds = p.beds.map(bed => besideBed(dimension, spot(b, bed))).filter(Boolean), work = p.at.shaft_entry ?? p.work, chest = BUILDINGS[type].jobs && p.chest && standNear(dimension, spot(b, p.chest), { from: 1, to: 2, up: 1, down: 2 });
    const goals = [["Arbeitsplatz", work && { ...spot(b, work) }], ["Bett", beds.at(-1)], ["Truhe", chest]].filter(([, goal]) => goal).map(([what, g]) => [what, Number.isInteger(g.x) ? { x: g.x + 0.5, y: g.y, z: g.z + 0.5 } : g]);
    const [ox, oz] = turn(b.r, p.door?.[0] ?? 0, (p.door?.[2] ?? -8) - 9), start = standNear(dimension, { x: b.at[0] + ox, y: at.y + land, z: b.at[2] + oz }, { to: 3, up: 3, down: 3 });
    if (!goals.length || !start) { say(`${type}/${d} ${name}: ${goals.length ? "kein Platz davor" : "nichts drinnen"}`); continue; }
    // alle zugleich: einer ins Bett, einer an die Arbeit, einer zur Truhe
    seen.clear();                                                         // (hier steht jedes Mal ein anderes Haus an derselben Stelle)
    const before = tally.jumps + tally.hops, steps = laid.length, doubt = [];
    doubts.tell = text => doubt.push(text);
    const walkers = goals.map(([what, goal]) => {
      const entity = dimension.spawnEntity("kingdomsatwar:citizen", start);
      lead(entity);
      return { what, goal, entity };
    });
    await wait(4);
    await Promise.race([Promise.all(walkers.map(async one => (one.there = await new Promise(done => job((function* () { done(yield* reach({ entity: one.entity, town, pace: 1 }, one.goal, { speed: RUN * 1.4, reach: 1, patience: 400 })); })(), "Probe"))))), wait(900)]);
    doubts.tell = undefined;
    const made = laid.slice(steps), jumps = tally.jumps + tally.hops - before;
    tried += walkers.length;
    stairs += made.length;
    for (const { what, goal, entity, there } of walkers) if (!there || dist(entity.location, goal) > 2.5) kaputt.push(`${type}/${d} ${name}, ${what}: ${there}, steht ${round(entity.location)}, Ziel ${round(goal)}`);
    if (jumps) kaputt.push(`${type}/${d} ${name}: ${jumps}-mal versetzt; Ziele ${walkers.map(w => `${w.what} ${round(w.goal)}`).join(", ")}; Bau ${b.at} r ${b.r} Kasten ${box.x0}..${box.x1} ${box.z0}..${box.z1}; ${made.join(", ") || "keine Stufen"}; ${doubt.join(" | ").slice(0, 500)}`);
    for (const { entity } of walkers) entity.remove();
    town.buildings.length = 0;
  }
  say(`${tried} Wege, ${stairs}-mal Stufen angelegt, ${kaputt.length}-mal ging es nicht zu Fuß`);
  for (const line of kaputt.slice(0, 60)) say(`Hang: ${line}`);
  ok(!kaputt.length, `${kaputt.length}-mal ging es nicht zu Fuß (${tried} Wege)`);
  endTown(town);
  for (let y = -2; y <= HIGH; y++) layer(at.y + y, "air");
  dimension.runCommand("tickingarea remove kaw_hang");
}, { seconds: 1650 });
