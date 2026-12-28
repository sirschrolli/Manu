// Minecrafts Minen: In neuem Land bleibt von ihnen nichts übrig (world/mines.js), und was von uns ist, bleibt stehen.
import { BlockVolume, EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { hold, sweep, tally } from "../world/mines.js";
import { foretell } from "../world/grid.js";
import { CELL, placesNear, SITES } from "../world/places.js";

const WOOD = ["rail", "web", "oak_fence", "dark_oak_fence", "oak_planks", "dark_oak_planks", "torch"].map(k => `minecraft:${k}`), MARK = ["kingdomsatwar:mine_mark"];
/** Zählt in einem Kasten: { Name: Zahl }; `skip`: Kästen, die nicht zählen */
function* count(d, { x0, z0, x1, z1 }, names, y0 = -64, y1 = 62, skip = []) {
  const sum = {};
  for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    for (const at of d.getBlocks(new BlockVolume({ x, y: y0, z }, { x: Math.min(x + 15, x1), y: y1, z: Math.min(z + 15, z1) }), { includeTypes: names }, true).getBlockLocationIterator()) {
      if (skip.some(b => at.x >= b.x0 && at.x <= b.x1 && at.z >= b.z0 && at.z <= b.z1)) continue;
      const id = d.getBlock(at).typeId.replace(/^\w+:/, "");
      sum[id] = (sum[id] ?? 0) + 1;
    }
    yield;
  }
  return sum;
}
const total = sum => Object.values(sum).reduce((a, b) => a + b, 0), overworld = () => world.getDimension("overworld");
/** Lässt einen Generator laufen (die Vorhersage wartet selbst auf den nächsten Tick) und stoppt nur seine eigene Zeit */
const run = async (generator, wait, time = { ms: 0, most: 0 }) => {
  for (;;) {
    const t = Date.now(), { done, value } = generator.next(), ms = Date.now() - t;
    time.ms += ms;
    time.most = Math.max(time.most, ms);
    if (done) return value;
    await wait(1);
  }
};
const load = (name, { x0, z0, x1, z1 }) => world.tickingAreaManager.createTickingArea(name, { dimension: overworld(), from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } });
/** Bis alle Merksteine in diesem Kasten erledigt sind; gibt zurück, wie viele noch warten */
async function settled(d, box, wait) {
  for (let i = 0; ; i++) {
    const left = total(await run(count(d, box, MARK, -64, -64), wait));
    if (!left || i > 80) return left;
    await wait(10);
  }
}
const square = (x, z, wide) => ({ x0: x, z0: z, x1: x + wide - 1, z1: z + wide - 1 });

probe("Minen: nichts bleibt", async ({ ok, wait }) => {
  const d = overworld(), places = [["Mine", -336, -368, 62]];      // Weltsamen 7: `/locate structure mineshaft` nennt −256, −288
  for (const [x, z] of [[3000, 3000], [-3000, 1000], [0, -4000], [-4000, -4000]]) {
    const at = d.calculateClosestBiomeFromSeed({ x, y: 90, z }, "minecraft:mesa");
    if (at && places.length < 2) places.push(["Tafelland", Math.floor(at.x / 16) * 16 - 80, Math.floor(at.z / 16) * 16 - 80, 126]);
  }
  places.push(["irgendwo", 1600, -1600, 62]);
  for (const [name, x, z, top] of places) {
    const box = square(x, z, 160), all = square(x - 16, z - 16, 192);
    hold.on = true;
    await load("minen", all);
    await wait(80);
    const cartsIn = () => d.getEntities({ type: "minecraft:chest_minecart" }).length, cartsBefore = cartsIn();
    const before = await run(count(d, box, WOOD, -64, top), wait), clean = { n: 0, ms: 0 }, dirty = { n: 0, ms: 0, most: 0, found: 0, filled: 0 };
    for (let cx = all.x0 >> 4; cx <= all.x1 >> 4; cx++) for (let cz = all.z0 >> 4; cz <= all.z1 >> 4; cz++) {
      const time = { ms: 0, most: 0 }, { found, filled } = await run(sweep(d, cx, cz), wait, time), of = found ? dirty : clean;
      of.n++;
      of.ms += time.ms;
      if (found) [dirty.most, dirty.found, dirty.filled] = [Math.max(dirty.most, time.most), dirty.found + found, dirty.filled + filled];
    }
    await wait(40);
    // (was der Weltgenerator von uns hierher gesetzt hat, bleibt: Netze der Brutgrotte, Balken der Gruft – samt dem Rand von zwei Blöcken, den mines.js darum verschont)
    const own = [];
    for (let cx = Math.floor((x - 224) / CELL); cx <= Math.floor((x + 256) / CELL); cx++) for (let cz = Math.floor((z - 224) / CELL); cz <= Math.floor((z + 256) / CELL); cz++) {
      for (const layer of ["land", "deep"]) own.push(...[await run(foretell(d, layer, cx, cz), wait)].filter(found => found?.natural).map(({ box: b }) => ({ x0: b.x0 - 2, z0: b.z0 - 2, x1: b.x1 + 2, z1: b.z1 + 2 })));
    }
    const after = await run(count(d, box, WOOD, -64, top, own), wait), things = d.getEntities({ type: "minecraft:item" }).map(e => e.getComponent("minecraft:item").itemStack.typeId.replace("minecraft:", ""));
    const carts = cartsIn();
    ok(!carts, `${name}: ${carts} Loren mit Truhe`);
    console.warn(`[KAW] MINEN ${name} ${x} ${z}: vorher ${JSON.stringify(before)} und ${cartsBefore} Loren, nachher ${JSON.stringify(after)}; ${clean.n} Chunks ohne ${(clean.ms / Math.max(clean.n, 1)).toFixed(2)} ms, ${dirty.n} mit `
      + `${(dirty.ms / Math.max(dirty.n, 1)).toFixed(2)} ms (längster Schritt ${dirty.most}); ${dirty.found} Blöcke, ${dirty.filled} Gangstücke geschlossen; Gegenstände ${things.join(" ") || "keine"}`);
    // (nur im Weltsamen 7 ist dort gewiss eine)
    if (name === "Mine" && total(before)) ok(before.rail > 50 && dirty.found > 500, `hier war gar keine Mine: ${JSON.stringify(before)}`);
    ok(dirty.most <= 25, `${name}: ein Schritt dauerte ${dirty.most} ms`);
    // (Spinnweben ohne jedes Holz: die Höhle einer unserer Spinnen)
    const webs = Object.keys(before).every(id => id === "web");
    if (!ok(webs || (!after.rail && !after.oak_fence && !after.dark_oak_fence && total(after) * 100 <= total(before)), `${name}: übrig blieb ${JSON.stringify(after)}`)) {
      const outside = k => ((x, y, z) => !own.some(b => x >= b.x0 && x <= b.x1 && z >= b.z0 && z <= b.z1))(...k.split(" ").map(Number));
      const rest = [...await run(spots(d, box, -64, top), wait)].filter(([k]) => outside(k));
      console.warn(`[KAW] MINEN ${name}, Reste: ${rest.slice(0, 12).map(([k, id]) => `${id.replace("minecraft:", "")} ${k}`).join(", ")}; unsere Kästen: ${own.map(b => `${b.x0}…${b.x1}/${b.z0}…${b.z1}`).join(", ")}`);
    }
    hold.on = false;
    const left = await settled(d, box, wait);
    ok(!left, `${name}: ${left} Merksteine warten noch`);
    // Was danach jemand baut, sieht sich niemand mehr an
    if (name === "Mine") {
      const at = { x: x + 40, y: 20, z: z + 40 };
      d.fillBlocks(new BlockVolume(at, { x: at.x + 4, y: at.y + 1, z: at.z + 4 }), "minecraft:oak_planks");
      await wait(150);
      ok(d.getBlock(at).typeId === "minecraft:oak_planks", "Bretter eines Spielers sind verschwunden");
    }
    world.tickingAreaManager.removeTickingArea("minen");
    await wait(20);
  }
}, { seconds: 400 });

/** Jede Stelle eines Kastens, an der Holz, Schienen oder Netze sind: „x y z“ -> Name */
function* spots(d, { x0, z0, x1, z1 }, y0, y1) {
  const out = new Map();
  for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    for (const p of d.getBlocks(new BlockVolume({ x, y: y0, z }, { x: Math.min(x + 15, x1), y: y1, z: Math.min(z + 15, z1) }), { includeTypes: WOOD }, true).getBlockLocationIterator()) out.set(`${p.x} ${p.y} ${p.z}`, d.getBlock(p).typeId);
    yield;
  }
  return out;
}
probe("Minen: Unseres bleibt stehen", async ({ ok, wait }) => {
  const d = overworld();
  let seen = 0;
  for (const layer of ["deep", "land"]) for (let cx = 6, cz = -6, n = 0; n < 5 && cx < 30; cx++) {
    const found = await run(foretell(d, layer, cx, cz, { old: true }), wait);
    if (!found?.natural) continue;
    n++;
    const { x0, z0, x1, z1 } = found.box, box = { x0, z0, x1, z1 }, all = { x0: x0 - 16, z0: z0 - 16, x1: x1 + 16, z1: z1 + 16 }, spec = SITES[found.kind].variants[found.variant];
    hold.on = true;
    await load("unseres", all);
    await wait(80);
    // (an der Oberfläche weiß erst das Verzeichnis, wie hoch es steht: Darunter darf eine Mine verschwinden)
    const y = found.y ?? placesNear(d, { x: found.x, z: found.z }, 60, found.kind)[0]?.y, parts = spec.parts ?? [spec], low = Math.max(-64, (y ?? 60) + parts.reduce((m, p) => Math.min(m, p.box[1]), 0));
    // (… und über einem Bauwerk der Tiefe auch)
    const high = y === undefined ? 140 : Math.min(140, y + parts.reduce((m, p) => Math.max(m, p.box[4]), 0));
    const before = await run(spots(d, box, low, high), wait), chunks = tally.chunks;
    hold.on = false;
    const left = await settled(d, all, wait);
    await wait(20);
    const after = await run(spots(d, box, low, high), wait), lost = [...before].filter(([k, id]) => after.get(k) !== id);
    if (before.size) seen++;
    console.warn(`[KAW] MINEN ${found.kind}/${found.variant} bei ${found.x} ${y} ${found.z}: ${before.size} Stellen, davon fort ${lost.length}, ${tally.chunks - chunks} Chunks`);
    ok(!left && !lost.length, `${found.kind}: ${lost.length} von ${before.size} fort, etwa ${lost.slice(0, 3).map(([k, id]) => `${id} ${k}`).join(", ")}; ${left} Merksteine warten`);
    world.tickingAreaManager.removeTickingArea("unseres");
    await wait(20);
  }
  ok(seen > 1, `nur ${seen} Bauwerke mit Holz gesehen`);
}, { seconds: 400 });

probe("Minen: hier baut schon jemand", async ({ ok, player, wait }) => {
  const { me, act } = await player(), d = me.dimension, p = me.location, cx = Math.floor(p.x) >> 4, cz = Math.floor(p.z) >> 4, mark = { x: cx * 16 + 8, y: -64, z: cz * 16 + 8 };
  const deep = { x: cx * 16 + 4, y: 10, z: cz * 16 + 4 }, rails = new BlockVolume({ x: deep.x, y: 11, z: deep.z }, { x: deep.x + 3, y: 11, z: deep.z });
  hold.on = true;
  await wait(5);
  d.setBlockType(mark, MARK[0]);
  d.fillBlocks(new BlockVolume(deep, { x: deep.x + 3, y: 12, z: deep.z }), "minecraft:oak_planks");
  d.fillBlocks(rails, "minecraft:oak_fence");
  const foot = { x: Math.floor(p.x), y: Math.floor(p.y) - 1, z: Math.floor(p.z) + 2 };
  if (foot.z >> 4 !== cz) foot.z -= 4;
  d.setBlockType(foot, "minecraft:stone");
  me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Mainhand, new ItemStack("minecraft:oak_planks", 5));
  await wait(12);
  await act("useOnBlock", 0, foot, "Up");
  await wait(8);
  ok(d.getBlock({ ...foot, y: foot.y + 1 }).typeId === "minecraft:oak_planks", "der Spieler hat nichts gesetzt");
  ok(d.getBlock(mark).typeId === "minecraft:bedrock", `der Merkstein ist noch ${d.getBlock(mark).typeId}`);
  hold.on = false;
  await wait(150);
  ok(d.getBlock({ ...deep, y: 11 }).typeId === "minecraft:oak_fence", "was hier stand, ist fort");
  // Gegenprobe: ohne Spieler verschwindet dasselbe
  d.setBlockType(mark, MARK[0]);
  for (let i = 0; i < 30 && d.getBlock(mark).typeId === MARK[0]; i++) await wait(10);
  ok(d.getBlock({ ...deep, y: 11 }).typeId !== "minecraft:oak_fence", "die Gegenprobe räumt nicht");
}, { seconds: 90 });
