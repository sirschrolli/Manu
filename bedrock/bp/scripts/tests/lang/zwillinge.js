// Haben unsere Zwillinge der Landschaften (tools/kaw/lands.py) alles, was Minecraft in den seinen wachsen lässt? (SAMEN=4711 --proben zwillinge … 600) Manches hängt am Merkmal des
// Bioms und kommt von selbst mit, manches könnte an seinem Namen hängen und fehlte dann still. In jeder Landschaft werden 25 Chunks gezählt.
// (Gemessen am 26.12.2026 in Welt 4711 und 29: alles da. Selten sind blaue Orchideen und Kreischer: In einer der beiden Welten stand in 50 Chunks keine.)
import { BlockTypes, BlockVolume, world } from "@minecraft/server";
import { written } from "../../core/lands.js";
import { withLoaded } from "../../world/load.js";
import { probe } from "../lib/probe.js";

/** Landschaft -> Gruppen von Blöcken: Aus jeder Gruppe muss etwas dastehen. `[tief]`: gesucht wird im Fels */
const SIGNS = {
  plains: "short_grass", sunflower_plains: "sunflower", meadow: "short_grass", forest: "oak_log", flower_forest: "allium azure_bluet red_tulip orange_tulip white_tulip pink_tulip lily_of_the_valley cornflower",
  birch_forest: "birch_log", birch_forest_mutated: "birch_log", roofed_forest: "dark_oak_log|brown_mushroom_block red_mushroom_block", pale_garden: "pale_oak_log|pale_moss_block|creaking_heart",
  cherry_grove: "cherry_log|pink_petals", taiga: "spruce_log|sweet_berry_bush fern large_fern", mega_taiga: "podzol|mossy_cobblestone|spruce_log", redwood_taiga_mutated: "podzol|spruce_log", cold_taiga: "spruce_log|snow_layer",
  ice_plains: "snow_layer", ice_plains_spikes: "packed_ice", frozen_river: "ice", grove: "spruce_log|snow", snowy_slopes: "snow|powder_snow", jagged_peaks: "snow", stony_peaks: "calcite", extreme_hills: "stone",
  extreme_hills_mutated: "gravel", extreme_hills_plus_trees: "spruce_log oak_log", savanna: "acacia_log", desert: "cactus|deadbush", mesa: "hardened_clay|red_sand", mesa_bryce: "hardened_clay|orange_terracotta",
  mesa_plateau_stone: "hardened_clay|oak_log", jungle: "jungle_log|vine|cocoa|melon_block", jungle_edge: "jungle_log|vine", bamboo_jungle: "bamboo|podzol|jungle_log", swampland: "waterlily|blue_orchid|vine|brown_mushroom red_mushroom",
  mangrove_swamp: "mangrove_log|mud", mushroom_island: "mycelium|brown_mushroom_block red_mushroom_block", beach: "sand", cold_beach: "sand|snow_layer", river: "seagrass|clay|reeds", ocean: "seagrass|kelp", cold_ocean: "seagrass|kelp",
  deep_ocean: "seagrass|kelp", deep_cold_ocean: "seagrass|kelp", lukewarm_ocean: "seagrass|kelp", deep_lukewarm_ocean: "seagrass|kelp", warm_ocean: "seagrass|sea_pickle|tube_coral_block brain_coral_block bubble_coral_block fire_coral_block horn_coral_block",
  frozen_ocean: "ice|packed_ice", deep_frozen_ocean: "packed_ice blue_ice",
  lush_caves: "[tief]moss_block|cave_vines cave_vines_body_with_berries cave_vines_head_with_berries|azalea flowering_azalea|clay|spore_blossom|small_dripleaf_block big_dripleaf",
  dripstone_caves: "[tief]dripstone_block|pointed_dripstone", deep_dark: "[tief]sculk|sculk_vein|sculk_sensor|sculk_catalyst|sculk_shrieker",
};
probe("Zwillinge", async ({ ok, player, wait }) => {
  await player({ mode: "Creative" });
  const over = world.getDimension("overworld"), bare = [], away = [], unknown = new Set();
  for (const [land, signs] of Object.entries(SIGNS)) {
    const deep = signs.startsWith("[tief]"), groups = signs.replace("[tief]", "").split("|").map(group => group.split(" ").map(name => `minecraft:${name}`)), found = groups.map(() => 0), high = deep ? 48 : 208, low = deep ? -64 : 32;
    for (const name of groups.flat()) if (!BlockTypes.get(name)) unknown.add(name);
    let here = 0, visits = 0;
    for (const [x0, z0] of [[0, 0], [2400, 2400], [-2400, -2400]]) {
      if (found.every(Boolean)) break;
      const at = over.calculateClosestBiomeFromSeed({ x: x0, y: deep ? -20 : 64, z: z0 }, `minecraft:${land}`, { boundingSize: { x: 6000, y: 128, z: 6000 } });
      if (!at) continue;
      visits++;
      // (die gefundene Stelle liegt am Rand: ein Stück weiter hinein, von wo die Suche kam, gesehen)
      const far = Math.hypot(at.x - x0, at.z - z0) || 1, x = at.x + (at.x - x0) / far * 32, z = at.z + (at.z - z0) / far * 32, x1 = Math.floor(x / 16) * 16 - 32, z1 = Math.floor(z / 16) * 16 - 32;
      await withLoaded(over, { x0: x1, z0: z1, x1: x1 + 79, z1: z1 + 79 }, async () => {
        for (let dx = 0; dx < 80; dx += 16) for (let dz = 0; dz < 80; dz += 16) {
          if (written(over, { x: x1 + dx + 8, y: deep ? -20 : 80, z: z1 + dz + 8 }) === `kingdomsatwar:mc_${land}`) here++;
          groups.forEach((group, i) => {
            const types = group.filter(name => BlockTypes.get(name));
            if (types.length) for (let y = low; y < high; y += 32) found[i] += over.getBlocks(new BlockVolume({ x: x1 + dx, y, z: z1 + dz }, { x: x1 + dx + 15, y: y + 31, z: z1 + dz + 15 }), { includeTypes: types }, true).getCapacity();
          });
        }
        await wait(1);
      });
    }
    if (!visits) {
      away.push(land);
      continue;
    }
    console.warn(`[KAW] ZWILLING ${land}: ${groups.map((group, i) => `${group[0].slice(10)} ${found[i]}`).join(", ")} (${here} von ${visits * 25} Chunks)`);
    groups.forEach((group, i) => !found[i] && here > 5 && bare.push(`${land}: ${group.map(name => name.slice(10)).join("/")}`));
  }
  if (away.length) console.warn(`[KAW] ZWILLING nicht in der Nähe: ${away}`);
  if (unknown.size) console.warn(`[KAW] ZWILLING unbekannte Blöcke in der Probe: ${[...unknown]}`);
  ok(!bare.length, `hier fehlt etwas: ${bare.join("; ")}`);
}, { seconds: 560 });
