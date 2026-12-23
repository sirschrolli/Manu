// Orte der Questreihen: der überfallene Wagen am Weg und das Lager der Bande. Sie entstehen erst, wenn jemand in die Nähe kommt – vorher ist
// das Land dort nicht geladen (wie `AmbushSite` und die Lager der Banden in Java).
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { rand } from "../core/vec.js";

const block = (id, states) => BlockPermutation.resolve(id, states);
const WATER = /water|lava|kelp|seagrass|ice$/;
const SOFT = /air|grass|fern|flower|leaves|log|vine|bush|snow_layer|poppy|dandelion|tulip|daisy|mushroom|azalea|bamboo|cactus|web|petals|litter|orchid|allium|lily|berries|sapling|plant|sunflower|rose|lilac|peony/;

/** Der feste Boden unter freiem Himmel, ohne Bäume und Gras; nichts, wenn dort Wasser steht oder das Land nicht geladen ist. */
export function ground(dimension, x, z) {
  let found;
  try {
    found = dimension.getTopmostBlock({ x: Math.floor(x), z: Math.floor(z) });
    while (found && SOFT.test(found.typeId)) found = found.below();
  } catch {
    return undefined;
  }
  return found && !WATER.test(found.typeId) ? { x: found.x, y: found.y + 1, z: found.z } : undefined;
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

/** Ein ebener, trockener Platz für `radius` Blöcke ringsum, so nah wie möglich an (x, z). */
export function clearing(dimension, x, z, radius = 5, search = 40) {
  let best;
  for (let r = 0; r <= search; r += 5) {
    for (let i = 0; i < Math.max(1, r); i += 2) {
      const a = i / Math.max(1, r) * Math.PI * 2;
      const middle = ground(dimension, x + Math.cos(a) * r, z + Math.sin(a) * r);
      if (!middle) continue;
      const around = [[radius, 0], [-radius, 0], [0, radius], [0, -radius], [radius, radius], [-radius, -radius], [radius, -radius], [-radius, radius]].map(([dx, dz]) => ground(dimension, middle.x + dx, middle.z + dz));
      if (around.some(place => !place)) continue;
      const slope = Math.max(...around.map(place => Math.abs(place.y - middle.y)));
      if (!best || slope < best.slope) best = { place: middle, slope };
      if (slope <= 1) return middle;
    }
    if (best && best.slope <= 2 && r >= 15) break;
  }
  return best?.place ?? ground(dimension, x, z);
}

/** Baut auf dem Platz: räumt weg, was darüber steht, und füllt Löcher auf. */
function level(dimension, center, radius, height = 6) {
  for (let dx = -radius; dx <= radius; dx++) for (let dz = -radius; dz <= radius; dz++) {
    if (dx * dx + dz * dz > (radius + 0.5) ** 2) continue;
    const top = ground(dimension, center.x + dx, center.z + dz);
    for (let y = 0; y < height; y++) {
      const found = dimension.getBlock({ x: center.x + dx, y: center.y + y, z: center.z + dz });
      if (found && !found.isAir) found.setType("minecraft:air");
    }
    const skin = top ? dimension.getBlock({ x: center.x + dx, y: top.y - 1, z: center.z + dz })?.typeId ?? "minecraft:grass_block" : "minecraft:dirt";
    for (let y = -1; y >= -4; y--) {
      const found = dimension.getBlock({ x: center.x + dx, y: center.y + y, z: center.z + dz });
      if (!found || (!found.isAir && !SOFT.test(found.typeId) && !WATER.test(found.typeId))) break;
      found.setType(y === -1 ? skin : "minecraft:dirt");
    }
  }
}

const NORTH = "north", SOUTH = "south", EAST = "east";
/** Klappen aus Fichtenholz als Bretter: `open` steht senkrecht. */
const board = (upper, open = false, direction = 0) => block("minecraft:spruce_trapdoor", { direction, open_bit: open, upside_down_bit: upper });

/** Der umgestürzte Wagen, die zerrissene Plane, aufgebrochene Kisten. Gibt die Mitte zurück. */
export function buildWagon(dimension, x, z) {
  const center = clearing(dimension, x, z, 4);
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

/** Das Lager der Bande: Feuer, zwei Zelte aus Stoff, Kisten – und die Bande selbst. Gibt { center, captain } zurück. */
export function buildCamp(dimension, x, z, name) {
  const center = clearing(dimension, x, z, 6);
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
  for (const [id, dx, dz] of [["bandit", 2, 1], ["bandit", -2, 1], ["bandit", 1, -3], ["bandit_archer", -2, -2]]) {
    const helper = dimension.spawnEntity(`kingdomsatwar:${id}`, spot(dx + rand(-0.3, 0.3), dz));
    helper.addTag("kaw_quest_gang");
  }
  return { center, captain };
}
