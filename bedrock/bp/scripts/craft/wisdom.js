// Erfahrungskugeln eines Sieges. Was ein Wesen von sich aus gibt, legt das Spiel hin (bei Bossen ihr Gerüst, boss/core/reward.js). Was die Mod dazutut – ein Champion gibt dreimal so
// viel, die Rune der Weisheit, wer ausgeruht ist, der Segen der Weisheit, geteilte Erfahrung –, rechnen in Java alle nacheinander an derselben Zahl (LivingExperienceDropEvent). Darum
// meldet hier jeder seinen Schritt an, und zuletzt liegt der ganze Unterschied da.
//
//   moreXp(50, (xp, { killer, dead, base }) => (wise(killer) ? Math.round(xp * 1.5) : xp));        kleine Zahl zuerst; `dead` fehlt bei Bossen
import { world } from "@minecraft/server";
import { definitionOf } from "../boss/core/define.js";
import { on } from "../core/bus.js";
import { culprit } from "../core/combat.js";
import { earned, latestOf, ORBS_REMEMBERED } from "../core/credit.js";
import { guard } from "../core/time.js";
import { XP } from "../data/craft_nature.js";
import { BODIES } from "../data/bosses.js";
import { TAG } from "../dungeon/tags.js";

const family = (entity, ...names) => names.some(name => entity.getComponent("minecraft:type_family")?.hasTypeFamily(name));
/** Wie viel Erfahrung (für Verzauberungen) ein Wesen gibt: eigene aus dem Paket, von Minecraft Ungeheuer fünf und Tiere zwei. */
export const xpOf = entity => XP[entity.typeId] ?? (family(entity, "monster") ? 5 : family(entity, "mob") && !family(entity, "villager") && !family(entity, "kaw_people") ? 2 : 0);
/** … und ein Boss: Die Kugeln legt sein Gerüst hin, am Wesen selbst steht keine. */
export const xpOfBoss = id => definitionOf(id)?.xp ?? BODIES[id.replace(/^\w+:/, "")]?.xp ?? 0;

const steps = [];
export function moreXp(order, fn) {
  steps.push({ order, fn });
  steps.sort((a, b) => a.order - b.order);
}
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Legt zu `base` das hin, was diesem Sieger mehr zusteht (`all`: auch `base` selbst). */
export function addXp(killer, base, dimension, at, dead, all = false) {
  if (!(base > 0) || !isPlayer(killer) || !killer.isValid) return;
  const xp = steps.reduce((sum, { fn }) => fn(sum, { killer, dead, base }), base), more = all ? xp : xp - base;
  if (more > 0) dimension.spawnXp(at, more);
}

/** Gerufene Gebeine geben keine Erfahrung (mobs/beasts/dungeon/crypt.js); Wächter und Endgegner zählen unten. */
const SUMMONED = "kaw_bone_summon";
world.afterEvents.entityDie.subscribe(guard("Erfahrung", ({ deadEntity: dead, damageSource }) => {
  if (!dead.isValid || isPlayer(dead) || dead.hasTag(SUMMONED) || dead.hasTag(TAG.boss)) return;
  const killer = culprit(damageSource);
  if (isPlayer(killer)) return addXp(killer, xpOf(dead), dead.dimension, dead.location, dead);
  // Setzt eine Wache oder das Feuer den letzten Schlag, gelten die Kugeln dem, der ihn zuletzt selbst traf (Java: KillCredit.onDeath, seit 1.1.2). Nach zwanzig Sekunden legt sie das Spiel
  // nicht mehr selbst hin
  const last = earned(damageSource.cause) ? latestOf(dead) : undefined;
  if (last) addXp(last.player, xpOf(dead), dead.dimension, dead.location, dead, last.ago >= ORBS_REMEMBERED);
}));
on("boss_defeated", ({ id, killer, at, dimension }) => at && addXp(culprit({ damagingEntity: killer }), xpOfBoss(id), dimension, { x: at.x, y: at.y + 1, z: at.z }));

// Ein Champion gibt dreimal so viel (Java: DungeonChampions, vor allen anderen)
moreXp(10, (xp, { dead }) => (dead?.hasTag(TAG.champion) ? xp * 3 : xp));
