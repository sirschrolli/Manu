// Was Minecraft in altem Land gebaut hat: finden, ansehen, abtragen. Von selbst reißt sich nichts ab – das entscheidet ein Spielleiter (admin/oldworld.js).
//
//   const found = await search(dimension, at, 300);          // [{ kind, x, z, spot }]: was nach der Rechnung (vanilla.js) hier stehen müsste und wirklich steht
//   const plan = await survey(dimension, found[0], tell);    // sieht es sich genau an: was verschwindet, wer dort wohnt, wo schon jemand gebaut hat
//   await raze(dimension, plan, tell);                       // trägt es ab und heilt das Land (heal.js)
//
// Was Spieler gebaut haben, bleibt stehen: Ein Dorf kennt das Addon Haus für Haus (pieces.js) und nimmt nur Blöcke fort, die genau dorthin gehören. Alles
// andere steht für sich in einem engen Kasten, dessen Platz feststeht; dort zählt, woraus es gebaut ist.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { isNewLand } from "../core/lands.js";
import { groundAt, isFirm } from "./ground.js";
import { BASE, breath, LEVEL, UPON, Wound } from "./heal.js";
import { withLoaded } from "./load.js";
import { work } from "./pace.js";
import { kin, learn, place, recognise, whence } from "./pieces.js";
import { placesNear } from "./places.js";
import { Slate } from "./slate.js";
import { clear, ruinGrid, spots, whereIs } from "./vanilla.js";

const LINE = "ruine", MS = 2, ICE = "minecraft:ice";
const mc = names => names.split(" ").map(name => `minecraft:${name}`);
const short = id => id.replace("minecraft:", "");

/** Alle Blöcke des Spiels, deren Name zu einem Muster passt (jedes nur einmal gesucht) */
const lists = new Map();
function* typesLike(test, rest) {
  const key = String(test);
  if (lists.has(key)) return lists.get(key);
  const out = [];
  let n = 0;
  for (const { id } of BlockTypes.getAll()) {
    if (id.startsWith("minecraft:") && test.test(short(id))) out.push(id);
    if (++n % 200 === 0) yield* rest();
  }
  lists.set(key, out);
  return out;
}
/** Jeder Block einer Sorte in einem Kasten: `fn(ort, kennung)` */
function* each(dimension, { x0, y0, z0, x1, y1, z1 }, includeTypes, rest, fn) {
  for (let y = y0; y <= y1; y += 32) {
    for (let x = x0; x <= x1; x += 16) {
      for (let z = z0; z <= z1; z += 16) {
        const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
        let n = 0;
        for (const at of dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator()) {
          const block = dimension.getBlock(at);
          if (block) fn(at, short(block.typeId));
          if (++n % 60 === 0) yield* rest();
        }
        yield* rest();
      }
    }
  }
}

// ------------------------------------------------------------------------------------------------ Was es gibt
const WOODS = "(?:oak|spruce|birch|jungle|acacia|dark_oak|mangrove|cherry|pale_oak)";
const TIMBER = new RegExp(`^(?:stripped_)?${WOODS}_(?:log|wood|planks|stairs|slab|double_slab|fence|fence_gate|door|trapdoor|button|pressure_plate|standing_sign|wall_sign)$|^(?:wooden_door|trapdoor|fence_gate|wooden_button|wooden_pressure_plate|standing_sign|wall_sign)$`);
const SANDY = /^(?:cut_|chiseled_|smooth_)?(?:red_)?sandstone(?:_stairs|_slab|_double_slab|_wall)?$/;
const BRICKY = /^(?:mossy_|cracked_|chiseled_)?stone_bricks?(?:_stairs|_slab|_double_slab|_wall)?$/;
const ROUGH = /^(?:mossy_)?cobblestone(?:_stairs|_slab|_double_slab|_wall)?$|^stone_stairs$|^normal_stone_slab$/;
const either = (...tests) => new RegExp(tests.map(t => (t instanceof RegExp ? t.source : t)).join("|"));
/**
 * Art -> { grid: Raster (vanilla.js), box: so weit reicht es von der Ecke seines Chunks (x0, z0, x1, z1 – an vielen Weltsamen nachgemessen), signs: [[Blöcke,
 * mindestens so viele] …] daran erkennt man es, made: woraus es besteht, low, high: Höhen, folk: wer dort wohnt, rooms: es hat Keller, core: Bruchstein
 * gehört nur rings um diese Blöcke dazu (den Turm) oder dicht ans übrige Bauwerk, anderswo sind es Findlinge }
 */
export const KINDS = {
  village: { grid: "village", box: [-112, -112, 127, 127], signs: [["bell bed grass_path composter hay_block farmland smooth_sandstone cut_sandstone white_terracotta orange_terracotta packed_ice", 10],
    ["bell bed wooden_door spruce_door jungle_door acacia_door chest composter lectern smoker barrel", 2]], folk: "villager_v2 villager cat iron_golem zombie_villager_v2 zombie_villager" },
  outpost: { grid: "outpost", box: [-40, -40, 40, 40], signs: [["birch_planks", 40], ["dark_oak_planks dark_oak_log dark_oak_fence", 20]], low: 40, high: 200, folk: "pillager iron_golem allay vindicator", core: "birch_planks",
    made: either(/^(?:stripped_)?dark_oak_(?:log|wood|planks|stairs|slab|double_slab|fence|fence_gate|door|trapdoor)$/, /^birch_(?:planks|log)$/, ROUGH,
      /^(?:white_wool|chest|torch|colored_torch_.*|standing_banner|wall_banner|pumpkin|carved_pumpkin|lit_pumpkin|hay_block|crafting_table|iron_bars|ladder)$/) },
  pyramid: { grid: "temple", box: [0, 0, 20, 20], signs: [["orange_terracotta", 8], ["cut_sandstone chiseled_sandstone sandstone_stairs", 4]], low: 34, high: 110, folk: "", rooms: true,
    made: either(SANDY, /^(?:orange_terracotta|blue_terracotta|stone_pressure_plate|tnt|chest|suspicious_sand)$/) },
  jungle: { grid: "temple", box: [-1, -1, 16, 16], signs: [["mossy_cobblestone cobblestone", 60], ["tripwire_hook trip_wire dispenser lever sticky_piston redstone_wire", 2]], low: 40, high: 140, folk: "", rooms: true,
    made: either(ROUGH, BRICKY, /^(?:tripwire_hook|trip_wire|dispenser|lever|sticky_piston|piston|sticky_piston_arm_collision|piston_arm_collision|redstone_wire|(?:un)?powered_repeater|chest|vine)$/) },
  hut: { grid: "temple", box: [-1, -1, 9, 9], signs: [["spruce_planks", 20], ["cauldron crafting_table flower_pot", 1]], low: 50, high: 100, folk: "witch cat",
    made: /^(?:spruce_(?:planks|stairs)|oak_(?:log|fence)|cauldron|crafting_table|flower_pot|potted_red_mushroom)$/ },
  igloo: { grid: "temple", box: [-8, -8, 9, 9], signs: [["white_carpet light_gray_carpet", 3], ["furnace crafting_table bed", 1]], low: 0, high: 160, folk: "villager_v2 zombie_villager_v2", rooms: true,
    made: either(BRICKY, "^(?:infested_.*|monster_egg|white_carpet|light_gray_carpet|red_carpet|bed|crafting_table|furnace|redstone_torch|trapdoor|ladder|iron_bars|brewing_stand|cauldron|web|chest|spruce_(?:planks|stairs|slab|double_slab|trapdoor|fence)|"
      + "oak_wall_sign|wall_sign|flower_pot|potted_cactus|torch|polished_andesite)$") },
  shipwreck: { grid: "shipwreck", box: [-4, -4, 32, 32], signs: [["oak_planks spruce_planks birch_planks jungle_planks acacia_planks dark_oak_planks mangrove_planks oak_stairs spruce_stairs birch_stairs jungle_stairs acacia_stairs dark_oak_stairs", 30]],
    low: 20, high: 100, folk: "", made: either(TIMBER, /^chest$/) },
  ruins: { grid: "ruins", box: [-24, -24, 40, 40], signs: [["stone_bricks cracked_stone_bricks mossy_stone_bricks chiseled_stone_bricks cut_sandstone smooth_sandstone chiseled_sandstone polished_granite polished_diorite", 8]], low: 0, high: 64, folk: "drowned",
    made: either(BRICKY, /^(?:cut|smooth|chiseled)_sandstone.*$/, /^sandstone_(?:stairs|slab|double_slab|wall)$/, /^polished_(?:granite|diorite|andesite).*$/, /^(?:light_blue|magenta|purple|blue|cyan)_(?:glazed_)?terracotta$/,
      /^(?:cobblestone|sea_lantern|chest|bricks|brick_block|suspicious_sand|suspicious_gravel|obsidian|prismarine.*|spruce_planks|dark_oak_planks|nether_brick)$/) },
  monument: { grid: "monument", box: [-24, -24, 40, 40], signs: [["prismarine prismarine_bricks dark_prismarine sea_lantern", 200]], low: 30, high: 64, folk: "guardian elder_guardian", rooms: true,
    made: /^(?:prismarine.*|dark_prismarine.*|sea_lantern|gold_block|wet_sponge|sponge)$/ },
  mansion: { grid: "mansion", box: [-64, -64, 79, 79], signs: [["dark_oak_planks birch_planks", 200], ["cobblestone cobblestone_wall", 40]], low: 40, high: 170, folk: "vindicator evocation_illager vex allay illusioner",
    made: either(/^(?:stripped_)?(?:dark_oak|birch|oak|spruce|jungle|acacia)_(?!sapling|leaves).*$/, ROUGH, /_carpet$/, /_wool$/, /glass/, /_stained_glass_pane$/,
      "^(?:bookshelf|chest|trapped_chest|torch|lever|iron_door|stone_button|flower_pot|potted_.*|tnt|obsidian|diamond_block|lapis_block|"
      + "crafting_table|lectern|cartography_table|loom|web|wheat|reeds|melon_stem|pumpkin_stem|farmland|bed|ladder|rail|standing_banner|wall_banner|anvil|cauldron|brown_mushroom_block|lava|redstone_wire|.*_terracotta|polished_andesite|smooth_stone_slab|smooth_stone_double_slab)$") },
  portal: { grid: "portal", box: [-26, -26, 26, 26], signs: [["netherrack", 10]], folk: "" },
};
const exists = names => mc(names).filter(id => BlockTypes.get(id));

/** Was steht an dieser Stelle? (Drei mal drei Chunks müssen geladen sein.) */
function* inspect(dimension, grid, { x, z }, rest) {
  if (grid === ruinGrid(dimension)) {
    // (brennt ihr Tor, benutzt es jemand: Dann steht sie nicht zur Wahl)
    const ruin = yield* whereIs(dimension, { x, z }), lit = ruin && new BlockVolume({ x: ruin.x0 - 4, y: Math.max(dimension.heightRange.min, ruin.y0 - 4), z: ruin.z0 - 4 }, { x: ruin.x1 + 4, y: ruin.y1 + 16, z: ruin.z1 + 4 });
    return ruin && !dimension.containsBlock(lit, { includeTypes: ["minecraft:portal"] }, true) ? "portal" : undefined;
  }
  for (const [kind, { signs, box }] of Object.entries(KINDS).filter(([, k]) => k.grid === grid)) {
    let all = true;
    // (nur dort zählen, wo es wirklich stehen kann – nebenan steht vielleicht etwas Ähnliches von uns)
    const [west, north, east, south] = [Math.max(-16, box[0]), Math.max(-16, box[1]), Math.min(31, box[2]), Math.min(31, box[3])];
    for (const [names, least] of signs) {
      let n = 0;
      for (let y = -32; y < 200 && n < least; y += 32) {
        for (let px = x + west; px <= x + east && n < least; px += 16) {
          for (let pz = z + north; pz <= z + south; pz += 16) {
            n += dimension.getBlocks(new BlockVolume({ x: px, y, z: pz }, { x: Math.min(px + 15, x + east), y: y + 31, z: Math.min(pz + 15, z + south) }), { includeTypes: exists(names) }, true).getCapacity();
            yield* rest();
          }
        }
      }
      if (n < least) {
        all = false;
        break;
      }
    }
    if (all) return kind;
  }
  return undefined;
}

/** Sieht überall nach, wo Minecraft im Umkreis gebaut haben könnte. Das nächste zuerst. */
export async function search(dimension, { x, z }, radius, tell = () => {}) {
  const list = [], out = [];
  // (im Nether stehen nur Portalruinen in einem Raster, das der Weltsamen verrät)
  const grids = dimension.id === "minecraft:overworld" ? new Set(Object.values(KINDS).map(k => k.grid)) : [ruinGrid(dimension)].filter(Boolean);
  for (const grid of grids) for (const spot of spots(grid, { x0: x - radius - 8, z0: z - radius - 8, x1: x + radius - 8, z1: z + radius - 8 })) list.push([grid, spot, Math.hypot(spot.x + 8 - x, spot.z + 8 - z)]);
  const near = list.filter(([, , d]) => d <= radius).sort((a, b) => a[2] - b[2]);
  for (const [i, [grid, spot]] of near.entries()) {
    tell(i / near.length);
    const at = { x: spot.x + 8, z: spot.z + 8 };
    // (was hier von uns steht, sieht mancher Regel nach ähnlich: Glocken, Betten, bemooster Bruchstein)
    if (placesNear(dimension, at, 400).some(({ box: b }) => at.x >= b.x0 - 4 && at.x <= b.x1 + 4 && at.z >= b.z0 - 4 && at.z <= b.z1 + 4)) continue;
    const kind = await withLoaded(dimension, { x0: spot.x - 16, z0: spot.z - 16, x1: spot.x + 31, z1: spot.z + 31 }, () => {
      // in neuem Land entsteht nur noch die Portalruine
      if (grid !== ruinGrid(dimension) && isNewLand(dimension, { ...at, y: 64 })) return undefined;
      return work(inspect(dimension, grid, spot, breath(MS)), "Altes suchen");
    }, LINE);
    if (kind) out.push({ kind, ...at, spot });
  }
  return out;
}

// ------------------------------------------------------------------------------------------------ Ansehen
/** Alles, was jemand gebaut haben kann (auch Minecraft); Stämme gehören dazu, weil sie Hausecken sind */
const BUILT = new RegExp("planks|_log$|_wood$|brick|stairs|slab|glass|door$|wool$|carpet$|^bed$|chest$|furnace$|torch|lantern$|fence|_wall$|terracotta|hardened_clay|_table|(?:hay|melon|iron|gold|diamond|emerald|lapis|coal|copper|netherite|quartz|slime|honey|honeycomb|bone|mushroom)_block$|cobblestone$|bell$|lectern|loom|smoker|barrel|composter|cauldron|grindstone|"
  + "stonecutter|bookshelf|brewing|ladder|flower_pot|farmland|grass_path|wheat|carrots|potatoes|beetroot|(?:melon|pumpkin)_stem$|pumpkin$|cut_|smooth_|chiseled|polished|campfire|^lava$|banner|sign$|button|pressure_plate|rail$|piston|hopper|redstone|lever|_ice$|"
  + "concrete|anvil|frame$|candle|bars$|chain$|shulker|beacon|potted_|web$|snow$|sea_pickle|dispenser|dropper|observer|scaffolding|tnt");
/** … und was davon auch von selbst entsteht (Findlinge, Baumstämme, Pilze, Eis, in der Wüste Felsnadeln mit glattem Sandstein): zählt nicht als „fremd“ */
const WILD = /^smooth_sandstone$|_log$|_wood$|^mossy_cobblestone$|^cobblestone$|mushroom_block|moss_|^snow$|_ice$|^pumpkin$|^melon_block$|^lava$|^clay_block$|^hay_block$|^grass_path$|^farmland$|coral|raw_|^bone_block$|^web$|^sea_pickle$|terracotta$|^hardened_clay$/;
/** Heuballen, Kürbisse, Melonen und Eis liegen in Dörfern als Haufen am Weg (Heu und Melonen auch weiter draußen: Von selbst wachsen sie dort nirgends) */
const HEAP = /^(?:hay_block|melon_block|pumpkin|blue_ice|packed_ice)$/, BALE = /^(?:hay_block|melon_block)$/;
const CAIRN = /^(?:(?:mossy_)?cobblestone(?:_wall|_stairs|_slab)?|stone_stairs|campfire)$/;
/** Was an den Beeten der Dörfer steht: ein Rand aus Falltüren, Eckpfosten mit Fackel, Komposter, eine Stufe, eine Laterne */
const TRIM = /^(?:composter|.*trapdoor|(?:mossy_)?cobblestone(?:_wall|_stairs|_slab)?|stone_stairs|.*_fence|.*_stairs|.*_slab|lantern|torch|campfire|chain|bell|(?:cut_|smooth_)?sandstone(?:_wall)?)$/;
/** Was in alten Stollen steht. Liegt es unter der Erde, hat es niemand gebaut. */
const PIT = /^(?:(?:dark_)?oak_(?:planks|fence)|rail|web|(?:iron_)?chain)$/;
/** Hat in diesem Kasten jemand gebaut? Dann der Kasten (16 × 16), in dem etwas steht. (Was auch von selbst entsteht – Stämme, Findlinge, Eis, Stollen –, zählt nicht.) */
export function* someoneBuilt(dimension, { x0, y0, z0, x1, y1, z1 }, rest) {
  const includeTypes = (yield* typesLike(BUILT, rest)).filter(id => !WILD.test(short(id)));
  for (let y = y0; y <= y1; y += 32) for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    const box = { x0: x, z0: z, x1: Math.min(x + 15, x1), z1: Math.min(z + 15, z1) }, volume = new BlockVolume({ x, y, z }, { x: box.x1, y: Math.min(y + 31, y1), z: box.z1 });
    yield* rest();
    if (!dimension.containsBlock(volume, { includeTypes }, true)) continue;
    for (const at of dimension.getBlocks(volume, { includeTypes }, true).getBlockLocationIterator()) {
      const id = short(dimension.getBlock(at)?.typeId ?? "rail");
      if (!PIT.test(id) || at.y >= (groundAt(dimension, at.x, at.z)?.y ?? -99) - 2) return box;
      yield* rest();
    }
  }
  return undefined;
}
const HOLDS = /chest$|barrel$|furnace$|smoker$|hopper$|dispenser$|dropper$|brewing_stand$|shulker_box$/;
const STYLES = [["desert", /sandstone|jungle_door/], ["savanna", /^acacia_/], ["plains", /^oak_|^stripped_oak|cobblestone/], ["taiga", /^spruce_|cobblestone/], ["snowy", /^stripped_spruce|^spruce_|_ice$|^lantern$/]];

/** Liegt in diesem Behälter etwas? */
function filled(dimension, at) {
  try {
    const box = dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
    return box !== undefined && box.emptySlotsCount < box.size;
  } catch {
    return false;
  }
}
/** Wer schläft hier? [Name, Ort des Betts] von allen, die gerade da sind */
const sleepers = (dimension, inside) => everyone().map(player => [player.name, player.getSpawnPoint()]).filter(([, bed]) => bed && bed.dimension.id === dimension.id && inside(bed));

const owners = [];
/** Was unberührt bleibt, auch wenn es aus denselben Blöcken ist: `spare(dimension => [kasten …])` – die Siedlung der Spieler meldet hier ihre Häuser an. */
export const spare = boxes => void owners.push(boxes);
/** Nimmt alles vom Plan, was in einem fremden Kasten liegt (unsere eigenen Bauwerke, die Siedlung) */
function* respect(dimension, cells, land, rest) {
  const kept = [...placesNear(dimension, { x: (land.x0 + land.x1) / 2, z: (land.z0 + land.z1) / 2 }, 400).map(one => one.box), ...owners.flatMap(boxes => boxes(dimension))]
    .filter(b => b.x1 >= land.x0 && b.x0 <= land.x1 && b.z1 >= land.z0 && b.z0 <= land.z1);
  if (!kept.length) return cells;
  const out = [];
  for (const [i, cell] of cells.entries()) {
    const [x, y, z] = cell;
    if (!kept.some(b => x >= b.x0 - 1 && x <= b.x1 + 1 && z >= b.z0 - 1 && z <= b.z1 + 1 && y >= b.y0 - 2 && y <= b.y1 + 2)) out.push(cell);
    if (i % 200 === 199) yield* rest();
  }
  return out;
}

/** Sieht sich ein Bauwerk genau an. Der Plan sagt, was `raze` tun wird. */
export async function survey(dimension, found, tell = () => {}) {
  const { kind, spot } = found, { box, folk } = KINDS[kind], area = { x0: spot.x + box[0] - 8, z0: spot.z + box[1] - 8, x1: spot.x + box[2] + 8, z1: spot.z + box[3] + 8 };
  if (kind === "portal") return { ...found, area, houses: 0, cells: [], paths: 0, foreign: 0, strange: {}, full: [], sleepers: [], boxes: [], folk: 0 };
  // Nur solange die Blöcke gelesen werden, muss das Land geladen sein, und nie ein ganzes Dorf auf einmal: Gerechnet wird danach, und die Häuser lernt das
  // Addon anderswo kennen.
  const village = kind === "village", someone = [], seen = village ? { blocks: new Map(), odd: new Map(), many: {}, full: new Set() } : undefined;
  let plan;
  for (const part of village ? quarters(area) : [area]) {
    await withLoaded(dimension, part, async () => {
      if (village) await work(collect(dimension, part, seen, breath(MS)), "Dorf ansehen");
      else plan = await work(alone(dimension, kind, spot, area, breath(MS)), "Altes ansehen");
      for (const e of neighbours(dimension, part)) someone.push({ typeId: e.typeId, location: e.location });
    }, LINE);
  }
  if (village) plan = await known(dimension, seen, tell);
  if (!plan) return undefined;
  plan.cells = await work(respect(dimension, plan.cells, area, breath(MS)), "Eigenes aussparen") ?? [];
  // so viel Land braucht das Abtragen: alles, was verschwindet, und ringsum gesunder Boden
  const land = { x0: Infinity, z0: Infinity, x1: -Infinity, z1: -Infinity };
  for (const [x, , z] of plan.cells) {
    land.x0 = Math.min(land.x0, x - 12);
    land.x1 = Math.max(land.x1, x + 12);
    land.z0 = Math.min(land.z0, z - 12);
    land.z1 = Math.max(land.z1, z + 12);
  }
  return { ...found, ...plan, area: plan.cells.length ? land : area, folk: someone.filter(e => dwells(e, folk, plan.boxes)).length };
}
/** Ein großes Gebiet in vier Vierteln */
function quarters({ x0, z0, x1, z1 }) {
  const x = Math.round((x0 + x1) / 32) * 16, z = Math.round((z0 + z1) / 32) * 16;
  return [{ x0, z0, x1: x - 1, z1: z - 1 }, { x0: x, z0, x1, z1: z - 1 }, { x0, z0: z, x1: x - 1, z1 }, { x0: x, z0: z, x1, z1 }];
}

const BEASTS = new Set(mc("cow sheep pig chicken horse donkey rabbit goat"));
/** Alle Wesen in der Gegend, die niemand gezähmt, benannt oder angeleint hat */
function neighbours(dimension, area) {
  const { min, max } = dimension.heightRange;
  return dimension.getEntities({ location: { x: area.x0, y: min, z: area.z0 }, volume: { x: area.x1 - area.x0, y: max - min, z: area.z1 - area.z0 } })
    .filter(e => !e.nameTag && !e.getComponent("minecraft:is_tamed") && !e.getComponent("minecraft:tameable")?.isTamed && !e.getComponent("minecraft:leashable")?.isLeashed);
}
/** Gehört dieses Wesen zum Bauwerk? Seine Leute überall, Vieh nur in den Ställen und Pferchen. */
function dwells({ typeId, location: { x, y, z } }, folk, boxes) {
  if (folk.split(" ").includes(short(typeId))) return true;
  return BEASTS.has(typeId) && boxes.some(b => b.pen && x >= b.x0 - 1 && x <= b.x1 + 2 && y >= b.y0 - 1 && y <= b.y1 + 1 && z >= b.z0 - 1 && z <= b.z1 + 2);
}

/** Was es am Rand eines Dorfs zu Hunderttausenden geben kann, ohne dass jemand gebaut hat: Tafelberge aus gebranntem Ton, Wälder, Eisberge. In einem Haus steckt es auch –
 *  gelesen wird es darum nur, wo sonst noch etwas Gebautes steht, und je Viertel höchstens so oft: im selben Würfel, in den Würfeln daneben. (Ein Block braucht gut
 *  400 Byte, und mehr als 250 MB darf der Speicher aller Skripte nicht brauchen: Dann schließt der Server die Welt.) */
const MASS = /_log$|_wood$|terracotta$|^hardened_clay$|^snow$|_ice$|mushroom_block|coral|moss_|^lava$|^clay_block$/, MOST = [15000, 8000], CUBE = 8;
/** Liest alles, was in diesem Viertel gebaut ist, und welche Truhen nicht leer sind. */
function* collect(dimension, area, { blocks, odd, many, full }, rest) {
  const types = yield* typesLike(BUILT, rest), mass = types.filter(id => MASS.test(short(id))), built = types.filter(id => !MASS.test(short(id)));
  const keep = (at, id) => {
    const key = place(at.x, at.y, at.z);
    blocks.set(key, kin(`minecraft:${id}`));
    odd.set(key, [at.x, at.y, at.z, id]);
    many[id] = (many[id] ?? 0) + 1;
    if (HOLDS.test(id) && filled(dimension, at)) full.add(key);
  };
  // Zuerst das Seltene, auch ein Stück in die anderen Viertel hinein (manches Haus steht auf der Grenze), dann das Massenhafte ringsum
  const low = 40, high = 160, near = new Set(), cubes = new Set(), wide = { x0: area.x0 - CUBE, z0: area.z0 - CUBE, x1: area.x1 + CUBE, z1: area.z1 + CUBE, y0: low, y1: high };
  yield* each(dimension, wide, built, rest, (at, id) => {
    near.add(place(Math.floor(at.x / CUBE), Math.floor(at.y / CUBE), Math.floor(at.z / CUBE)));
    if (at.x >= area.x0 && at.x <= area.x1 && at.z >= area.z0 && at.z <= area.z1) keep(at, id);
  });
  for (const cube of near) {
    const [cx, cy, cz] = whence(cube);
    for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
      const beside = place(cx + dx, cy + dy, cz + dz);
      if (!near.has(beside)) cubes.add(beside);
    }
    yield* rest();
  }
  for (const [i, set] of [near, cubes].entries()) {
    let n = 0;
    for (const cube of set) {
      yield* rest();
      const [cx, cy, cz] = whence(cube).map(v => v * CUBE), x0 = Math.max(cx, area.x0), z0 = Math.max(cz, area.z0), x1 = Math.min(cx + CUBE - 1, area.x1), z1 = Math.min(cz + CUBE - 1, area.z1);
      if (n >= MOST[i]) break;
      if (x0 > x1 || z0 > z1) continue;
      const box = new BlockVolume({ x: x0, y: Math.max(low, cy), z: z0 }, { x: x1, y: Math.min(high, cy + CUBE - 1), z: z1 });
      for (const at of dimension.getBlocks(box, { includeTypes: mass }, true).getBlockLocationIterator()) {
        const block = dimension.getBlock(at);
        if (block) keep(at, short(block.typeId));
        if (++n % 60 === 0) yield* rest();
      }
    }
  }
}

/** Erkennt das Dorf Haus für Haus. */
async function known(dimension, { blocks, odd, many, full }, tell) {
  // Welche Bauart? Die mit den meisten passenden Blöcken zuerst; erkennt sie zu wenig, noch die nächste
  const styles = STYLES.map(([style, test]) => [style, Object.entries(many).reduce((n, [id, count]) => n + (test.test(id) && !/_log$|_wood$/.test(id) ? count : 0), 0)]).sort((a, b) => b[1] - a[1]);
  let houses = [];
  for (const [i, [style, count]] of styles.slice(0, 3).entries()) {
    if (count < 40) break;
    const pieces = await learn(style, share => tell((i + share) / 3)), these = await work(recognise(blocks, pieces, breath(MS)), "Häuser erkennen") ?? [];
    if (these.length > houses.length) houses = these;
    if (houses.length >= 5) break;
  }
  return work(judge(dimension, houses, blocks, odd, full, breath(MS)), "Dorf beurteilen");
}

/** Was von einem Dorf verschwindet: seine Häuser, Wege und Heuhaufen. Alles andere bleibt; was danach noch dasteht, hat jemand gebaut. */
function* judge(dimension, houses, blocks, odd, holding, rest) {
  const cells = [], mine = new Set(), full = [], boxes = [], sleeping = [];
  for (const { piece, cells: list, x, y, z, size } of houses) {
    const box = { x0: x, y0: y, z0: z, x1: x + size[0] - 1, y1: y + size[1] - 1, z1: z + size[2] - 1, pen: piece.many.fence_gate > 0 || piece.many.hay_block > 0 };
    const beds = sleepers(dimension, at => at.x >= box.x0 && at.x <= box.x1 && at.z >= box.z0 && at.z <= box.z1 && Math.abs(at.y - (box.y0 + box.y1) / 2) <= size[1]);
    boxes.push(box);
    // In diesem Haus schläft jemand: Es bleibt, wie es ist
    if (beds.length) {
      box.kept = true;
      sleeping.push(...beds.map(([name]) => name));
      for (const [px, py, pz] of list) mine.add(place(px, py, pz));
      continue;
    }
    const trunks = new Set(piece.tree ? list.filter(c => /_log$/.test(c[3])).map(c => c[0] * 65536 + c[2]) : []), lamp = piece.pool === "decor";
    for (const [px, py, pz, what] of list) {
      const key = place(px, py, pz);
      // (steht hier etwas anderes als im Bauplan, gehört es zum Nachbarhaus – oder jemand hat es gesetzt)
      if (mine.has(key) || (blocks.get(key) ?? what) !== what) continue;
      mine.add(key);
      if (piece.tree && (/_log$|_leaves$/.test(what) || trunks.has(px * 65536 + pz))) continue;
      if (holding.has(key)) {
        full.push([px, py, pz]);
        continue;
      }
      cells.push([px, py, pz, what, lamp ? UPON : BASE]);
    }
    yield* rest();
  }
  const close = (x, z, far) => boxes.some(b => x >= b.x0 - far && x <= b.x1 + far && z >= b.z0 - far && z <= b.z1 + far);
  let paths = 0, foreign = 0, n = 0;
  const strange = {}, streets = new Set(), beside = [], others = [], farther = [];
  // Erst die Wege. (Sie führen auch über freies Feld; weiter als dreißig Blöcke vom letzten Haus hat sie jemand anderes angelegt)
  for (const [key, [x, y, z, id]] of odd) {
    if (++n % 300 === 0) yield* rest();
    if (mine.has(key)) continue;
    const street = id === "grass_path" ? "soil" : id === "smooth_sandstone" && !blocks.has(place(x, y + 1, z)) ? id : undefined;
    if (street && close(x, z, 30)) {
      cells.push([x, y, z, street, LEVEL]);
      streets.add(key);
      paths++;
    } else if (street) farther.push([key, x, y, z, street]);
    else if (id === "farmland" || id === "hardened_clay") beside.push([key, x, y, z, id]);
    else others.push([key, x, y, z, id]);
  }
  const touches = (x, y, z) => [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => [0, 1, -1].some(dy => streets.has(place(x + dx, y + dy, z + dz))));
  // Manche Straße führt noch ein Stück weiter hinaus: Solange sie zusammenhängt, gehört sie dazu (auch über einen Absatz hinweg: Sie folgt dem Gelände)
  const lane = new Set();
  for (const [x, , z, what, how] of cells) if (how === LEVEL && what !== "water") lane.add(`${x},${z}`);
  yield* rest();
  for (let left = farther.filter(([, x, , z]) => close(x, z, 64)), step = 0; step < 40 && left.length; step++) {
    const taken = left.filter(([, x, , z]) => [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => lane.has(`${x + dx},${z + dz}`)));
    if (!taken.length) break;
    for (const [key, x, y, z, street] of taken) {
      cells.push([x, y, z, street, LEVEL]);
      streets.add(key);
      lane.add(`${x},${z}`);
      paths++;
    }
    left = left.filter(one => !taken.includes(one));
    yield* rest();
  }
  // Was die Straße säumt, gehört zu ihr: die schmalen Beete der Savannendörfer, die Ziegelmuster der Wüstendörfer – Schritt für Schritt vom Weg aus
  if (paths > 40) {
    for (let step = 0, left = beside; step < 10 && left.length; step++) {
      const taken = left.filter(([, x, y, z, id]) => touches(x, y, z) && (id === "farmland" || step < 3));
      if (!taken.length) break;
      for (const [key, x, y, z, id] of taken) {
        streets.add(key);
        cells.push([x, y, z, id === "farmland" ? "soil" : id, LEVEL, id === "farmland"]);
      }
      left = left.filter(one => !taken.includes(one));
      yield* rest();
    }
  }
  // … und die kleinen wilden Beete zwischen den Häusern: ein Fleck Acker ohne gerade Kante, oft mit einem Wasserloch. (Was jemand anlegt, ist ein Rechteck.)
  for (const patch of yield* patches(beside.filter(([key, , , , id]) => id === "farmland" && !streets.has(key)), rest)) {
    const xs = patch.map(cell => cell[1]), zs = patch.map(cell => cell[3]), wide = Math.max(...xs) - Math.min(...xs) + 1, long = Math.max(...zs) - Math.min(...zs) + 1;
    yield* rest();
    if (patch.length > 60 || patch.length > 4 && patch.length > wide * long * 0.85 || !close(xs[0], zs[0], 24)) continue;
    // (sie liegen mal im Boden, mal einen Block hoch darauf)
    for (const [key, x, y, z] of patch) {
      streets.add(key);
      cells.push([x, y, z, "soil", BASE, true]);
    }
  }
  const bits = new Map();
  for (const [key, x, y, z, id] of [...others, ...beside]) {
    if (++n % 300 === 0) yield* rest();
    if (streets.has(key)) continue;
    const what = kin(`minecraft:${id}`), below = place(x, y - 1, z);
    if ((HEAP.test(id) && close(x, z, BALE.test(id) ? 30 : 12)) || (what === "crop" && (mine.has(below) || streets.has(below)))) cells.push([x, y, z, what, UPON]);
    else if (!WILD.test(id) || id === "cobblestone") bits.set(key, [x, y, z, id]);
  }
  // Kleinkram gehört dazu, wenn er an einem Beet steht oder an einem Haus klebt (Schornsteine und Stufen sitzen nicht immer gleich); alles andere hat jemand
  // hingestellt
  const garden = new Set();
  for (const [x, , z, , , bed] of cells) if (bed) for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) garden.add(`${x + dx},${z + dz}`);
  yield* rest();
  const planted = ([x, , z]) => garden.has(`${x},${z}`);
  const walls = houses.map(({ piece }, i) => ({ ...boxes[i], many: piece.many })).filter(b => !b.kept);
  const stuck = ([x, y, z, id]) => walls.some(b => x >= b.x0 - 1 && x <= b.x1 + 1 && z >= b.z0 - 1 && z <= b.z1 + 1 && y >= b.y0 - 1 && y <= b.y1 + 1 && (TRIM.test(id) || b.many[kin(`minecraft:${id}`)]));
  // (über Wasser legt das Spiel statt des Wegs hier und da ein Brett)
  const plank = bit => bit.length <= 6 && bit.every(([, , , id]) => /_planks$/.test(id)) && bit.some(([x, , z]) => [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => lane.has(`${x + dx},${z + dz}`)));
  // (in der Taiga liegen als Zierde kleine Haufen aus Bruchstein und Stufen)
  const cairns = houses.some(({ piece }) => piece.style === "taiga");
  // (ein Stollen unter dem Dorf ist nichts Fremdes)
  const pit = bit => bit.every(([, , , id]) => PIT.test(id) || id === "torch") && bit.every(([x, y, z]) => {
    const away = b => Math.max(b.x0 - x, x - b.x1, 0) + Math.max(b.z0 - z, z - b.z1, 0), next = boxes.reduce((a, b) => (!a || away(b) < away(a) ? b : a), undefined);
    return next && y < next.y0 - 3;
  });
  for (const bit of yield* clumps(bits, rest)) {
    if (plank(bit) || cairns && bit.length > 1 && bit.length <= 6 && bit.every(([, , , id]) => CAIRN.test(id)) && close(bit[0][0], bit[0][2], 20) || bit.every(([, , , id]) => TRIM.test(id)) && (bit.length <= 8 ? bit.some(planted) : bit.every(planted)) || bit.length <= 6 && bit.every(one => !HOLDS.test(one[3]) && stuck(one))) {
      for (const [x, y, z, id] of bit) cells.push([x, y, z, kin(`minecraft:${id}`), UPON]);
    } else if (!pit(bit)) {
      for (const [x, , z, id] of bit) {
        // (ein Weg, über den Sand oder Lehm geraten ist, liegt unsichtbar im Boden)
        if (WILD.test(id) || !close(x, z, 3) || id === "smooth_sandstone") continue;
        foreign++;
        strange[id] = (strange[id] ?? 0) + 1;
      }
    }
    yield* rest();
  }
  return { houses: houses.length, cells, paths, foreign, strange, full, sleepers: sleeping, boxes };
}

/** Was sich berührt, auch über Eck: [[[x, y, z, kennung] …] …] */
function* clumps(bits, rest) {
  const left = new Map(bits), out = [];
  let n = 0;
  for (const [key, first] of left) {
    left.delete(key);
    const clump = [first];
    for (const [x, y, z] of clump) {
      for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
        const next = place(x + dx, y + dy, z + dz), one = left.get(next);
        if (!one) continue;
        left.delete(next);
        clump.push(one);
      }
      if (++n % 100 === 0) yield* rest();
    }
    out.push(clump);
  }
  return out;
}
/** Zusammenhängende Flecken (auch über Eck, über eine Lücke hinweg und eine Stufe hinauf): [[schlüssel, x, y, z, …] …] */
function* patches(list, rest) {
  let n = 0;
  const left = new Map(list.map(one => [`${one[1]},${one[3]}`, one])), out = [];
  for (const [at, one] of left) {
    left.delete(at);
    const patch = [one];
    for (const [, x, y, z] of patch) {
      for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) {
        const next = left.get(`${x + dx},${z + dz}`);
        if (!next || Math.abs(next[2] - y) > 2) continue;
        left.delete(`${x + dx},${z + dz}`);
        patch.push(next);
      }
      if (++n % 60 === 0) yield* rest();
    }
    out.push(patch);
  }
  return out;
}

/** Ein Bauwerk, das für sich steht: Was in seinem Kasten aus seinen Blöcken besteht, gehört dazu – Baumstämme mit Laub daran nicht. */
function* alone(dimension, kind, { x, z }, area, rest) {
  const { made, box: [west, north, east, south], low, high, core } = KINDS[kind], cells = [], full = [], logs = new Map(), box = { x0: x + west, y0: low, z0: z + north, x1: x + east, y1: high, z1: z + south };
  const vines = [], mine = new Set(), rough = [];
  const asleep = sleepers(dimension, at => at.x >= box.x0 && at.x <= box.x1 && at.z >= box.z0 && at.z <= box.z1);
  const types = yield* typesLike(made, rest);
  yield* each(dimension, box, types, rest, (at, id) => {
    if (core && (ROUGH.test(id) || id === "pumpkin")) rough.push([at.x, at.y, at.z, kin(`minecraft:${id}`), BASE]);
    else if (/_log$|_wood$/.test(id)) logs.set(place(at.x, at.y, at.z), [at.x, at.y, at.z, kin(`minecraft:${id}`)]);
    else if (id === "vine") vines.push([at.x, at.y, at.z]);
    // (im Braustand des Iglus steht von Anfang an ein Trank)
    else if (HOLDS.test(id) && !(kind === "igloo" && id === "brewing_stand") && filled(dimension, at)) full.push([at.x, at.y, at.z]);
    else if (id === "bed" && asleep.some(([, bed]) => Math.abs(bed.x - at.x) < 3 && Math.abs(bed.z - at.z) < 3)) return;
    else cells.push([at.x, at.y, at.z, kin(`minecraft:${id}`), BASE]);
  });
  if (rough.length) {
    const heart = cells.filter(cell => cell[3] === core), xs = heart.map(cell => cell[0]), zs = heart.map(cell => cell[2]);
    const [x0, x1, z0, z1] = [Math.min(...xs) - 4, Math.max(...xs) + 4, Math.min(...zs) - 4, Math.max(...zs) + 4];
    // (und unter den Zelten und Käfigen ringsum)
    const beside = new Set();
    for (const [px, , pz] of cells) for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) beside.add(`${px + dx},${pz + dz}`);
    yield* rest();
    for (const cell of rough) if (cell[0] >= x0 && cell[0] <= x1 && cell[2] >= z0 && cell[2] <= z1 || beside.has(`${cell[0]},${cell[2]}`)) cells.push(cell);
  }
  const leafy = yield* trees(dimension, logs, rest);
  for (const [key, cell] of logs) if (!leafy.has(key)) cells.push([...cell, BASE]);
  // (Ranken gehören nur dazu, wo sie am Gemäuer hängen; die Kuppel eines Iglus ist aus Schnee wie das Land ringsum: alles um Teppich und Ofen)
  for (const [px, py, pz] of cells) mine.add(place(px, py, pz));
  for (const [px, py, pz] of vines) if ([[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => mine.has(place(px + dx, py, pz + dz)))) cells.push([px, py, pz, "vine", UPON]);
  yield* rest();
  // (auch im Keller liegt einer)
  const floor = kind === "igloo" ? Math.max(...cells.map(cell => (/_carpet$/.test(cell[3]) ? cell[1] : -99))) : -99, rug = cells.filter(cell => cell[1] === floor && /_carpet$/.test(cell[3]));
  if (rug.length) {
    const xs = rug.map(cell => cell[0]), zs = rug.map(cell => cell[2]);
    const [x0, x1, z0, z1] = [Math.min(...xs), Math.max(...xs), Math.min(...zs), Math.max(...zs)];
    // (der Eingang ragt auf einer Seite zwei Blöcke weiter hinaus als die Kuppel)
    yield* each(dimension, { x0: x0 - 5, y0: floor - 1, z0: z0 - 5, x1: x1 + 5, y1: floor + 4, z1: z1 + 5 }, mc("snow ice"), rest, (at, id) => {
      if (at.y >= floor || (at.x >= x0 - 3 && at.x <= x1 + 3 && at.z >= z0 - 3 && at.z <= z1 + 3)) cells.push([at.x, at.y, at.z, id, BASE]);
    });
  }
  return { houses: 1, cells, paths: 0, foreign: 0, strange: {}, full, sleepers: asleep.map(([name]) => name), boxes: [] };
}
/** Welche dieser Stämme gehören zu Bäumen? Ein Stamm, an dem irgendwo sein eigenes Laub hängt, ist einer. */
function* trees(dimension, logs, rest) {
  const out = new Set(), seen = new Set();
  for (const [key, [x, y, z]] of logs) {
    if (seen.has(key)) continue;
    seen.add(key);
    const group = [[x, y, z]], leaf = `minecraft:${logs.get(key)[3].replace(/^stripped_|_(?:log|wood)$/g, "")}_leaves`;
    let leaves = 0;
    for (let i = 0; i < group.length; i++) {
      const [a, b, c] = group[i];
      for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
        const next = place(a + dx, b + dy, c + dz);
        if (logs.has(next) && !seen.has(next)) {
          seen.add(next);
          group.push([a + dx, b + dy, c + dz]);
        } else if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) === 1 && !logs.has(next) && dimension.getBlock({ x: a + dx, y: b + dy, z: c + dz })?.typeId === leaf) leaves++;
      }
      yield* rest();
    }
    if (leaves >= 3) for (const [a, b, c] of group) out.add(place(a, b, c));
  }
  return out;
}

// ------------------------------------------------------------------------------------------------ Abtragen
/** Trägt ein Bauwerk nach dem Plan ab. Gibt zurück, wie viele Blöcke verschwanden. */
export async function raze(dimension, plan, tell = () => {}) {
  const { kind, spot, area } = plan;
  if (kind === "portal") return clear(dimension, spot, { asked: true, spare: at => filled(dimension, at), line: LINE, most: MS });
  return withLoaded(dimension, area, async () => {
    for (const one of neighbours(dimension, area).filter(e => dwells(e, KINDS[kind].folk, plan.boxes))) {
      const { x, y, z } = one.location;
      for (let i = 0; i < 3; i++) dimension.spawnParticle("minecraft:basic_smoke_particle", { x, y: y + 0.4 + i * 0.5, z });
      one.remove();
    }
    const slate = new Slate(dimension);
    const gone = await work((function* () {
      const rest = breath(MS), wound = new Wound(dimension, area, { most: MS, cut: kind === "village" || kind === "mansion", rooms: KINDS[kind].rooms });
      let n = 0;
      for (const [i, [x, y, z, what, how]] of plan.cells.entries()) {
        // (steht dort inzwischen etwas anderes, gehört es jemandem)
        const block = dimension.getBlock({ x, y, z });
        if (block && (kin(block.typeId) === what || (what === "water" && block.typeId === ICE))) {
          wound.take(x, y, z, how);
          n++;
        }
        if (i % 40 === 0) yield* rest();
        if (i % 2000 === 0) tell((i / plan.cells.length) * 0.3);
      }
      // Die Beete hatten Wasserlöcher; was daraus vielleicht schon den Hang hinunterläuft, versiegt mit ihnen (ein See gleich daneben nicht)
      const dry = new Set();
      for (const [x, y, z, , how, bed] of plan.cells) {
        if (!bed) continue;
        for (const [dx, dz] of SIDES) {
          const pool = dry.has(place(x + dx, y, z + dz)) ? [] : puddle(dimension, x + dx, y, z + dz);
          for (const [px, py, pz] of pool) {
            dry.add(place(px, py, pz));
            // (im Boden eingelassen, oder es fließt nur darüber hin)
            const sunk = SIDES.filter(([a, b]) => isFirm(dimension.getBlock({ x: px + a, y: py, z: pz + b }))).length >= 2;
            wound.take(px, py, pz, sunk ? how : UPON);
          }
        }
        yield* rest();
      }
      yield* wound.heal(slate);
      return n;
    })(), "Altes abtragen");
    tell(0.6);
    await work(slate.carve(), "Gelände");
    for (const item of dimension.getEntities({ type: "minecraft:item", location: { x: area.x0, y: dimension.heightRange.min, z: area.z0 }, volume: { x: area.x1 - area.x0, y: 380, z: area.z1 - area.z0 } })) {
      if (/seeds|torch|flower|dandelion|poppy|wheat|carrot|potato|beetroot|vine|snowball|stick/.test(item.getComponent("minecraft:item")?.itemStack.typeId ?? "")) item.remove();
    }
    tell(1);
    return gone ?? 0;
  }, LINE);
}
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
/** Wasser an dieser Stelle? 2: eine Quelle, 1: es fließt nur, 0: keines */
function wetness(dimension, at) {
  const block = dimension.getBlock(at), id = block?.typeId;
  if (id === ICE) return 2;                                                // (in den verschneiten Dörfern sind die Löcher zugefroren, anderswo wächst Seegras darin)
  return id && kin(id) === "water" ? (block.permutation.getState("liquid_depth") > 0 ? 1 : 2) : 0;
}
/** Das Wasserloch hier und alles, was aus ihm herausläuft – auch ein ganzer Bach den Hang hinunter. Ein See ist keins: Mündet der Bach in einen, versiegt nur das Loch. */
function puddle(dimension, x, y, z) {
  const flood = (from, springs, most) => {
    const pool = [], seen = new Set([place(...from)]), open = [from];
    let sources = 0;
    for (const [px, py, pz] of open) {
      const wet = wetness(dimension, { x: px, y: py, z: pz });
      if (!wet || (springs && wet < 2)) continue;
      pool.push([px, py, pz]);
      if (wet === 2 && ++sources > (springs ? 12 : 40) || pool.length > most) return undefined;
      for (const [dx, dy, dz] of [...SIDES.map(([a, b]) => [a, 0, b]), [0, 1, 0], [0, -1, 0]]) {
        const key = place(px + dx, py + dy, pz + dz);
        if (!seen.has(key)) seen.add(key), open.push([px + dx, py + dy, pz + dz]);
      }
    }
    return pool;
  };
  return flood([x, y, z], false, 500) ?? flood([x, y, z], true, 12) ?? [];
}
