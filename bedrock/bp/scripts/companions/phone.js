// Leute ansprechen am Handy: Ein Tipp auf ein Wesen ist dort für das Spiel ein Schlag. Wer ohne Waffe in der Hand einen Bürger, einen Händler oder einen
// eigenen Soldaten antippt, will mit ihm reden – der Schlag fällt aus, und es geschieht, was sonst der Knopf täte. (Eigene Tiere: touch.js)
import { onDamage } from "../core/damage.js";
import { ownerId } from "../core/owner.js";
import { soon } from "../core/time.js";
import { isFamily } from "./bond.js";
import { touches } from "./inputs.js";
import { armed } from "./touch.js";

/** So heißt das Ansprechen im Verhalten der Leute (minecraft:interact); jeder kennt eines davon. */
const WAYS = ["kaw:talk", "kaw:touch", "kaw:tap"];
const PEOPLE = ["kaw_people", "kaw_citizen", "kaw_villager"];
onDamage("Ansprechen am Handy", 2, hit => {
  const { target, attacker, weapon } = hit;
  if (!hit.melee || hit.scripted || attacker.typeId !== "minecraft:player" || armed(weapon) || !touches(attacker)) return;
  if (!PEOPLE.some(name => isFamily(target, name)) && !(isFamily(target, "kaw_soldier") && ownerId(target) === attacker.id)) return;
  hit.cancel = true;
  soon(() => {
    for (const name of WAYS) {
      if (!target.isValid) return;
      try {
        target.triggerEvent(name);
        return;
      } catch {
        // so heißt es bei ihm nicht
      }
    }
  }, "Ansprechen am Handy");
});
