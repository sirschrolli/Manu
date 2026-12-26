// Ein Haus auf einer Anhöhe, die Tür vom Tal abgewandt: Stufen vor der Tür helfen da nicht. Die Leute treten einen Pfad hinauf (und kommen auf ihm auch wieder
// hinunter), rühren aber weder das Haus an noch eine Mauer, eine Hecke oder einen Graben, die jemand um seine Siedlung gezogen hat – dann werden sie lieber hinübergesetzt.
import { lead } from "../core/mind.js";
import { job } from "../core/time.js";
import { dist } from "../core/vec.js";
import { RUN, changed, standNear, tally } from "../core/walk.js";
import { doubts, laid, reach, seen } from "../town/doorsteps.js";
import { besideBed } from "../town/people.js";
import { bounds, planOf, spot } from "../town/plans.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise } from "./lib/siedlung.js";

probe("town_trail", async ({ ok, player, dimension, at, wait }) => {
  const R = 24, say = text => console.warn(`[KAW] ${text}`);
  dimension.runCommand(`tickingarea add circle ${at.x} 0 ${at.z} 3 kaw_pfad true`);
  await wait(40);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 40, z: at.z + 0.5 } });
  me.runCommand("effect @s slow_falling infinite 1 true");
  const fill = (x0, y0, z0, x1, y1, z1, id) => {
    for (let y = y0; y <= y1; y++) for (const [a, b] of [[x0, Math.min(x1, 0)], [Math.max(x0, 1), x1]]) for (const [c, d] of [[z0, Math.min(z1, 0)], [Math.max(z0, 1), z1]]) if (a <= b && c <= d) dimension.runCommand(`fill ${at.x + a} ${at.y + y} ${at.z + c} ${at.x + b} ${at.y + y} ${at.z + d} ${id}`);
  };
  const ring = (r, wide, y0, y1, id) => {
    fill(-r, y0, -r, r, y1, -r + wide - 1, id), fill(-r, y0, r - wide + 1, r, y1, r, id), fill(-r, y0, -r, -r + wide - 1, y1, r, id), fill(r - wide + 1, y0, -r, r, y1, r, id);
  };
  const town = newTown(me, dimension, { x: at.x, y: at.y + 60, z: at.z }, "Pfaddorf");
  const cells = function* (r, low, high) { for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) for (let y = low; y <= high; y++) yield { x: at.x + x, y: at.y + y, z: at.z + z }; };
  /** Land, Haus `up` Blöcke über dem Tal, und einer, der vom Tal ins Bett will: { there, moved, made, broken } */
  const evening = async (up, shape) => {
    fill(-R, -9, -R, R, -2, R, "dirt"), fill(-R, -1, -R, R, -1, R, "grass_block"), fill(-R, 0, -R, R, 20, R, "air");
    shape();
    const b = await raise(town, { type: "house", d: 8, r: 0, at: [at.x, at.y + up, at.z] }, wait), box = bounds(b), p = planOf(b);
    for (const cell of cells(R, -9, 14)) changed(dimension, cell);
    await wait(2);
    // (Gras vergeht unter einem Hügel und wächst anderswo nach: Das zählt nicht)
    const look = c => dimension.getBlock(c).typeId.replace("grass_block", "dirt"), before = new Map([...cells(R, -8, 12)].map(c => [c, look(c)]));
    const bed = p.beds.map(one => besideBed(dimension, spot(b, one))).find(Boolean), goal = Number.isInteger(bed.x) ? { x: bed.x + 0.5, y: bed.y, z: bed.z + 0.5 } : bed;
    const start = standNear(dimension, { x: at.x, y: at.y, z: at.z + 21 }, { to: 2, up: 2, down: 2 }), entity = dimension.spawnEntity("kingdomsatwar:citizen", start), sum = () => tally.jumps + tally.hops;
    lead(entity);
    seen.clear();
    const jumps = sum(), steps = laid.length;
    doubts.tell = text => say(`  ${text.replace(/-?\d+ -?\d+ -?\d+/, p => p.split(" ").map((n, i) => n - [at.x, at.y, at.z][i]).join(" "))}`);
    const walk = to => new Promise(done => job((function* () { done(yield* reach({ entity, town, pace: 1 }, to, { speed: RUN * 1.4, reach: 1, patience: 500 })); })(), "Probe"));
    const there = await walk(goal) && dist(entity.location, goal) < 2.5, moved = sum() - jumps, made = laid.slice(steps);
    // und morgens wieder hinunter
    doubts.tell = undefined;
    const back = there && !moved && await walk(start) && dist(entity.location, start) < 2.5, again = sum() - jumps - moved;
    const touched = [...before].filter(([c, id]) => look(c) !== id && !/_door$/.test(id)), inHouse = touched.filter(([c]) => c.x >= box.x0 && c.x <= box.x1 && c.z >= box.z0 && c.z <= box.z1);
    if (made.length && !up) for (const z of [-10, -9, -8, -7, -6, -4]) say(`  Schnitt z ${z}: ${[3, 2, 1, 0].map(y => [11, 12, 13, 14, 15, 16, 17, 18].map(x => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).typeId.slice(10, 14)).join(" ")).join(" | ")}`);
    entity.remove();
    town.buildings.length = 0;
    return { there, moved, made, back, again, touched, inHouse };
  };
  const hill = await evening(4, () => (fill(-14, 0, -20, 14, 2, 13, "dirt"), fill(-14, 3, -20, 14, 3, 13, "grass_block")));
  say(`Pfad: Anhöhe: ${JSON.stringify({ ...hill, touched: hill.touched.map(([c, id]) => `${c.x - at.x} ${c.y - at.y} ${c.z - at.z} ${id.slice(10)}`).join(", ") })}`);
  ok(hill.there && !hill.moved, `Haus auf der Anhöhe: angekommen ${hill.there}, versetzt ${hill.moved}`);
  ok(hill.made.some(line => /^Pfad/.test(line)), `es gibt einen Pfad (${hill.made.join("; ") || "nichts angelegt"})`);
  ok(hill.back && !hill.again, `wieder hinunter: ${hill.back}, versetzt ${hill.again}`);
  ok(!hill.inHouse.length && hill.touched.length > 0 && hill.touched.length <= 28, `${hill.touched.length} Blöcke Erde bewegt, ${hill.inHouse.length} auf dem Grund des Hauses`);
  for (const [name, shape] of [["Mauer", () => ring(15, 1, 0, 2, "stone")], ["dicker Wall", () => ring(16, 3, 0, 2, "dirt")], ["Graben", () => ring(17, 3, -6, -1, "air")], ["Hecke", () => ring(15, 1, 0, 1, 'oak_leaves ["persistent_bit"=true]')]]) {
    const { there, moved, made, touched } = await evening(0, shape);
    ok(!touched.length, `${name} bleibt ganz (${touched.length} Blöcke verändert; ${made.join("; ") || "nichts angelegt"})`);
    ok(there && moved === 1, `${name}: er wird hinübergesetzt (da ${there}, versetzt ${moved})`);
  }
  endTown(town);
  fill(-R, -9, -R, R, 20, R, "air");
  fill(-R, -1, -R, R, -1, R, "stone");
  dimension.runCommand("tickingarea remove kaw_pfad");
}, { seconds: 360 });
