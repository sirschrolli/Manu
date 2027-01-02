// Grundlagen für world/slate.js: Was macht eine leere Struktur mit unberührten Stellen, was kostet es, eine ganze Säule auf einmal zu setzen, und was wird
// dabei aus Wasser, Seegras, Sand, Schnee und Kelp?   TESTS=kladde … 300
import { BlockPermutation, BlockVolume, StructureSaveMode, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { SITES } from "../../world/generated/sites.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const P = (id, states) => BlockPermutation.resolve(id.includes(":") ? id : `minecraft:${id}`, states);
let n = 0;
const blank = size => world.structureManager.createEmpty(`kaw:kladde_${++n}`, size, StructureSaveMode.Memory);
const time = (name, times, fn) => {
  const from = Date.now();
  for (let i = 0; i < times; i++) fn(i);
  const took = Date.now() - from;
  say(`${name}: ${times}× in ${took} ms = ${((took * 1000) / times).toFixed(1)} µs`);
  return took;
};
/** Die nächsten Ticks: Wie lange dauert jeder (was das Spiel danach noch rechnet)? */
async function after(name, ticks = 12) {
  const gaps = [];
  for (let i = 0, last = Date.now(); i < ticks; i++) {
    await system.waitTicks(1);
    gaps.push(Date.now() - last);
    last = Date.now();
  }
  say(`  danach (${name}): ${gaps.join(" ")} ms`);
}
const what = b => (b ? `${b.typeId.replace("minecraft:", "")}${b.isWaterlogged ? "+wasser" : ""}` : "–");

probe("Kladde", async ({ ok, equal, dimension, wait }) => {
  const STONE = P("stone"), DIRT = P("dirt"), AIR = P("air"), WATER = P("water"), SAND = P("sand"), GRASS = P("grass_block"), GLASS = P("glass");
  dimension.setBlockPermutation({ x: 0, y: 121, z: 0 }, STONE);
  dimension.setBlockPermutation({ x: 1, y: 121, z: 0 }, STONE);
  say(`dasselbe Objekt? aufgelöst ${P("stone") === P("stone")}, aus der Welt ${dimension.getBlock({ x: 0, y: 121, z: 0 }).permutation === dimension.getBlock({ x: 1, y: 121, z: 0 }).permutation}, Welt und aufgelöst ${dimension.getBlock({ x: 0, y: 121, z: 0 }).permutation === P("stone")}`);
  const manager = world.structureManager, X = -32, Z = 16, Y = 150, at = (x, y, z) => dimension.getBlock({ x: X + x, y: Y + y, z: Z + z });
  const box = (x0, y0, z0, x1, y1, z1, p) => dimension.fillBlocks(new BlockVolume({ x: X + x0, y: Y + y0, z: Z + z0 }, { x: X + x1, y: Y + y1, z: Z + z1 }), p);
  // 1. unberührte Stellen
  box(0, 0, 0, 15, 7, 15, STONE);
  let s = blank({ x: 16, y: 8, z: 16 });
  s.setBlockPermutation({ x: 1, y: 1, z: 1 }, DIRT);
  s.setBlockPermutation({ x: 2, y: 7, z: 2 }, AIR);
  s.setBlockPermutation({ x: 3, y: 7, z: 3 }, WATER);
  manager.place(s, dimension, { x: X, y: Y, z: Z });
  const seen = new Map();
  for (let x = 0; x < 16; x++) for (let y = 0; y < 8; y++) for (let z = 0; z < 16; z++) seen.set(at(x, y, z).typeId, (seen.get(at(x, y, z).typeId) ?? 0) + 1);
  equal(Object.fromEntries(seen), { "minecraft:stone": 2045, "minecraft:dirt": 1, "minecraft:air": 1, "minecraft:water": 1 }, "nur drei Stellen geändert");
  manager.delete(s);
  // 2. was es kostet
  const air = () => { for (let y = 0; y < 64; y += 16) box(0, y, 0, 15, y + 15, 15, AIR); };
  air();
  await wait(5);
  time("createEmpty 16×64×16", 20, () => manager.delete(blank({ x: 16, y: 64, z: 16 })));
  s = blank({ x: 16, y: 64, z: 16 });
  const loc = { x: 0, y: 0, z: 0 };
  time("Struktur beschreiben (ein Ort-Objekt)", 16384, i => { loc.x = i & 15; loc.z = (i >> 4) & 15; loc.y = i >> 8; s.setBlockPermutation(loc, i % 3 ? STONE : DIRT); });
  time("Struktur voll setzen (16.384 Blöcke)", 1, () => manager.place(s, dimension, { x: X, y: Y, z: Z }));
  await after("voll gesetzt");
  time("dieselbe noch einmal (nichts ändert sich)", 1, () => manager.place(s, dimension, { x: X, y: Y, z: Z }));
  await after("noch einmal");
  time("Struktur lesen", 4096, i => s.getBlockPermutation({ x: i & 15, z: (i >> 4) & 15, y: i >> 8 }));
  manager.delete(s);
  time("fillBlocks 4.096 Luft", 4, i => box(0, i * 16, 0, 15, i * 16 + 15, 15, AIR));
  await after("Luft");
  time("fillBlocks 4.096 Stein", 4, i => box(0, i * 16, 0, 15, i * 16 + 15, 15, STONE));
  await after("Stein");
  s = blank({ x: 16, y: 64, z: 16 });
  for (let i = 0; i < 768; i++) s.setBlockPermutation({ x: i & 15, z: (i >> 4) & 15, y: 30 + (i >> 8) }, GRASS);
  time("Struktur mit 768 von 16.384 setzen", 1, () => manager.place(s, dimension, { x: X, y: Y, z: Z }));
  await after("768");
  manager.delete(s);
  time("768 einzelne setBlockPermutation", 768, i => dimension.setBlockPermutation({ x: X + (i & 15), z: Z + ((i >> 4) & 15), y: Y + 40 + (i >> 8) }, GRASS));
  await after("einzeln");
  time("256× fillBlocks 1×4×1", 256, i => box(i & 15, 44, i >> 4, i & 15, 47, i >> 4, AIR));
  await after("Säulen");
  time("getBlock + typeId", 4096, i => dimension.getBlock({ x: X + (i & 15), z: Z + ((i >> 4) & 15), y: Y + (i >> 8) }).typeId);
  time("getBlock + permutation", 4096, i => dimension.getBlock({ x: X + (i & 15), z: Z + ((i >> 4) & 15), y: Y + (i >> 8) }).permutation);
  time("getTopmostBlock", 1024, i => dimension.getTopmostBlock({ x: X + (i & 15), z: Z + ((i >> 4) & 15) }));
  time("createFromWorld 16×64×16", 10, () => {
    const copy = manager.createFromWorld(`kaw:kladde_${++n}`, dimension, { x: X, y: Y, z: Z }, { x: X + 15, y: Y + 63, z: Z + 15 }, { includeEntities: false, saveMode: StructureSaveMode.Memory });
    manager.delete(copy);
  });
  time("getBlocks (Filter) 16×64×16", 20, () => dimension.getBlocks(new BlockVolume({ x: X, y: Y, z: Z }, { x: X + 15, y: Y + 63, z: Z + 15 }), { includeTypes: ["minecraft:grass_block"] }, true).getCapacity());
  time("4.096 leere Schritte (Rechnen)", 4096, i => (i * 7) & 15);
  const typed = new Uint16Array(4096);
  time("4.096× in ein Feld schreiben", 4096, i => { typed[((i & 15) << 8) | (((i >> 4) & 15) << 4) | (i >> 8)] = i; });
  air();
  // 3. Wasser und was darin wächst: jeweils nebeneinander Struktur und Füllen
  box(0, 0, 0, 15, 4, 15, STONE);
  box(1, 1, 1, 14, 4, 14, WATER);
  await wait(10);
  for (let x = 1; x <= 14; x++) for (const z of [2, 6]) {
    box(x, 1, z, x, 1, z, P("dirt"));
    dimension.runCommand(`setblock ${X + x} ${Y + 2} ${Z + z} seagrass`);
  }
  await wait(5);
  say(`Seegras: ${what(at(1, 2, 2))}`);
  const kinds = [["sand", SAND], ["Luft", AIR], ["Wasser", WATER], ["Zaun", P("oak_fence")], ["Glas", GLASS], ["Stufe", P("smooth_stone_slab")]];
  s = blank({ x: 16, y: 5, z: 16 });
  kinds.forEach(([, p], i) => s.setBlockPermutation({ x: 1 + i * 2, y: 2, z: 2 }, p));
  manager.place(s, dimension, { x: X, y: Y, z: Z });
  kinds.forEach(([, p], i) => box(1 + i * 2, 2, 6, 1 + i * 2, 2, 6, p));
  say(`auf Seegras – Struktur: ${kinds.map(([k], i) => `${k}→${what(at(1 + i * 2, 2, 2))}`).join(", ")}`);
  say(`auf Seegras – Füllen:   ${kinds.map(([k], i) => `${k}→${what(at(1 + i * 2, 2, 6))}`).join(", ")}`);
  await wait(20);
  say(`eine Sekunde später – Struktur: ${kinds.map(([k], i) => `${k}→${what(at(1 + i * 2, 2, 2))}`).join(", ")}`);
  say(`eine Sekunde später – Füllen:   ${kinds.map(([k], i) => `${k}→${what(at(1 + i * 2, 2, 6))}`).join(", ")}`);
  manager.delete(s);
  // 4. fällt Sand, dem die Stütze genommen wird? rutscht Sand, der in die Luft gesetzt wird?
  box(0, 0, 0, 15, 12, 15, AIR);
  box(0, 4, 0, 15, 4, 15, STONE);
  box(0, 5, 0, 15, 6, 15, SAND);
  await wait(10);
  s = blank({ x: 16, y: 12, z: 16 });
  for (let x = 0; x < 4; x++) s.setBlockPermutation({ x, y: 4, z: 2 }, AIR);
  for (let x = 0; x < 4; x++) s.setBlockPermutation({ x, y: 11, z: 10 }, SAND);
  manager.place(s, dimension, { x: X, y: Y, z: Z });
  manager.delete(s);
  box(8, 4, 2, 11, 4, 2, AIR);
  box(8, 11, 10, 11, 11, 10, SAND);
  await wait(30);
  say(`Stütze fort – Struktur: ${[0, 1, 2, 3].map(x => what(at(x, 5, 2))).join(" ")}; Füllen: ${[8, 9, 10, 11].map(x => what(at(x, 5, 2))).join(" ")}`);
  say(`Sand in die Luft – Struktur: ${[0, 1, 2, 3].map(x => what(at(x, 11, 10))).join(" ")}; Füllen: ${[8, 9, 10, 11].map(x => what(at(x, 11, 10))).join(" ")}`);
  // 5. ein Becken voll Wasser: auf einmal oder gefüllt
  for (const how of ["Struktur", "Füllen"]) {
    box(0, 0, 0, 15, 17, 15, AIR);
    box(0, 0, 0, 15, 16, 15, STONE);
    box(1, 1, 1, 14, 16, 14, AIR);
    await wait(20);
    if (how === "Struktur") {
      s = blank({ x: 16, y: 17, z: 16 });
      for (let x = 1; x < 15; x++) for (let y = 1; y < 17; y++) for (let z = 1; z < 15; z++) s.setBlockPermutation({ x, y, z }, WATER);
      time("Wasser 14×16×14 als Struktur", 1, () => manager.place(s, dimension, { x: X, y: Y, z: Z }));
      manager.delete(s);
    } else time("Wasser 14×16×14 gefüllt", 1, () => box(1, 1, 1, 14, 16, 14, WATER));
    await after(`Wasser ${how}`, 24);
  }
  // Boden und Wasser in einer einzigen Struktur, ohne Wand am Rand
  box(0, 0, 0, 15, 17, 15, AIR);
  await wait(20);
  s = blank({ x: 16, y: 17, z: 16 });
  for (let x = 0; x < 16; x++) for (let z = 0; z < 16; z++) for (let y = 0; y < 12; y++) s.setBlockPermutation({ x, y, z }, y < 6 ? STONE : WATER);
  time("Boden und Wasser zusammen", 1, () => manager.place(s, dimension, { x: X, y: Y, z: Z }));
  manager.delete(s);
  await after("Boden und Wasser", 24);
  say(`neben dem offenen Wasser: ${what(at(16, 8, 8))} ${what(at(-1, 8, 8))}`);
  for (let y = 0; y < 32; y += 16) dimension.fillBlocks(new BlockVolume({ x: X - 8, y: Y - 16 + y, z: Z - 8 }, { x: X + 23, y: Y - 1 + y + (y ? 4 : 0), z: Z + 23 }), AIR, { ignoreChunkBoundErrors: true });
  // 6. Schnee und Gras über einem getauschten Boden
  box(0, 0, 0, 15, 0, 15, GRASS);
  box(0, 1, 0, 15, 1, 15, P("snow_layer"));
  await wait(5);
  s = blank({ x: 16, y: 3, z: 16 });
  for (let x = 0; x < 4; x++) s.setBlockPermutation({ x, y: 0, z: 2 }, DIRT);
  for (let x = 4; x < 8; x++) s.setBlockPermutation({ x, y: 0, z: 2 }, AIR);
  manager.place(s, dimension, { x: X, y: Y, z: Z });
  manager.delete(s);
  box(8, 0, 2, 11, 0, 2, DIRT);
  box(12, 0, 2, 15, 0, 2, AIR);
  await wait(10);
  say(`Schnee über Erde/Luft – Struktur: ${what(at(1, 1, 2))} ${what(at(5, 1, 2))}; Füllen: ${what(at(9, 1, 2))} ${what(at(13, 1, 2))}`);
  // 7. was eine Kachel kostet
  const all = [], names = Object.keys(SITES).filter(k => ["overworld"].includes(SITES[k].world));
  for (const kind of names) for (const spec of SITES[kind].variants.slice(0, 1)) for (const part of spec.parts ?? [spec]) if (part.name) part.tiles.forEach((_, i) => all.push(`kaw:${part.name}_${i}`));
  const list = [];
  for (let i = 0; i < 60; i++) {
    const id = all[Math.floor((i * all.length) / 60)], tile = manager.get(id);
    if (!tile) continue;
    const from = Date.now();
    manager.place(tile, dimension, { x: -16, y: 140, z: -16 });
    const took = Date.now() - from;
    await wait(1);
    list.push([took, Date.now() - from, `${id.replace("kaw:", "")} ${tile.size.x}×${tile.size.y}×${tile.size.z}`]);
  }
  list.sort((a, b) => b[0] - a[0]);
  say(`60 Kacheln: Mitte ${list[list.length >> 1]?.[0]} ms, die teuersten ${list.slice(0, 8).map(l => `${l[0]} ms (Tick ${l[1]}) ${l[2]}`).join("; ")}`);
  for (let y = 140; y < 204; y += 8) dimension.fillBlocks(new BlockVolume({ x: -16, y, z: -16 }, { x: 15, y: y + 7, z: 15 }), AIR);
  ok(true, "gemessen");
}, { seconds: 200 });
