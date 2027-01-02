// Was man sieht und hört, wenn jemand arbeitet: Jeder Block klingt nach sich selbst, und bei jedem Handgriff stieben ein paar Splitter von ihm (in Java: Jobs.strike,
// BuilderJob.place, levelEvent 2001). Der Baumeister, der Bauer, der Holzfäller und der Bergmann benutzen dieselben drei Handgriffe:
//   laid(dimension, at, id)      einen Block setzen            struck(dimension, at, id)   ein Hieb darauf            broke(dimension, at, id)   abbauen, ernten
import { BLOCK_COLORS } from "../data/particles.js";
import { particle, sound } from "../core/fx.js";

/** Klanggruppe -> [setzen, abbauen, draufschlagen]; so heißen die Klänge im Spiel (sounds.json, block_sounds) */
const TONES = {
  stone: ["place.stone", "dig.stone", "hit.stone"], wood: ["place.wood", "dig.wood", "hit.wood"], grass: ["place.grass", "dig.grass", "hit.grass"], gravel: ["place.gravel", "dig.gravel", "hit.gravel"],
  sand: ["place.sand", "dig.sand", "hit.sand"], cloth: ["place.cloth", "dig.cloth", "hit.cloth"], glass: ["place.stone", "random.glass", "hit.stone"], iron: ["place.iron", "break.iron", "hit.iron"],
  copper: ["place.copper", "dig.copper", "hit.copper"], slate: ["place.deepslate_bricks", "dig.deepslate_bricks", "hit.deepslate_bricks"], lantern: ["block.lantern.place", "block.lantern.break", "block.lantern.hit"],
  scaffold: ["block.scaffolding.place", "block.scaffolding.break", "block.scaffolding.hit"], candle: ["place.candle", "dig.candle", "hit.candle"],
};
/** Welcher Block in welche Gruppe gehört; das Erste, das passt, gilt. Alles andere ist Stein. */
const KINDS = [
  [/glass_bench|roof_tile|stonecutter|grindstone|furnace|smoker|_ore$/, "stone"], [/scaffold/, "scaffold"], [/glass|stained_window/, "glass"], [/(?<!jack_o_)lantern|chandelier/, "lantern"], [/candle(?!_sconce)/, "candle"],
  [/wool|carpet/, "cloth"], [/iron_(bars|door|trapdoor|block|chain)|:chain$|anvil|:bell$|rail$|cauldron|hopper|gold_leaf/, "iron"], [/copper|lightning_rod/, "copper"], [/deepslate|dark_stone|slate_shingle/, "slate"],
  [/leaves|sapling|propagule|topiary|azalea|hay_block|:target$|moss_(block|carpet)|_bush$|rose|tulip|poppy|cornflower|daisy|allium|bluet|lily|orchid|dandelion|peony|lilac|lavender|fern|grass|vine|wheat|carrots|potatoes|beetroot|onions|cabbages|tomatoes|barley|grapes|garlic_crop|hops/, "grass"],
  [/(?<!mud)sand$|concrete_powder/, "sand"], [/dirt|gravel|farmland|podzol|mycelium|_path$|mud$|clay$/, "gravel"],
  [/_log$|_wood$|_stem$|_hyphae$|plank|spruce|oak|birch|jungle|acacia|mangrove|cherry|bamboo|timber|wooden|barrel|chest|door|bench|table|chair|shelf|lectern|loom|ladder|sign|banner|:bed$|bunk|shutters|composter|campfire|pumpkin|melon|lever|shingle|throne|ledger|register|:feast$/, "wood"],
];
const groups = new Map();
const groupOf = id => {
  let group = groups.get(id);
  if (!group) groups.set(id, (group = KINDS.find(([names]) => names.test(id))?.[1] ?? "stone"));
  return group;
};
/** Der Klang dieses Blocks: `how` 0 setzen, 1 abbauen, 2 draufschlagen. */
export const toneOf = (id, how) => TONES[groupOf(id)][how];

/** Splitter dieses Blocks um seine Mitte. (Kennt die Tafel seine Farbe nicht, sagt sie der Block, der dort steht.) */
export const crumbs = (dimension, at, id, count = 5, spread = 0.3) => void particle(dimension, "block", { x: Math.floor(at.x) + 0.5, y: Math.floor(at.y) + 0.5, z: Math.floor(at.z) + 0.5 },
  { block: BLOCK_COLORS[id] === undefined && dimension.isChunkLoaded(at) ? dimension.getBlock(at) ?? id : id, count, spread, speed: 0.05 });

/** Ein Block ist gesetzt. `loud`: mit Klang; der Nächste im selben Zug stiebt nur. */
export function laid(dimension, at, id, loud = true) {
  if (loud) sound(dimension, toneOf(id, 0), at, { volume: 0.7, pitch: 0.9 });
  crumbs(dimension, at, id, loud ? 5 : 3);
}
/** Ein Block ist weggeräumt (vom Baumeister: leiser als ein gefällter Stamm). */
export function cleared(dimension, at, id, loud = true) {
  if (loud) sound(dimension, toneOf(id, 1), at, { volume: 0.7, pitch: 0.9 });
  crumbs(dimension, at, id, loud ? 5 : 3);
}
/** Ein Hieb: Er sitzt, aber der Block hält noch. */
export function struck(dimension, at, id) {
  sound(dimension, toneOf(id, 2), at, { volume: 0.6, pitch: 0.8 });
  crumbs(dimension, at, id, 6, 0.25);
}
/** Er ist ab: ein Stamm, eine reife Frucht, eine Mauer. */
export function broke(dimension, at, id) {
  sound(dimension, toneOf(id, 1), at, { pitch: 0.8 });
  crumbs(dimension, at, id, 20, 0.3);
}
/** Jemand greift in eine Truhe oder ein Fass (`shut`: und macht wieder zu). */
export const lid = (dimension, at, shut = false) =>
  sound(dimension, `${dimension.isChunkLoaded(at) && dimension.getBlock(at)?.typeId === "minecraft:barrel" ? "BARREL" : "CHEST"}_${shut ? "CLOSE" : "OPEN"}`, at, { volume: 0.5 });
/** Die Staubwolke, wenn ein ganzer Abschnitt auf einmal steht (oder jemand geht). */
export const puff = (dimension, at, count = 6, spread = { x: 1.2, y: 0.4, z: 1.2 }, speed = 0.01) => void particle(dimension, "poof", at, { count, spread, speed });
