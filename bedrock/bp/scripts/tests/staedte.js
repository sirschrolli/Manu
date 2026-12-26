// Minecrafts Endstadt gibt es nicht: Sie ist fort, bevor jemand sie sehen könnte, mit ihren Shulkern; Endstein und Chorus bleiben, und was von uns ist, auch. In Land, in dem früher
// schon jemand war, bleibt sie stehen.      TESTS=staedte
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { fate, GONE, KEPT, mark, possible, tally } from "../world/cities.js";
import { watchBuilding, withLoaded } from "../world/load.js";
import { CELL, enter } from "../world/places.js";
import { nearest, realize } from "../world/plan.js";
import { spots } from "../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), CITY = ["purpur_block", "purpur_pillar", "purpur_stairs", "purpur_slab", "end_bricks", "magenta_stained_glass", "end_rod", "chest", "ender_chest", "ladder"].map(n => `minecraft:${n}`);
probe("Endstädte", async ({ ok, equal, player, wait }) => {
  const end = world.getDimension("the_end"), { me } = await player({ mode: "Creative" }), steps = [];
  watchBuilding(text => /Endstadt|starwatch/.test(text) && steps.push(`${Date.now() % 1e6}: ${text}`));
  // (auf Samen 7 stehen hier welche, gezählt ohne Addon; ihre Shulker kommen nur, wenn Wesen erscheinen dürfen)
  end.runCommand("gamerule domobspawning true");
  const at = (x, z) => [...spots("city", { x0: x, z0: z, x1: x, z1: z })][0], sure = [at(1376, 64), at(976, 960), at(2000, -224)];
  if (!ok(sure.every(spot => spot && possible(end, spot)), `Stellen aus dem Weltsamen: ${JSON.stringify(sure)}`)) return;
  const count = async ({ x, z }, types) => {
    let n = 0, guards = 0;
    for (const [a, b] of [[-128, -128], [0, -128], [-128, 0], [0, 0]]) await withLoaded(end, { x0: x + a, z0: z + b, x1: x + a + 127, z1: z + b + 127 }, async () => {
      await wait(40);
      for (const y of [48, 112, 176]) n += end.getBlocks(new BlockVolume({ x: x + a, y, z: z + b }, { x: x + a + 127, y: y + 63, z: z + b + 127 }), { includeTypes: types }, true).getCapacity();
      guards += end.getEntities({ type: "minecraft:shulker", location: { x: x + a, y: 48, z: z + b }, volume: { x: 128, y: 200, z: 128 } }).filter(e => !e.getDynamicProperty("kaw:place")).length;
    }, "probe");
    return [n, guards];
  };
  // --- jemand fliegt in vierhundert Blöcken Entfernung vorbei: Sie ist fort, ehe er näher kommt
  const [first, second, kept] = sure;     // 6800, 13800 und 11000 Blöcke
  mark(kept.key, KEPT);
  const before = Date.now();
  me.teleport({ x: first.x + 420, y: 120, z: first.z }, { dimension: end });
  let ticks = 0;
  for (; ticks < 1200 && !fate(first.key); ticks += 10) await wait(10);
  say(`die erste war nach ${ticks} Ticks fort (${Date.now() - before} ms); bisher ${JSON.stringify(tally)}; ${steps.join(" | ")}`);
  equal(fate(first.key), GONE, "die Stelle ist erledigt");
  ok(ticks < 600, `das dauerte ${ticks} Ticks`);
  ok(tally.cities > 0 && tally.blocks > 5000 && tally.shulkers > 5, `geräumt: ${JSON.stringify(tally)}`);
  equal(await count(first, CITY), [0, 0], "von ihr ist nichts übrig, auch kein Shulker");
  ok((await count(first, ["minecraft:end_stone"]))[0] > 20000 && (await count(first, ["minecraft:chorus_plant"]))[0] > 0, "Endstein und Chorus stehen noch");
  // --- Land, in dem mit einer früheren Fassung schon jemand war
  me.teleport({ x: kept.x + 300, y: 120, z: kept.z });
  await wait(200);
  const [left, guards] = await count(kept, CITY);
  ok(left > 1000 && guards > 0, `in altem Land bleibt sie stehen (${left} Blöcke, ${guards} Shulker)`);
  // --- der Bauhof baut eine Sternwarte dorthin, wo eine Stadt steht: Erst verschwindet sie, dann steht die Warte ganz da
  me.teleport({ x: 100, y: 120, z: 0 });
  await wait(40);
  if (ok(!fate(second.key), "die zweite steht noch")) {
    const cx = Math.floor(second.x / CELL), cz = Math.floor(second.z / CELL), place = enter("end", cx, cz, { k: "starwatch", v: 0, p: [second.x, 64, second.z], s: 0 }), real = await realize(place);
    if (ok(real?.standing, "die Sternwarte steht")) {
      equal(fate(second.key), GONE, "vorher ist die Stadt fort");
      const b = real.box;
      let own = 0, other = 0, where = "";
      const left = new Map();
      for (const [a, c] of [[-128, -128], [0, -128], [-128, 0], [0, 0]]) await withLoaded(end, { x0: second.x + a, z0: second.z + c, x1: second.x + a + 127, z1: second.z + c + 127 }, async () => {
        for (const y of [48, 112, 176]) for (const at of end.getBlocks(new BlockVolume({ x: second.x + a, y, z: second.z + c }, { x: second.x + a + 127, y: y + 63, z: second.z + c + 127 }), { includeTypes: CITY }, true).getBlockLocationIterator()) {
          if (at.x >= b.x0 && at.x <= b.x1 && at.z >= b.z0 && at.z <= b.z1) own++;
          else {
            const key = `Chunk ${at.x >> 4},${at.z >> 4} ${end.getBlock(at)?.typeId.slice(10)}`;
            if (!other++) where = `${end.getBlock(at)?.typeId} ${at.x},${at.y},${at.z}`;
            left.set(key, (left.get(key) ?? 0) + 1);
          }
        }
        await wait(1);
      }, "probe");
      if (other) say(`übrig: ${[...left].map(([k, n]) => `${k} ${n}`).join("; ")}`);
      equal(other, 0, `ringsum steht nichts mehr von ihr (${where}; Warte ${JSON.stringify(b)})`);
      ok(own > 1500, `die Sternwarte ist ganz (${own} ihrer Blöcke)`);
    }
  }
  say(`${JSON.stringify(tally)}; ${steps.slice(-14).join(" | ")}`);
  watchBuilding(undefined);
}, { seconds: 420 });
