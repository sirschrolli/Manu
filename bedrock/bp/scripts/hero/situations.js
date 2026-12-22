// Die Lagen: wann ein Knoten wie „Nachtklinge“ oder „Rückenstich“ gilt. Hiebe, Pfeile und Zauber zählen – der Sturzhieb nur für Hiebe, der
// Fernschuss nur für Geschosse.
import { EquipmentSlot } from "@minecraft/server";
import { alive, health } from "../core/combat.js";
import { afflicted } from "../core/effects.js";
import { manaShare, maxMana } from "../core/mana.js";
import { fullMoon, isDay, isNight, raining, underSky } from "../core/sky.js";
import { dist, norm, sub } from "../core/vec.js";
import { is } from "./foes.js";

const SEA_LEVEL = 63;
const WOODS = ["forest", "taiga", "jungle"];
const at = entity => entity.dimension.id.replace("minecraft:", "");
const full = entity => {
  const h = health(entity);
  return !!h && h.currentValue >= h.effectiveMax - 1e-3;
};

/** Steht er hinter dem Ziel (es schaut von ihm weg)? */
function behind(player, target) {
  const look = norm({ ...target.getViewDirection(), y: 0 }), to = norm({ ...sub(player.location, target.location), y: 0 });
  return look.x * to.x + look.z * to.z < -0.3;
}
const crowd = player => player.dimension.getEntities({ location: player.location, maxDistance: 8, excludeTypes: ["minecraft:item", "minecraft:xp_orb"] })
  .filter(e => is(e, "E") && alive(e)).length >= 3;

const WHEN = {
  night: ({ attacker }) => isNight(attacker),
  full_moon: ({ attacker }) => isNight(attacker) && fullMoon(),
  day: ({ attacker }) => isDay(attacker) && underSky(attacker),
  undead: ({ target }) => is(target, "U"),
  arthropod: ({ target }) => is(target, "A"),
  illager: ({ target }) => is(target, "I") || target.typeId === "minecraft:witch",
  beast: ({ target }) => is(target, "T"),
  aquatic: ({ target }) => is(target, "W"),
  airborne: ({ attacker, melee }) => melee && !attacker.isOnGround && !attacker.isClimbing && !attacker.isInWater && attacker.getVelocity().y < -0.02,
  behind: ({ attacker, target }) => behind(attacker, target),
  first_strike: ({ target, health: before }) => before >= (health(target)?.effectiveMax ?? Infinity) - 1e-3,
  full_health: ({ attacker }) => full(attacker),
  outnumbered: ({ attacker }) => crowd(attacker),
  burning: ({ target }) => !!target.getComponent("minecraft:onfire"),
  in_water: ({ attacker }) => attacker.isInWater,
  rain: ({ attacker }) => raining(attacker),
  underground: ({ attacker }) => at(attacker) === "overworld" && attacker.location.y < SEA_LEVEL && !underSky(attacker),
  nether: ({ attacker }) => at(attacker) === "nether",
  foreign: ({ attacker }) => at(attacker) !== "overworld" && at(attacker) !== "nether",
  sneaking: ({ attacker }) => attacker.isSneaking,
  mounted: ({ attacker }) => !!attacker.getComponent("minecraft:riding"),
  forest: ({ attacker }) => attacker.dimension.getBiome(attacker.location)?.getTags().some(tag => WOODS.includes(tag)),
  afflicted: ({ target }) => afflicted(target),
  full_mana: ({ attacker }) => maxMana(attacker) > 0 && manaShare(attacker) >= 0.9,
  shield: ({ attacker }) => /shield/.test(attacker.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Offhand)?.typeId ?? ""),
  far_shot: ({ attacker, target, projectile }) => !!projectile && dist(attacker.location, target.location) >= 20,
  full_food: ({ attacker }) => (attacker.getComponent("minecraft:player.hunger")?.currentValue ?? 0) >= 20,
};

/** Gilt diese Lage für den Treffer? */
export const holds = (name, hit) => !!WHEN[name]?.(hit);
/** Was alle Lagen zusammen für diesen Treffer bringen (`own`: Lage -> Zuschlag). */
export const situational = (own, hit) => Object.entries(own).reduce((sum, [name, bonus]) => sum + (holds(name, hit) ? bonus : 0), 0);
