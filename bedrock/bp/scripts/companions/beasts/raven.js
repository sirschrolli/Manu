// Der Rabe (RavenEntity): scheu, liebt Gold. Zahm hält er Ausschau – Ungeheuer nahe seinem Herrn tragen ein Leuchtzeichen, neue meldet er krächzend.
import { play } from "../../core/body.js";
import { alive } from "../../core/combat.js";
import { dist } from "../../core/vec.js";
import { reveal, revealed } from "../../hero/marks.js";
import { isMonster } from "../bond.js";
import { bird, birdOrder, cry, perch, takeOff, wake } from "../birds.js";
import { SIT, modeOf, pet } from "../pets.js";
import { actionbar, t } from "../../core/text.js";

const RAVEN = "kingdomsatwar:raven";
/** Alle fünf Sekunden, höchstens sechs Ungeheuer bis zwanzig Blöcke um seinen Herrn; das Zeichen hält sechs Sekunden. */
const INTERVAL = 100, RANGE = 20, MOST = 6, MARK = 120;

const PERCHES = /leaves|fence|wall$|_log$/;
bird(RAVEN, {
  cruise: 0.42, radius: 9, height: 10, air: [200, 500], ground: [400, 1000], flee: 5, circle: 2.2, treetops: true, rest: "sit",
  flap: ["entity.raven.flap", 0.7], cry: "call", peck: "peck", beak: [2, 25],
  spot: (id, block) => (PERCHES.test(id) ? 0.5 : block.isLiquid ? undefined : 0),
});

/** Hält Ausschau; gibt zurück, wie viele er zeigt. */
export function scout(state, owner) {
  const { pet: raven } = state;
  if (!owner || modeOf(raven) === SIT || dist(raven.location, owner.location) > 32) return 0;
  const foes = owner.dimension.getEntities({ location: owner.location, maxDistance: RANGE, families: ["monster"] })
    .filter(e => alive(e) && isMonster(e) && !e.getEffect("invisibility"))
    .sort((a, b) => dist(a.location, owner.location) - dist(b.location, owner.location)).slice(0, MOST);
  const fresh = foes.some(foe => !revealed(owner, foe));
  for (const foe of foes) reveal(owner, foe, MARK, 0xFF6A4A);
  if (fresh) play(raven, "call");
  return foes.length;
}

pet(RAVEN, {
  food: ["minecraft:gold_nugget"], chance: 5, heal: 4, hint: "kaw.begleiter.raven.hint",
  rest: "sit", order: birdOrder, load: wake, eats: state => play(state.pet, "peck", { quiet: true }),
  shy(state, player) {
    if (!takeOff(state)) return;
    cry(state);
    actionbar(player, "§7", t("message.kingdomsatwar.raven.shy"));
  },
  tick(state, owner) {
    perch(state, owner);
    if (owner && state.age % INTERVAL < 10) scout(state, owner);
  },
});
