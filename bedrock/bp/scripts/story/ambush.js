// Orte der Questreihen: der überfallene Wagen am Weg und das Lager der Bande. Sie entstehen erst, wenn jemand in die Nähe kommt – vorher ist
// das Land dort nicht geladen (wie `AmbushSite` und die Lager der Banden in Java).
import { BlockPermutation, BlockVolume, ItemStack } from "@minecraft/server";
import { rand } from "../core/vec.js";
import { groundAt, isFirm, isNatural } from "../world/ground.js";

const block = (id, states) => BlockPermutation.resolve(id, states);
const WATER = /water|lava|kelp|seagrass|ice$/;

/** Der feste Boden unter freiem Himmel, ohne Bäume und Gras – wo die Füße stehen; nichts, wenn dort Wasser steht oder das Land nicht geladen ist. */
export function ground(dimension, x, z) {
  const at = { x: Math.floor(x), z: Math.floor(z) }, found = groundAt(dimension, at.x, at.z);
  if (!found || found.water || WATER.test(found.id)) return undefined;
  // (die Suche von oben sieht auch durch Lava hindurch)
  return dimension.getBlock({ ...at, y: found.y + 1 })?.isLiquid ? undefined : { x: at.x, y: found.y + 1, z: at.z };
}

const SEAS = ["ocean", "deep_ocean", "cold_ocean", "lukewarm_ocean", "river"].map(id => `minecraft:${id}`), SEA = 63;
/** Mitten im Wasser? Das verrät schon der Keim der Welt, ohne dass dort etwas geladen wird (er rechnet im Raster von 32 Blöcken; kleinere Kästen nimmt er nicht). */
export function wet(dimension, { x, z }) {
  try {
    return SEAS.some(id => {
      const found = dimension.calculateClosestBiomeFromSeed({ x, y: SEA, z }, id, { boundingSize: { x: 128, y: 128, z: 128 } });
      return found && Math.abs(found.x - x) < 16 && Math.abs(found.z - z) < 16;
    });
  } catch {
    return false;          // die Welt verrät es nicht (etwa eine flache): Dann zeigt es sich erst dort
  }
}

/** So viel höher darf der Boden am Rand liegen (er wird abgetragen) und so viel tiefer (er wird aufgefüllt), wie in Java; so tiefe Tümpel lassen sich zuschütten */
const HIGHER = 3, LOWER = 2, GRID = 4, SHALLOW = 3;
const LOG = /(_log|_wood|(crimson|warped|mushroom)_stem|mushroom_block)$/, TILLED = /farmland|grass_path/;
/**
 * Ein Platz für `radius` Blöcke ringsum, so nah wie möglich an (x, z): eben, trocken und gewachsen – nie, wo jemand gebaut oder gepflügt hat –, am liebsten einer,
 * auf dem kein Baum fallen muss (wie `Hideout.find` in Java). Ist es überall zu steil, der flachste. undefined: nur Wasser, Gebautes oder nichts geladen.
 * `even`: Der Aufrufer ebnet den Platz selbst – dann ist y die mittlere Höhe des Landes, sonst die des Bodens genau dort. Findet sich nichts Trockenes, darf
 * dann auch ein Stück flaches Wasser dabei sein (im Sumpf ist es nirgends anders), er schüttet es zu.
 */
export function clearing(dimension, x, z, radius = 5, search = 40, even = false) {
  const columns = new Map(), [mx, mz] = [Math.floor(x), Math.floor(z)];
  const look = (px, pz) => {
    const key = (px - mx + 128) * 256 + pz - mz + 128;
    let found = columns.get(key);
    if (found !== undefined) return found;
    const g = groundAt(dimension, px, pz), over = g && dimension.getBlock({ x: px, y: g.y + 1, z: pz });
    if (!g || TILLED.test(g.id) || !isNatural(g.id) || over?.typeId.endsWith("lava")) found = null;
    else if (g.water || WATER.test(g.id)) found = even && g.water <= SHALLOW && !/lava/.test(g.id) ? { wet: true } : null;
    else found = { y: g.y + 1, tree: LOG.test(over?.typeId ?? "") };
    columns.set(key, found);
    return found;
  };
  /** Wie eben ist es um (cx, cz), und wie viele Stämme stehen dort? Der Platz liegt so hoch wie das meiste Land ringsum. undefined: Hier geht es nicht. */
  const survey = (cx, cz) => {
    const middle = look(cx, cz), heights = [];
    if (!middle || middle.tree || middle.wet) return undefined;
    let trees = 0, wet = 0;
    for (let dx = -radius - 1; dx <= radius + 1; dx += 2) for (let dz = -radius - 1; dz <= radius + 1; dz += 2) {
      if (dx * dx + dz * dz > (radius + 1.6) ** 2) continue;
      const here = look(cx + dx, cz + dz);
      if (!here) return undefined;
      if (here.wet && ++wet > 14) return undefined;
      if (here.wet) continue;
      if (here.tree) trees++;
      heights.push(here.y);
    }
    heights.sort((a, b) => a - b);
    const y = heights[heights.length >> 1], rise = heights.at(-1) - y, drop = y - heights[0];
    // (wer den Platz nicht ebnet, stellt sich mitten hinauf: Dort muss es stimmen)
    if (Math.abs(middle.y - y) > 1) return undefined;
    return { place: { x: cx, y: even ? y : middle.y, z: cz }, trees, flat: !wet && rise <= HIGHER && drop <= LOWER, rough: Math.max(rise, drop) + wet };
  };
  let best, second;
  // (Im dichten Wald muss immer ein Baum fallen, im Gebirge ist es nirgends eben: Dann lohnt es nicht, das ganze Land abzusuchen.)
  for (let ring = 0; ring * GRID <= search && !(best && ring > (best.trees ? 6 : 3)) && !(second && ring > 9); ring++) {
    for (let i = -ring; i <= ring; i++) for (let j = -ring; j <= ring; j++) {
      if (Math.max(Math.abs(i), Math.abs(j)) !== ring) continue;
      const found = survey(mx + i * GRID, mz + j * GRID);
      if (found?.flat && !found.trees && found.rough <= 1) return found.place;
      if (found?.flat && (!best || found.trees * 2 + found.rough < best.trees * 2 + best.rough)) best = found;
      if (found && !found.flat && (!second || found.rough < second.rough)) second = found;
    }
  }
  return (best ?? second)?.place;
}

const CROWNS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak", "azalea"].map(wood => `minecraft:${wood}_leaves`).concat("minecraft:azalea_leaves_flowered");
/** Fällt die Bäume, die in einen Platz ragen, ganz: alle Stämme, die mit einem Stamm dort zusammenhängen, und ihr Laub (sonst schwebte die halbe Krone darüber). */
export function fell(dimension, center, radius) {
  const known = new Set(), logs = [];
  const add = (x, y, z) => {
    const key = `${x},${y},${z}`;
    if (known.has(key) || logs.length >= 300) return;
    known.add(key);
    if (LOG.test(dimension.getBlock({ x, y, z })?.typeId ?? "")) logs.push({ x, y, z });
  };
  for (let dx = -radius; dx <= radius; dx++) for (let dz = -radius; dz <= radius; dz++) for (let dy = -1; dy <= 10; dy++) add(center.x + dx, center.y + dy, center.z + dz);
  for (let i = 0; i < logs.length; i++) {
    const p = logs[i];
    for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) if (p.y + dy >= center.y - 1) add(p.x + dx, p.y + dy, p.z + dz);
  }
  const leaves = (from, to) => dimension.fillBlocks(new BlockVolume(from, to), "minecraft:air", { blockFilter: { includeTypes: CROWNS }, ignoreChunkBoundErrors: true });
  const done = [];
  for (const { x, y, z } of logs) {
    if (!done.some(p => Math.abs(p.x - x) <= 1 && Math.abs(p.z - z) <= 1 && Math.abs(p.y - y) <= 2)) {
      leaves({ x: x - 4, y: y - 3, z: z - 4 }, { x: x + 4, y: y + 5, z: z + 4 });
      done.push({ x, y, z });
    }
    dimension.getBlock({ x, y, z })?.setType(y < center.y ? "minecraft:dirt" : "minecraft:air");
  }
  leaves({ x: center.x - radius, y: center.y, z: center.z - radius }, { x: center.x + radius, y: center.y + 6, z: center.z + radius });
}

/** Baut auf dem Platz: Bäume fort, Buckel ab, Mulden aufgefüllt, oben wieder, was dort wächst. */
function level(dimension, center, radius, height = 6) {
  fell(dimension, center, radius);
  for (let dx = -radius; dx <= radius; dx++) for (let dz = -radius; dz <= radius; dz++) {
    if (dx * dx + dz * dz > (radius + 0.5) ** 2) continue;
    const top = ground(dimension, center.x + dx, center.z + dz);
    const skin = top ? dimension.getBlock({ x: center.x + dx, y: top.y - 1, z: center.z + dz })?.typeId ?? "minecraft:grass_block" : "minecraft:dirt";
    for (let y = 0; y < height; y++) {
      const found = dimension.getBlock({ x: center.x + dx, y: center.y + y, z: center.z + dz });
      if (found && !found.isAir) found.setType("minecraft:air");
    }
    for (let y = -1; y >= -4; y--) {
      const found = dimension.getBlock({ x: center.x + dx, y: center.y + y, z: center.z + dz });
      if (!found || isFirm(found)) {
        if (y === -1 && found?.typeId === "minecraft:dirt") found.setType(skin);          // unter einem abgetragenen Buckel läge blanke Erde
        break;
      }
      found.setType(y === -1 ? skin : "minecraft:dirt");
    }
  }
}

const NORTH = "north", SOUTH = "south", EAST = "east";
/** Klappen aus Fichtenholz als Bretter: `open` steht senkrecht. */
const board = (upper, open = false, direction = 0) => block("minecraft:spruce_trapdoor", { direction, open_bit: open, upside_down_bit: upper });

/** Der umgestürzte Wagen, die zerrissene Plane, aufgebrochene Kisten. Gibt die Mitte zurück. */
export function buildWagon(dimension, x, z) {
  const center = clearing(dimension, x, z, 4, 40, true);
  if (!center) return undefined;
  level(dimension, center, 5);
  const set = (dx, dy, dz, permutation) => dimension.setBlockPermutation({ x: center.x + dx, y: center.y + dy, z: center.z + dz }, permutation);
  // die Wagenspuren von Westen
  for (let dx = -5; dx <= -2; dx++) for (const dz of [-1, 1]) {
    const below = dimension.getBlock({ x: center.x + dx, y: center.y - 1, z: center.z + dz });
    if (below && /grass_block|dirt/.test(below.typeId)) below.setType("minecraft:grass_path");
  }
  // der Wagen auf der Seite: der Boden steht senkrecht, oben und unten die Seitenbretter, nach Norden offen
  const planks = block("minecraft:spruce_planks");
  for (let dx = -1; dx <= 2; dx++) {
    set(dx, 0, 0, planks);
    set(dx, 1, 0, planks);
    set(dx, 0, -1, board(false));
    set(dx, 1, -1, board(true));
  }
  set(-2, 0, 0, block("minecraft:spruce_fence"));
  set(-3, 0, 0, block("minecraft:spruce_fence"));
  // die Räder: zwei noch am Wagen, eins abgebrochen im Gras
  const wheel = (face, direction) => block("kingdomsatwar:wagon_wheel", { "kaw:face": face, "minecraft:cardinal_direction": direction });
  set(-1, 0, 1, wheel("wall", SOUTH));
  set(2, 0, 1, wheel("wall", SOUTH));
  set(3, 0, 3, wheel("floor", EAST));
  for (const [dx, dz] of [[-1, -2], [0, -2], [1, -3], [2, -2], [0, -3], [1, -2]]) set(dx, 0, dz, block("minecraft:white_carpet"));
  for (const [dx, dz, color] of [[-3, -3, "red"], [-2, -3, "red"], [3, -3, "yellow"]]) set(dx, 0, dz, block(`minecraft:${color}_carpet`));
  set(-3, 0, -1, block("minecraft:barrel", { facing_direction: 5 }));
  set(4, 0, 0, block("minecraft:barrel", { facing_direction: 1 }));
  set(-3, 0, 2, block("minecraft:hay_block"));
  set(1, 0, 2, block("minecraft:lantern", { hanging: false }));
  // die aufgebrochene Kiste: was die Bande nicht wollte
  set(3, 0, -1, block("minecraft:chest", { "minecraft:cardinal_direction": NORTH }));
  const chest = dimension.getBlock({ x: center.x + 3, y: center.y, z: center.z - 1 })?.getComponent("minecraft:inventory")?.container;
  chest?.setItem(3, new ItemStack("minecraft:bread", 2));
  chest?.setItem(11, new ItemStack("minecraft:string", 3));
  chest?.setItem(14, new ItemStack("minecraft:paper", 1));
  chest?.setItem(22, new ItemStack("minecraft:wheat", 4));
  return center;
}

/** Der Hauptmann der Bande vor seinem Feuer. */
export function chief(dimension, center, name) {
  const captain = dimension.spawnEntity("kingdomsatwar:bandit_captain", { x: center.x + 0.5, y: center.y, z: center.z - 1.5 });
  captain.nameTag = name;
  captain.addTag("kaw_quest_gang");
  return captain;
}

/** Das Lager der Bande: Feuer, zwei Zelte aus Stoff, Kisten – und die Bande selbst: der Hauptmann und `crew` seiner Leute. Gibt { center, captain } zurück. */
export const CREW = [["bandit_archer", -2, -2], ["bandit", 2, 1], ["bandit", -2, 1], ["bandit", 1, -3]];
export function buildCamp(dimension, x, z, name, crew = CREW.length) {
  const center = clearing(dimension, x, z, 6, 40, true);
  if (!center) return undefined;
  level(dimension, center, 7);
  const set = (dx, dy, dz, permutation) => dimension.setBlockPermutation({ x: center.x + dx, y: center.y + dy, z: center.z + dz }, permutation);
  set(0, 0, 0, block("minecraft:campfire", { "minecraft:cardinal_direction": NORTH, extinguished: false }));
  // zwei Zelte: Wolltuch über einem First aus Zaunpfählen
  for (const side of [-1, 1]) {
    const color = side < 0 ? "red" : "brown";
    for (let dz = -1; dz <= 1; dz++) {
      set(side * 4, 2, dz, block(`minecraft:${color}_wool`));
      set(side * 4 - 1, 1, dz, block(`minecraft:${color}_wool`));
      set(side * 4 + 1, 1, dz, block(`minecraft:${color}_wool`));
      set(side * 4 - 2, 0, dz, block(`minecraft:${color}_wool`));
      set(side * 4 + 2, 0, dz, block(`minecraft:${color}_wool`));
    }
    set(side * 4, 0, 1, block("minecraft:hay_block"));
    set(side * 4, 0, 0, block(`minecraft:${side < 0 ? "gray" : "green"}_carpet`));
  }
  for (const [dx, dz] of [[2, -3], [3, -4], [-3, 4]]) set(dx, 0, dz, block("minecraft:barrel", { facing_direction: 1 }));
  set(2, 1, -3, block("minecraft:lantern", { hanging: false }));
  set(-1, 0, 3, block("minecraft:spruce_log", { pillar_axis: "x" }));
  set(0, 0, 3, block("minecraft:spruce_log", { pillar_axis: "x" }));
  const spot = (dx, dz) => ({ x: center.x + dx + 0.5, y: center.y, z: center.z + dz + 0.5 });
  const captain = chief(dimension, center, name);
  for (const [id, dx, dz] of CREW.slice(0, crew)) {
    const helper = dimension.spawnEntity(`kingdomsatwar:${id}`, spot(dx + rand(-0.3, 0.3), dz));
    helper.addTag("kaw_quest_gang");
  }
  return { center, captain };
}
