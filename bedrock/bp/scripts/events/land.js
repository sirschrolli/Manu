// Das Land: Welche Biome die Jahreszeiten spüren, wo Sand- und Schneestürme toben, was gewachsen ist und was gebaut, wie hoch der Boden liegt.
import { world } from "@minecraft/server";
import { openSky, underSky } from "../core/sky.js";
import { t } from "../core/text.js";

// ------------------------------------------------------------------------------------------- Biome
/** Temperatur wie in der Java-Mod (unter 0,15 schneit es): nur Biome, die von der Regel ihrer Marken abweichen, stehen einzeln da. */
const WARMTH = {
  plains: 0.8, sunflower_plains: 0.8, beach: 0.8, swampland: 0.8, swampland_mutated: 0.8, mangrove_swamp: 0.8, mushroom_island: 0.9, mushroom_island_shore: 0.9,
  forest: 0.7, forest_hills: 0.7, flower_forest: 0.7, birch_forest_hills_mutated: 0.7, roofed_forest: 0.7, roofed_forest_mutated: 0.7, pale_garden: 0.7,
  birch_forest: 0.6, birch_forest_hills: 0.6, birch_forest_mutated: 0.6, dappled_forest: 0.6, meadow: 0.5, cherry_grove: 0.5, river: 0.5,
  taiga: 0.25, taiga_hills: 0.25, taiga_mutated: 0.25, redwood_taiga_mutated: 0.25, mega_taiga: 0.3, mega_taiga_hills: 0.3, redwood_taiga_hills_mutated: 0.3,
  extreme_hills: 0.2, extreme_hills_edge: 0.2, extreme_hills_mutated: 0.2, extreme_hills_plus_trees: 0.2, extreme_hills_plus_trees_mutated: 0.2, stone_beach: 0.2,
  cold_beach: 0.05, frozen_river: 0, ice_plains: 0, ice_plains_spikes: 0, ice_mountains: 0, grove: -0.2, snowy_slopes: -0.3, cold_taiga: -0.5, cold_taiga_hills: -0.5,
  cold_taiga_mutated: -0.5, frozen_peaks: -0.7, jagged_peaks: -0.7,
  // die eigenen Landschaften
  frost_peaks: -0.7, storm_coast: 0.4, primeval_forest: 0.7, royal_meadows: 0.8, mist_moor: 0.6, wisteria_vale: 0.6,
};
const SAND = new Set(["desert", "desert_hills", "desert_mutated"]);
const RED_SAND = new Set(["mesa", "mesa_bryce", "mesa_plateau", "mesa_plateau_mutated", "mesa_plateau_stone", "mesa_plateau_stone_mutated"]);
const PEAKS = new Set(["frost_peaks", "frozen_peaks", "jagged_peaks", "snowy_slopes", "ice_plains_spikes"]);

const plain = id => id.slice(id.indexOf(":") + 1);

/** Nur für Proben: gilt statt des wirklichen Bioms. */
export const pretend = { biome: undefined };
/** Name des Bioms ohne Namensraum („plains“) – leer, wo nichts geladen ist. */
export function biomeAt(dimension, at) {
  if (pretend.biome) return pretend.biome;
  try {
    return plain(dimension.getBiome(at).id);
  } catch {
    return "";
  }
}

/** Spürt diese Landschaft die Jahreszeiten? (Meere, Heißes und Höhlen nicht.) */
export const seasonal = biome => biome in WARMTH;
export const warmth = biome => WARMTH[biome] ?? 1;
/** So kalt wird es mit der Höhe (wie im Spiel: ab 80 ein wenig je Block). */
export const temperatureAt = (biome, y) => warmth(biome) - Math.max(0, y - 80) * 0.00125;
export const sandy = biome => SAND.has(biome) || RED_SAND.has(biome);
export const redSand = biome => RED_SAND.has(biome);
export const peaks = biome => PEAKS.has(biome);
export const FROSTY = 0.15;

// ------------------------------------------------------------------------------------------- Blöcke
/** Gewachsener Boden. */
const EARTH = new Set(["grass_block", "dirt", "coarse_dirt", "dirt_with_roots", "podzol", "mycelium", "moss_block", "mud", "pale_moss_block"]);
const STONE = new Set(["stone", "granite", "diorite", "andesite", "tuff", "deepslate", "gravel", "clay", "sand", "red_sand", "sandstone", "red_sandstone", "hardened_clay", "snow", "snow_layer",
  "basalt", "blackstone", "calcite"]);
/** Boden der eigenen Landschaften und der Vulkane. */
const OWN_GROUND = new Set(["ash_block", "ash_layer", "cinder_soil", "volcanic_rock", "cobbled_volcanic_rock", "burnt_soil", "fresh_ash", "frozen_soil", "rime_stone", "glacier_ice", "stormstone", "drift_sand",
  "peat", "glowing_moss"]);
const TERRACOTTA = /^(white|orange|yellow|brown|red|light_gray|gray|black|cyan|blue|light_blue|green|lime|magenta|pink|purple)_terracotta$/;
/** Halme, Blumen und Büsche, über die man hinweggeht. */
const PLANTS = new Set(["short_grass", "tall_grass", "fern", "large_fern", "deadbush", "bush", "leaf_litter", "sweet_berry_bush", "vine", "firefly_bush", "short_dry_grass", "tall_dry_grass", "pink_petals", "wildflowers",
  "sunflower", "lilac", "rose_bush", "peony", "poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "orange_tulip", "red_tulip", "white_tulip", "pink_tulip", "blue_orchid",
  "lily_of_the_valley", "torchflower", "wither_rose", "closed_eyeblossom", "open_eyeblossom", "golden_dandelion", "brown_mushroom", "red_mushroom", "crimson_roots", "warped_roots", "pale_hanging_moss", "glow_lichen",
  "fireweed", "frost_flower", "garden_rose", "pale_moss_carpet", "moss_carpet"]);
const LOG = /^(oak|birch|spruce|jungle|acacia|dark_oak|mangrove|cherry|pale_oak)_(log|wood)$/;
const LEAVES = /(_leaves|_leaves_flowered)$/;

/** Fragt nach jeder Kennung nur einmal: Es gibt gut zweitausend Blöcke, aber Millionen Nachfragen. */
function known(test) {
  const answers = new Map();
  return id => {
    let found = answers.get(id);
    if (found === undefined) answers.set(id, (found = test(id)));
    return found;
  };
}
export const isAir = id => id === "minecraft:air";
export const isLeaves = known(id => LEAVES.test(id));
export const isPlant = known(id => PLANTS.has(plain(id)));
export const isLog = known(id => id.startsWith("minecraft:") && LOG.test(plain(id)));
export const isWater = id => id === "minecraft:water" || id === "minecraft:flowing_water";
export const isLava = id => id === "minecraft:lava" || id === "minecraft:flowing_lava";
export const isEarth = known(id => EARTH.has(plain(id)));
/** Natürlicher, fester Boden (nichts Gebautes): Erde, Gestein, Sand, Kies, Ton, Asche, Schnee. */
export const isGround = known(id => {
  const name = plain(id);
  return id.startsWith("minecraft:") ? EARTH.has(name) || STONE.has(name) || TERRACOTTA.test(name) : OWN_GROUND.has(name);
});
/** Was ein Meteorit umpflügen darf: natürlicher Boden, Luft und Pflanzen – kein Laub, kein Holz, nichts Gebautes, kein Wasser. */
export const isNatural = id => isAir(id) || isGround(id) || isPlant(id);

/** Trägt dieser Block etwas (kein Gras, kein Feuer, keine Fackel, kein Wasser)? Bedrock verrät es Scripts nicht, darum nach dem Namen. */
const FLIMSY = /fire$|torch$|_carpet$|sapling$|rail$|_crop$|^snow_layer$|_sign$|_button$|pressure_plate$|^lever$|^web$|^ladder$|^reeds$|_coral|^vine$|^frame$|wire$|^(wheat|carrots|potatoes|beetroot|melon_stem|pumpkin_stem|waterlily)$/;
const flimsy = known(id => isPlant(id) || FLIMSY.test(plain(id)));
export const isFirm = block => !!block && !block.isAir && !block.isLiquid && !flimsy(block.typeId);

/** Gewachsenes Laub (gesetztes hält eine Hecke, keinen Wald). */
export function wildLeaves(block) {
  return isLeaves(block.typeId) && !block.permutation.getState("persistent_bit");
}

/** Woran man Gebautes erkennt: Bretter, Türen, Zäune, Betten, Wolle, Glas, Truhen, Lichter, Felder, Wege, Werkstätten. */
const BUILT = new RegExp("(_planks|_door|_fence|_fence_gate|_wool|_stairs|_slab|_trapdoor|_carpet|_sign|candle|glass|glass_pane|_bed|_pressure_plate|_banner)$");
const BUILT_ONE = new Set(["bed", "chest", "trapped_chest", "barrel", "locked_barrel","crafting_table", "furnace", "lit_furnace", "smoker", "lit_smoker", "blast_furnace", "lit_blast_furnace", "bookshelf", "lectern", "torch", "soul_torch", "lantern",
  "soul_lantern", "hay_block", "ladder", "bell", "composter", "loom", "cartography_table", "fletching_table", "smithing_table", "stonecutter_block", "grindstone", "farmland", "grass_path", "campfire",
  "soul_campfire", "frame", "flower_pot", "wheat", "carrots", "potatoes", "beetroot"]);
const NOT_BUILT = new Set(["moss_carpet", "pale_moss_carpet"]);
export const isBuilt = known(id => {
  const name = plain(id);
  return !NOT_BUILT.has(name) && (BUILT_ONE.has(name) || BUILT.test(name));
});

// ------------------------------------------------------------------------------------------- Höhe und Himmel
let above;
export const overworld = () => (above ??= world.getDimension("overworld"));

/** Am Rand der geladenen Welt gibt das Spiel mitunter Blöcke her, die man nichts fragen darf: Die gelten als nicht geladen. */
const live = block => (block?.isValid ? block : undefined);
export function blockAt(dimension, at) {
  try {
    return live(dimension.getBlock(at));
  } catch {
    return undefined;
  }
}
export const idAt = (dimension, at) => blockAt(dimension, at)?.typeId ?? "";

/** Was zu einem Baum gehört – samt der Luft zwischen Ästen und Boden. */
const isWood = known(id => isLog(id) || isLeaves(id) || isAir(id) || isPlant(id));
/**
 * Die Oberfläche an dieser Stelle: { y: erste freie Höhe über dem Boden, ground: Kennung des Bodens, on: was darauf steht (Luft, Pflanze,
 * Schnee; bei Seen Wasser oder Lava – dann ist y die Höhe über dem Spiegel), block: der Boden } – oder nichts, wo nichts geladen ist.
 * (Gemessen: `getTopmostBlock` sieht durch Laub, Pflanzen und Wasser hindurch bis zum ersten festen Block.)
 */
export function surface(dimension, x, z) {
  let block;
  try {
    block = live(dimension.getTopmostBlock({ x: Math.floor(x), z: Math.floor(z) }));
    // durch Bäume hindurch bis zum Boden (höchstens so tief, wie Bäume hoch sind)
    for (let i = 0; block && i < 48 && isWood(block.typeId); i++) block = block.below();
  } catch {
    return undefined;
  }
  if (!block || isWood(block.typeId)) return undefined;
  const above = block.above();
  let on = above?.typeId ?? "minecraft:air";
  if (isWater(on) || isLava(on)) {
    let top = above;
    for (let i = 0; i < 64; i++) {
      const next = top.above();
      if (!next || !(isWater(next.typeId) || isLava(next.typeId))) break;
      top = next;
    }
    return { y: top.y + 1, ground: on, on, block: top };
  }
  return { y: block.y + 1, ground: block.typeId, on, block };
}

const TOP = 319, EVERYTHING = { includePassableBlocks: true, includeLiquidBlocks: true };
/** Was an dieser Stelle ganz oben ist – auch Laub, Pflanzen und Wasser. `from`: Höhe, ab der gesucht wird (wo sicher nichts höher ragt, geht es schneller). */
export function crown(dimension, x, z, from = TOP) {
  try {
    return live(dimension.getBlockBelow({ x: Math.floor(x), y: Math.min(TOP, Math.floor(from)), z: Math.floor(z) }, EVERYTHING));
  } catch {
    return undefined;
  }
}

export { openSky, underSky };

/** Wie weit im Freien ist ein Wesen: 1 unter offenem Himmel, 0 tief in Haus oder Höhle. (Das Himmelslicht wird mit der Nacht schwächer.) */
export function openness(entity) {
  try {
    const { dimension } = entity, head = entity.getHeadLocation();
    const light = dimension.getSkyLightLevel(head), full = dimension.getSkyLightLevel({ ...head, y: dimension.heightRange.max - 1 });
    return light <= 0 ? 0 : Math.max(0, Math.min(1, (light + 15 - full - 4) / 9));
  } catch {
    return 0;
  }
}

export const isLoaded = (dimension, x, z) => {
  try {
    return dimension.isChunkLoaded({ x, y: 64, z });
  } catch {
    return false;
  }
};

/** Himmelsrichtung von hier nach dort (0 = Norden, dann im Uhrzeigersinn: `bounty.kingdomsatwar.compass.<n>`) und Entfernung auf zehn Blöcke gerundet. */
export function heading(from, to) {
  const dx = to.x - from.x, dz = to.z - from.z;
  return { octant: ((Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)) % 8) + 8) % 8, distance: Math.max(10, Math.round(Math.hypot(dx, dz) / 10) * 10) };
}
/** „etwa 120 Blöcke nordöstlich“ */
export function whereTo(from, to) {
  const { octant, distance } = heading(from, to);
  return t("bounty.kingdomsatwar.direction", distance, t(`bounty.kingdomsatwar.compass.${octant}`));
}
