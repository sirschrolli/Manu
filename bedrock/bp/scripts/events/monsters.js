// Monster, die ein Ereignis herbeiruft (Blutmond, Finsternis): dieselbe Art, die dort auch sonst nachts umgeht, im Dunkeln, auf festem Boden,
// nicht zu nah und nie zu viele.
import { Difficulty, world } from "@minecraft/server";
import { rand } from "../core/vec.js";
import { biomeAt, blockAt, isAir, isGround, isPlant, sandy, surface } from "./land.js";

/** Wer nachts umgeht: [Kennung, Gewicht], nach der Landschaft. */
const COMMON = [["zombie", 95], ["zombie_villager_v2", 5], ["skeleton", 100], ["spider", 100], ["creeper", 100], ["enderman", 10], ["witch", 5]];
const AT = [
  [biome => /^dragon_graveyard/.test(biome), [["skeleton", 90], ["husk", 60], ["parched", 40], ["spider", 60], ["creeper", 60], ["enderman", 10], ["kingdomsatwar:bone_caller", 14], ["kingdomsatwar:scarab", 24]]],
  [biome => sandy(biome), [["husk", 80], ["zombie", 15], ["skeleton", 60], ["parched", 40], ["spider", 100], ["creeper", 80], ["enderman", 10]]],
  [biome => /^(ice_|cold_taiga|frozen_|jagged|snowy|grove|frost_peaks|cold_beach)/.test(biome), [["zombie", 80], ["stray", 80], ["skeleton", 20], ["spider", 70], ["creeper", 80], ["enderman", 10]]],
  [biome => /^(swampland|mangrove_swamp|mist_moor)/.test(biome), [["zombie", 70], ["bogged", 50], ["skeleton", 40], ["spider", 80], ["creeper", 80], ["witch", 20], ["slime", 60], ["kingdomsatwar:mire_shambler", 14]]],
  [biome => /^(roofed_forest|primeval_forest|pale_garden)/.test(biome), [...COMMON, ["kingdomsatwar:werewolf", 6]]],
  [biome => /^(plains|sunflower|forest|taiga|mega_taiga|savanna|meadow|birch|royal_meadows|wisteria_vale)/.test(biome), [...COMMON, ["kingdomsatwar:bandit", 8], ["kingdomsatwar:bandit_archer", 5]]],
];

export function nightMonster(biome) {
  const list = (AT.find(([test]) => test(biome)) ?? [null, COMMON])[1];
  let roll = Math.random() * list.reduce((sum, [, weight]) => sum + weight, 0);
  for (const [id, weight] of list) if ((roll -= weight) < 0) return id.includes(":") ? id : `minecraft:${id}`;
  return "minecraft:zombie";
}

/** Dürfen gerade Monster erscheinen? */
export const spawning = () => world.gameRules.doMobSpawning && world.getDifficulty() !== Difficulty.Peaceful;

export const isMonster = entity => !!entity.getComponent("minecraft:type_family")?.hasTypeFamily("monster");

/** So viele Monster sind schon um diesen Spieler. */
export const crowdAround = (player, radius) => player.dimension.getEntities({ location: player.location, maxDistance: radius, families: ["monster"] }).length;

/**
 * Lässt bis zu `count` Monster um den Spieler erscheinen, `near` bis `far` Blöcke entfernt, solange weniger als `crowd` in der Nähe sind.
 * `dark`: nur, wo es dunkel genug ist. Gibt sie zurück.
 */
export function summonAround(player, { count = 2, near = 18, far = 36, crowd = 14, radius = 40, tries = 8, dark = true, up = 24 } = {}) {
  if (!spawning()) return [];
  const room = crowd - crowdAround(player, radius);
  const { dimension, location } = player, found = [];
  for (let i = 0; i < tries && found.length < Math.min(count, room); i++) {
    const angle = rand(0, Math.PI * 2), distance = rand(near, far);
    const x = Math.floor(location.x + Math.cos(angle) * distance), z = Math.floor(location.z + Math.sin(angle) * distance);
    const land = surface(dimension, x, z);
    if (!land || !isGround(land.ground) || Math.abs(land.y - location.y) > up) continue;
    if (!(isAir(land.on) || isPlant(land.on) || land.on === "minecraft:snow_layer") || !isAir(blockAt(dimension, { x, y: land.y + 1, z })?.typeId ?? "")) continue;
    if (dimension.getPlayers({ location: { x, y: land.y, z }, maxDistance: near - 4 }).length) continue;
    if (dark && blockLight(dimension, { x, y: land.y, z }) > 0) continue;
    try {
      const mob = dimension.spawnEntity(nightMonster(biomeAt(dimension, { x, y: land.y, z })), { x: x + 0.5, y: land.y, z: z + 0.5 }, { initialRotation: rand(-180, 180) });
      found.push(mob);
    } catch {
      // diese Art gibt es hier nicht
    }
  }
  return found;
}

/** Licht von Fackeln und Laternen; 0, wo nur der Himmel leuchtet. */
export function blockLight(dimension, at) {
  try {
    const light = dimension.getLightLevel(at);
    return light > dimension.getSkyLightLevel(at) ? light : 0;
  } catch {
    return 15;
  }
}
