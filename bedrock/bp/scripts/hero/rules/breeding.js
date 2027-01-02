// Langsamere Tierzucht (rules/HardWorld der Java-Mod): Jungtiere brauchen doppelt so lange, bis sie erwachsen sind, und die Eltern doppelt so lange,
// bis sie wieder wollen (zehn Minuten). Rind, Schaf, Schwein, Huhn, Ziege, Esel und Fuchs haben das schon in ihrem Wesen stehen
// (tools/kaw/entity_minds.py). Um alle anderen Tiere von Minecraft kümmert sich dieses Script: Kurz bevor ein Junges erwachsen wird, beginnt seine
// Kindheit noch einmal von vorn – mit demselben Ereignis wie bei der Geburt (gemessen: Es stellt die Zeit zurück) –, und wer gerade ein Junges bekam,
// nimmt solange kein Futter für die nächste Paarung.
import { world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { health } from "../../core/combat.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, soon } from "../../core/time.js";
import { dist } from "../../core/vec.js";

const FISH = /^(cod|salmon)$/, HAY = /^hay_block$/, NONE = /^$/;
/** Tier -> womit es sich paaren lässt. (Schildkröten und Schnüffler legen Eier: Bei ihnen zählt nur die Kindheit.) */
const FOOD = {
  rabbit: /^(carrot|golden_carrot|dandelion)$/, wolf: /^(cooked_)?(beef|chicken|porkchop|rabbit|mutton)$|^rotten_flesh$/, cat: FISH, ocelot: FISH,
  horse: /^(golden_carrot|(enchanted_)?golden_apple)$/, llama: HAY, trader_llama: HAY, camel: /^cactus$/, panda: /^bamboo$/, strider: /^warped_fungus$/,
  hoglin: /^crimson_fungus$/, mooshroom: /^wheat$/, axolotl: /^tropical_fish_bucket$/, armadillo: /^spider_eye$/,
  bee: /tulip$|flower|^(allium|azure_bluet|blue_orchid|dandelion|cornflower|lilac|lily_of_the_valley|oxeye_daisy|peony|pink_petals|poppy|rose_bush|spore_blossom|wither_rose|pitcher_plant)$/,
  nautilus: /^(cooked_)?(cod|salmon|pufferfish|tropical_fish)(_bucket)?$/, turtle: NONE, sniffer: NONE,
};
const kindOf = entity => FOOD[entity.typeId.slice(10)];
/** So lange ruhen die Eltern (Ticks). */
const REST = 12000;
/** So lange dauert eine Kindheit bei Minecraft (Sekunden), und so viele Ticks vor ihrem Ende beginnt sie von vorn. */
const CHILDHOOD = 1200, EARLY = 900;
const LOOK = 600, AGE = "kaw:childhood", RESTS = "kaw:rest";

/** Junge in ihrer ersten Kindheit; wie alt sie sind, steht an ihnen selbst. */
const young = new Map();
const isChild = entity => entity.hasComponent("minecraft:is_baby");
world.afterEvents.entitySpawn.subscribe(guard("Zucht", ({ entity, cause }) => {
  if (!entity.isValid || !kindOf(entity) || !isChild(entity)) return;
  if (entity.getComponent("minecraft:ageable")?.duration === CHILDHOOD) {
    entity.setDynamicProperty(AGE, 0);
    young.set(entity.id, entity);
  }
  if (cause !== "Born") return;
  const parents = entity.dimension.getEntities({ type: entity.typeId, location: entity.location, maxDistance: 6 }).filter(other => other.id !== entity.id && !isChild(other));
  for (const parent of parents.sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location)).slice(0, 2)) parent.setDynamicProperty(RESTS, gameTime() + REST);
}));
world.afterEvents.entityLoad.subscribe(guard("Zucht", ({ entity }) => {
  if (!entity.isValid || !entity.hasComponent("minecraft:ageable")) return;
  if (kindOf(entity) && entity.getDynamicProperty(AGE) !== undefined) young.set(entity.id, entity);
  if (entity.getDynamicProperty(READY) !== undefined) hasty.set(entity.id, entity);
}));
/** Alle Jungen sind um so viele Ticks älter. */
export function grown(ticks) {
  for (const [id, entity] of young) {
    if (!entity.isValid) {
      young.delete(id);
      continue;
    }
    const age = isChild(entity) ? (entity.getDynamicProperty(AGE) ?? 0) + ticks : undefined;
    if (age < CHILDHOOD * 20 - EARLY) {
      entity.setDynamicProperty(AGE, age);
      continue;
    }
    young.delete(id);
    entity.setDynamicProperty(AGE, undefined);
    if (age !== undefined) entity.triggerEvent("minecraft:entity_born");
  }
}
every(LOOK, () => young.size && grown(LOOK), "Zucht");

/** Die Jungen der Fruchtbaren Herde (Krone des Hirten) sind schon nach zehn Minuten erwachsen – auch wenn die Welt dazwischen neu lädt. */
const HASTE = 12000, READY = "kaw:grows", hasty = new Map();
export function hasten(child) {
  child.setDynamicProperty(READY, gameTime() + HASTE);
  hasty.set(child.id, child);
}
/** Wer an der Reihe ist, wird groß. */
export function ripen(now = gameTime()) {
  for (const [id, entity] of hasty) {
    if (entity.isValid && isChild(entity)) {
      if (entity.getDynamicProperty(READY) > now) continue;
      const { growUp } = entity.getComponent("minecraft:ageable") ?? {};
      entity.setDynamicProperty(READY, undefined);
      if (growUp) entity.triggerEvent(growUp.eventName);
    }
    hasty.delete(id);
  }
}
every(100, () => hasty.size && ripen(), "Fruchtbare Herde");

/** Braucht dieses Tier noch Ruhe, ehe es sich mit diesem Futter wieder paart? (Ist es verletzt, darf man es damit heilen.) */
export function rests(target, item) {
  if (!item || !kindOf(target)?.test(item.typeId.replace("minecraft:", "")) || !(target.getDynamicProperty(RESTS) > gameTime())) return false;
  const life = health(target);
  return !life || life.currentValue >= life.effectiveMax;
}
world.beforeEvents.playerInteractWithEntity.subscribe(event => {
  const { player, target, itemStack } = event;
  if (!target.isValid || !rests(target, itemStack)) return;
  event.cancel = true;
  soon(() => player.isValid && actionbar(player, "§7", t("kaw.hero.breeding.rests")), "Zucht");
});
