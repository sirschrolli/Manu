// Vorläufig: nimmt Minecrafts Bauwerke in altem Land auf (gebaut ohne die Zwillings-Landschaften).
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { ceiling, record } from "../lib/gelaende.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const HALF = { village: 96, outpost: 32, temple: 24, monument: 40, mansion: 56, ruins: 40, shipwreck: 24 };
const MANY = { village: 3, outpost: 2, temple: 5, monument: 1, mansion: 0, ruins: 3, shipwreck: 3 };
const short = id => id.replace("minecraft:", "").replace("kingdomsatwar:", "kaw:");
/** Zählt alle Blöcke, die nicht zum gewachsenen Land gehören */
function* strange(dimension, box, y0, y1) {
  const out = {}, plain = ["air", "stone", "dirt", "grass_block", "sand", "gravel", "water", "flowing_water", "deepslate", "tuff", "andesite", "diorite", "granite", "sandstone", "short_grass", "tall_grass", "coal_ore", "copper_ore",
    "iron_ore", "clay", "snow", "snow_layer", "ice", "packed_ice", "bedrock", "red_sand", "red_sandstone", "hardened_clay", "seagrass", "kelp"].map(id => `minecraft:${id}`);
  for (let x = box.x0; x <= box.x1; x += 32) for (let z = box.z0; z <= box.z1; z += 32) for (let y = y0; y <= y1; y += 16) {
    const volume = new BlockVolume({ x, y, z }, { x: Math.min(x + 31, box.x1), y: Math.min(y + 15, y1), z: Math.min(z + 31, box.z1) });
    for (const at of dimension.getBlocks(volume, { excludeTypes: plain }, true).getBlockLocationIterator()) {
      const id = short(dimension.getBlock(at).typeId);
      const o = (out[id] ??= [0, 999, -999]);
      o[0]++;
      o[1] = Math.min(o[1], at.y);
      o[2] = Math.max(o[2], at.y);
    }
    yield;
  }
  return out;
}

probe("Altland", async ({ ok }) => {
  const dimension = world.getDimension("overworld");
  say(`Samen ${world.seed}`);
  for (const [grid, half] of Object.entries(HALF)) {
    const list = [...spots(grid, { x0: -1500, z0: -1500, x1: 1500, z1: 1500 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z));
    let taken = 0;
    for (const { x, z } of list.slice(0, 14)) {
      if (taken >= MANY[grid]) break;
      await withLoaded(dimension, { x0: x - 24, z0: z - 24, x1: x + 23, z1: z + 23 }, async narrow => {
        const biome = short(dimension.getBiome({ x, y: 64, z }).id), top = ceiling(dimension, { x0: x - 20, z0: z - 20, x1: x + 20, z1: z + 20 });
        const near = await work(strange(dimension, { x0: x - 24, z0: z - 24, x1: x + 23, z1: z + 23 }, 40, top), "Zählen");
        const names = Object.entries(near).filter(([id]) => /planks|brick|cobble|chiseled|cut_|smooth|polished|wool|bell|path|chest|glass|stairs|slab|prismarine|bed$|terracotta/.test(id)).map(([id, [n, a, b]]) => `${id} ${n} (${a}-${b})`);
        say(`${grid} ${x} ${z} ${biome} oben ${top}: ${names.join(", ") || "nichts"}`);
        if (names.length < 2) return;
        taken++;
        if (half > 24) await narrow({ x0: x - half - 8, z0: z - half - 8, x1: x + half + 7, z1: z + half + 7 });
        const box = { x0: x - half, z0: z - half, x1: x + half - 1, z1: z + half - 1 }, high = ceiling(dimension, box, 3);
        await work(record(dimension, `${grid} ${x} ${z} ${biome}`, { ...box, y0: 40, y1: high + 1 }), "Aufnahme");
        const who = {};
        for (const e of dimension.getEntities({ location: { x: box.x0, y: 0, z: box.z0 }, volume: { x: half * 2, y: 200, z: half * 2 } })) who[short(e.typeId)] = (who[short(e.typeId)] ?? 0) + 1;
        say(`${grid} ${x} ${z}: Wesen ${JSON.stringify(who)}`);
      }, "probe");
    }
  }
  ok(true);
}, { seconds: 900 });
