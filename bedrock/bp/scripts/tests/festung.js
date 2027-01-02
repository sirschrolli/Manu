// Minecrafts Festung mit dem Endportal: In neuem Land bleibt von ihr nichts übrig (world/fort.js), und wo schon jemand war, bleibt sie ganz.
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { hold, tally } from "../world/mines.js";
import { work } from "../world/pace.js";
import { CELL, settle } from "../world/places.js";
import { FORT_REACH, fortHere, fortIn, fortNear, oldLand } from "../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), MARK = "kingdomsatwar:mine_mark";
const WALLS = ["stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "infested_stone_bricks", "infested_mossy_stone_bricks", "infested_cracked_stone_bricks", "end_portal_frame", "bookshelf", "iron_bars", "iron_door", "wooden_door",
  "stone_button", "ladder", "torch", "web", "oak_planks", "oak_fence", "stone_brick_stairs", "stone_stairs", "smooth_stone_slab", "smooth_stone_double_slab", "mob_spawner", "chest", "cobblestone", "smooth_stone"].map(id => `minecraft:${id}`);
/** Zählt Chunk für Chunk: { Summe je Art, Kasten, Chunks mit Mauerwerk } */
async function census(d, x0, z0, x1, z1, wait) {
  const sum = {}, box = { x0: 1e9, y0: 1e9, z0: 1e9, x1: -1e9, y1: -1e9, z1: -1e9 }, chunks = new Set();
  for (let x = x0; x <= x1; x += 16) {
    for (let z = z0; z <= z1; z += 16) for (let y = -63; y <= 80; y += 36) {
      for (const at of d.getBlocks(new BlockVolume({ x, y, z }, { x: x + 15, y: y + 35, z: z + 15 }), { includeTypes: WALLS }, true).getBlockLocationIterator()) {
        const id = d.getBlock(at)?.typeId.slice(10) ?? "nichts";
        sum[id] = (sum[id] ?? 0) + 1;
        if (!/stone_bricks|portal/.test(id)) continue;
        chunks.add(`${x >> 4} ${z >> 4}`);
        for (const axis of ["x", "y", "z"]) (box[`${axis}0`] = Math.min(box[`${axis}0`], at[axis])), (box[`${axis}1`] = Math.max(box[`${axis}1`], at[axis]));
      }
    }
    await wait(1);
  }
  return { sum, box, chunks };
}
/** Ein Stück Boden aus Mauerwerk mit drei Blöcken Luft darüber und ringsum */
async function hall(d, { cx, cz }, wait) {
  for (let y = -60; y < 60; y++) {
    for (let x = cx * 16 - 16; x < cx * 16 + 32; x += 2) for (let z = cz * 16 - 16; z < cz * 16 + 32; z += 2) {
      if (!/stone_bricks$/.test(d.getBlock({ x, y, z })?.typeId ?? "")) continue;
      if ([[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]].every(([a, b]) => [1, 2].every(up => d.getBlock({ x: x + a, y: y + up, z: z + b })?.isAir))) return { x, y, z };
    }
    await wait(1);
  }
  return undefined;
}
const masonry = sum => Object.entries(sum).reduce((n, [id, v]) => n + (/stone_bricks|portal|bookshelf|iron/.test(id) ? v : 0), 0);

probe("Festung mit dem Endportal", async ({ ok, equal, player, wait }) => {
  const d = world.getDimension("overworld"), all = [];
  for (let rx = -4; rx <= 4; rx++) for (let rz = -4; rz <= 4; rz++) if (fortIn(rx, rz)) all.push(fortIn(rx, rz));
  all.sort((a, b) => Math.hypot(a.cx, a.cz) - Math.hypot(b.cx, b.cz));
  say(`Samen ${world.seed}: Festungen bei ${all.slice(0, 6).map(f => `${f.cx * 16 + 2} ${f.cz * 16 + 2}`).join(" | ")}`);
  const [first, second] = all, load = (name, { cx, cz }, r) => world.tickingAreaManager.createTickingArea(name, { dimension: d, from: { x: (cx - r) * 16, y: 0, z: (cz - r) * 16 }, to: { x: (cx + r) * 16 + 15, y: 0, z: (cz + r) * 16 + 15 } });
  const at = fort => [(fort.cx - 6) * 16, (fort.cz - 6) * 16, (fort.cx + 6) * 16 + 15, (fort.cz + 6) * 16 + 15];
  // erst, wie sie dasteht (die Merksteine warten)
  hold.on = true;
  // (der Bauhof hält vielleicht noch Land für die Probe davor: Mehr als 300 Chunks gibt das Spiel keinem)
  const { tickingAreaManager: manager } = world;
  for (let i = 0; i < 90 && manager.maxChunkCount - manager.chunkCount < 13 * 13; i++) await wait(10);
  await load("festung", first, 6);
  await wait(60);
  const before = await census(d, ...at(first), wait);
  say(`vorher: ${before.chunks.size} Chunks, Kasten ${JSON.stringify(before.box)}, ${JSON.stringify(before.sum)}`);
  ok(masonry(before.sum) > 800, `Bei ${first.cx * 16} ${first.cz * 16} steht keine Festung: ${JSON.stringify(before.sum)}`);
  hold.on = false;
  const waiting = () => {
    let n = 0;
    for (let cx = first.cx - 6; cx <= first.cx + 6; cx++) for (let cz = first.cz - 6; cz <= first.cz + 6; cz++) if (d.getBlock({ x: cx * 16 + 8, y: -64, z: cz * 16 + 8 })?.typeId === MARK) n++;
    return n;
  };
  const start = Date.now();
  for (let i = 0; i < 160 && waiting(); i++) await wait(20);
  equal(waiting(), 0, "Merksteine übrig");
  const after = await census(d, ...at(first), wait);
  say(`nachher (${Math.round((Date.now() - start) / 1000)} s): ${JSON.stringify(after.sum)}, geräumt ${tally.forts}`);
  equal(masonry(after.sum), 0, `Mauerwerk übrig in ${[...after.chunks].join(", ")}: ${JSON.stringify(after.sum)}`);
  world.tickingAreaManager.removeTickingArea("festung");
  await wait(20);
  // eine, die schon im erkundeten Land liegt, bleibt
  if (!ok(second, "nur eine Festung im Umkreis")) return;
  const far = fortNear(second.cx + FORT_REACH + 1, second.cz), near = fortNear(second.cx + FORT_REACH, second.cz - FORT_REACH);
  equal([far === undefined, near?.key], [true, second.key], "fortNear");
  const [x, z] = [second.cx * 16, second.cz * 16];
  settle("overworld", Math.floor((x + 130) / CELL), Math.floor(z / CELL));
  await wait(200);
  await work(oldLand(), "Probe");
  equal([fortHere(d, second.cx, second.cz), fortHere(d, first.cx, first.cz)], [false, true], "fortHere: erkundet bleibt, neu verschwindet");
  await load("festung", second, 2);
  await wait(400);
  const kept = await census(d, x - 32, z - 32, x + 47, z + 47, wait);
  say(`erkundet: ${JSON.stringify(kept.sum)}`);
  ok(masonry(kept.sum) > 300, `Eine schon erkundete Festung ist angetastet: ${JSON.stringify(kept.sum)}`);
  world.tickingAreaManager.removeTickingArea("festung");
  await wait(20);
  // steht schon jemand darin, wenn ihr Land zum ersten Mal lebt, bleibt sie auch – und er wird nicht eingemauert
  const third = all[2], { me } = await player({ mode: "Creative" });
  hold.on = true;
  await load("festung", third, 2);
  await wait(60);
  const floor = await hall(d, third, wait);
  if (!ok(floor, "In der dritten Festung ist kein Gang zu finden")) return;
  me.teleport({ x: floor.x + 0.5, y: floor.y + 1, z: floor.z + 0.5 });
  await wait(20);
  hold.on = false;
  await wait(500);
  const head = d.getBlock({ x: floor.x, y: floor.y + 1, z: floor.z }), lived = await census(d, third.cx * 16 - 32, third.cz * 16 - 32, third.cx * 16 + 47, third.cz * 16 + 47, wait);
  say(`er steht darin bei ${floor.x} ${floor.y + 1} ${floor.z}: ${head?.typeId}, ${JSON.stringify(lived.sum)}`);
  ok(head?.isAir && masonry(lived.sum) > 300 && !fortHere(d, third.cx, third.cz), `Wer schon darin steht, steht in ${head?.typeId}: ${JSON.stringify(lived.sum)}`);
  world.tickingAreaManager.removeTickingArea("festung");
}, { seconds: 360 });
