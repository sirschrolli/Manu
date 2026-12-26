// Unsere eigenen Untoten gehorchen den Regeln der Untoten (Java: Merkmal „undead“): Was Lebende heilt, verletzt sie, und was Lebende verletzt, heilt sie. Bedrock
// kehrt das nur bei den Untoten von Minecraft um; „Bann“ trifft auch unsere härter, und Gift und Regeneration berühren sie von selbst nicht (alles gemessen).
import { world } from "@minecraft/server";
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
// Wie stark eine Sofortwirkung war, sagt nur, was sie an Leben ändern will: Lebende heilt sie um vier (verletzt sie um sechs), Untote verletzt sie um sechs (heilt sie um vier)
world.beforeEvents.entityHeal.subscribe(guard("Untote: Heilung", event => {
  const { healedEntity: mob, healing } = event;
  if (event.healSource.cause !== "Heal" || !restless(mob)) return;
  event.cancel = true;
  soon(() => hurt(mob, healing * 1.5, undefined, "magic"), "Untote: Heilung");
}));
// Sofortschaden kommt als Magie, die kein Script austeilt: von niemandem (der Zustand selbst), von einem Pfeil oder aus einer Flasche – dann gilt der als Angreifer, der sie warf
onDamage("Untote: Schaden", 2, hit => {
  if (hit.cause !== "magic" || hit.scripted || !restless(hit.target)) return;
  const { target, attacker, amount, projectile } = hit;
  if (attacker && projectile?.typeId !== "minecraft:arrow" && !ask("splashed", { entity: target }, false)) return;
  hit.cancel = true;
  soon(() => target.isValid && heal(target, amount / 1.5, { plain: true }), "Untote: Schaden");
});
