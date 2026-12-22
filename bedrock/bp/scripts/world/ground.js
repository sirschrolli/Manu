// Das Gelände lesen und ebnen: Wo ist der Boden unter Bäumen und Wasser, ist er natürlich, wie schräg ist er – und wie bekommt ein Bauwerk
// einen Platz, der aussieht, als wäre er immer da gewesen (Fundament, sanfter Übergang ringsum, keine halben Bäume).
import { BlockVolume } from "@minecraft/server";

const AIR = "minecraft:air", WATER = "minecraft:water";
/** Was auf dem Boden steht, aber nicht Boden ist */
const SOFT = new RegExp("^[a-z]+:(?:.*(?:_leaves|leaves_flowered|_log|_wood|_stem|_hyphae|_sapling|_roots|_vines?|vines?_|_plant|_bush|_carpet|_petals|_coral|_fan|"
  + "_mushroom|_mushroom_block|_fungus|_wart_block|_sprouts|_flower|_tulip|_orchid|_bluet|_daisy|_grass|_nest|_foliage|_cap|_crystal_cluster|_layer|_berries)|"
  + "air|vine|web|leaf_litter|kelp|seagrass|reeds|bamboo|cactus|fern|large_fern|tallgrass|deadbush|waterlily|dandelion|poppy|cornflower|allium|lilac|peony|"
  + "wildflowers|bush|firefly_bush|short_grass|tall_grass|sunflower|rose_bush|snow_layer|sea_pickle|shroomlight|mangrove_propagule|cocoa|bee_nest|bubble_column|"
  + "ghostcap|moonbell|starlace|star_blossom|moon_fern|pale_grass|reed|fire|soul_fire|pointed_dripstone|big_dripleaf|small_dripleaf_block|pumpkin|melon_block|"
  + "sweet_berry_bush|torchflower|pitcher_plant|open_eyeblossom|closed_eyeblossom|cactus_flower|creaking_heart|resin_clump|glow_lichen|red_mushroom|brown_mushroom)$");
/** Gewachsener Boden – steht dort etwas anderes, hat schon jemand gebaut (auch Minecraft selbst) */
const NATURAL = new RegExp("^[a-z]+:(?:.*(?:_grass|grass_block|dirt|_soil|_sand|sandstone|_stone|stone|_ice|ice|_clay|terracotta|_ore|_moss|moss_block|_gravel|"
  + "_nylium|_marble|stardust|_rock|_shale|_mycelium)|dirt_with_roots|coarse_dirt|podzol|mycelium|mud|sand|red_sand|gravel|granite|diorite|andesite|tuff|calcite|"
  + "deepslate|snow|powder_snow|clay|netherrack|soul_sand|soul_soil|basalt|blackstone|magma|end_stone|dripstone_block|smooth_basalt|farmland|grass_path|obsidian|"
  + "ash_block|peat|rubble|shale|glacier_ice|lava|water|flowing_water|flowing_lava|bedrock|nacre_block|cinder_soil|amethyst_block)$");
const NOT_NATURAL = /(?:cobblestone|cut_|chiseled|smooth_(?:stone|sandstone|red)|polished|brick|planks|slab|stairs|wall|glass|wool|concrete)/;

const soft = new Map(), natural = new Map();
const known = (map, id, test) => {
  let found = map.get(id);
  if (found === undefined) map.set(id, (found = test(id)));
  return found;
};
export const isSoft = id => known(soft, id, i => SOFT.test(i));
export const isNatural = id => known(natural, id, i => NATURAL.test(i) && !NOT_NATURAL.test(i));
export const isWater = id => id === WATER || id === "minecraft:flowing_water";

const underWater = block => block && (isWater(block.typeId) || block.isWaterlogged || /kelp|seagrass/.test(block.typeId));

/** Der Boden einer Säule: { y, id, water } – `water`: wie viele Blöcke Wasser darüber stehen; undefined, wo nichts ist oder nichts geladen. */
export function groundAt(dimension, x, z, from) {
  let block;
  try {
    block = from === undefined ? dimension.getTopmostBlock({ x, z }) : dimension.getTopmostBlock({ x, z }, from);
  } catch {
    return undefined;
  }
  for (let i = 0; block && i < 120; i++) {
    const id = block.typeId;
    // (Eis auf dem Meer ist kein Land)
    if (!isWater(id) && !isSoft(id) && !(id === "minecraft:ice" && underWater(block.below()))) {
      // das Spiel überspringt Wasser bei der Suche von oben: nachsehen, was über dem Boden steht
      let water = 0;
      for (let above = block.above(); water < 80 && underWater(above); above = above.above()) water++;
      return { y: block.y, id, water };
    }
    block = block.below();
  }
  return undefined;
}

/** Merkt sich den Boden der Säulen eines Gebiets. */
export class Relief {
  constructor(dimension, from) {
    this.dimension = dimension;
    this.from = from;
    this.columns = new Map();
  }

  at(x, z) {
    const key = x * 65536 + z;
    let found = this.columns.get(key);
    if (found === undefined) {
      found = groundAt(this.dimension, x, z, this.from) ?? null;
      this.columns.set(key, found);
    }
    return found;
  }

  /** Überblick über ein Rechteck: tiefste, höchste, mittlere Höhe, Anteil Wasser und Anteil Gebautes. */
  survey(x0, z0, x1, z1, step = 6) {
    const heights = [];
    let water = 0, built = 0, none = 0, deep = 0;
    for (let x = x0; x <= x1; x += step) {
      for (let z = z0; z <= z1; z += step) {
        const g = this.at(x, z);
        if (!g) {
          none++;
          continue;
        }
        heights.push(g.y);
        if (g.water) water++;
        deep = Math.max(deep, g.water);
        if (!isNatural(g.id)) built++;
      }
    }
    const n = heights.length;
    if (!n) return { n: 0, none, low: 0, high: 0, middle: 0, spread: 999, water: 0, built: 0, deep: 0 };
    heights.sort((a, b) => a - b);
    const low = heights[0], high = heights[n - 1];
    // einzelne Spitzen und Löcher zählen nicht als Schräge
    const spread = heights[Math.floor((n - 1) * 0.95)] - heights[Math.floor((n - 1) * 0.05)];
    return { n, none, low, high, middle: heights[n >> 1], spread, water: water / n, built: built / n, deep };
  }
}

/** Füllt einen Kasten in Stücken, die das Spiel annimmt (höchstens 32.768 Blöcke). */
export function* fill(dimension, x0, y0, z0, x1, y1, z1, block, options) {
  if (x1 < x0 || y1 < y0 || z1 < z0) return;
  const high = Math.min(32, y1 - y0 + 1), wide = high > 16 ? 32 : 42;
  for (let y = y0; y <= y1; y += high) {
    for (let x = x0; x <= x1; x += wide) {
      for (let z = z0; z <= z1; z += wide) {
        dimension.fillBlocks(new BlockVolume({ x, y, z }, { x: Math.min(x + wide - 1, x1), y: Math.min(y + high - 1, y1), z: Math.min(z + wide - 1, z1) }), block, options);
        yield;
      }
    }
  }
}

/** Alles, was zu Bäumen gehört (zum Roden). */
const TREES = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak"].flatMap(w => [`minecraft:${w}_log`, `minecraft:${w}_wood`,
  `minecraft:${w}_leaves`]).concat(["minecraft:azalea_leaves", "minecraft:azalea_leaves_flowered", "minecraft:vine", "minecraft:mangrove_roots", "minecraft:bee_nest",
  "minecraft:brown_mushroom_block", "minecraft:red_mushroom_block", "minecraft:mushroom_stem", "minecraft:bamboo", "minecraft:pale_hanging_moss", "minecraft:cocoa",
  "minecraft:crimson_stem", "minecraft:warped_stem", "minecraft:nether_wart_block", "minecraft:warped_wart_block", "minecraft:shroomlight", "minecraft:weeping_vines",
  "minecraft:chorus_plant", "minecraft:chorus_flower", "minecraft:cactus"],
  ["ancient", "charred", "glimmer", "shadow", "bleached", "ender"].flatMap(w => [`kingdomsatwar:${w}_log`, `kingdomsatwar:${w}_leaves`]));
let felling;

/** Holt die Bäume aus einem Kasten – nur Holz, Laub und Ranken, das Gelände bleibt. */
export function* clearTrees(dimension, x0, y0, z0, x1, y1, z1, exists) {
  felling ??= { blockFilter: { includeTypes: TREES.filter(exists) } };
  yield* fill(dimension, x0, y0, z0, x1, y1, z1, AIR, felling);
}

/** Womit ein Boden unter der obersten Schicht weitergeht. */
const UNDER = { "minecraft:grass_block": "minecraft:dirt", "minecraft:podzol": "minecraft:dirt", "minecraft:mycelium": "minecraft:dirt", "minecraft:grass_path": "minecraft:dirt",
  "minecraft:farmland": "minecraft:dirt", "minecraft:sand": "minecraft:sandstone", "minecraft:red_sand": "minecraft:red_sandstone", "minecraft:crimson_nylium": "minecraft:netherrack",
  "minecraft:warped_nylium": "minecraft:netherrack", "minecraft:powder_snow": "minecraft:snow", "minecraft:gravel": "minecraft:stone", "minecraft:magma": "minecraft:netherrack",
  "kingdomsatwar:shadow_grass": "kingdomsatwar:shadow_soil", "kingdomsatwar:fae_grass": "kingdomsatwar:fae_soil", "kingdomsatwar:ash_block": "kingdomsatwar:cinder_soil",
  "kingdomsatwar:ender_moss": "minecraft:end_stone", "minecraft:ice": "minecraft:dirt", "minecraft:water": "minecraft:sand" };
export const under = id => UNDER[id] ?? id;

/** Abstand jeder Zelle zum Grundriss (halbe Blöcke, höchstens `limit`); `rows`: [z der ersten Reihe, x0, x1, x0, x1 …] */
function distances(rows, margin) {
  const z0 = rows[0], count = (rows.length - 1) >> 1;
  let x0 = Infinity, x1 = -Infinity;
  for (let i = 0; i < count; i++) {
    if (rows[1 + 2 * i] <= rows[2 + 2 * i]) {
      x0 = Math.min(x0, rows[1 + 2 * i]);
      x1 = Math.max(x1, rows[2 + 2 * i]);
    }
  }
  const wide = x1 - x0 + 1 + 2 * margin, long = count + 2 * margin, far = 2 * margin + 1;
  const cells = new Uint8Array(wide * long).fill(255);
  for (let i = 0; i < count; i++) {
    for (let x = rows[1 + 2 * i]; x <= rows[2 + 2 * i]; x++) cells[(i + margin) * wide + x - x0 + margin] = 0;
  }
  // zweimal darüber: waagerecht und senkrecht kostet 2, schräg 3
  const relax = (i, j, cost) => {
    if (cells[j] + cost < cells[i]) cells[i] = cells[j] + cost;
  };
  for (let z = 0; z < long; z++) {
    for (let x = 0; x < wide; x++) {
      const i = z * wide + x;
      if (x) relax(i, i - 1, 2);
      if (z) relax(i, i - wide, 2);
      if (z && x) relax(i, i - wide - 1, 3);
      if (z && x < wide - 1) relax(i, i - wide + 1, 3);
    }
  }
  for (let z = long - 1; z >= 0; z--) {
    for (let x = wide - 1; x >= 0; x--) {
      const i = z * wide + x;
      if (x < wide - 1) relax(i, i + 1, 2);
      if (z < long - 1) relax(i, i + wide, 2);
      if (z < long - 1 && x < wide - 1) relax(i, i + wide + 1, 3);
      if (z < long - 1 && x) relax(i, i + wide - 1, 3);
    }
  }
  return { cells, wide, long, x0: x0 - margin, z0: z0 - margin, far };
}

const smooth = t => t * t * (3 - 2 * t);

/**
 * Ebnet den Bauplatz: Innerhalb des Grundrisses liegt der Boden danach auf `floor` (oberster Block), ringsum geht er über `margin` Blöcke sanft
 * in das Gelände über. Hügel werden abgetragen, Senken aufgefüllt – mit dem, was dort ohnehin liegt. `fluid`: womit Abgetragenes gefüllt wird
 * (unter Wasser: Wasser).
 */
export function* level(relief, rows, ox, oz, floor, { margin = 7, fluid = AIR, clear = 0, sea } = {}) {
  const { cells, wide, long, x0, z0, far } = distances(rows, margin);
  const dimension = relief.dimension;
  let work = 0;
  for (let j = 0; j < long; j++) {
    for (let i = 0; i < wide; i++) {
      const d = cells[j * wide + i];
      if (d >= far) continue;
      const x = ox + x0 + i, z = oz + z0 + j, g = relief.at(x, z);
      if (++work % 24 === 0) yield;
      if (!g) continue;
      const inside = d <= 1;
      let target = inside ? floor : Math.round(floor + (g.y - floor) * smooth(d / far));
      // ein Ufer bleibt ein Ufer: außerhalb des Grundrisses wird Wasser nicht zugeschüttet
      if (!inside && g.water && fluid === AIR && target > g.y && (sea === undefined || target <= sea)) target = g.y;
      if (target === g.y) {
        if (inside && clear) dimension.fillBlocks(new BlockVolume({ x, y: floor + 1, z }, { x, y: floor + clear, z }), fluid);
        continue;
      }
      const soil = under(g.id);
      if (target > g.y) {
        if (soil !== g.id) dimension.setBlockType({ x, y: g.y, z }, soil);
        if (target - g.y > 1) dimension.fillBlocks(new BlockVolume({ x, y: g.y + 1, z }, { x, y: target - 1, z }), soil);
      } else {
        dimension.fillBlocks(new BlockVolume({ x, y: target + 1, z }, { x, y: Math.max(g.y, inside ? floor + clear : g.y) + 2, z }), fluid);
      }
      dimension.setBlockType({ x, y: target, z }, g.water && g.id === "minecraft:dirt" && target >= (sea ?? 62) ? "minecraft:grass_block" : g.id);
    }
  }
}
