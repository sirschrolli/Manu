// Der Alte Birkenwald trägt bei Minecraft das Merkmal „overworld“ nicht; sein Zwilling hat es (tools/kaw/lands.py). Liegen dort unsere Erze und Kristalle, wird die Mine geräumt,
// und wächst sonst alles wie vorher? Zum Vergleich daneben ein gewöhnlicher Birkenwald (TESTS=birkenwald SAMEN=… 260)
import { BlockTypes, BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Alter Birkenwald", async ({ ok, wait }) => {
  const d = world.getDimension("overworld"), own = BlockTypes.getAll().map(type => type.id).filter(id => /^kingdomsatwar:.*(?:_ore$|crystal)/.test(id));
  const theirs = ["coal_ore", "deepslate_coal_ore", "iron_ore", "deepslate_iron_ore", "copper_ore", "gold_ore", "deepslate_gold_ore", "deepslate_diamond_ore", "birch_log", "granite", "tuff", "mossy_cobblestone", "rail", "oak_fence"].map(id => `minecraft:${id}`);
  for (const land of ["birch_forest_mutated", "birch_forest"]) {
    let at;
    for (const [x, z] of [[0, 0], [4000, 0], [0, 4000], [-4000, 0], [0, -4000]]) at ??= d.calculateClosestBiomeFromSeed({ x, y: 80, z }, `minecraft:${land}`);
    if (!ok(at, `kein ${land}`)) continue;
    // so liegt möglichst viel davon in den Chunks
    const x0 = (at.x >> 4) * 16 - 48, z0 = (at.z >> 4) * 16 - 48, box = { x0, z0, x1: x0 + 127, z1: z0 + 127 };
    await withLoaded(d, box, async () => {
      await wait(500);
      const many = {}, chunks = [];
      for (let x = x0; x < x0 + 128; x += 16) for (let z = z0; z < z0 + 128; z += 16) {
        // (nur Chunks, die ganz in dieser Landschaft liegen)
        if (![[1, 1], [14, 1], [1, 14], [14, 14], [8, 8]].every(([a, b]) => d.getBiome({ x: x + a, y: 80, z: z + b })?.id === `minecraft:${land}`)) continue;
        chunks.push([x, z]);
        for (let y = -64; y < 160; y += 32) for (const p of d.getBlocks(new BlockVolume({ x, y, z }, { x: x + 15, y: y + 31, z: z + 15 }), { includeTypes: [...own, ...theirs] }, true).getBlockLocationIterator()) {
          const id = d.getBlock(p).typeId.replace(/^minecraft:/, "").replace("kingdomsatwar:", "kaw:");
          many[id] = (many[id] ?? 0) + 1;
        }
        await wait(1);
      }
      const per = Object.fromEntries(Object.entries(many).map(([id, n]) => [id, +(n / Math.max(1, chunks.length)).toFixed(1)]));
      say(`${land} bei ${at.x} ${at.z}, ${chunks.length} Chunks, je Chunk: ${JSON.stringify(per)}`);
      ok(chunks.length >= 6, `${land}: nur ${chunks.length} ganze Chunks`);
      ok(Object.keys(many).filter(id => id.startsWith("kaw:")).length >= 6, `${land}: Unsere Erze fehlen: ${JSON.stringify(per)}`);
      ok(!many.rail, `${land}: ${many.rail} Schienen übrig`);
    }, "probe");
  }
}, { seconds: 240 });
