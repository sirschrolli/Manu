// Die Eule (OwlEntity): bei Tag döst sie, bei Nacht jagt sie. Zahm wacht sie: Ihr Herr sieht im Dunkeln mit ihren Augen, und sie stellt Phantome.
import { hasPose, play, pose } from "../../core/body.js";
import { alive } from "../../core/combat.js";
import { actionbar, t } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { isTame } from "../bond.js";
import { bird, birdOrder, cry, face, isDay, perch, takeOff, wake } from "../birds.js";
import { SIT, modeOf, pet } from "../pets.js";

const OWL = "kingdomsatwar:owl";
/** So nah muss sie sein; die Nachtsicht wird laufend erneuert, darum flackert sie nie. */
const WATCH = 16, SIGHT = 420;

bird(OWL, {
  cruise: 0.38, radius: 12, height: 8, air: [400, 600], ground: [300, 600], flee: 4, circle: 2.4, treetops: true, rest: "sit",
  flap: ["entity.owl.flap", 0.25], cry: "call", peck: "peck", beak: [3, 25],
  // am liebsten oben in den Bäumen
  spot: (id, block) => (/leaves|_log$/.test(id) ? 4 : block.isLiquid ? undefined : 0),
  busy: state => isDay() && !!(state.groundBudget = Math.max(state.groundBudget ?? 0, state.groundTicks + 200)) && false,
  stirred: state => pose(state.pet, "dozing", false),
});

/** Die Nachtwache. `night` gibt die Tageszeit vor (für Proben). */
export function keepWatch(state, owner, night = !isDay()) {
  if (!night || !owner || dist(state.pet.location, owner.location) > WATCH) return false;
  owner.addEffect("night_vision", SIGHT, { amplifier: 0, showParticles: false });
  if (modeOf(state.pet) !== SIT && !state.foe) {
    const phantom = owner.dimension.getEntities({ location: owner.location, maxDistance: 24, type: "minecraft:phantom", closest: 1 })[0];
    if (alive(phantom)) face(state, phantom);
  }
  return true;
}

pet(OWL, {
  food: ["minecraft:rabbit"], chance: 5, heal: 4, hint: "kaw.begleiter.owl.hint",
  rest: "sit", order: birdOrder, load: wake, eats: state => play(state.pet, "peck", { quiet: true }),
  shy(state, player) {
    if (!takeOff(state)) return;
    cry(state);
    actionbar(player, "§7", t("message.kingdomsatwar.owl.shy"));
  },
  tick(state, owner) {
    const { pet: owl } = state, day = isDay(), tame = isTame(owl);
    if (!tame && day && state.air && !state.spot) state.airBudget = Math.min(state.airBudget, state.airTicks + 40);   // bei Tag sucht sie sich einen Ast
    perch(state, owner);
    const dozing = day && !state.air && !state.foe && (!tame || modeOf(owl) === SIT);
    if (dozing !== hasPose(owl, "dozing")) pose(owl, "dozing", dozing);
    if (owner && state.age % 40 < 10) keepWatch(state, owner);
  },
});
