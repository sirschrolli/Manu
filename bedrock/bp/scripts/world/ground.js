// Das Gelände lesen und ebnen: Wo ist der Boden unter Bäumen und Wasser, ist er natürlich, wie schräg ist er – und wie bekommt ein Bauwerk
// einen Platz, der aussieht, als wäre er immer da gewesen (Fundament, sanfter Übergang ringsum, keine halben Bäume).
//
// Roden, Festigen und Ebnen schreiben auf eine Schiefertafel (slate.js): `clearTrees(tafel, …)`, `level(relief, …, { slate: tafel })` – gesetzt wird, wenn der
// Aufrufer `tafel.carve()` laufen lässt. Mit einer Dimension statt einer Tafel (oder ohne) setzen sie gleich selbst.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { HOLLOW } from "../data/firm.js";
import { boughs } from "./boughs.js";
import { Slate } from "./slate.js";

const AIR = "minecraft:air", WATER = "minecraft:water";
/** Was auf dem Boden steht, aber nicht Boden ist */
const SOFT = new RegExp("^[a-z]+:(?:.*(?:_leaves|leaves_flowered|_log|_wood|_stem|_hyphae|_sapling|_roots|_vines?|vines?_|_plant|_bush|_carpet|_petals|_coral|_fan|"
  + "_mushroom|_mushroom_block|_fungus|_wart_block|_sprouts|_flower|_tulip|_orchid|_bluet|_daisy|_grass|_nest|_foliage|_cap|_crystal_cluster|_layer|_berries)|"
  + "air|vine|web|leaf_litter|kelp|seagrass|reeds|bamboo|cactus|fern|large_fern|tallgrass|deadbush|waterlily|dandelion|poppy|cornflower|allium|lilac|peony|"
  + "wildflowers|bush|firefly_bush|short_grass|tall_grass|sunflower|rose_bush|snow_layer|sea_pickle|shroomlight|mangrove_propagule|cocoa|bee_nest|bubble_column|"
  + "ghostcap|moonbell|starlace|star_blossom|moon_fern|pale_grass|reed|fire|soul_fire|pointed_dripstone|big_dripleaf|small_dripleaf_block|pumpkin|melon_block|"
  + "sweet_berry_bush|torchflower|pitcher_plant|open_eyeblossom|closed_eyeblossom|cactus_flower|creaking_heart|resin_clump|glow_lichen|red_mushroom|brown_mushroom|"
  + "vale_iris|bone_bloom|dragon_thorn|dragon_fang|dragon_bone_block|dragon_bone_slab|petrified_horn|withered_fence)$");
/** Gewachsener Boden – steht dort etwas anderes, hat schon jemand gebaut (auch Minecraft selbst) */
const NATURAL = new RegExp("^[a-z]+:(?:.*(?:_grass|grass_block|dirt|_soil|_sand|sandstone|_stone|stone|_ice|ice|_clay|terracotta|_ore|_moss|moss_block|_gravel|"
  + "_nylium|_marble|stardust|_rock|_shale|_mycelium)|dirt_with_roots|coarse_dirt|podzol|mycelium|mud|sand|red_sand|gravel|granite|diorite|andesite|tuff|calcite|"
  + "deepslate|snow|powder_snow|clay|netherrack|soul_sand|soul_soil|basalt|blackstone|magma|end_stone|dripstone_block|smooth_basalt|farmland|grass_path|obsidian|"
  + "ash_block|peat|rubble|shale|glacier_ice|lava|water|flowing_water|flowing_lava|bedrock|nacre_block|cinder_soil|amethyst_block|(?:cracked_)?red_earth|"
  + "(?:rust_)?dragon_fossil)$");
const NOT_NATURAL = /(?:cobblestone|cut_|chiseled|smooth_(?:stone|sandstone|red)|polished|brick|planks|slab|stairs|wall|glass|wool|concrete)/;

const soft = new Map(), natural = new Map();
const known = (map, id, test) => {
  let found = map.get(id);
  if (found === undefined) map.set(id, (found = test(id)));
  return found;
};
/** Boden, der nur heißt wie ein Gewächs */
const TURF = /:(?:fae|shadow)_grass$/;
export const isSoft = id => known(soft, id, i => SOFT.test(i) && !TURF.test(i));
export const isNatural = id => known(natural, id, i => NATURAL.test(i) && !NOT_NATURAL.test(i));
/** Heißt wie ein Gewächs und trägt doch: Holz, Laub, Pilzhüte, Laternen, Töpfe … */
const TOUGH = new RegExp("^minecraft:icicle$|:(?:.*(?:leaves|leaves_flowered|_log|_wood|(?<!melon|pumpkin)_stem|_hyphae|_wart_block|_mushroom_block|_cap|_lantern|_hanging_sign|"
  + "_golem_statue)|potted_\\w+|(?:amethyst|star_quartz)_cluster|(?:muddy_)?mangrove_roots|gnarled_roots|dirt_with_roots|creaking_heart|cactus|pumpkin|melon_block|shroomlight|"
  + "bee_nest|chorus_plant|chorus_flower|waterlily|big_dripleaf|crystal_foliage|raven_banner|temple_door|soul_bell|topiary_ball|pitcher_crop)$");
/** Durchlässig, obwohl es nicht wie ein Gewächs heißt */
const OPEN = new RegExp(":(?:.*(?:_portal|_rift|_torch|_torch_\\w+|_banner|_web|_sign|_button|_pressure_plate|rail|_door|_shelf|_sconce|_crop|_shells|_statue|_anemone|_mirror|bell|_patch|_cluster)|"
  + "(?:light_block|topiary|colored_torch)_\\w+|torch|tide_gate|dungeon_gate|dungeon_exit|redstone_wire|trip_wire|tripwire_hook|lever|ladder|frame|glow_frame|scaffolding|chalkboard|"
  + "wheat|carrots|potatoes|beetroot|nether_wart|melon_stem|pumpkin_stem|frog_spawn|sculk_vein|spore_blossom|pale_hanging_moss|wither_rose|golden_dandelion|lily_of_the_valley|"
  + "red_shrub|thornbriar|bramble|\\w+_petals|\\w+_wisteria_vines(?:_plant)?|vale_iris|dragon_thorn|bone_bloom|dragon_fang|soul_reeds|lantern_mushroom|void_bloom|fireweed|glowcap|glow_algae|gladiator_net|life_blossom|rice|ender_fern|barley|market_stall|fae_rose|"
  + "garden_rose|rose_arch|ember_peppers|quicksand|quagmire|onions|shadow_tubers|storm_crystal|duskgrain|hops|lavender|snare|silk_strands|tube_worms|moonflower|grapes|tomatoes|"
  + "cabbages|giant_kelp|ender_shroom|ash_snow|wildfire|chandelier|fire_lily|icicle|invisible_bedrock)$");
const firm = new Map(), open = new Map();
/** Liegt oder steht nur auf dem Boden (Muscheln, Riesentang, Fackeln, Feldfrüchte …) */
const isOpen = id => known(open, id, i => OPEN.test(i) && !TOUGH.test(i) && i !== "minecraft:bell");
const OURS = "kingdomsatwar:";
/**
 * Kann man darauf stehen (und stieße man sich daran)? Ob ein Block fest ist, verrät Bedrock Scripts nur in Versuchsfassungen: `Block.isSolid` ist sonst immer undefined.
 * Bei unseren Blöcken steht es in ihren Dateien (tools/kaw/firm.py), bei denen von Minecraft hilft nur der Name. Mit Strahlen an allen Blöcken nachgemessen (tests/fest.js).
 */
export const isFirm = block => !!block && !block.isAir && !block.isLiquid && known(firm, block.typeId, id => (id.startsWith(OURS) ? !HOLLOW.has(id.slice(OURS.length))
  : TOUGH.test(id) || (!isSoft(id) && !(OPEN.test(id) && id !== "minecraft:bell"))));
export const isWater = id => id === WATER || id === "minecraft:flowing_water";

/**
 * Worauf man zu stehen (oder zu schwimmen) käme, fiele man hier hinab: der nächste Block mit Körper – auch Laub, Stufen, Zäune, Glas – oder die Fläche von Wasser
 * und Lava (`isLiquid`); undefined, wenn auf `far` Blöcken nichts kommt oder nichts geladen ist. Der Block an der Stelle selbst zählt mit.
 * (Gemessen, tests/oberster.js: `getBlockBelow` mit `includePassableBlocks: false` sieht nur volle Blöcke, und Wasser auch mit `includeLiquidBlocks` nie.)
 */
export function footing(dimension, { x, y, z }, far = 64) {
  const least = y - far;
  try {
    for (let i = 0; i < 16 && y > least; i++) {
      const block = dimension.getBlockBelow({ x, y, z }, { includePassableBlocks: true, includeLiquidBlocks: true, maxDistance: Math.ceil(y - least) });
      if (!block || block.isLiquid || underWater(block) || isFirm(block)) return block;
      y = block.y - 1;                                                       // Gras, Schnee, eine Fackel: darunter weiter
    }
  } catch {
    // nicht geladen oder unter der Welt
  }
  return undefined;
}

const underWater = block => block && (isWater(block.typeId) || block.isWaterlogged || /kelp|seagrass/.test(block.typeId));

/** Meeresspiegel der Oberwelt: Dort liegt fast alles Wasser, dort wird zuerst nachgesehen. */
const SEA = 62;
/** Unsichtbar und nirgends Boden: der Platzhalter über offener Erde (tools/kaw/puzzle.py) und im Ende der Merkstein ganz unten in jedem Chunk (cities.js), auch über der Leere */
const HUSH = "kingdomsatwar:site_hush";
/** Der Boden einer Säule: { y, id, water } – `water`: wie viele Blöcke Wasser darüber stehen; undefined, wo nichts ist oder nichts geladen. */
export function groundAt(dimension, x, z, from) {
  try {
    let block = from === undefined ? dimension.getTopmostBlock({ x, z }) : dimension.getTopmostBlock({ x, z }, from);
    for (let i = 0; block && i < 120; i++) {
      const id = block.typeId;
      // (Eis auf dem Meer ist kein Land, und auf Muscheln oder Tang steht kein Haus: Sonst schüttete `level` Senken damit zu)
      if (id !== HUSH && !isWater(id) && !isSoft(id) && !isOpen(id) && !(id === "minecraft:ice" && underWater(block.below()))) return { y: block.y, id, water: depthAt(dimension, x, block.y, z) };
      block = block.below();
    }
  } catch {
    // nicht geladen
  }
  return undefined;
}
/** Das Spiel überspringt Wasser bei der Suche von oben: nachsehen, was über dem Boden steht. */
function depthAt(dimension, x, y, z) {
  if (!underWater(dimension.getBlock({ x, y: y + 1, z }))) return 0;
  if (y < SEA && underWater(dimension.getBlock({ x, y: SEA, z })) && !underWater(dimension.getBlock({ x, y: SEA + 1, z }))) return SEA - y;
  let water = 1;
  while (water < 80 && underWater(dimension.getBlock({ x, y: y + water + 1, z }))) water++;
  return water;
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

  /** Überblick über ein Rechteck: tiefste, höchste, mittlere Höhe, Anteil Wasser und Anteil Gebautes. (Für große Rechtecke: `yield* scan(…)`.) */
  survey(...area) {
    const steps = this.scan(...area);
    for (;;) {
      const { done, value } = steps.next();
      if (done) return value;
    }
  }

  /** Dasselbe in kleinen Schritten */
  *scan(x0, z0, x1, z1, step = 6) {
    const heights = [];
    let water = 0, built = 0, none = 0, deep = 0, seen = 0;
    for (let x = x0; x <= x1; x += step) {
      for (let z = z0; z <= z1; z += step) {
        if (++seen % 20 === 0) yield;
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

/** Füllt einen Kasten in Stücken von höchstens 4.096 Blöcken: Ein Block kostet auf dem Server rund eine Mikrosekunde, auf einem Handy das Vierfache. */
export function* fill(dimension, x0, y0, z0, x1, y1, z1, block, options) {
  for (let y = y0; y <= y1; y += 16) {
    for (let x = x0; x <= x1; x += 16) {
      for (let z = z0; z <= z1; z += 16) {
        dimension.fillBlocks(new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 15, y1), z: Math.min(z + 15, z1) }), block, options);
        yield;
      }
    }
  }
}

/** Alles, was zu Bäumen gehört (zum Roden). */
const TREES = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak"].flatMap(w => [`minecraft:${w}_log`, `minecraft:${w}_wood`,
  `minecraft:${w}_leaves`]).concat(["minecraft:azalea_leaves", "minecraft:azalea_leaves_flowered", "minecraft:vine", "minecraft:cave_vines", "minecraft:cave_vines_body_with_berries", "minecraft:cave_vines_head_with_berries", "minecraft:mangrove_roots", "minecraft:bee_nest",
  "minecraft:brown_mushroom_block", "minecraft:red_mushroom_block", "minecraft:mushroom_stem", "minecraft:bamboo", "minecraft:pale_hanging_moss", "minecraft:cocoa",
  "minecraft:crimson_stem", "minecraft:warped_stem", "minecraft:nether_wart_block", "minecraft:warped_wart_block", "minecraft:shroomlight", "minecraft:weeping_vines",
  "minecraft:chorus_plant", "minecraft:chorus_flower", "minecraft:cactus"],
  ["ancient", "charred", "glimmer", "shadow", "bleached", "ender", "wisteria", "withered"].flatMap(w => [`kingdomsatwar:${w}_log`, `kingdomsatwar:${w}_leaves`]),
  // … und was auf dem Drachenfriedhof herumsteht: Wer dort baut, räumt die Gerippe fort
  ["wisteria_wood", "withered_fence", "dragon_bone_block", "dragon_bone_slab", "petrified_horn", "dragon_fang"].map(n => `kingdomsatwar:${n}`), ["violet", "white", "pink"].flatMap(c => ["leaves", "vines", "vines_plant"].map(part => `kingdomsatwar:${c}_wisteria_${part}`)));
let felling, woods, leaves;

/** Wie `fillBlocks` mit einem Filter, nur auf der Tafel: Was in dem Kasten zu `filter` passt, wird `what`. Was schon auf der Tafel steht, bleibt. */
export function* sift(slate, x0, y0, z0, x1, y1, z1, what, filter, keep) {
  const n = slate.number(what);
  let work = 0;
  for (let y = y0; y <= y1; y += 32) {
    for (let x = x0; x <= x1; x += 16) {
      for (let z = z0; z <= z1; z += 16) {
        const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
        for (const at of slate.dimension.getBlocks(box, filter, true).getBlockLocationIterator()) {
          if (!slate.at(at.x, at.y, at.z) && (!keep || keep(at.x, at.y, at.z))) slate.run(at.x, at.z, at.y, at.y, n);
          if (++work % 250 === 0) yield;
        }
        yield;
      }
    }
  }
}

/** Holt die Bäume aus einem Kasten – nur Holz, Laub und Ranken, das Gelände bleibt. Zweige, die danach daneben in der Luft hingen, gehen mit. */
export function* clearTrees(target, x0, y0, z0, x1, y1, z1, exists) {
  if (!felling) {
    const all = TREES.filter(exists);
    felling = { includeTypes: all };
    woods = all.filter(id => /(_log|_wood|(crimson|warped)_stem)$/.test(id));
    leaves = all.filter(id => /leaves/.test(id));
  }
  const slate = target instanceof Slate ? target : new Slate(target);
  yield* sift(slate, x0, y0, z0, x1, y1, z1, AIR, felling);
  yield* boughs(slate, [x0, y0, z0, x1, y1, z1], woods, leaves);
  if (slate !== target) yield* slate.carve();
}

const FALLING = { includeTypes: ["minecraft:gravel", "minecraft:sand", "minecraft:red_sand", "minecraft:suspicious_gravel", "minecraft:suspicious_sand"] };
/** Festigt den Fels rings um einen Hohlraum: Sonst rutscht der Kies darüber hinein, sobald der Raum entsteht. (Am Rand des Geladenen bleibt liegen, was
 *  liegt: Dort ist ohnehin schon wieder fester Fels.) */
export function* steady(slate, x0, y0, z0, x1, y1, z1) {
  if (y0 < 0) yield* sift(slate, x0, y0, z0, x1, Math.min(y1, -1), z1, "minecraft:deepslate", FALLING);
  if (y1 >= 0) yield* sift(slate, x0, Math.max(y0, 0), z0, x1, y1, z1, "minecraft:stone", FALLING);
}

let weeds;
/** Fällt nicht ab, oder soll auch ohne Boden bleiben (was an Wänden hängt, regelt sich selbst; Bäume nimmt `clearTrees`) */
const FAST_HELD = new RegExp(":(?:air|fire|soul_fire|web|bubble_column|snow_layer|.*(?:_leaves|leaves_flowered|_log|_wood|_stem|_hyphae|_vines?|vines?_.*|vine|_sign|_banner|_door|_torch|torch|rail|"
  + "_portal|_rift|_button|_pressure_plate|light_block_\\d+))$");
/** Alles, was abfällt, wenn ihm der Boden genommen wird: Gras, Blumen, Laubstreu, Seegras, Tang, Muscheln … (einmal aus allen Blöcken des Spiels gesucht,
 *  nach und nach: Es sind über zweitausend) */
function* weedTypes() {
  if (weeds) return weeds;
  const found = [], trees = new Set(TREES);
  let n = 0;
  for (const { id } of BlockTypes.getAll()) {
    if ((isSoft(id) || isOpen(id)) && !trees.has(id) && !TOUGH.test(id) && !FAST_HELD.test(id)) found.push(id);
    if (++n % 50 === 0) yield;
  }
  return (weeds = found);
}
/**
 * Merkt in einem Kasten alle Pflanzen vor, deren Boden die Tafel ändert oder an deren Stelle etwas anderes kommt (`within`: auch die hier, denn gleich wird
 * gebaut). Sie verschwinden einen Augenblick vor allem anderen – sonst fielen sie als Gegenstände herunter und lägen zu Hunderten herum, sobald jemand kommt.
 */
export function* weed(slate, x0, y0, z0, x1, y1, z1, within) {
  const { dimension } = slate, includeTypes = yield* weedTypes();
  let work = 0;
  const gone = new Set(), keyOf = (x, y, z) => (y + 64) * 1048576 + (x - x0) * 1024 + z - z0;
  for (let y = y0; y <= y1; y += 32) {
    for (let x = x0; x <= x1; x += 16) {
      for (let z = z0; z <= z1; z += 16) {
        const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
        // von unten nach oben: Wem der Halm darunter genommen wird, der fällt auch
        const list = [...dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator()].sort((a, b) => a.y - b.y);
        for (const p of list) {
          if (!slate.at(p.x, p.y, p.z) && !slate.at(p.x, p.y - 1, p.z) && !gone.has(keyOf(p.x, p.y - 1, p.z)) && !within?.(p.x, p.y, p.z)) continue;
          const plant = dimension.getBlock(p);
          if (!plant) continue;
          gone.add(keyOf(p.x, p.y, p.z));
          slate.pluck(p.x, p.y, p.z, plant.isWaterlogged || /kelp|seagrass/.test(plant.typeId) ? WATER : AIR);
          if (++work % 120 === 0) yield;
        }
        yield;
      }
    }
  }
}

/** Womit ein Boden unter der obersten Schicht weitergeht. */
const UNDER = { "minecraft:grass_block": "minecraft:dirt", "minecraft:podzol": "minecraft:dirt", "minecraft:mycelium": "minecraft:dirt", "minecraft:grass_path": "minecraft:dirt",
  "minecraft:farmland": "minecraft:dirt", "minecraft:sand": "minecraft:sandstone", "minecraft:red_sand": "minecraft:red_sandstone", "minecraft:crimson_nylium": "minecraft:netherrack",
  "minecraft:warped_nylium": "minecraft:netherrack", "minecraft:powder_snow": "minecraft:snow", "minecraft:gravel": "minecraft:stone", "minecraft:magma": "minecraft:netherrack",
  "kingdomsatwar:shadow_grass": "kingdomsatwar:shadow_soil", "kingdomsatwar:fae_grass": "kingdomsatwar:fae_soil", "kingdomsatwar:ash_block": "kingdomsatwar:cinder_soil",
  "kingdomsatwar:ender_moss": "minecraft:end_stone", "minecraft:ice": "minecraft:dirt", "minecraft:water": "minecraft:sand" };
export const under = id => UNDER[id] ?? id;

/** Abstand jeder Zelle zum Grundriss (halbe Blöcke, höchstens `limit`); `rows`: [z der ersten Reihe, x0, x1, x0, x1 …] */
export function distances(rows, margin) {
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
 * (unter Wasser: Wasser). `track`: `relief` kennt danach die neuen Höhen. `base`: woraus unter dem Bauwerk ein Sims wächst, wo gar kein Boden ist (Rand einer Insel im End). `slate`: die Tafel.
 */
export function* level(relief, rows, ox, oz, floor, { margin = 7, fluid = AIR, clear = 0, sea, base, slate: given, track } = {}) {
  const { cells, wide, long, x0, z0, far } = distances(rows, margin), slate = given ?? new Slate(relief.dimension), empty = slate.number(fluid);
  /** Wo im Grundriss über dem neuen Boden noch etwas stehen könnte: 1 bis `clear`, 2 zwei Lagen höher (dort wurde abgetragen) */
  const above = new Uint8Array(clear ? wide * long : 0), shared = slate.columns.size > 0;
  let work = 0;
  for (let j = 0; j < long; j++) {
    for (let i = 0; i < wide; i++) {
      const d = cells[j * wide + i];
      if (d >= far) continue;
      const x = ox + x0 + i, z = oz + z0 + j, g = relief.at(x, z);
      if (++work % 24 === 0) yield;
      const inside = d <= 1;
      if (!g) {
        if (inside && base) slate.run(x, z, floor - 2 - ((x * 7 + z * 13) & 3), floor, base);
        continue;
      }
      // (was nebenan schon gebaut ist, bleibt)
      if (!inside && !isNatural(g.id)) continue;
      let target = inside ? floor : Math.round(floor + (g.y - floor) * smooth(d / far));
      // ein Ufer bleibt ein Ufer: außerhalb des Grundrisses wird Wasser nicht zugeschüttet
      if (!inside && g.water && fluid === AIR && target > g.y && (sea === undefined || target <= sea)) target = g.y;
      if (target === g.y) {
        if (inside && clear) above[j * wide + i] = 1;
        continue;
      }
      const soil = under(g.id);
      if (target > g.y) {
        if (soil !== g.id) slate.run(x, z, g.y, g.y, soil);
        slate.run(x, z, g.y + 1, target - 1, soil);
      } else {
        slate.run(x, z, target + 1, g.y + 2, empty);
        if (inside && clear) above[j * wide + i] = 2;
      }
      slate.run(x, z, target, target, g.water && g.id === "minecraft:dirt" && target >= (sea ?? 62) ? "minecraft:grass_block" : g.id);
      if (track) relief.columns.set(x * 65536 + z, { ...g, y: target, water: Math.max(0, g.y + g.water - target) });
    }
  }
  if (clear) {
    // was der Übergang des Nachbarhauses hier schon aufgeschüttet hat, kommt auch wieder fort
    for (let i = 0; shared && i < above.length; i++) {
      if (!above[i]) continue;
      const x = ox + x0 + (i % wide), z = oz + z0 + Math.floor(i / wide), top = floor + clear + (above[i] === 2 ? 2 : 0);
      for (let y = floor + 1; y <= top; y++) if (slate.at(x, y, z)) slate.run(x, z, y, y, empty);
      if (++work % 40 === 0) yield;
    }
    const [west, north] = [ox + x0, oz + z0], keep = (x, y, z) => {
      const mark = above[(z - north) * wide + x - west];
      return mark === 2 || (mark === 1 && y <= floor + clear);
    };
    yield* sift(slate, west + margin - 1, floor + 1, north + margin - 1, west + wide - margin, floor + clear + 2, north + long - margin, empty, { excludeTypes: [AIR] }, keep);
  }
  if (!given) yield* slate.carve();
}
