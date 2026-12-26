// Der Stups: Ein Wesen, das keinem Script gehorcht, nimmt sich nur den vor, der es verletzt – also trifft es ein Hauch in dessen Namen. (Ein Ziel kennt die
// stabile Schnittstelle nicht.) `nudge(golem, player)`; es verliert dabei so gut wie nichts. Wer weit weg ist, folgt dem Stups nur manchmal (gemessen).
import { alive, hurt } from "./combat.js";
import { onDamage } from "./damage.js";

let nudging = false;
onDamage("Stups", 299, hit => {
  if (nudging) hit.amount = 0.01;
});
export function nudge(entity, foe) {
  if (!alive(entity) || !foe?.isValid) return;
  nudging = true;
  try {
    hurt(entity, 1, foe, "entityAttack", { quiet: true });
  } finally {
    nudging = false;
  }
  // (sonst flöge es zwei Blöcke weit von dem fort, zu dem es soll)
  if (entity.isValid && entity.typeId !== "minecraft:player") entity.clearVelocity();
}
