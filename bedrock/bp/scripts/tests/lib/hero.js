// Hilfen für die Proben des Helden.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { refreshAll } from "../../hero/abilities.js";
import { lucky } from "../../hero/crowns.js";
import { setXp } from "../../hero/level.js";
import { refresh } from "../../hero/powers.js";
import { hero, total } from "../../hero/state.js";

export const enchanted = (id, enchantment, level) => {
  const stack = new ItemStack(id);
  stack.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType(enchantment), level });
  return stack;
};
/** Tötet, als hätte `killer` zugeschlagen. */
export const slay = (victim, killer) => victim.applyDamage(5000, { cause: "entityAttack", damagingEntity: killer });
export const bag = player => player.getComponent("minecraft:inventory").container;
/** Gibt ihm etwas in die Hand. */
export const hold = (player, stack) => bag(player).setItem(player.selectedSlotIndex, stack);
export const count = (player, id) => {
  let n = 0;
  for (let i = 0; i < bag(player).size; i++) if (bag(player).getItem(i)?.typeId === id) n += bag(player).getItem(i).amount;
  return n;
};
export const life = entity => entity.getComponent("minecraft:health").currentValue;
export const fill = entity => entity.getComponent("minecraft:health").resetToMaxValue();

/** Gibt ihm genau diese Punkte (ohne Fenster und Kosten), auf dieser Stufe. */
export function teach(player, skills, level = 1000) {
  const data = hero(player);
  data.skills = {};
  if (data.xp !== total(level)) setXp(player, total(level));
  data.skills = { ...skills };
  refresh(player);
  refreshAll(player);
}
/** Ab jetzt gelingt ihm alles, was sonst vom Zufall abhängt. */
export const blessed = (player, on = true) => void (on ? lucky.add(player.id) : lucky.delete(player.id));

/** Ein Wesen, das stillhält: ohne Kampfstil (sonst würfelte ihn das Thema „Monster“ aus), ohne Rüstung (auf „schwer“ tragen Zombies mitunter welche, sogar
 *  verzauberte), ohne Kraft, ohne Brand. */
export function dummy(dimension, id, at) {
  const entity = dimension.spawnEntity(id, at);
  entity.setDynamicProperty("kaw:style", JSON.stringify({ temper: null, move: null, tempo: 1 }));
  for (const slot of ["armor.head", "armor.chest", "armor.legs", "armor.feet", "weapon.mainhand"]) entity.runCommand(`replaceitem entity @s slot.${slot} 0 air`);
  entity.addEffect("fire_resistance", 20000, { showParticles: false });
  entity.addEffect("slowness", 20000, { amplifier: 20, showParticles: false });
  entity.addEffect("weakness", 20000, { amplifier: 20, showParticles: false });
  return entity;
}
/** Misst Treffer: `const meter = watch(); … meter.last(ziel)`; am Ende `meter.stop()`. */
export function watch() {
  const seen = [];
  const listener = world.afterEvents.entityHurt.subscribe(event => {
    if (event.hurtEntity.isValid) seen.push({ id: event.hurtEntity.id, amount: event.damage, cause: event.damageSource.cause });
  });
  return {
    seen,
    of: entity => seen.filter(hit => hit.id === entity.id).map(hit => Math.round(hit.amount * 100) / 100),
    clear: () => void seen.splice(0),
    stop: () => world.afterEvents.entityHurt.unsubscribe(listener),
  };
}
export const items = (dimension, at, radius = 3) =>
  dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: radius }).map(e => e.getComponent("minecraft:item").itemStack);
export const sweepUp = (dimension, at) => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).forEach(e => e.remove());
