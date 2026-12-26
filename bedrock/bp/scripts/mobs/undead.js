// Unsere eigenen Untoten gehorchen den Regeln der Untoten (Java: Merkmal „undead“): Was Lebende heilt, verletzt sie, und was Lebende verletzt, heilt sie. Bedrock
// kehrt das nur bei den Untoten von Minecraft um; „Bann“ trifft auch unsere härter, und Gift und Regeneration berühren sie von selbst nicht (alles gemessen).
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { heal, hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { guard, soon } from "../core/time.js";

/** Art -> gehört sie zu unseren Untoten? */
const kinds = new Map();
export function restless(entity) {
  let is = kinds.get(entity.typeId);
  if (is === undefined) kinds.set(entity.typeId, (is = entity.typeId.startsWith("kingdomsatwar:") && !!entity.getComponent("minecraft:type_family")?.hasTypeFamily("undead")));
  return is;
}
/** Kennung -> Tick: Diesen trifft gerade ein Zustand „Sofortschaden“. Der Schaden folgt einen Tick später. */
const harmed = new Map();

world.afterEvents.effectAdd.subscribe(guard("Untote: Wirkung", ({ entity, effect }) => {
  if (effect?.typeId.replace("minecraft:", "") !== "instant_damage" || !entity.isValid || !restless(entity)) return;
  harmed.set(entity.id, system.currentTick);
  if (harmed.size > 40) harmed.delete(harmed.keys().next().value);
}));
// Um wie viel, sagt erst, was die Wirkung an Leben ändern will: Lebende heilt sie um vier (verletzt sie um sechs), Untote verletzt sie um sechs (heilt sie um vier). Aus einer
// geworfenen Flasche kommt sie ohne „effectAdd“ (gemessen)
world.beforeEvents.entityHeal.subscribe(guard("Untote: Heilung", event => {
  const { healedEntity: mob, healing } = event;
  if (event.healSource.cause !== "Heal" || !restless(mob)) return;
  event.cancel = true;
  soon(() => hurt(mob, healing * 1.5, undefined, "magic"), "Untote: Heilung");
}));
onDamage("Untote: Schaden", 2, hit => {
  if (hit.cause !== "magic" || hit.scripted || !restless(hit.target)) return;
  const { target, amount, projectile } = hit;
  if (!(system.currentTick - (harmed.get(target.id) ?? -9) < 3) && projectile?.typeId !== "minecraft:arrow" && !ask("splashed", { entity: target }, false)) return;
  hit.cancel = true;
  soon(() => target.isValid && heal(target, amount / 1.5, { plain: true }), "Untote: Schaden");
});
