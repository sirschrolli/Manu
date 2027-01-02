// Fallenstellen: Schlinge und Kastenfalle. In der Stille – kein Licht aus Fackeln, freier Himmel, kein Spieler in der Nähe – fängt sich etwas, nachts
// eher als am Tag. Regeln: Java trapping/*.
import { BlockTypes, BlockVolume, ItemStack, world } from "@minecraft/server";
import { LAMPS } from "../data/craft_nature.js";
import { emit } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { thundering } from "../core/sky.js";
import { actionbar, t } from "../core/text.js";
import { randInt } from "../core/vec.js";
import { badlands, biomeOf, desert, savanna, snowy, taiga } from "./biomes.js";
import { creative, give, spend } from "./bag.js";
import { front, setState, station } from "./station.js";

const SHY = 12, LIGHT = 8, SKY = 8;
const PELTS = { red_fox: "fox_pelt", silver_fox: "silver_fox_pelt", arctic_fox: "arctic_fox_pelt", desert_fox: "desert_fox_pelt" };
const isHare = prey => /_hare$/.test(prey);
/** Was in diesem Biom in die Schlinge geht. */
export const hareFor = biome => (snowy(biome) ? "snow_hare" : desert(biome) || badlands(biome) || savanna(biome) ? "desert_hare" : "field_hare");
/** … und was zum Köder aus Beeren kommt: Silberfüchse sind selten, in der Taiga etwas weniger. */
export function foxFor(biome, random = Math.random) {
  if (snowy(biome)) return random() < 0.85 ? "arctic_fox" : "red_fox";
  if (desert(biome) || badlands(biome)) return "desert_fox";
  return random() < (taiga(biome) ? 0.1 : 0.04) ? "silver_fox" : "red_fox";
}
/** Was man bekommt: Fleisch und Fell, selten eine Pfote – vom Fuchs nur der Pelz. */
export function loot(prey, meat, foot, random = Math.random) {
  if (PELTS[prey]) return [[`kingdomsatwar:${PELTS[prey]}`, 1]];
  if (!isHare(prey)) return [];
  return [["minecraft:rabbit", meat], ["minecraft:rabbit_hide", 1], ...(random() < 1 / foot ? [["minecraft:rabbit_foot", 1]] : [])];
}

/** Ist es dort still genug? */
export function quiet(block) {
  const { dimension, location } = block;
  if (dimension.getPlayers({ location: block.center(), maxDistance: SHY }).some(p => p.getGameMode() !== "Spectator")) return false;
  return block.getSkyLightLevel() >= SKY && !lamplit(dimension, location);
}
/** Was leuchtet: Block -> wie hell. */
const GLOW = { torch: 14, soul_torch: 10, copper_torch: 14, lantern: 15, soul_lantern: 10, campfire: 15, soul_campfire: 10, glowstone: 15, sea_lantern: 15, shroomlight: 15, lit_pumpkin: 15,
  ochre_froglight: 15, verdant_froglight: 15, pearlescent_froglight: 15, lava: 15, flowing_lava: 15, fire: 15, soul_fire: 10, lit_redstone_lamp: 15, beacon: 15, end_rod: 14, lit_furnace: 13, lit_smoker: 13, lit_blast_furnace: 13 };
let glowing;
/** Macht eine Lampe die Stelle hell? Bedrock nennt das Licht nur insgesamt, darum suchen wir, was leuchtet: Mit jedem Block wird es um eins schwächer. */
function lamplit(dimension, at) {
  glowing ??= new Map([...Object.entries(GLOW).map(([name, light]) => [`minecraft:${name}`, light]), ...Object.entries(LAMPS)].filter(([id]) => BlockTypes.get(id)));
  const far = 15 - LIGHT, found = dimension.getBlocks(new BlockVolume({ x: at.x - far, y: at.y - far, z: at.z - far }, { x: at.x + far, y: at.y + far, z: at.z + far }), { includeTypes: [...glowing.keys()] }, true);
  for (const spot of found.getBlockLocationIterator()) {
    const light = glowing.get(dimension.getBlock(spot)?.typeId) ?? 0;
    if (light - Math.abs(spot.x - at.x) - Math.abs(spot.y - at.y) - Math.abs(spot.z - at.z) >= LIGHT) return true;
  }
  return false;
}
const dark = () => {
  const time = world.getTimeOfDay();
  return (time > 13000 && time < 23000) || thundering();
};
export const lucky = (random = Math.random) => random() < 1 / (dark() ? 5 : 10);

/** Etwas ist gefangen. */
export function spring(block, prey) {
  setState(block, "kaw:prey", prey);
  if (block.permutation.getState("kaw:bait") !== undefined) setState(block, "kaw:bait", "none");
  const at = block.center(), snare = block.typeId.endsWith("snare");
  sound(block.dimension, snare ? "block.tripwire.click" : "close.iron_trapdoor", at, snare ? { volume: 0.6, pitch: 0.8 } : { volume: 0.9, pitch: 1.1 });
  sound(block.dimension, isHare(prey) ? "mob.rabbit.hurt" : "mob.fox.ambient", at, { volume: snare ? 0.8 : 0.7 });
}

/** Lässt das Tier frei – vor der Tür, oder oben hinaus, wenn dort kein Platz ist. */
export function release(block, prey) {
  const f = front(block), out = block.offset({ x: f.x, y: 0, z: f.z }), spot = out?.isAir ? out : block.above() ?? block;
  return block.dimension.spawnEntity(isHare(prey) ? "minecraft:rabbit" : "minecraft:fox", spot.bottomCenter());     // das Fell richtet sich nach dem Biom
}

const caught = (player, prey) => emit("trapped", { player, prey });
function take(player, block, prey, meat, foot) {
  for (const [id, count] of loot(prey, meat, foot)) give(player, id, count);
  sound(block.dimension, "armor.equip_leather", player.location, { volume: 0.8 });
  caught(player, prey);
}

// ------------------------------------------------------------------------------------------- Schlinge
const FOOT = 20, TEAR = 5;
function tear(block) {
  const at = block.center(), dimension = block.dimension;
  block.setType("minecraft:air");
  dimension.spawnItem(new ItemStack("minecraft:string"), at);
  sound(dimension, "block.tripwire.click", at, { volume: 0.8, pitch: 0.9 });
}
station("snare", {
  use({ player, block }) {
    const prey = block.permutation.getState("kaw:prey");
    if (prey === "none") return;
    take(player, block, prey, 1, FOOT);
    if (randInt(1, TEAR) === 1) {
      tear(block);
      actionbar(player, "§7", t("message.kingdomsatwar.trapping.snare_torn"));
    } else {
      setState(block, "kaw:prey", "none");
      sound(block.dimension, "block.tripwire.click", block.center(), { volume: 0.8, pitch: 1.2 });
    }
  },
  tick({ block, at, dimension }) {
    if (block.permutation.getState("kaw:prey") === "none" && quiet(block) && lucky()) spring(block, hareFor(biomeOf(dimension, at)));
  },
  broken({ player, permutation, at, dimension }) {
    const prey = permutation.getState("kaw:prey");
    if (prey !== "none" && !creative(player)) for (const [id, count] of loot(prey, 1, FOOT)) dimension.spawnItem(new ItemStack(id, count), { x: at.x + 0.5, y: at.y + 0.3, z: at.z + 0.5 });
  },
});
/** Ein echter Hase, der hineinläuft, hängt fest (keiner mit Namen, an der Leine oder ein Junges); der Mordshase zerreißt sie. */
kind("minecraft:rabbit", {
  every: 5,                                                                                        // ein Satz dauert acht bis zehn Ticks: sonst springt er darüber weg
  tick(hare) {
    const block = hare.dimension.getBlock(hare.location);
    if (block?.typeId !== "kingdomsatwar:snare" || block.permutation.getState("kaw:prey") !== "none") return;
    if (hare.nameTag || hare.getComponent("minecraft:is_baby") || hare.getComponent("minecraft:leashable")?.leashHolder) return;
    const variant = hare.getComponent("minecraft:variant")?.value;
    if (variant === 99) return tear(block);
    hare.remove();
    spring(block, hareFor(biomeOf(block.dimension, block.location)));
  },
});

// ------------------------------------------------------------------------------------------- Kastenfalle
const GREENS = new Set(["minecraft:carrot", "minecraft:golden_carrot", "minecraft:yellow_flower", "minecraft:dandelion", "kingdomsatwar:cabbage"]);
const BERRIES = new Set(["minecraft:sweet_berries", "minecraft:glow_berries", "kingdomsatwar:grapes", "kingdomsatwar:strawberries"]);
export const baitOf = id => (GREENS.has(id) ? "greens" : BERRIES.has(id) ? "berries" : undefined);
station("animal_trap", {
  use({ player, block, item }) {
    const prey = block.permutation.getState("kaw:prey"), bait = baitOf(item?.typeId);
    if (prey !== "none") {
      setState(block, "kaw:prey", "none");
      setState(block, "kaw:bait", "none");
      sound(block.dimension, "open.iron_trapdoor", block.center(), { volume: 0.9, pitch: 1.1 });
      if (player.isSneaking) {
        release(block, prey);
        caught(player, prey);
      } else take(player, block, prey, 2, 10);
    } else if (bait && block.permutation.getState("kaw:bait") === "none") {
      setState(block, "kaw:bait", bait);
      sound(block.dimension, "CROP_PLANTED", block.center());
      spend(player);
    } else if (block.permutation.getState("kaw:bait") === "none") actionbar(player, "§7", t("kaw.trap.bait"));
    else actionbar(player, "§7", t("kaw.trap.waiting"));
  },
  tick({ block, at, dimension }) {
    const bait = block.permutation.getState("kaw:bait");
    if (bait === "none" || block.permutation.getState("kaw:prey") !== "none" || !quiet(block) || !lucky()) return;
    const biome = biomeOf(dimension, at);
    spring(block, bait === "berries" ? foxFor(biome) : hareFor(biome));
  },
  gone({ block, permutation }) {
    const prey = permutation.getState("kaw:prey");
    if (prey !== "none") release(block, prey);
  },
});
