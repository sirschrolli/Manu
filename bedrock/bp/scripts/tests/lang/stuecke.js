// Vorläufig: Lassen sich Minecrafts Dorfhäuser zur Laufzeit kennenlernen? Wie viele gibt es, was kostet es, wie sehen sie aus?
import { BlockVolume, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const short = id => id.replace("minecraft:", "");
probe("Stuecke", async ({ ok }) => {
  const sm = world.structureManager, area = { x0: 0, z0: 0, x1: 95, z1: 95 };
  for (const [id, X, Z] of [["kingdomsatwar:the_void", 20000, 20000], ["minecraft:overworld", 608, 608]]) {
    const dimension = world.getDimension(id), Y = 200, here = id.slice(id.indexOf(":") + 1, id.indexOf(":") + 9);
    await withLoaded(dimension, { x0: X - 48, z0: Z - 48, x1: X + 47, z1: Z + 47 }, async () => {
      const place = (pool, target, options) => sm.placeJigsaw(`minecraft:${pool}`, target, 1, dimension, { x: X, y: Y, z: Z }, options);
      const works = {};
      for (const pool of ["village/plains/houses", "village/plains/town_centers", "village/plains/streets", "village/plains/decor", "village/plains/terminators", "village/plains/zombie/houses", "village/desert/houses", "village/savanna/houses", "village/snowy/houses", "village/taiga/houses"]) {
        for (const target of ["minecraft:building_entrance", "minecraft:street", "minecraft:bottom", "minecraft:empty", "minecraft:side", "minecraft:top"]) {
          for (let k = 0; k < 3; k++) {
            try {
              const { min, max } = place(pool, target, { includeEntities: false });
              (works[pool] ??= {})[target.slice(10)] = [max.x - min.x + 1, max.y - min.y + 1, max.z - min.z + 1].join("x");
              for (let y = min.y; y <= max.y; y += 16) for (let x = min.x; x <= max.x; x += 32) for (let z = min.z; z <= max.z; z += 32) dimension.fillBlocks(new BlockVolume({ x, y, z }, { x: x + 31, y: y + 15, z: z + 31 }), "minecraft:air", { ignoreChunkBoundErrors: true });
              break;
            } catch (error) {
              (works[pool] ??= {})[target.slice(10)] ??= String(error).slice(0, 40);
            }
          }
          await system.waitTicks(1);
        }
      }
      for (const [pool, how] of Object.entries(works)) say(`${here} ${pool}: ${JSON.stringify(how)}`);
      if (here.startsWith("overworl")) return;
      for (const [pool, rounds] of [["village/plains/houses", 240], ["village/desert/houses", 60], ["village/savanna/houses", 60], ["village/snowy/houses", 60], ["village/taiga/houses", 60], ["village/plains/town_centers", 20]]) {
        const kinds = new Map(), target = pool.endsWith("houses") ? "minecraft:building_entrance" : "minecraft:bottom";
        let time = 0, read = 0, last = 0;
        for (let k = 0; k < rounds; k++) {
          let from = Date.now(), box;
          try {
            box = place(pool, target, { includeEntities: false });
          } catch (error) {
            say(`${pool}: ${String(error).slice(0, 100)}`);
            break;
          }
          time += Date.now() - from;
          const { min, max } = box, size = [max.x - min.x + 1, max.y - min.y + 1, max.z - min.z + 1], volume = new BlockVolume(min, max), hist = {};
          if (volume.getCapacity() > 32768) continue;
          from = Date.now();
          for (const at of dimension.getBlocks(volume, { excludeTypes: ["minecraft:air"] }, true).getBlockLocationIterator()) {
            const t = short(dimension.getBlock(at).typeId);
            hist[t] = (hist[t] ?? 0) + 1;
          }
          read += Date.now() - from;
          const key = `${[size[0], size[2]].sort((a, b) => a - b).join("x")}x${size[1]} ${Object.entries(hist).filter(([t]) => !/wheat|carrots|potatoes|beetroot|cobblestone/.test(t)).sort().map(([t, n]) => `${t}${n}`).join(",")}`;
          if (!kinds.has(key)) last = k + 1;
          kinds.set(key, (kinds.get(key) ?? 0) + 1);
          dimension.fillBlocks(volume, "minecraft:air");
          if (k % 4 === 3) await system.waitTicks(1);
        }
        say(`${here} ${pool}: ${kinds.size} Arten in ${rounds} Würfen (die letzte neue beim ${last}.), setzen ${time} ms, lesen ${read} ms; einmal: ${[...kinds.values()].filter(n => n === 1).length}`);
        if (pool === "village/plains/houses") for (const [key, n] of [...kinds].sort()) say(`   ${n}x ${key.slice(0, 200)}`);
      }
      // Eine Truhe, die noch niemand geöffnet hat: Was sieht ein Script darin?
      for (let k = 0; k < 80; k++) {
        const { min, max } = place("village/plains/houses", "minecraft:building_entrance", { includeEntities: false }), volume = new BlockVolume(min, max), [at] = [...dimension.getBlocks(volume, { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()];
        if (at) {
          const chest = dimension.getBlock(at).getComponent("minecraft:inventory")?.container;
          say(`Truhe nach ${k + 1} Häusern: ${chest?.size} Plätze, leer ${chest?.emptySlotsCount}, darin ${Array.from({ length: chest?.size ?? 0 }, (_, i) => chest.getItem(i)?.typeId).filter(Boolean).join(" ")}`);
          dimension.fillBlocks(volume, "minecraft:air");
          await system.waitTicks(4);
          say(`Gegenstände danach: ${dimension.getEntities({ type: "minecraft:item" }).length}`);
          break;
        }
        dimension.fillBlocks(volume, "minecraft:air");
      }
    }, "probe");
  }
  void area;
  ok(true);
}, { seconds: 200 });
