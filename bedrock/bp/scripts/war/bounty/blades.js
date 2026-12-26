// Ein Drittel der Räuber trägt ein altes Steinschwert statt der Eisenaxt (Java: BanditEntity.populateDefaultEquipmentSlots) – und trifft damit schwächer.
import { EntityInitializationCause, world } from "@minecraft/server";
import { harder } from "../../core/armor.js";
import { onDamage } from "../../core/damage.js";
import { guard } from "../../core/time.js";
import { chance } from "../../core/vec.js";
import { arm } from "../blows.js";

const BANDIT = "kingdomsatwar:bandit", SWORD = "kaw_steinschwert";
/** Drei Punkte bringt er selbst mit, die Axt acht dazu, das Schwert nur vier. */
const WEAKER = (3 + 4) / (3 + 8);

/** Gibt ihm das Steinschwert in die Hand. */
export function stoneSword(bandit) {
  bandit.addTag(SWORD);
  arm(bandit, "main", "minecraft:stone_sword");
}
world.afterEvents.entitySpawn.subscribe(guard("Steinschwert der Räuber", ({ entity, cause }) => {
  // (mancher ist im selben Augenblick schon wieder fort)
  if (entity.isValid && entity.typeId === BANDIT && cause !== EntityInitializationCause.Loaded && !entity.hasTag(SWORD) && chance(1 / 3)) stoneSword(entity);
}));
onDamage("Steinschwert der Räuber", 4, hit => {
  if (hit.melee && hit.attacker.typeId === BANDIT && hit.attacker.hasTag(SWORD)) harder(hit, WEAKER);
});
