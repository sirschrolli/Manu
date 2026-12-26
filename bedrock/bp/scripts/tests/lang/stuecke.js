// Vorläufig: Lernt Minecrafts Dorfhäuser kennen (jedes einmal, irgendwo im Nichts) und schreibt sie ins Protokoll.
import { BlockVolume, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const short = id => id.replace("minecraft:", "");
probe("Stuecke", async ({ ok }) => {
  const sm = world.structureManager, dimension = world.getDimension("kingdomsatwar:the_void"), X = 20000, Z = 20000, Y = 100;
  await withLoaded(dimension, { x0: X - 64, z0: Z - 64, x1: X + 63, z1: Z + 63 }, async () => {
    for (const style of ["plains", "desert", "savanna", "snowy", "taiga"]) {
      for (const [pool, target, rounds] of [["houses", "building_entrance", 420], ["town_centers", "bottom", 40], ["decor", "bottom", 40], ["terminators", "street", 30], ["streets", "street", 60]]) {
        const kinds = new Map(), start = Date.now();
        let time = 0, read = 0, last = 0, fail = 0;
        for (let k = 0; k < rounds; k++) {
          let from = Date.now(), box;
          const x = X - 40 + ((k * 7) % 80), z = Z - 40 + ((k * 13 + (k >> 4)) % 80);
          try {
            box = sm.placeJigsaw(`minecraft:village/${style}/${pool}`, `minecraft:${target}`, 1, dimension, { x, y: Y, z }, { includeEntities: false });
          } catch {
            fail++;
            continue;
          }
          time += Date.now() - from;
          const { min, max } = box, size = [max.x - min.x + 1, max.y - min.y + 1, max.z - min.z + 1], volume = new BlockVolume(min, max), hist = {}, cells = [];
          if (volume.getCapacity() > 32768) { say(`zu groß ${size}`); continue; }
          from = Date.now();
          for (const at of dimension.getBlocks(volume, { excludeTypes: ["minecraft:air"] }, true).getBlockLocationIterator()) {
            const t = short(dimension.getBlock(at).typeId);
            hist[t] = (hist[t] ?? 0) + 1;
            cells.push([t, at.x - min.x, at.y - min.y, at.z - min.z]);
          }
          read += Date.now() - from;
          const key = `${[size[0], size[2]].sort((a, b) => a - b).join("x")}x${size[1]} ${Object.entries(hist).filter(([t]) => !/wheat|carrots|potatoes|beetroot|cobblestone|farmland|water|melon|pumpkin|torch$|_door$|grass|cactus|deadbush/.test(t)).sort().map(([t, n]) => `${t}${n}`).join(",")}`;
          if (!kinds.has(key)) {
            last = k + 1;
            kinds.set(key, { n: 0, size, cells });
          }
          kinds.get(key).n++;
          dimension.fillBlocks(volume, "minecraft:air");
          if (Date.now() % 7 === 0) await system.waitTicks(1);
        }
        const once = [...kinds.values()].filter(k => k.n === 1).length;
        say(`${style}/${pool}: ${kinds.size} Arten in ${rounds} Würfen (${fail} gingen nicht, die letzte neue beim ${last}.), setzen ${time} ms, lesen ${read} ms, ganz ${Date.now() - start} ms; nur einmal: ${once}`);
        for (const [key, { n, size, cells }] of kinds) {
          const types = {};
          for (const [t, x, y, z] of cells) (types[t] ??= []).push((x * 64 + z) * 64 + y);
          console.warn(`[KAW] STUECK ${JSON.stringify({ style, pool, n, size, key: key.slice(0, 60), types })}`);
          if (Math.random() < 0.3) await system.waitTicks(1);
        }
      }
    }
  }, "probe");
  ok(true);
}, { seconds: 280 });
