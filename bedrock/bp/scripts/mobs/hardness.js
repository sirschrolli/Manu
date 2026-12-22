// Härte der Monster (Java: rules/Hardness, rules/HardCombat): doppelt so viel Leben, 50 % härtere Treffer, giftige Hiebe, und wer sie in Ruhe
// lässt, muss von vorn anfangen. Bosse haben ihre eigenen Zahlen (boss/). Den Umkreis, in dem sie wittern, legt tools/kaw/combat.py fest.
import { system } from "@minecraft/server";
import { alive, effect, heal, health } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { every, later } from "../core/time.js";
import { isEnemy, isMonster } from "./foes.js";
import { dealing } from "./strike.js";

const HEALTH = 2;
const DAMAGE = 1.5;
const FOREVER = 20000000;

/** Gibt einem Monster beim ersten Erscheinen sein volles Leben (in Schritten von vier Punkten: So viel gibt eine Stufe Extraleben). */
export function toughen(mob, more = 1) {
  const life = health(mob);
  if (!life) return;
  const base = life.effectiveMax;
  const steps = Math.round((base * HEALTH * more - base) / 4);
  if (steps < 1 || base >= 400) return;
  mob.addEffect("health_boost", FOREVER, { amplifier: Math.min(255, steps - 1), showParticles: false });
  later(1, () => mob.isValid && health(mob)?.resetToMaxValue(), "Leben der Monster");
}

onDamage("Härte", 30, hit => {
  if (hit.attacker && isEnemy(hit.attacker) && !isMonster(hit.target)) hit.amount *= DAMAGE;
});

// ------------------------------------------------------------------------------------------- Giftige Treffer
const ZOMBIES = new Set(["zombie", "husk", "drowned", "zombie_villager_v2", "zombie_villager", "zombie_pigman", "zoglin"].map(n => `minecraft:${n}`));
const SKELETONS = new Set(["skeleton", "stray", "bogged", "parched", "wither_skeleton"].map(n => `minecraft:${n}`));
const arthropod = mob => /spider|silverfish|endermite|scarab/.test(mob.typeId) || mob.getComponent("minecraft:type_family")?.hasTypeFamily("arthropod");

afterDamage("Giftige Treffer", hit => {
  const { attacker, target } = hit;
  if (target.typeId !== "minecraft:player" || hit.amount <= 0 || !attacker || !isEnemy(attacker)) return;
  const shot = !!hit.projectile || !!dealing()?.shot;
  if (shot) {
    if (SKELETONS.has(attacker.typeId) && Math.random() < 0.25) effect(target, "slowness", 60);
  } else if (!hit.melee) return;
  else if (ZOMBIES.has(attacker.typeId)) Math.random() < 0.3 && effect(target, "hunger", 200);
  else if (arthropod(attacker)) Math.random() < 0.3 && effect(target, "poison", 100);
  else if (Math.random() < 0.15) effect(target, "weakness", 80);
});

// ------------------------------------------------------------------------------------------- Heilung
/** Verwundete Monster: Kennung -> { mob, last }. Nur sie werden nachgesehen. */
const wounded = new Map();
afterDamage("Wunden der Monster", hit => {
  if (isEnemy(hit.target)) wounded.set(hit.target.id, { mob: hit.target, last: system.currentTick });
});
every(20, () => {
  const now = system.currentTick;
  for (const [id, wound] of wounded) {
    const { mob, last } = wound;
    if (!mob.isValid || !alive(mob)) {
      wounded.delete(id);
      continue;
    }
    if (now - last < 100 || mob.getComponent("minecraft:onfire")) continue;
    const life = health(mob);
    if (life.currentValue >= life.effectiveMax) wounded.delete(id);
    else heal(mob, 0.5);
  }
}, "Heilung der Monster");
