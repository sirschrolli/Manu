// Was steht in einem Chunk neuen Landes? Je Landschaft: unsere Blöcke je Chunk, an der Oberfläche und im Fels – jeder davon wird auf dem Gerät eigens gezeichnet.
// TESTS=inhalt … 420     (wie viele Flächen ein Block hat, steht im Ressourcenpaket)
import { BlockTypes, BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { closest, deeper, tempo } from "../../world/climate.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const say = text => console.warn(`[KAW] MESS ${text}`), WIDE = 6;
const LANDS = ["plains", "forest", "birch_forest", "taiga", "desert", "savanna", "roofed_forest", "meadow", "ice_plains", "ocean", "swampland", "jungle"].map(id => `minecraft:${id}`)
  .concat(["royal_meadows", "primeval_forest", "mist_moor", "ash_fields", "rock_gorges", "coral_coast", "storm_coast", "frost_peaks"].map(id => `kingdomsatwar:${id}`));

probe("Inhalt", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), own = BlockTypes.getAll().map(t => t.id).filter(id => id.startsWith("kingdomsatwar:"));
  const wild = ["short_grass", "tall_grass", "fern", "large_fern", "leaf_litter", "oak_leaves", "birch_leaves", "spruce_leaves", "dark_oak_leaves", "acacia_leaves", "jungle_leaves", "wildflowers", "bush", "seagrass", "kelp", "snow_layer"].map(id => `minecraft:${id}`);
  dimension.runCommand("gamerule domobspawning false");
  tempo.rest = 0;
  for (const land of LANDS) {
    const near = await work(closest(dimension, [land], 900, 900, 3600), "Suche"), at = near && (await work(deeper(dimension, [land], near), "Suche"));
    if (!at) {
      say(`${land}: nicht gefunden`);
      continue;
    }
    const cx = at.x >> 4, cz = at.z >> 4, top = new Map(), rock = new Map(), plants = new Map();
    await withLoaded(dimension, { x0: cx * 16, z0: cz * 16, x1: (cx + WIDE) * 16 - 1, z1: (cz + WIDE) * 16 - 1 }, async () => {
      await wait(10);
      for (let i = 0; i < WIDE; i++) for (let j = 0; j < WIDE; j++) {
        const x = (cx + i) * 16, z = (cz + j) * 16;
        for (const [from, to, ids, into] of [[-64, 49, own, rock], [50, 180, own, top], [50, 180, wild, plants]]) {
          for (const spot of dimension.getBlocks(new BlockVolume({ x, y: from, z }, { x: x + 15, y: to, z: z + 15 }), { includeTypes: ids }, true).getBlockLocationIterator()) {
            const id = dimension.getBlock(spot).typeId.split(":")[1];
            into.set(id, (into.get(id) ?? 0) + 1);
          }
        }
        await wait(1);
      }
    }, "probe");
    const n = WIDE * WIDE, list = map => [...map].sort((a, b) => b[1] - a[1]).slice(0, 14).map(([id, k]) => `${id} ${(k / n).toFixed(1)}`).join(", "), sum = map => ([...map.values()].reduce((a, b) => a + b, 0) / n).toFixed(0);
    say(`${land.split(":")[1]}: oben eigene ${sum(top)} je Chunk (${list(top)}); im Fels ${sum(rock)} (${list(rock)}); von Minecraft ${sum(plants)} (${list(plants)})`);
  }
  ok(true, "gezählt");
}, { seconds: 400 });
